package edu.ddd.cp.layered.application.purchasing;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import edu.ddd.cp.layered.application.inventory.InventoryService;
import edu.ddd.cp.layered.application.inventory.ReceiveStockCommand;
import edu.ddd.cp.layered.domain.purchasing.PurchaseOrder;
import edu.ddd.cp.layered.domain.purchasing.PurchaseOrderLine;
import edu.ddd.cp.layered.domain.purchasing.PurchaseOrderLineDecision;
import edu.ddd.cp.layered.infrastructure.purchasing.PurchaseOrderRepository;
import edu.ddd.cp.shared.kernel.BusinessRuleException;
import edu.ddd.cp.shared.kernel.RestaurantCalendar;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Purchase order acceptance scenario. It calls the public Inventory application
 * service in the same transaction, so accepted lines create stock atomically with
 * the inspection decision while rejected lines only mark a return.
 */
@Service("layeredPurchaseReceptionService")
public class PurchaseReceptionService {

	private final PurchaseOrderRepository purchaseOrderRepository;

	private final InventoryService inventoryService;

	private final RestaurantCalendar calendar;

	public PurchaseReceptionService(PurchaseOrderRepository purchaseOrderRepository, InventoryService inventoryService,
			RestaurantCalendar calendar) {
		this.purchaseOrderRepository = purchaseOrderRepository;
		this.inventoryService = inventoryService;
		this.calendar = calendar;
	}

	@Transactional
	public void accept(InspectPurchaseOrderCommand command) {
		if (command.orderId() == null) {
			throw new BusinessRuleException("Не выбран заказ поставщику");
		}
		if (command.lines() == null || command.lines().isEmpty()) {
			throw new BusinessRuleException("Приёмка требует решения по каждой строке заказа");
		}
		Map<UUID, PurchaseOrderLineDecision> decisions = new LinkedHashMap<>();
		for (PurchaseOrderLineDecision line : command.lines()) {
			if (line == null) {
				throw new BusinessRuleException("Не заполнено решение по строке заказа");
			}
			if (decisions.put(line.lineId(), line) != null) {
				throw new BusinessRuleException("Строка заказа указана в приёмке несколько раз");
			}
		}

		PurchaseOrder order = purchaseOrderRepository.lockById(command.orderId())
			.orElseThrow(() -> new BusinessRuleException("Заказ поставщику не найден"));
		List<PurchaseOrderLine> acceptedLines = order.inspect(decisions, calendar.now());
		for (PurchaseOrderLine line : acceptedLines) {
			PurchaseOrderLineDecision decision = decisions.get(line.getId());
			inventoryService.receive(new ReceiveStockCommand(line.getProductId(), line.getQuantity(),
					decision.expiryDate(), line.getId()));
		}
		purchaseOrderRepository.save(order);
	}

}
