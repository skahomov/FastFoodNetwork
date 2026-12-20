package edu.ddd.cp.shared.web;

import edu.ddd.cp.config.RestaurantProperties;
import edu.ddd.cp.shared.ui.ArchitectureSection;
import edu.ddd.cp.shared.ui.UiFormat;
import jakarta.servlet.http.HttpServletRequest;

import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

/**
 * Adds the layout model shared by all Thymeleaf pages. Controllers of both slices
 * remain responsible for their own page data.
 */
@ControllerAdvice
public class GlobalModelAttributes {

	private final ArchitectureLinks links;
	private final RestaurantProperties restaurantProperties;
	private final UiFormat uiFormat;

	public GlobalModelAttributes(ArchitectureLinks links, RestaurantProperties restaurantProperties,
			UiFormat uiFormat) {
		this.links = links;
		this.restaurantProperties = restaurantProperties;
		this.uiFormat = uiFormat;
	}

	@ModelAttribute
	public void addLayoutAttributes(HttpServletRequest request, Model model) {
		Architecture activeArchitecture = Architecture.fromPath(request.getRequestURI()).orElse(null);
		model.addAttribute("activeArch", activeArchitecture);
		model.addAttribute("basePath", activeArchitecture != null ? activeArchitecture.path() : "");
		model.addAttribute("fmt", uiFormat);
		model.addAttribute("currentPath", request.getRequestURI());
		model.addAttribute("layeredUrl", Architecture.LAYERED.path());
		model.addAttribute("hexagonalUrl", Architecture.HEXAGONAL.path());
		model.addAttribute("navSections", ArchitectureSection.values());
		model.addAttribute("restaurantName", restaurantProperties.name());
		model.addAttribute("restaurantZone", restaurantProperties.timezone());
		model.addAttribute("currency", restaurantProperties.currency());
		if (activeArchitecture != null) {
			model.addAttribute("switchArch", activeArchitecture.other());
			model.addAttribute("switchUrl", links.switchUrl(activeArchitecture, request));
		}
	}

}
