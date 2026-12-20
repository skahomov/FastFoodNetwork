package edu.ddd.cp.hexagonal.orders.adapter.in.web;

import java.util.List;
import java.util.UUID;
import java.util.stream.IntStream;

import edu.ddd.cp.hexagonal.orders.application.command.AddCustomerOrderLineCommand;
import edu.ddd.cp.hexagonal.orders.application.command.ChangeCustomerOrderLineQuantityCommand;
import edu.ddd.cp.hexagonal.orders.application.command.RemoveCustomerOrderLineCommand;
import edu.ddd.cp.hexagonal.orders.application.port.in.ManageCustomerOrderUseCase;
import edu.ddd.cp.hexagonal.orders.application.port.in.QueryOrdersUseCase;
import edu.ddd.cp.hexagonal.orders.application.query.OrdersOverview;
import edu.ddd.cp.shared.kernel.BusinessRuleException;
import edu.ddd.cp.shared.ui.ArchitectureSection;
import edu.ddd.cp.shared.ui.orders.OrdersPageView;
import edu.ddd.cp.shared.web.Architecture;
import jakarta.servlet.http.HttpServletRequest;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/**
 * Inbound web adapter of the Orders and kitchen board sections in the hexagonal
 * slice. It depends only on input ports and maps query models into the shared view.
 */
@Controller
@RequestMapping("/hexagonal")
public class HexagonalOrdersController {

	private final ManageCustomerOrderUseCase manageUseCase;

	private final QueryOrdersUseCase queryUseCase;

	public HexagonalOrdersController(ManageCustomerOrderUseCase manageUseCase, QueryOrdersUseCase queryUseCase) {
		this.manageUseCase = manageUseCase;
		this.queryUseCase = queryUseCase;
	}

	@GetMapping({"/orders", "/orders/", "/kitchen", "/kitchen/"})
	public String page(HttpServletRequest request, Model model) {
		boolean kitchen = isKitchen(request);
		ArchitectureSection section = kitchen ? ArchitectureSection.KITCHEN : ArchitectureSection.ORDERS;
		OrdersPageView view = toView(queryUseCase.getOverview());
		model.addAttribute("arch", Architecture.HEXAGONAL);
		model.addAttribute("section", section);
		model.addAttribute("pageTitle", section.title());
		model.addAttribute("orders", view);
		model.addAttribute("kitchen", view);
		model.addAttribute("menuItems", view.menuItems());
		model.addAttribute("orderRows", view.orders());
		return kitchen ? "kitchen/index" : "orders/index";
	}

	@PostMapping({"/orders", "/orders/", "/kitchen", "/kitchen/"})
	public String createDraft(HttpServletRequest request, RedirectAttributes redirectAttributes) {
		try {
			manageUseCase.createDraft();
			redirectAttributes.addFlashAttribute("successMessage", "Черновик заказа создан");
		}
		catch (BusinessRuleException ex) {
			redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
		}
		return redirect(request);
	}

	@PostMapping({"/orders/{orderId}/lines", "/kitchen/{orderId}/lines"})
	public String addLine(HttpServletRequest request, @PathVariable UUID orderId,
			@RequestParam(required = false) UUID menuItemId, @RequestParam(required = false) Integer quantity,
			RedirectAttributes redirectAttributes) {
		try {
			if (quantity == null) {
				throw new BusinessRuleException("Укажите количество блюда");
			}
			manageUseCase.addLine(new AddCustomerOrderLineCommand(orderId, menuItemId, quantity));
			redirectAttributes.addFlashAttribute("successMessage", "Позиция добавлена в заказ");
		}
		catch (BusinessRuleException ex) {
			redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
		}
		return redirect(request);
	}

	@PostMapping({"/orders/{orderId}/lines/{lineId}/quantity", "/kitchen/{orderId}/lines/{lineId}/quantity"})
	public String changeQuantity(HttpServletRequest request, @PathVariable UUID orderId, @PathVariable UUID lineId,
			@RequestParam(required = false) Integer quantity, RedirectAttributes redirectAttributes) {
		try {
			if (quantity == null) {
				throw new BusinessRuleException("Укажите количество блюда");
			}
			manageUseCase.changeLineQuantity(new ChangeCustomerOrderLineQuantityCommand(orderId, lineId, quantity));
			redirectAttributes.addFlashAttribute("successMessage", "Количество изменено");
		}
		catch (BusinessRuleException ex) {
			redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
		}
		return redirect(request);
	}

	@PostMapping({"/orders/{orderId}/lines/{lineId}/remove", "/kitchen/{orderId}/lines/{lineId}/remove"})
	public String removeLine(HttpServletRequest request, @PathVariable UUID orderId, @PathVariable UUID lineId,
			RedirectAttributes redirectAttributes) {
		try {
			manageUseCase.removeLine(new RemoveCustomerOrderLineCommand(orderId, lineId));
			redirectAttributes.addFlashAttribute("successMessage", "Позиция удалена из заказа");
		}
		catch (BusinessRuleException ex) {
			redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
		}
		return redirect(request);
	}

	@PostMapping({"/orders/{orderId}/place", "/kitchen/{orderId}/place"})
	public String place(HttpServletRequest request, @PathVariable UUID orderId,
			RedirectAttributes redirectAttributes) {
		return runAction(request, redirectAttributes, "Заказ передан на кухню", () -> manageUseCase.place(orderId));
	}

	@PostMapping({"/orders/{orderId}/start", "/kitchen/{orderId}/start"})
	public String startPreparation(HttpServletRequest request, @PathVariable UUID orderId,
			RedirectAttributes redirectAttributes) {
		return runAction(request, redirectAttributes, "Приготовление начато",
				() -> manageUseCase.startPreparation(orderId));
	}

	@PostMapping({"/orders/{orderId}/lines/{lineId}/ready", "/kitchen/{orderId}/lines/{lineId}/ready"})
	public String markLineReady(HttpServletRequest request, @PathVariable UUID orderId, @PathVariable UUID lineId,
			RedirectAttributes redirectAttributes) {
		return runAction(request, redirectAttributes, "Готовность позиции отмечена",
				() -> manageUseCase.markLineReady(orderId, lineId));
	}

	@PostMapping({"/orders/{orderId}/complete", "/kitchen/{orderId}/complete"})
	public String complete(HttpServletRequest request, @PathVariable UUID orderId,
			RedirectAttributes redirectAttributes) {
		return runAction(request, redirectAttributes, "Заказ выдан", () -> manageUseCase.complete(orderId));
	}

	@PostMapping({"/orders/{orderId}/cancel", "/kitchen/{orderId}/cancel"})
	public String cancel(HttpServletRequest request, @PathVariable UUID orderId,
			RedirectAttributes redirectAttributes) {
		return runAction(request, redirectAttributes, "Заказ отменён", () -> manageUseCase.cancel(orderId));
	}

	private String runAction(HttpServletRequest request, RedirectAttributes redirectAttributes, String successMessage,
			Runnable action) {
		try {
			action.run();
			redirectAttributes.addFlashAttribute("successMessage", successMessage);
		}
		catch (BusinessRuleException ex) {
			redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
		}
		return redirect(request);
	}

	private String redirect(HttpServletRequest request) {
		return "redirect:/hexagonal/" + (isKitchen(request) ? "kitchen" : "orders");
	}

	private boolean isKitchen(HttpServletRequest request) {
		return request.getRequestURI().contains("/kitchen");
	}

	private OrdersPageView toView(OrdersOverview overview) {
		List<OrdersOverview.OrderRow> source = overview.orders();
		int total = source.size();
		List<OrdersPageView.OrderRow> orders = IntStream.range(0, total)
			.mapToObj(index -> {
				OrdersOverview.OrderRow order = source.get(index);
				return new OrdersPageView.OrderRow(order.id(), total - index, order.status(), order.totalAmount(),
						order.createdAt(), order.placedAt(), order.startedAt(), order.readyAt(), order.completedAt(),
						order.lines()
							.stream()
							.map(line -> new OrdersPageView.LineRow(line.id(), line.menuItemId(),
									line.nameSnapshot(), line.priceSnapshot(), line.quantity(), line.lineTotal(),
									line.ready()))
							.toList());
			})
			.toList();
		return new OrdersPageView(
				overview.menuItems()
					.stream()
					.map(item -> new OrdersPageView.MenuItemRow(item.id(), item.name(), item.price()))
					.toList(),
				orders);
	}

}
