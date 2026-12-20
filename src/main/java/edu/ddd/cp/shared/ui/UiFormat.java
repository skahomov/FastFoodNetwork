package edu.ddd.cp.shared.ui;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.NumberFormat;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.Map;

import edu.ddd.cp.config.RestaurantProperties;

import org.springframework.stereotype.Component;

/**
 * Single place for user-facing formatting: restaurant-local time, two-decimal
 * quantities, human units and Russian labels for internal status codes.
 */
@Component
public class UiFormat {

	private static final Locale RU = Locale.forLanguageTag("ru-RU");

	private static final Map<String, String> UNITS = Map.of("kg", "кг", "l", "л", "pcs", "шт.");

	private static final Map<String, String> ORDER_STATUS = Map.of(
			"DRAFT", "Черновик",
			"PLACED", "Передан на кухню",
			"IN_PREPARATION", "Готовится",
			"READY", "Готов к выдаче",
			"COMPLETED", "Выдан",
			"CANCELLED", "Отменён");

	private static final Map<String, String> PURCHASE_STATUS = Map.ofEntries(
			Map.entry("DRAFT", "Черновик"),
			Map.entry("SENT", "Отправлен"),
			Map.entry("CONFIRMED", "Подтверждён"),
			Map.entry("REJECTED", "Отклонён"),
			Map.entry("SHIPPED", "Отгружен"),
			Map.entry("ARRIVED", "Прибыл"),
			Map.entry("ACCEPTED", "Принят"),
			Map.entry("ACCEPTED_WITH_RETURN", "Принят с возвратом"),
			Map.entry("RETURNED", "Возврат"));

	private static final Map<String, String> LINE_STATUS = Map.of(
			"NEW", "Новая",
			"ACCEPTED", "Принята",
			"REJECTED", "Возврат");

	private static final Map<String, String> ALERT_STATUS = Map.of(
			"OPEN", "Требует решения",
			"DECIDED", "Решение принято",
			"CLOSED", "Запас восстановлен");

	private static final Map<String, String> COUNT_STATUS = Map.of(
			"IN_PROGRESS", "Идёт подсчёт",
			"APPLIED", "Проведена",
			"STALE", "Устарела");

	private static final Map<String, String> MOVEMENT_KIND = Map.of(
			"RECEIPT", "Поступление",
			"CONSUMPTION", "Списание",
			"EXPIRY_WRITEOFF", "Списание просрочки",
			"INVENTORY_ADJUSTMENT", "Инвентаризация");

	private static final Map<String, String> MOVEMENT_SOURCE = Map.of(
			"RECEIPT", "Приёмка на склад",
			"CONSUMPTION", "Ручное списание",
			"EXPIRY_WRITEOFF", "Списание просрочки",
			"INVENTORY_ADJUSTMENT", "Инвентаризация");

	private static final Map<String, String> DECISION = Map.of(
			"PURCHASE", "Создать черновик закупки",
			"DEFER", "Отложить");

	private final ZoneId zone;

	private final DateTimeFormatter dateTime;

	private final DateTimeFormatter date;

	public UiFormat(RestaurantProperties properties) {
		this.zone = properties.zoneId();
		this.dateTime = DateTimeFormatter.ofPattern("dd/MM/yy HH:mm").withZone(zone);
		this.date = DateTimeFormatter.ofPattern("dd/MM/yy");
	}

	public String dateTime(Instant value) {
		return value == null ? "—" : dateTime.format(value);
	}

	public String date(LocalDate value) {
		return value == null ? "—" : date.format(value);
	}

	public String qty(BigDecimal value) {
		return number(value, 2);
	}

	public String money(BigDecimal value, String currency) {
		String amount = number(value, 2);
		if ("RUB".equalsIgnoreCase(currency)) {
			return amount + "\u00A0₽";
		}
		return amount + "\u00A0" + currency;
	}

	public String inputQty(BigDecimal value) {
		return (value == null ? BigDecimal.ZERO : value).setScale(2, RoundingMode.UNNECESSARY).toPlainString();
	}

	public String inputQty(Number value) {
		if (value == null) {
			return inputQty(BigDecimal.ZERO);
		}
		if (value instanceof BigDecimal decimal) {
			return inputQty(decimal);
		}
		return BigDecimal.valueOf(value.doubleValue()).setScale(2, RoundingMode.HALF_UP).toPlainString();
	}

	public String unit(String code) {
		return code == null ? "" : UNITS.getOrDefault(code, code);
	}

	public String orderStatus(String code) {
		return label(ORDER_STATUS, code);
	}

	public String purchaseStatus(String code) {
		return label(PURCHASE_STATUS, code);
	}

	public String lineStatus(String code) {
		return label(LINE_STATUS, code);
	}

	public String alertStatus(String code) {
		return label(ALERT_STATUS, code);
	}

	public String countStatus(String code) {
		return label(COUNT_STATUS, code);
	}

	public String movementKind(String code) {
		return label(MOVEMENT_KIND, code);
	}

	public String movementSource(String code) {
		return label(MOVEMENT_SOURCE, code);
	}

	public String decision(String code) {
		return code == null ? "Решение не принималось" : label(DECISION, code);
	}

	public String orderStatusClass(String code) {
		return switch (code) {
			case "COMPLETED", "READY" -> "success";
			case "CANCELLED" -> "danger";
			case "DRAFT", "PLACED" -> "warning";
			default -> "info";
		};
	}

	public String purchaseStatusClass(String code) {
		return switch (code) {
			case "REJECTED", "RETURNED" -> "danger";
			case "ACCEPTED", "ACCEPTED_WITH_RETURN" -> "success";
			case "DRAFT", "ARRIVED" -> "warning";
			default -> "info";
		};
	}

	public String lineStatusClass(String code) {
		return switch (code) {
			case "ACCEPTED" -> "success";
			case "REJECTED" -> "danger";
			default -> "muted";
		};
	}

	public String alertStatusClass(String code) {
		return switch (code) {
			case "OPEN" -> "danger";
			case "CLOSED" -> "success";
			default -> "muted";
		};
	}

	public String countStatusClass(String code) {
		return switch (code) {
			case "IN_PROGRESS" -> "info";
			case "APPLIED" -> "success";
			default -> "muted";
		};
	}

	private String number(BigDecimal value, int fractionDigits) {
		if (value == null) {
			return "0,00";
		}
		NumberFormat format = NumberFormat.getNumberInstance(RU);
		format.setMinimumFractionDigits(fractionDigits);
		format.setMaximumFractionDigits(fractionDigits);
		format.setGroupingUsed(true);
		return format.format(value);
	}

	private String label(Map<String, String> labels, String code) {
		return code == null ? "" : labels.getOrDefault(code, code);
	}

}
