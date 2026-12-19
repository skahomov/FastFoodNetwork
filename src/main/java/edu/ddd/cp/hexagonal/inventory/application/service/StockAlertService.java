package edu.ddd.cp.hexagonal.inventory.application.service;

import edu.ddd.cp.hexagonal.inventory.application.command.DecideStockAlertCommand;
import edu.ddd.cp.hexagonal.inventory.application.port.in.DecideStockAlertUseCase;
import edu.ddd.cp.hexagonal.inventory.application.port.out.StockAlertRepository;
import edu.ddd.cp.hexagonal.inventory.domain.StockAlert;
import edu.ddd.cp.shared.kernel.BusinessRuleException;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class StockAlertService implements DecideStockAlertUseCase {

	private final StockAlertRepository stockAlertRepository;

	public StockAlertService(StockAlertRepository stockAlertRepository) {
		this.stockAlertRepository = stockAlertRepository;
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
	}

}
