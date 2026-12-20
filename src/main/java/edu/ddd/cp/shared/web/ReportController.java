package edu.ddd.cp.shared.web;

import java.time.LocalDate;

import edu.ddd.cp.shared.analytics.CompletedOrdersReport;
import edu.ddd.cp.shared.analytics.CompletedOrdersReportService;
import edu.ddd.cp.shared.analytics.OutboxRelay;
import edu.ddd.cp.shared.analytics.RelayResult;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
public class ReportController {

	private final CompletedOrdersReportService reportService;

	private final OutboxRelay outboxRelay;

	public ReportController(CompletedOrdersReportService reportService, OutboxRelay outboxRelay) {
		this.reportService = reportService;
		this.outboxRelay = outboxRelay;
	}

	@GetMapping("/report/completed-orders")
	public String completedOrders(
			@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
			@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
			Model model) {
		model.addAttribute("pageTitle", "Выданные заказы");
		model.addAttribute("from", from);
		model.addAttribute("to", to);
		try {
			CompletedOrdersReport report = reportService.load(from, to);
			model.addAttribute("report", report);
			model.addAttribute("from", report.from());
			model.addAttribute("to", report.to());
		}
		catch (IllegalArgumentException ex) {
			model.addAttribute("periodError", ex.getMessage());
		}
		return "report/completed-orders";
	}

	@PostMapping("/report/completed-orders/retry")
	public String retryOutbox(RedirectAttributes redirectAttributes) {
		try {
			RelayResult result = outboxRelay.retryNow();
			if (result.failed() > 0) {
				redirectAttributes.addFlashAttribute("errorMessage",
						"Не все данные удалось обновить. Попробуйте повторить позже.");
			}
			else if (result.processed() == 0) {
				redirectAttributes.addFlashAttribute("successMessage", "Данные отчёта уже актуальны");
			}
			else {
				redirectAttributes.addFlashAttribute("successMessage", "Данные отчёта обновлены");
			}
		}
		catch (RuntimeException ex) {
			redirectAttributes.addFlashAttribute("errorMessage",
					"Не удалось обновить отчёт. Попробуйте повторить позже.");
		}
		return "redirect:/report/completed-orders";
	}

}
