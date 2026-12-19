package edu.ddd.cp.hexagonal.inventory.application.service;

import java.math.BigDecimal;
import java.util.UUID;

import edu.ddd.cp.hexagonal.inventory.application.command.DecideStockAlertCommand;
import edu.ddd.cp.hexagonal.inventory.application.port.in.DecideStockAlertUseCase;
import edu.ddd.cp.hexagonal.inventory.application.port.out.ProductStockRepository;
import edu.ddd.cp.hexagonal.inventory.application.port.out.PurchaseOrderDraftPort;
import edu.ddd.cp.hexagonal.inventory.application.port.out.StockAlertRepository;
import edu.ddd.cp.hexagonal.inventory.domain.AlertDecision;
import edu.ddd.cp.hexagonal.inventory.domain.ProductStock;
import edu.ddd.cp.hexagonal.inventory.domain.StockAlert;
import edu.ddd.cp.shared.kernel.BusinessRuleException;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service("hexagonalStockAlertService")
public class StockAlertService implements DecideStockAlertUseCase {

	private final StockAlertRepository stockAlertRepository;

	private final ProductStockRepository productRepository;

	private final PurchaseOrderDraftPort purchaseOrderDraftPort;

	public StockAlertService(StockAlertRepository stockAlertRepository, ProductStockRepository productRepository,
			PurchaseOrderDraftPort purchaseOrderDraftPort) {
		this.stockAlertRepository = stockAlertRepository;
		this.productRepository = productRepository;
		this.purchaseOrderDraftPort = purchaseOrderDraftPort;
	}

	@Override
	@Transactional
	public void decide(DecideStockAlertCommand command) {
		if (command.alertId() == null) {
			throw new BusinessRuleException("Не выбрано уведомление");
		}
		StockAlert alert = stockAlertRepository.findByIdForUpdate(command.alertId())
			.orElseThrow(() -> new BusinessRuleException("Уведомление о дефиците не найдено"));
		alert.decide(command.decision(), command.comment());
		stockAlertRepository.save(alert);
		if (alert.decision() == AlertDecision.PURCHASE) {
			ProductStock product = productRepository.findById(alert.productId())
				.orElseThrow(() -> new BusinessRuleException("Продукт уведомления не найден"));
			BigDecimal suggestedQuantity = product.criticalLevel().signum() > 0 ? product.criticalLevel()
					: BigDecimal.ONE;
			UUID ignored = purchaseOrderDraftPort.createDraftForAlert(product.id(), suggestedQuantity, null);
			if (ignored == null) {
				throw new BusinessRuleException("Не удалось создать черновик закупки");
			}
		}
	}

}
