package edu.ddd.cp.hexagonal.purchasing.application.service;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import edu.ddd.cp.hexagonal.purchasing.application.port.in.QueryPurchasingUseCase;
import edu.ddd.cp.hexagonal.purchasing.application.port.out.PurchaseOrderRepository;
import edu.ddd.cp.hexagonal.purchasing.application.port.out.PurchasingProductRepository;
import edu.ddd.cp.hexagonal.purchasing.application.port.out.SupplierRepository;
import edu.ddd.cp.hexagonal.purchasing.application.query.PurchasingOverview;
import edu.ddd.cp.hexagonal.purchasing.domain.PurchasingProduct;
import edu.ddd.cp.hexagonal.purchasing.domain.Supplier;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service("hexagonalPurchasingOverviewQueryService")
public class PurchasingOverviewQueryService implements QueryPurchasingUseCase {

	private final PurchaseOrderRepository purchaseOrderRepository;

	private final SupplierRepository supplierRepository;

	private final PurchasingProductRepository productRepository;

	public PurchasingOverviewQueryService(PurchaseOrderRepository purchaseOrderRepository,
			SupplierRepository supplierRepository, PurchasingProductRepository productRepository) {
		this.purchaseOrderRepository = purchaseOrderRepository;
		this.supplierRepository = supplierRepository;
		this.productRepository = productRepository;
	}

	@Override
	@Transactional(readOnly = true)
	public PurchasingOverview getOverview() {
		List<PurchasingProduct> products = productRepository.findAllOrderedByName();
		Map<UUID, PurchasingProduct> productById = products.stream()
			.collect(Collectors.toMap(PurchasingProduct::id, Function.identity()));
		List<Supplier> suppliers = supplierRepository.findAllOrderedByName();
		Map<UUID, Supplier> supplierById = suppliers.stream()
			.collect(Collectors.toMap(Supplier::id, Function.identity()));

		List<PurchasingOverview.SupplierRow> supplierRows = suppliers.stream()
			.map(supplier -> new PurchasingOverview.SupplierRow(supplier.id(), supplier.name()))
			.toList();
		List<PurchasingOverview.ProductRow> productRows = products.stream()
			.map(product -> new PurchasingOverview.ProductRow(product.id(), product.name(), product.unit(),
					product.criticalLevel()))
			.toList();
		List<PurchasingOverview.OrderRow> orderRows = purchaseOrderRepository.findAllNewestFirst()
			.stream()
			.map(order -> new PurchasingOverview.OrderRow(order.id(), order.supplierId(),
					supplierById.containsKey(order.supplierId()) ? supplierById.get(order.supplierId()).name() : "",
					order.status().name(), order.createdAt(), order.updatedAt(),
					order.lines()
						.stream()
						.map(line -> new PurchasingOverview.LineRow(line.id(), line.productId(),
								productById.containsKey(line.productId())
										? productById.get(line.productId()).name() : "",
								productById.containsKey(line.productId())
										? productById.get(line.productId()).unit() : "",
								line.quantity(), line.status().name(), line.rejectionReason(), line.inspectedAt()))
						.toList()))
			.toList();
		return new PurchasingOverview(supplierRows, productRows, orderRows);
	}

}
