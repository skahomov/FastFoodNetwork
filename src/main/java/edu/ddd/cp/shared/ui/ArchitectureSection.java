package edu.ddd.cp.shared.ui;

import java.util.Arrays;
import java.util.Optional;

/**
 * Top-level sections shared by both architecture slices in the web shell.
 */
public enum ArchitectureSection {

	INVENTORY("inventory", "Склад", "Inventory", "M1",
			"Партии, сроки годности, оприходование, FEFO, списание и инвентаризация."),
	PURCHASING("purchasing", "Закупки", "Purchasing", "M2",
			"Заказы поставщикам, ответ поставщика, отгрузка, прибытие, приёмка и возврат."),
	ORDERS("orders", "Заказы", "Orders", "M3",
			"Черновик заказа посетителя, передача на кухню, готовность и выдача."),
	KITCHEN("kitchen", "Кухня", "Orders / kitchen board", "M3",
			"Кухонная доска: приготовление, готовность позиций и выдача готового заказа.");

	private final String slug;
	private final String title;
	private final String contextName;
	private final String milestone;
	private final String description;

	ArchitectureSection(String slug, String title, String contextName, String milestone, String description) {
		this.slug = slug;
		this.title = title;
		this.contextName = contextName;
		this.milestone = milestone;
		this.description = description;
	}

	public String slug() {
		return slug;
	}

	public String title() {
		return title;
	}

	public String contextName() {
		return contextName;
	}

	public String milestone() {
		return milestone;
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
