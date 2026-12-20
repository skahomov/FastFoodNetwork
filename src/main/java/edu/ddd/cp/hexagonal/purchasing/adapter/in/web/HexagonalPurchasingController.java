package edu.ddd.cp.hexagonal.purchasing.adapter.in.web;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.stream.IntStream;

import edu.ddd.cp.hexagonal.purchasing.application.command.AddPurchaseOrderLineCommand;
import edu.ddd.cp.hexagonal.purchasing.application.command.CreatePurchaseOrderCommand;
import edu.ddd.cp.hexagonal.purchasing.application.command.InspectPurchaseOrderCommand;
import edu.ddd.cp.hexagonal.purchasing.application.port.in.PurchaseOrderDraftUseCase;
import edu.ddd.cp.hexagonal.purchasing.application.port.in.PurchaseOrderLifecycleUseCase;
import edu.ddd.cp.hexagonal.purchasing.application.port.in.PurchaseReceptionUseCase;
import edu.ddd.cp.hexagonal.purchasing.application.port.in.QueryPurchasingUseCase;
import edu.ddd.cp.hexagonal.purchasing.application.query.PurchasingOverview;
import edu.ddd.cp.hexagonal.purchasing.domain.PurchaseOrderLineDecision;
import edu.ddd.cp.shared.kernel.BusinessRuleException;
import edu.ddd.cp.shared.ui.ArchitectureSection;
import edu.ddd.cp.shared.ui.purchasing.PurchasingPageView;
import edu.ddd.cp.shared.web.Architecture;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/**
 * Inbound web adapter of the Purchasing context in the hexagonal slice. It depends
 * only on input ports and maps query models into the shared view model.
 */
@Controller
@RequestMapping("/hexagonal/purchasing")
public class HexagonalPurchasingController {

	private static final String BASE_PATH = "/hexagonal/purchasing";

	private static final String VIEW_NAME = "purchasing/index";

	private final PurchaseOrderDraftUseCase draftUseCase;

	private final PurchaseOrderLifecycleUseCase lifecycleUseCase;

	private final PurchaseReceptionUseCase receptionUseCase;

	private final QueryPurchasingUseCase queryUseCase;

	public HexagonalPurchasingController(PurchaseOrderDraftUseCase draftUseCase,
			PurchaseOrderLifecycleUseCase lifecycleUseCase, PurchaseReceptionUseCase receptionUseCase,
			QueryPurchasingUseCase queryUseCase) {
		this.draftUseCase = draftUseCase;
		this.lifecycleUseCase = lifecycleUseCase;
		this.receptionUseCase = receptionUseCase;
		this.queryUseCase = queryUseCase;
	}

	@GetMapping({"", "/"})
	public String purchasing(Model model) {
		PurchasingPageView view = toView(queryUseCase.getOverview());
		model.addAttribute("arch", Architecture.HEXAGONAL);
		model.addAttribute("section", ArchitectureSection.PURCHASING);
		model.addAttribute("pageTitle", ArchitectureSection.PURCHASING.title());
		model.addAttribute("purchasing", view);
		model.addAttribute("suppliers", view.suppliers());
		model.addAttribute("products", view.products());
		model.addAttribute("orders", view.orders());
		return VIEW_NAME;
	}

	@PostMapping("/orders")
	public String createOrder(@RequestParam(required = false) UUID supplierId, RedirectAttributes redirectAttributes) {
		try {
			draftUseCase.createDraft(new CreatePurchaseOrderCommand(supplierId));
			redirectAttributes.addFlashAttribute("successMessage", "Черновик заказа поставщику создан");
		}
		catch (BusinessRuleException ex) {
			redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
		}
		return "redirect:" + BASE_PATH;
	}

	@PostMapping("/orders/{orderId}/lines")
	public String addLine(@PathVariable UUID orderId, @RequestParam(required = false) UUID productId,
			@RequestParam(required = false) java.math.BigDecimal quantity, RedirectAttributes redirectAttributes) {
		try {
			if (quantity == null) {
				throw new BusinessRuleException("Укажите количество продукта");
			}
			lifecycleUseCase.addLine(new AddPurchaseOrderLineCommand(orderId, productId, quantity));
			redirectAttributes.addFlashAttribute("successMessage", "Позиция добавлена в черновик заказа");
		}
		catch (BusinessRuleException ex) {
			redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
		}
		return "redirect:" + BASE_PATH;
	}

	@PostMapping("/orders/{orderId}/lines/{lineId}/remove")
	public String removeLine(@PathVariable UUID orderId, @PathVariable UUID lineId,
			RedirectAttributes redirectAttributes) {
		try {
			lifecycleUseCase.removeLine(orderId, lineId);
			redirectAttributes.addFlashAttribute("successMessage", "Позиция удалена из черновика заказа");
		}
		catch (BusinessRuleException ex) {
			redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
		}
		return "redirect:" + BASE_PATH;
	}

	@PostMapping("/orders/{orderId}/send")
	public String send(@PathVariable UUID orderId, RedirectAttributes redirectAttributes) {
		return runAction(redirectAttributes, "Заказ отправлен поставщику", () -> lifecycleUseCase.send(orderId));
	}

	@PostMapping("/orders/{orderId}/confirm")
	public String confirm(@PathVariable UUID orderId, RedirectAttributes redirectAttributes) {
		return runAction(redirectAttributes, "Поставщик подтвердил заказ", () -> lifecycleUseCase.confirm(orderId));
	}

	@PostMapping("/orders/{orderId}/reject")
	public String reject(@PathVariable UUID orderId, RedirectAttributes redirectAttributes) {
		return runAction(redirectAttributes, "Поставщик отклонил заказ", () -> lifecycleUseCase.reject(orderId));
	}

	@PostMapping("/orders/{orderId}/ship")
	public String ship(@PathVariable UUID orderId, RedirectAttributes redirectAttributes) {
		return runAction(redirectAttributes, "Отгрузка зарегистрирована", () -> lifecycleUseCase.ship(orderId));
	}

	@PostMapping("/orders/{orderId}/arrive")
	public String arrive(@PathVariable UUID orderId, RedirectAttributes redirectAttributes) {
		return runAction(redirectAttributes, "Прибытие заказа зарегистрировано",
				() -> lifecycleUseCase.arrive(orderId));
	}

	@PostMapping("/orders/{orderId}/accept")
	public String accept(@PathVariable UUID orderId, @RequestParam(required = false) List<String> lineId,
			@RequestParam(required = false) List<String> decision,
			@RequestParam(required = false) List<String> expiryDate,
			@RequestParam(required = false) List<String> rejectionReason, RedirectAttributes redirectAttributes) {
		try {
			List<PurchaseOrderLineDecision> decisions = parseDecisions(lineId, decision, expiryDate, rejectionReason);
			receptionUseCase.accept(new InspectPurchaseOrderCommand(orderId, decisions));
			redirectAttributes.addFlashAttribute("successMessage", "Приёмка заказа проведена");
		}
		catch (BusinessRuleException ex) {
			redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
		}
		return "redirect:" + BASE_PATH;
	}

	private String runAction(RedirectAttributes redirectAttributes, String successMessage, Runnable action) {
		try {
			action.run();
			redirectAttributes.addFlashAttribute("successMessage", successMessage);
		}
		catch (BusinessRuleException ex) {
			redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
		}
		return "redirect:" + BASE_PATH;
	}

	private List<PurchaseOrderLineDecision> parseDecisions(List<String> lineIds, List<String> decisions,
			List<String> expiryDates, List<String> rejectionReasons) {
		if (lineIds == null || lineIds.isEmpty()) {
			throw new BusinessRuleException("Приёмка требует решения по каждой строке заказа");
		}
		if (decisions == null || decisions.size() != lineIds.size()) {
			throw new BusinessRuleException("Примите решение по каждой строке заказа");
		}
		List<PurchaseOrderLineDecision> result = new ArrayList<>();
		for (int i = 0; i < lineIds.size(); i++) {
			UUID lineId = parseUuid(lineIds.get(i));
			boolean accepted = parseAccepted(decisions.get(i));
			LocalDate expiry = parseDate(valueAt(expiryDates, i));
			String reason = valueAt(rejectionReasons, i);
			result.add(new PurchaseOrderLineDecision(lineId, accepted, expiry, reason));
		}
		return result;
	}

	private String valueAt(List<String> values, int index) {
		if (values == null || index >= values.size()) {
			return null;
		}
		return values.get(index);
	}

	private UUID parseUuid(String value) {
		try {
			return UUID.fromString(value);
		}
		catch (IllegalArgumentException | NullPointerException ex) {
			throw new BusinessRuleException("Некорректная строка заказа");
		}
	}

	private boolean parseAccepted(String value) {
		String normalized = value == null ? "" : value.trim().toUpperCase(Locale.ROOT);
		return switch (normalized) {
			case "ACCEPT", "ACCEPTED" -> true;
			case "REJECT", "REJECTED" -> false;
			default -> throw new BusinessRuleException("Не выбрано решение по строке заказа");
		};
	}

	private LocalDate parseDate(String value) {
		if (value == null || value.isBlank()) {
			return null;
		}
		try {
			return LocalDate.parse(value.trim());
		}
		catch (DateTimeParseException ex) {
			throw new BusinessRuleException("Некорректный срок годности");
		}
	}

	private PurchasingPageView toView(PurchasingOverview overview) {
		List<PurchasingOverview.OrderRow> source = overview.orders();
		int total = source.size();
		List<PurchasingPageView.OrderRow> orderRows = IntStream.range(0, total)
			.mapToObj(index -> {
				PurchasingOverview.OrderRow order = source.get(index);
				return new PurchasingPageView.OrderRow(order.id(), total - index, order.supplierId(),
						order.supplierName(), order.status(), order.createdAt(), order.updatedAt(),
						order.lines()
							.stream()
							.map(line -> new PurchasingPageView.LineRow(line.id(), line.productId(),
									line.productName(), line.unit(), line.quantity(), line.status(),
									line.rejectionReason(), line.inspectedAt()))
							.toList());
			})
			.toList();
		return new PurchasingPageView(
				overview.suppliers()
					.stream()
					.map(supplier -> new PurchasingPageView.SupplierRow(supplier.id(), supplier.name()))
					.toList(),
				overview.products()
					.stream()
					.map(product -> new PurchasingPageView.ProductRow(product.id(), product.name(), product.unit(),
							product.criticalLevel()))
					.toList(),
				orderRows);
	}

}
