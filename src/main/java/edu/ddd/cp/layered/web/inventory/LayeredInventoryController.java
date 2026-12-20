package edu.ddd.cp.layered.web.inventory;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import edu.ddd.cp.layered.application.inventory.ApplyInventoryCountCommand;
import edu.ddd.cp.layered.application.inventory.ConsumeStockCommand;
import edu.ddd.cp.layered.application.inventory.DecideStockAlertCommand;
import edu.ddd.cp.layered.application.inventory.InventoryOverview;
import edu.ddd.cp.layered.application.inventory.InventoryService;
import edu.ddd.cp.layered.application.inventory.ReceiveStockCommand;
import edu.ddd.cp.layered.domain.inventory.AlertDecision;
import edu.ddd.cp.shared.kernel.BusinessRuleException;
import edu.ddd.cp.shared.ui.ArchitectureSection;
import edu.ddd.cp.shared.ui.inventory.InventoryPageView;
import edu.ddd.cp.shared.web.Architecture;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/**
 * Web layer of the Inventory context in the layered slice. Controllers only translate
 * HTTP parameters into application commands and application read models into the
 * shared view model; all business rules live in the domain and application layers.
 */
@Controller
@RequestMapping("/layered/inventory")
public class LayeredInventoryController {

	private static final String BASE_PATH = "/layered/inventory";

	private static final String VIEW_NAME = "inventory/index";

	private final InventoryService inventoryService;

	public LayeredInventoryController(InventoryService inventoryService) {
		this.inventoryService = inventoryService;
	}

	@GetMapping({"", "/"})
	public String inventory(Model model) {
		InventoryOverview overview = inventoryService.getOverview();
		InventoryPageView view = toView(overview);
		model.addAttribute("arch", Architecture.LAYERED);
		model.addAttribute("section", ArchitectureSection.INVENTORY);
		model.addAttribute("pageTitle", ArchitectureSection.INVENTORY.title());
		model.addAttribute("inventory", view);
		model.addAttribute("today", view.today());
		model.addAttribute("products", view.products());
		model.addAttribute("batches", view.batches());
		model.addAttribute("movements", view.movements());
		model.addAttribute("counts", view.counts());
		model.addAttribute("alerts", view.alerts());
		return VIEW_NAME;
	}

	@PostMapping("/receipts")
	public String receive(@RequestParam UUID productId, @RequestParam BigDecimal quantity,
			@RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate expiryDate,
			@RequestParam(required = false) UUID purchaseOrderLineId, RedirectAttributes redirectAttributes) {
		try {
			inventoryService.receive(new ReceiveStockCommand(productId, quantity, expiryDate, purchaseOrderLineId));
			redirectAttributes.addFlashAttribute("successMessage", "Поступление оприходовано");
		}
		catch (BusinessRuleException ex) {
			redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
		}
		return "redirect:" + BASE_PATH;
	}

	@PostMapping("/consumption")
	public String consume(@RequestParam UUID productId, @RequestParam BigDecimal quantity,
			@RequestParam(required = false) UUID causeId, RedirectAttributes redirectAttributes) {
		try {
			inventoryService.consume(new ConsumeStockCommand(productId, quantity, causeId));
			redirectAttributes.addFlashAttribute("successMessage", "Расход по FEFO проведён");
		}
		catch (BusinessRuleException ex) {
			redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
		}
		return "redirect:" + BASE_PATH;
	}

	@PostMapping("/expiry-writeoff")
	public String writeOffExpired(RedirectAttributes redirectAttributes) {
		try {
			int writtenOff = inventoryService.writeOffExpired();
			redirectAttributes.addFlashAttribute("successMessage",
					writtenOff == 0 ? "Просроченных партий с остатком нет" : "Списано просроченных партий: " + writtenOff);
		}
		catch (BusinessRuleException ex) {
			redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
		}
		return "redirect:" + BASE_PATH;
	}

	@PostMapping("/counts")
	public String startCount(RedirectAttributes redirectAttributes) {
		try {
			inventoryService.startInventoryCount();
			redirectAttributes.addFlashAttribute("successMessage", "Инвентаризация начата: снимок остатков зафиксирован");
		}
		catch (BusinessRuleException ex) {
			redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
		}
		return "redirect:" + BASE_PATH;
	}

	@PostMapping("/counts/{countId}/apply")
	public String applyCount(@PathVariable UUID countId, @RequestParam(required = false) List<UUID> batchId,
			@RequestParam(required = false) List<BigDecimal> countedQty, RedirectAttributes redirectAttributes) {
		try {
			List<UUID> batches = batchId == null ? List.of() : batchId;
			List<BigDecimal> counted = countedQty == null ? List.of() : countedQty;
			if (batches.size() != counted.size()) {
				throw new BusinessRuleException("Для каждой строки инвентаризации укажите учтённое количество");
			}
			Map<UUID, BigDecimal> countedByBatch = new LinkedHashMap<>();
			for (int i = 0; i < batches.size(); i++) {
				if (countedByBatch.put(batches.get(i), counted.get(i)) != null) {
					throw new BusinessRuleException("Партия указана в форме инвентаризации несколько раз");
				}
			}
			inventoryService.applyInventoryCount(new ApplyInventoryCountCommand(countId, countedByBatch));
			redirectAttributes.addFlashAttribute("successMessage", "Инвентаризация проведена, остатки скорректированы");
		}
		catch (BusinessRuleException ex) {
			redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
		}
		return "redirect:" + BASE_PATH;
	}

	@PostMapping("/alerts/{alertId}/decision")
	public String decideAlert(@PathVariable UUID alertId, @RequestParam String decision,
			@RequestParam(required = false) String comment, RedirectAttributes redirectAttributes) {
		try {
			AlertDecision parsed = parseDecision(decision);
			inventoryService.decideAlert(new DecideStockAlertCommand(alertId, parsed, comment));
			redirectAttributes.addFlashAttribute("successMessage", "Решение по уведомлению сохранено");
		}
		catch (BusinessRuleException ex) {
			redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
		}
		return "redirect:" + BASE_PATH;
	}

	private AlertDecision parseDecision(String decision) {
		try {
			return AlertDecision.valueOf(decision);
		}
		catch (IllegalArgumentException | NullPointerException ex) {
			throw new BusinessRuleException("Не выбрано решение по уведомлению");
		}
	}

	private InventoryPageView toView(InventoryOverview overview) {
		DateTimeFormatter batchDateFormat = DateTimeFormatter.ofPattern("dd/MM/yy");
		Map<UUID, String> batchLabels = new HashMap<>();
		overview.batches()
			.forEach(batch -> batchLabels.put(batch.id(), batch.productName() + ", годен до "
					+ batchDateFormat.format(batch.expiryDate())));
		return new InventoryPageView(overview.today(),
				overview.products()
					.stream()
					.map(product -> new InventoryPageView.ProductRow(product.id(), product.name(), product.unit(),
							product.criticalLevel(), product.stockVersion(), product.available(),
							product.totalRemaining(), product.lowStock()))
					.toList(),
				overview.batches()
					.stream()
					.map(batch -> new InventoryPageView.BatchRow(batch.id(), batch.productId(), batch.productName(),
							batch.unit(), batch.purchaseOrderLineId(), batch.quantityReceived(),
							batch.quantityRemaining(), batch.expiryDate(), batch.receivedAt(), batch.expired(),
							batch.available()))
					.toList(),
				overview.movements()
					.stream()
					.map(movement -> new InventoryPageView.MovementRow(movement.id(), movement.batchId(),
							batchLabels.getOrDefault(movement.batchId(), movement.productName()), movement.productId(),
							movement.productName(), movement.kind(), movement.quantityDelta(), movement.occurredAt(),
							movement.causeId()))
					.toList(),
				overview.counts()
					.stream()
					.map(count -> new InventoryPageView.CountRow(count.id(), count.status(), count.createdAt(),
							count.completedAt(), count.lines()
								.stream()
								.map(line -> new InventoryPageView.CountLineRow(line.id(), line.batchId(),
										batchLabels.getOrDefault(line.batchId(), line.productName()),
										line.productName(), line.snapshotQty(), line.countedQty(),
										line.stockVersion(), line.delta()))
								.toList()))
					.toList(),
				overview.alerts()
					.stream()
					.map(alert -> new InventoryPageView.AlertRow(alert.id(), alert.productId(), alert.productName(),
							alert.unit(), alert.status(), alert.openedAt(), alert.closedAt(), alert.decision(),
							alert.decisionComment(), alert.available(), alert.criticalLevel()))
					.toList());
	}

}
