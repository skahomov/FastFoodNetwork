package edu.ddd.cp.hexagonal.purchasing.application.service;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import edu.ddd.cp.hexagonal.purchasing.application.command.InspectPurchaseOrderCommand;
import edu.ddd.cp.hexagonal.purchasing.application.port.in.PurchaseReceptionUseCase;
import edu.ddd.cp.hexagonal.purchasing.application.port.out.InventoryReceiptRequest;
import edu.ddd.cp.hexagonal.purchasing.application.port.out.InventoryReceivingPort;
import edu.ddd.cp.hexagonal.purchasing.application.port.out.PurchaseOrderCalendarPort;
import edu.ddd.cp.hexagonal.purchasing.application.port.out.PurchaseOrderRepository;
import edu.ddd.cp.hexagonal.purchasing.domain.PurchaseOrder;
import edu.ddd.cp.hexagonal.purchasing.domain.PurchaseOrderLine;
import edu.ddd.cp.hexagonal.purchasing.domain.PurchaseOrderLineDecision;
import edu.ddd.cp.shared.kernel.BusinessRuleException;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Purchase order acceptance use case. Accepted lines are received through the
 * InventoryReceivingPort output port in the same transaction; rejected lines only
 * mark a return and never increase stock.
 */
@Service("hexagonalPurchaseReceptionService")
public class PurchaseReceptionService implements PurchaseReceptionUseCase {

	private final PurchaseOrderRepository purchaseOrderRepository;

	private final InventoryReceivingPort inventoryReceivingPort;

	private final PurchaseOrderCalendarPort calendar;

	public PurchaseReceptionService(PurchaseOrderRepository purchaseOrderRepository,
			InventoryReceivingPort inventoryReceivingPort, PurchaseOrderCalendarPort calendar) {
		this.purchaseOrderRepository = purchaseOrderRepository;
		this.inventoryReceivingPort = inventoryReceivingPort;
		this.calendar = calendar;
	}

	@Override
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
			PurchaseOrderLineDecision decision = decisions.get(line.id());
			inventoryReceivingPort.receive(new InventoryReceiptRequest(line.productId(), line.quantity(),
					decision.expiryDate(), line.id()));
		}
		purchaseOrderRepository.save(order);
	}

}
