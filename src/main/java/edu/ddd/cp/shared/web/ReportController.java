package edu.ddd.cp.shared.web;

import java.time.LocalDate;

import edu.ddd.cp.shared.analytics.CompletedOrdersReport;
import edu.ddd.cp.shared.analytics.CompletedOrdersReportService;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

@Controller
public class ReportController {

	private final CompletedOrdersReportService reportService;

	public ReportController(CompletedOrdersReportService reportService) {
		this.reportService = reportService;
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

}
