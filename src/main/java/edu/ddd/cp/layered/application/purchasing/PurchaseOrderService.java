package edu.ddd.cp.layered.application.purchasing;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import edu.ddd.cp.layered.domain.purchasing.PurchaseOrder;
import edu.ddd.cp.layered.domain.purchasing.PurchaseOrderLine;
import edu.ddd.cp.layered.domain.purchasing.PurchasingProduct;
import edu.ddd.cp.layered.domain.purchasing.Supplier;
import edu.ddd.cp.layered.infrastructure.purchasing.PurchaseOrderRepository;
import edu.ddd.cp.layered.infrastructure.purchasing.PurchasingProductRepository;
import edu.ddd.cp.layered.infrastructure.purchasing.SupplierRepository;
import edu.ddd.cp.shared.kernel.BusinessRuleException;
import edu.ddd.cp.shared.kernel.Quantity;
import edu.ddd.cp.shared.kernel.RestaurantCalendar;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Application service of the Purchasing context in the layered implementation.
 * It handles drafting and the supplier-side lifecycle of purchase orders.
 */
@Service("layeredPurchaseOrderService")
public class PurchaseOrderService {

	private final PurchaseOrderRepository purchaseOrderRepository;

	private final SupplierRepository supplierRepository;

	private final PurchasingProductRepository productRepository;

	private final RestaurantCalendar calendar;

	public PurchaseOrderService(PurchaseOrderRepository purchaseOrderRepository,
			SupplierRepository supplierRepository, PurchasingProductRepository productRepository,
			RestaurantCalendar calendar) {
		this.purchaseOrderRepository = purchaseOrderRepository;
		this.supplierRepository = supplierRepository;
		this.productRepository = productRepository;
		this.calendar = calendar;
	}

	@Transactional
	public UUID createDraft(CreatePurchaseOrderCommand command) {
		if (command.supplierId() == null) {
			throw new BusinessRuleException("Не выбран поставщик");
		}
		Supplier supplier = supplierRepository.findById(command.supplierId())
			.orElseThrow(() -> new BusinessRuleException("Поставщик не найден"));
		PurchaseOrder order = PurchaseOrder.draft(UUID.randomUUID(), supplier.getId(), calendar.now());
		purchaseOrderRepository.save(order);
		return order.getId();
	}

	/**
	 * Creates a draft purchase order with one prefilled line after the manager has
	 * explicitly chosen "Создать черновик закупки" for a low-stock alert. When no
	 * supplier is specified, the first supplier in name order is used as a default.
	 */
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
		PurchaseOrder order = PurchaseOrder.draft(UUID.randomUUID(), supplier.getId(), now);
		order.addLine(UUID.randomUUID(), product.getId(), quantity);
		purchaseOrderRepository.save(order);
		return order.getId();
	}

	private Supplier resolveSupplier(UUID supplierId) {
		if (supplierId != null) {
			return supplierRepository.findById(supplierId)
				.orElseThrow(() -> new BusinessRuleException("Поставщик не найден"));
		}
		return supplierRepository.findFirstByOrderByNameAsc()
			.orElseThrow(() -> new BusinessRuleException("В справочнике нет поставщиков для создания закупки"));
	}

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

	@Transactional
	public void removeLine(UUID orderId, UUID lineId) {
		if (orderId == null) {
			throw new BusinessRuleException("Не выбран заказ поставщику");
		}
		if (lineId == null) {
			throw new BusinessRuleException("Не выбрана строка заказа");
		}
		PurchaseOrder order = lockOrder(orderId);
		order.removeLine(lineId);
		purchaseOrderRepository.save(order);
	}

	@Transactional
	public void send(UUID orderId) {
		PurchaseOrder order = lockOrder(orderId);
		order.send(calendar.now());
		purchaseOrderRepository.save(order);
	}

	@Transactional
	public void confirm(UUID orderId) {
		PurchaseOrder order = lockOrder(orderId);
		order.confirm(calendar.now());
		purchaseOrderRepository.save(order);
	}

	@Transactional
	public void reject(UUID orderId) {
		PurchaseOrder order = lockOrder(orderId);
		order.reject(calendar.now());
		purchaseOrderRepository.save(order);
	}

	@Transactional
	public void ship(UUID orderId) {
		PurchaseOrder order = lockOrder(orderId);
		order.ship(calendar.now());
		purchaseOrderRepository.save(order);
	}

	@Transactional
	public void arrive(UUID orderId) {
		PurchaseOrder order = lockOrder(orderId);
		order.arrive(calendar.now());
		purchaseOrderRepository.save(order);
	}

	@Transactional(readOnly = true)
	public PurchaseOrderOverview getOverview() {
		List<PurchasingProduct> products = productRepository.findAllByOrderByNameAsc();
		Map<UUID, PurchasingProduct> productById = products.stream()
			.collect(Collectors.toMap(PurchasingProduct::getId, Function.identity()));
		List<Supplier> suppliers = supplierRepository.findAllByOrderByNameAsc();
		Map<UUID, Supplier> supplierById = suppliers.stream()
			.collect(Collectors.toMap(Supplier::getId, Function.identity()));

		List<PurchaseOrderOverview.SupplierRow> supplierRows = suppliers.stream()
			.map(supplier -> new PurchaseOrderOverview.SupplierRow(supplier.getId(), supplier.getName()))
			.toList();
		List<PurchaseOrderOverview.ProductRow> productRows = products.stream()
			.map(product -> new PurchaseOrderOverview.ProductRow(product.getId(), product.getName(),
					product.getUnit(), product.getCriticalLevel()))
			.toList();
		List<PurchaseOrderOverview.OrderRow> orderRows = purchaseOrderRepository
			.findAllByOrderByCreatedAtDescIdDesc()
			.stream()
			.map(order -> new PurchaseOrderOverview.OrderRow(order.getId(), order.getSupplierId(),
					supplierById.containsKey(order.getSupplierId()) ? supplierById.get(order.getSupplierId()).getName()
							: "",
					order.getStatus().name(), order.getCreatedAt(), order.getUpdatedAt(),
					order.getLines()
						.stream()
						.map(line -> new PurchaseOrderOverview.LineRow(line.getId(), line.getProductId(),
								productById.containsKey(line.getProductId())
										? productById.get(line.getProductId()).getName() : "",
								productById.containsKey(line.getProductId())
										? productById.get(line.getProductId()).getUnit() : "",
								line.getQuantity(), line.getStatus().name(), line.getRejectionReason(),
								line.getInspectedAt()))
						.toList()))
			.toList();
		return new PurchaseOrderOverview(supplierRows, productRows, orderRows);
	}

	private PurchaseOrder lockOrder(UUID orderId) {
		if (orderId == null) {
			throw new BusinessRuleException("Не выбран заказ поставщику");
		}
		return purchaseOrderRepository.lockById(orderId)
			.orElseThrow(() -> new BusinessRuleException("Заказ поставщику не найден"));
	}

}
