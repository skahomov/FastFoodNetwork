package edu.ddd.cp.layered.domain.purchasing;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import edu.ddd.cp.shared.kernel.BusinessRuleException;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PurchaseOrderTest {

	private static final Instant T0 = Instant.parse("2026-03-10T09:00:00Z");

	private static final UUID SUPPLIER = UUID.randomUUID();

	private static final UUID PRODUCT_A = UUID.randomUUID();

	private static final UUID PRODUCT_B = UUID.randomUUID();

	private final PurchaseOrder order = PurchaseOrder.draft(UUID.randomUUID(), SUPPLIER, T0);

	@Test
	void emptyDraftCannotBeSentAndCompositionIsFrozenAfterSending() {
		assertThatThrownBy(() -> order.send(T0)).isInstanceOf(BusinessRuleException.class);
		assertThat(order.getStatus()).isEqualTo(PurchaseOrderStatus.DRAFT);

		UUID lineA = UUID.randomUUID();
		order.addLine(lineA, PRODUCT_A, new BigDecimal("5"));
		assertThatThrownBy(() -> order.addLine(UUID.randomUUID(), PRODUCT_A, new BigDecimal("2")))
			.isInstanceOf(BusinessRuleException.class);
		order.removeLine(lineA);
		assertThat(order.getLines()).isEmpty();
		order.addLine(lineA, PRODUCT_A, new BigDecimal("5"));
		order.addLine(UUID.randomUUID(), PRODUCT_B, new BigDecimal("2"));

		order.send(T0.plusSeconds(10));
		assertThat(order.getStatus()).isEqualTo(PurchaseOrderStatus.SENT);

		assertThatThrownBy(() -> order.addLine(UUID.randomUUID(), PRODUCT_A, new BigDecimal("1")))
			.isInstanceOf(BusinessRuleException.class);
		assertThatThrownBy(() -> order.removeLine(lineA)).isInstanceOf(BusinessRuleException.class);
		assertThat(order.getLines()).hasSize(2);
	}

	@Test
	void supplierRejectionIsAllowedOnlyBeforeShipment() {
		PurchaseOrder rejectedFromSent = orderWithLine();
		rejectedFromSent.send(T0);
		rejectedFromSent.reject(T0.plusSeconds(1));
		assertThat(rejectedFromSent.getStatus()).isEqualTo(PurchaseOrderStatus.REJECTED);

		PurchaseOrder rejectedFromConfirmed = orderWithLine();
		rejectedFromConfirmed.send(T0);
		rejectedFromConfirmed.confirm(T0.plusSeconds(1));
		rejectedFromConfirmed.reject(T0.plusSeconds(2));
		assertThat(rejectedFromConfirmed.getStatus()).isEqualTo(PurchaseOrderStatus.REJECTED);

		PurchaseOrder shipped = orderArrived();
		assertThatThrownBy(() -> shipped.reject(T0.plusSeconds(10))).isInstanceOf(BusinessRuleException.class);
		assertThat(shipped.getStatus()).isEqualTo(PurchaseOrderStatus.ARRIVED);
	}

	@Test
	void acceptanceRequiresDecisionForEveryLineAndExpiryForAcceptedLine() {
		PurchaseOrder arrived = orderArrived();
		PurchaseOrderLine lineA = arrived.getLines().get(0);
		PurchaseOrderLine lineB = arrived.getLines().get(1);

		assertThatThrownBy(() -> arrived.inspect(Map.of(), T0)).isInstanceOf(BusinessRuleException.class);
		assertThatThrownBy(() -> arrived.inspect(Map.of(lineA.getId(),
				new PurchaseOrderLineDecision(lineA.getId(), true, LocalDate.of(2026, 3, 20), null)), T0))
			.isInstanceOf(BusinessRuleException.class);
		assertThatThrownBy(() -> new PurchaseOrderLineDecision(lineA.getId(), true, null, null))
			.isInstanceOf(BusinessRuleException.class);
		assertThat(arrived.getStatus()).isEqualTo(PurchaseOrderStatus.ARRIVED);
		assertThat(arrived.getLines()).allMatch(PurchaseOrderLine::isNew);
		assertThat(lineB.getId()).isNotNull();
	}

	@Test
	void mixedAcceptanceFinalizesWithReturnAndRepeatedInspectionIsIdempotent() {
		PurchaseOrder arrived = orderArrived();
		PurchaseOrderLine lineA = arrived.getLines().get(0);
		PurchaseOrderLine lineB = arrived.getLines().get(1);
		Map<UUID, PurchaseOrderLineDecision> decisions = new LinkedHashMap<>();
		decisions.put(lineA.getId(),
				new PurchaseOrderLineDecision(lineA.getId(), true, LocalDate.of(2026, 3, 20), null));
		decisions.put(lineB.getId(),
				new PurchaseOrderLineDecision(lineB.getId(), false, null, "  Повреждена упаковка  "));

		List<PurchaseOrderLine> accepted = arrived.inspect(decisions, T0.plusSeconds(20));

		assertThat(arrived.getStatus()).isEqualTo(PurchaseOrderStatus.ACCEPTED_WITH_RETURN);
		assertThat(accepted).extracting(PurchaseOrderLine::getId).containsExactly(lineA.getId());
		assertThat(lineA.getStatus()).isEqualTo(PurchaseOrderLineStatus.ACCEPTED);
		assertThat(lineB.getStatus()).isEqualTo(PurchaseOrderLineStatus.REJECTED);
		assertThat(lineB.getRejectionReason()).isEqualTo("Повреждена упаковка");
		assertThat(lineA.getInspectedAt()).isEqualTo(T0.plusSeconds(20));

		// Repeating the same decisions is idempotent.
		List<PurchaseOrderLine> repeated = arrived.inspect(decisions, T0.plusSeconds(30));
		assertThat(arrived.getStatus()).isEqualTo(PurchaseOrderStatus.ACCEPTED_WITH_RETURN);
		assertThat(repeated).extracting(PurchaseOrderLine::getId).containsExactly(lineA.getId());
		assertThat(lineA.getInspectedAt()).isEqualTo(T0.plusSeconds(20));

		// Changing the decision of an inspected line is rejected.
		Map<UUID, PurchaseOrderLineDecision> changed = new LinkedHashMap<>(decisions);
		changed.put(lineB.getId(),
				new PurchaseOrderLineDecision(lineB.getId(), true, LocalDate.of(2026, 3, 21), null));
		assertThatThrownBy(() -> arrived.inspect(changed, T0.plusSeconds(40)))
			.isInstanceOf(BusinessRuleException.class);
		assertThat(lineB.getStatus()).isEqualTo(PurchaseOrderLineStatus.REJECTED);
		assertThat(arrived.getStatus()).isEqualTo(PurchaseOrderStatus.ACCEPTED_WITH_RETURN);
	}

	@Test
	void allAcceptedAndAllRejectedProduceTerminalStatuses() {
		PurchaseOrder allAccepted = orderArrived();
		Map<UUID, PurchaseOrderLineDecision> acceptAll = new LinkedHashMap<>();
		for (PurchaseOrderLine line : allAccepted.getLines()) {
			acceptAll.put(line.getId(),
					new PurchaseOrderLineDecision(line.getId(), true, LocalDate.of(2026, 3, 25), null));
		}
		assertThat(allAccepted.inspect(acceptAll, T0.plusSeconds(20))).hasSize(2);
		assertThat(allAccepted.getStatus()).isEqualTo(PurchaseOrderStatus.ACCEPTED);

		PurchaseOrder allRejected = orderArrived();
		Map<UUID, PurchaseOrderLineDecision> rejectAll = new LinkedHashMap<>();
		for (PurchaseOrderLine line : allRejected.getLines()) {
			rejectAll.put(line.getId(),
					new PurchaseOrderLineDecision(line.getId(), false, null, null));
		}
		assertThat(allRejected.inspect(rejectAll, T0.plusSeconds(20))).isEmpty();
		assertThat(allRejected.getStatus()).isEqualTo(PurchaseOrderStatus.RETURNED);
	}

	private PurchaseOrder orderWithLine() {
		PurchaseOrder result = PurchaseOrder.draft(UUID.randomUUID(), SUPPLIER, T0);
		result.addLine(UUID.randomUUID(), PRODUCT_A, new BigDecimal("5"));
		return result;
	}

	private PurchaseOrder orderArrived() {
		PurchaseOrder result = PurchaseOrder.draft(UUID.randomUUID(), SUPPLIER, T0);
		result.addLine(UUID.randomUUID(), PRODUCT_A, new BigDecimal("5"));
		result.addLine(UUID.randomUUID(), PRODUCT_B, new BigDecimal("3"));
		result.send(T0.plusSeconds(1));
		result.confirm(T0.plusSeconds(2));
		result.ship(T0.plusSeconds(3));
		result.arrive(T0.plusSeconds(4));
		return result;
	}

}
