package edu.ddd.cp.shared.ui;

import java.util.Arrays;
import java.util.Optional;

/**
 * Top-level operational sections shared by both architecture slices in the web shell.
 */
public enum ArchitectureSection {

	INVENTORY("inventory", "Склад", "Остатки, партии, инвентаризация и движение запасов"),
	PURCHASING("purchasing", "Закупки", "Заказы поставщикам, поставка и приёмка"),
	ORDERS("orders", "Заказы", "Заказы посетителей и их состав"),
	KITCHEN("kitchen", "Кухня", "Кухонная доска и готовность заказов");

	private final String slug;
	private final String title;
	private final String description;

	ArchitectureSection(String slug, String title, String description) {
		this.slug = slug;
		this.title = title;
		this.description = description;
	}

	public String slug() {
		return slug;
	}

	public String title() {
		return title;
	}

	public String description() {
		return description;
	}

	public static Optional<ArchitectureSection> fromSlug(String slug) {
		return Arrays.stream(values())
			.filter(section -> section.slug.equals(slug))
			.findFirst();
	}

}
