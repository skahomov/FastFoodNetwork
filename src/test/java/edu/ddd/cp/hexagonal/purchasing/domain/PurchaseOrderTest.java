package edu.ddd.cp.hexagonal.purchasing.domain;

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
		assertThat(order.status()).isEqualTo(PurchaseOrderStatus.DRAFT);

		UUID lineA = UUID.randomUUID();
		order.addLine(lineA, PRODUCT_A, new BigDecimal("5"));
		assertThatThrownBy(() -> order.addLine(UUID.randomUUID(), PRODUCT_A, new BigDecimal("2")))
			.isInstanceOf(BusinessRuleException.class);
		order.removeLine(lineA);
		assertThat(order.lines()).isEmpty();
		order.addLine(lineA, PRODUCT_A, new BigDecimal("5"));
		order.addLine(UUID.randomUUID(), PRODUCT_B, new BigDecimal("2"));

		order.send(T0.plusSeconds(10));
		assertThat(order.status()).isEqualTo(PurchaseOrderStatus.SENT);

		assertThatThrownBy(() -> order.addLine(UUID.randomUUID(), PRODUCT_A, new BigDecimal("1")))
			.isInstanceOf(BusinessRuleException.class);
		assertThatThrownBy(() -> order.removeLine(lineA)).isInstanceOf(BusinessRuleException.class);
		assertThat(order.lines()).hasSize(2);
	}

	@Test
	void supplierRejectionIsAllowedOnlyBeforeShipment() {
		PurchaseOrder rejectedFromSent = orderWithLine();
		rejectedFromSent.send(T0);
		rejectedFromSent.reject(T0.plusSeconds(1));
		assertThat(rejectedFromSent.status()).isEqualTo(PurchaseOrderStatus.REJECTED);

		PurchaseOrder rejectedFromConfirmed = orderWithLine();
		rejectedFromConfirmed.send(T0);
		rejectedFromConfirmed.confirm(T0.plusSeconds(1));
		rejectedFromConfirmed.reject(T0.plusSeconds(2));
		assertThat(rejectedFromConfirmed.status()).isEqualTo(PurchaseOrderStatus.REJECTED);

		PurchaseOrder shipped = orderArrived();
		assertThatThrownBy(() -> shipped.reject(T0.plusSeconds(10))).isInstanceOf(BusinessRuleException.class);
		assertThat(shipped.status()).isEqualTo(PurchaseOrderStatus.ARRIVED);
	}

	@Test
	void acceptanceRequiresDecisionForEveryLineAndExpiryForAcceptedLine() {
		PurchaseOrder arrived = orderArrived();
		PurchaseOrderLine lineA = arrived.lines().get(0);
		PurchaseOrderLine lineB = arrived.lines().get(1);

		assertThatThrownBy(() -> arrived.inspect(Map.of(), T0)).isInstanceOf(BusinessRuleException.class);
		assertThatThrownBy(() -> arrived.inspect(Map.of(lineA.id(),
				new PurchaseOrderLineDecision(lineA.id(), true, LocalDate.of(2026, 3, 20), null)), T0))
			.isInstanceOf(BusinessRuleException.class);
		assertThatThrownBy(() -> new PurchaseOrderLineDecision(lineA.id(), true, null, null))
			.isInstanceOf(BusinessRuleException.class);
		assertThat(arrived.status()).isEqualTo(PurchaseOrderStatus.ARRIVED);
		assertThat(arrived.lines()).allMatch(PurchaseOrderLine::isNew);
		assertThat(lineB.id()).isNotNull();
	}

	@Test
	void mixedAcceptanceFinalizesWithReturnAndRepeatedInspectionIsIdempotent() {
		PurchaseOrder arrived = orderArrived();
		PurchaseOrderLine lineA = arrived.lines().get(0);
		PurchaseOrderLine lineB = arrived.lines().get(1);
		Map<UUID, PurchaseOrderLineDecision> decisions = new LinkedHashMap<>();
		decisions.put(lineA.id(),
				new PurchaseOrderLineDecision(lineA.id(), true, LocalDate.of(2026, 3, 20), null));
		decisions.put(lineB.id(),
				new PurchaseOrderLineDecision(lineB.id(), false, null, "  Повреждена упаковка  "));

		List<PurchaseOrderLine> accepted = arrived.inspect(decisions, T0.plusSeconds(20));

		assertThat(arrived.status()).isEqualTo(PurchaseOrderStatus.ACCEPTED_WITH_RETURN);
		assertThat(accepted).extracting(PurchaseOrderLine::id).containsExactly(lineA.id());
		assertThat(lineA.status()).isEqualTo(PurchaseOrderLineStatus.ACCEPTED);
		assertThat(lineB.status()).isEqualTo(PurchaseOrderLineStatus.REJECTED);
		assertThat(lineB.rejectionReason()).isEqualTo("Повреждена упаковка");
		assertThat(lineA.inspectedAt()).isEqualTo(T0.plusSeconds(20));

		// Repeating the same decisions is idempotent.
		List<PurchaseOrderLine> repeated = arrived.inspect(decisions, T0.plusSeconds(30));
		assertThat(arrived.status()).isEqualTo(PurchaseOrderStatus.ACCEPTED_WITH_RETURN);
		assertThat(repeated).extracting(PurchaseOrderLine::id).containsExactly(lineA.id());
		assertThat(lineA.inspectedAt()).isEqualTo(T0.plusSeconds(20));

		// Changing the decision of an inspected line is rejected.
		Map<UUID, PurchaseOrderLineDecision> changed = new LinkedHashMap<>(decisions);
		changed.put(lineB.id(),
				new PurchaseOrderLineDecision(lineB.id(), true, LocalDate.of(2026, 3, 21), null));
		assertThatThrownBy(() -> arrived.inspect(changed, T0.plusSeconds(40)))
			.isInstanceOf(BusinessRuleException.class);
		assertThat(lineB.status()).isEqualTo(PurchaseOrderLineStatus.REJECTED);
		assertThat(arrived.status()).isEqualTo(PurchaseOrderStatus.ACCEPTED_WITH_RETURN);
	}

	@Test
	void allAcceptedAndAllRejectedProduceTerminalStatuses() {
		PurchaseOrder allAccepted = orderArrived();
		Map<UUID, PurchaseOrderLineDecision> acceptAll = new LinkedHashMap<>();
		for (PurchaseOrderLine line : allAccepted.lines()) {
			acceptAll.put(line.id(),
					new PurchaseOrderLineDecision(line.id(), true, LocalDate.of(2026, 3, 25), null));
		}
		assertThat(allAccepted.inspect(acceptAll, T0.plusSeconds(20))).hasSize(2);
		assertThat(allAccepted.status()).isEqualTo(PurchaseOrderStatus.ACCEPTED);

		PurchaseOrder allRejected = orderArrived();
		Map<UUID, PurchaseOrderLineDecision> rejectAll = new LinkedHashMap<>();
		for (PurchaseOrderLine line : allRejected.lines()) {
			rejectAll.put(line.id(),
					new PurchaseOrderLineDecision(line.id(), false, null, null));
		}
		assertThat(allRejected.inspect(rejectAll, T0.plusSeconds(20))).isEmpty();
		assertThat(allRejected.status()).isEqualTo(PurchaseOrderStatus.RETURNED);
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
