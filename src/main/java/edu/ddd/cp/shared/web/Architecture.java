package edu.ddd.cp.shared.web;

import java.util.Arrays;
import java.util.Optional;

/**
 * The two independently implemented architecture slices exposed by the web UI.
 */
public enum Architecture {

	LAYERED("layered", "Слоистая", "Layered Architecture"),
	HEXAGONAL("hexagonal", "Гексагональная", "Hexagonal Architecture");

	private final String slug;
	private final String displayName;
	private final String styleName;

	Architecture(String slug, String displayName, String styleName) {
		this.slug = slug;
		this.displayName = displayName;
		this.styleName = styleName;
	}

	public String slug() {
		return slug;
	}

	public String displayName() {
		return displayName;
	}

	public String styleName() {
		return styleName;
	}

	public String path() {
		return "/" + slug;
	}

	public String sectionPath(String sectionSlug) {
		return path() + "/" + sectionSlug;
	}

	public Architecture other() {
		return this == LAYERED ? HEXAGONAL : LAYERED;
	}

	public static Optional<Architecture> fromPath(String requestPath) {
		if (requestPath == null) {
			return Optional.empty();
		}
		return Arrays.stream(values())
			.filter(architecture -> requestPath.equals(architecture.path())
					|| requestPath.startsWith(architecture.path() + "/"))
			.findFirst();
	}

}
