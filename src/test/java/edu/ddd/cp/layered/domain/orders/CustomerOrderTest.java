package edu.ddd.cp.layered.domain.orders;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;

import edu.ddd.cp.shared.kernel.BusinessRuleException;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CustomerOrderTest {

	private static final Instant T0 = Instant.parse("2026-03-10T09:00:00Z");

	private static final UUID BURGER = UUID.fromString("33333333-3333-3333-3333-333333333301");

	private static final UUID FRIES = UUID.fromString("33333333-3333-3333-3333-333333333302");

	private final CustomerOrder order = CustomerOrder.draft(UUID.randomUUID(), T0);

	@Test
	void draftSupportsCompositionChangesAndRejectsEmptyTransfer() {
		assertThatThrownBy(() -> order.place(Map.of(), T0)).isInstanceOf(BusinessRuleException.class);

		UUID burgerLine = UUID.randomUUID();
		order.addLine(burgerLine, BURGER, "Чизбургер", new BigDecimal("349.00"), 2);
		assertThat(order.getTotalAmount()).isEqualByComparingTo("698.00");
		assertThatThrownBy(() -> order.addLine(UUID.randomUUID(), BURGER, "Чизбургер", new BigDecimal("349.00"), 1))
			.isInstanceOf(BusinessRuleException.class);
		order.changeLineQuantity(burgerLine, 3);
		assertThat(order.getTotalAmount()).isEqualByComparingTo("1047.00");

		UUID friesLine = UUID.randomUUID();
		order.addLine(friesLine, FRIES, "Картофель фри", new BigDecimal("149.00"), 1);
		order.removeLine(friesLine);
		assertThat(order.getTotalAmount()).isEqualByComparingTo("1047.00");
		assertThat(order.getLines()).hasSize(1);

		order.place(Map.of(BURGER, new MenuItemSnapshot(BURGER, "Чизбургер", new BigDecimal("349.00"))), T0);
		assertThat(order.getStatus()).isEqualTo(CustomerOrderStatus.PLACED);

		assertThatThrownBy(() -> order.addLine(UUID.randomUUID(), FRIES, "Картофель фри", new BigDecimal("149.00"), 1))
			.isInstanceOf(BusinessRuleException.class);
		assertThatThrownBy(() -> order.changeLineQuantity(burgerLine, 1)).isInstanceOf(BusinessRuleException.class);
		assertThatThrownBy(() -> order.removeLine(burgerLine)).isInstanceOf(BusinessRuleException.class);
	}

	@Test
	void priceIsReFixedFromCurrentMenuWhenPlacedAndFrozenAfterwards() {
		UUID lineId = UUID.randomUUID();
		order.addLine(lineId, BURGER, "Старое имя", new BigDecimal("300.00"), 2);
		assertThat(order.getTotalAmount()).isEqualByComparingTo("600.00");

		order.place(Map.of(BURGER, new MenuItemSnapshot(BURGER, "Чизбургер", new BigDecimal("349.00"))), T0);

		CustomerOrderLine line = order.getLines().get(0);
		assertThat(line.getNameSnapshot()).isEqualTo("Чизбургер");
		assertThat(line.getPriceSnapshot()).isEqualByComparingTo("349.00");
		assertThat(line.getLineTotal()).isEqualByComparingTo("698.00");
		assertThat(order.getTotalAmount()).isEqualByComparingTo("698.00");

		// A later menu change cannot affect the already placed order.
		order.startPreparation(T0.plusSeconds(1));
		assertThat(line.getPriceSnapshot()).isEqualByComparingTo("349.00");
		assertThat(order.getTotalAmount()).isEqualByComparingTo("698.00");
	}

	@Test
	void orderBecomesReadyOnlyWhenAllLinesAreReadyAndRepeatedCompletionIsIdempotent() {
		UUID burgerLine = UUID.randomUUID();
		UUID friesLine = UUID.randomUUID();
		order.addLine(burgerLine, BURGER, "Чизбургер", new BigDecimal("349.00"), 1);
		order.addLine(friesLine, FRIES, "Картофель фри", new BigDecimal("149.00"), 1);
		order.place(Map.of(BURGER, new MenuItemSnapshot(BURGER, "Чизбургер", new BigDecimal("349.00")), FRIES,
				new MenuItemSnapshot(FRIES, "Картофель фри", new BigDecimal("149.00"))), T0);

		assertThatThrownBy(() -> order.markLineReady(burgerLine, T0)).isInstanceOf(BusinessRuleException.class);
		assertThatThrownBy(() -> order.complete(T0)).isInstanceOf(BusinessRuleException.class);

		order.startPreparation(T0.plusSeconds(1));
		assertThat(order.getStatus()).isEqualTo(CustomerOrderStatus.IN_PREPARATION);
		order.markLineReady(burgerLine, T0.plusSeconds(2));
		assertThat(order.getStatus()).isEqualTo(CustomerOrderStatus.IN_PREPARATION);
		order.markLineReady(friesLine, T0.plusSeconds(3));
		assertThat(order.getStatus()).isEqualTo(CustomerOrderStatus.READY);
		assertThat(order.getReadyAt()).isEqualTo(T0.plusSeconds(3));

		assertThat(order.complete(T0.plusSeconds(4))).isTrue();
		assertThat(order.getStatus()).isEqualTo(CustomerOrderStatus.COMPLETED);
		assertThat(order.getCompletedAt()).isEqualTo(T0.plusSeconds(4));
		assertThat(order.complete(T0.plusSeconds(5))).isFalse();
		assertThat(order.getCompletedAt()).isEqualTo(T0.plusSeconds(4));
	}

	@Test
	void cancellationIsAllowedInDraftAndPlacedButForbiddenAfterPreparationStarts() {
		CustomerOrder draft = CustomerOrder.draft(UUID.randomUUID(), T0);
		draft.cancel(T0);
		assertThat(draft.getStatus()).isEqualTo(CustomerOrderStatus.CANCELLED);
		assertThatThrownBy(() -> draft.complete(T0)).isInstanceOf(BusinessRuleException.class);

		CustomerOrder placed = placedOrder();
		placed.cancel(T0.plusSeconds(2));
		assertThat(placed.getStatus()).isEqualTo(CustomerOrderStatus.CANCELLED);

		CustomerOrder inPreparation = placedOrder();
		inPreparation.startPreparation(T0.plusSeconds(2));
		assertThatThrownBy(() -> inPreparation.cancel(T0.plusSeconds(3)))
			.isInstanceOf(BusinessRuleException.class);
		assertThat(inPreparation.getStatus()).isEqualTo(CustomerOrderStatus.IN_PREPARATION);

		CustomerOrder ready = placedOrder();
		ready.startPreparation(T0.plusSeconds(2));
		ready.markLineReady(ready.getLines().get(0).getId(), T0.plusSeconds(3));
		assertThatThrownBy(() -> ready.cancel(T0.plusSeconds(4))).isInstanceOf(BusinessRuleException.class);
		assertThat(ready.getStatus()).isEqualTo(CustomerOrderStatus.READY);
	}

	private CustomerOrder placedOrder() {
		CustomerOrder result = CustomerOrder.draft(UUID.randomUUID(), T0);
		result.addLine(UUID.randomUUID(), BURGER, "Чизбургер", new BigDecimal("349.00"), 1);
		result.place(Map.of(BURGER, new MenuItemSnapshot(BURGER, "Чизбургер", new BigDecimal("349.00"))), T0);
		return result;
	}

}
