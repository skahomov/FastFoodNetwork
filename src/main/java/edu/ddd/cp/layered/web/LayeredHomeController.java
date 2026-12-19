package edu.ddd.cp.layered.web;

import edu.ddd.cp.shared.ui.ArchitectureSection;
import edu.ddd.cp.shared.web.Architecture;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.server.ResponseStatusException;

/**
 * Entry pages of the layered slice. Business screens are added in M1-M3 using the
 * classic layered flow: web -> application -> infrastructure -> domain.
 */
@Controller
@RequestMapping("/layered")
public class LayeredHomeController {

	@GetMapping({"", "/"})
	public String home(Model model) {
		model.addAttribute("arch", Architecture.LAYERED);
		model.addAttribute("pageTitle", "Слоистая архитектура");
		model.addAttribute("sections", ArchitectureSection.values());
		return "architecture/home";
	}

	@GetMapping("/{sectionSlug}")
	public String section(@PathVariable String sectionSlug, Model model) {
		ArchitectureSection section = ArchitectureSection.fromSlug(sectionSlug)
			.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Раздел не найден"));
		model.addAttribute("arch", Architecture.LAYERED);
		model.addAttribute("section", section);
		model.addAttribute("pageTitle", section.title());
		return "architecture/section";
	}

}
