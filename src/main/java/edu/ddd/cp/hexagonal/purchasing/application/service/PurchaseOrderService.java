package edu.ddd.cp.hexagonal.purchasing.application.service;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import edu.ddd.cp.hexagonal.purchasing.application.command.AddPurchaseOrderLineCommand;
import edu.ddd.cp.hexagonal.purchasing.application.command.CreatePurchaseOrderCommand;
import edu.ddd.cp.hexagonal.purchasing.application.port.in.PurchaseOrderDraftUseCase;
import edu.ddd.cp.hexagonal.purchasing.application.port.in.PurchaseOrderLifecycleUseCase;
import edu.ddd.cp.hexagonal.purchasing.application.port.out.PurchaseOrderCalendarPort;
import edu.ddd.cp.hexagonal.purchasing.application.port.out.PurchaseOrderRepository;
import edu.ddd.cp.hexagonal.purchasing.application.port.out.PurchasingProductRepository;
import edu.ddd.cp.hexagonal.purchasing.application.port.out.SupplierRepository;
import edu.ddd.cp.hexagonal.purchasing.domain.PurchaseOrder;
import edu.ddd.cp.hexagonal.purchasing.domain.PurchasingProduct;
import edu.ddd.cp.hexagonal.purchasing.domain.Supplier;
import edu.ddd.cp.shared.kernel.BusinessRuleException;
import edu.ddd.cp.shared.kernel.Quantity;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Use cases for drafting and the supplier-side lifecycle of purchase orders.
 */
@Service("hexagonalPurchaseOrderService")
public class PurchaseOrderService implements PurchaseOrderDraftUseCase, PurchaseOrderLifecycleUseCase {

	private final PurchaseOrderRepository purchaseOrderRepository;

	private final SupplierRepository supplierRepository;

	private final PurchasingProductRepository productRepository;

	private final PurchaseOrderCalendarPort calendar;

	public PurchaseOrderService(PurchaseOrderRepository purchaseOrderRepository,
			SupplierRepository supplierRepository, PurchasingProductRepository productRepository,
			PurchaseOrderCalendarPort calendar) {
		this.purchaseOrderRepository = purchaseOrderRepository;
		this.supplierRepository = supplierRepository;
		this.productRepository = productRepository;
		this.calendar = calendar;
	}

	@Override
	@Transactional
	public UUID createDraft(CreatePurchaseOrderCommand command) {
		if (command.supplierId() == null) {
			throw new BusinessRuleException("Не выбран поставщик");
		}
		Supplier supplier = supplierRepository.findById(command.supplierId())
			.orElseThrow(() -> new BusinessRuleException("Поставщик не найден"));
		PurchaseOrder order = PurchaseOrder.draft(UUID.randomUUID(), supplier.id(), calendar.now());
		purchaseOrderRepository.save(order);
		return order.id();
	}

	@Override
	@Transactional
	public UUID createDraftFromAlert(UUID productId, BigDecimal suggestedQuantity, UUID supplierId) {
		if (productId == null) {
			throw new BusinessRuleException("Не выбран продукт для черновика закупки");
		}
		PurchasingProduct product = productRepository.findById(productId)
			.orElseThrow(() -> new BusinessRuleException("Продукт не найден"));
		Supplier supplier = resolveSupplier(supplierId);
		BigDecimal quantity = Quantity.requirePositive(
				suggestedQuantity != null ? suggestedQuantity : BigDecimal.ONE,
				"Количество в черновике закупки должно быть положительным");
		Instant now = calendar.now();
		PurchaseOrder order = PurchaseOrder.draft(UUID.randomUUID(), supplier.id(), now);
		order.addLine(UUID.randomUUID(), product.id(), quantity);
		purchaseOrderRepository.save(order);
		return order.id();
	}

	private Supplier resolveSupplier(UUID supplierId) {
		if (supplierId != null) {
			return supplierRepository.findById(supplierId)
				.orElseThrow(() -> new BusinessRuleException("Поставщик не найден"));
		}
		return supplierRepository.findFirstOrderedByName()
			.orElseThrow(() -> new BusinessRuleException("В справочнике нет поставщиков для создания закупки"));
	}

	@Override
	@Transactional
	public void addLine(AddPurchaseOrderLineCommand command) {
		if (command.orderId() == null) {
			throw new BusinessRuleException("Не выбран заказ поставщику");
		}
		if (command.productId() == null) {
			throw new BusinessRuleException("Не выбран продукт");
		}
		if (productRepository.findById(command.productId()).isEmpty()) {
			throw new BusinessRuleException("Продукт не найден");
		}
		PurchaseOrder order = lockOrder(command.orderId());
		order.addLine(UUID.randomUUID(), command.productId(), command.quantity());
		purchaseOrderRepository.save(order);
	}

	@Override
	@Transactional
	public void removeLine(UUID orderId, UUID lineId) {
		if (lineId == null) {
			throw new BusinessRuleException("Не выбрана строка заказа");
		}
		PurchaseOrder order = lockOrder(orderId);
		order.removeLine(lineId);
		purchaseOrderRepository.save(order);
	}

	@Override
	@Transactional
	public void send(UUID orderId) {
		PurchaseOrder order = lockOrder(orderId);
		order.send(calendar.now());
		purchaseOrderRepository.save(order);
	}

	@Override
	@Transactional
	public void confirm(UUID orderId) {
		PurchaseOrder order = lockOrder(orderId);
		order.confirm(calendar.now());
		purchaseOrderRepository.save(order);
	}

	@Override
	@Transactional
	public void reject(UUID orderId) {
		PurchaseOrder order = lockOrder(orderId);
		order.reject(calendar.now());
		purchaseOrderRepository.save(order);
	}

	@Override
	@Transactional
	public void ship(UUID orderId) {
		PurchaseOrder order = lockOrder(orderId);
		order.ship(calendar.now());
		purchaseOrderRepository.save(order);
	}

	@Override
	@Transactional
	public void arrive(UUID orderId) {
		PurchaseOrder order = lockOrder(orderId);
		order.arrive(calendar.now());
		purchaseOrderRepository.save(order);
	}

	private PurchaseOrder lockOrder(UUID orderId) {
		if (orderId == null) {
			throw new BusinessRuleException("Не выбран заказ поставщику");
		}
		return purchaseOrderRepository.lockById(orderId)
			.orElseThrow(() -> new BusinessRuleException("Заказ поставщику не найден"));
	}

}
