package edu.ddd.cp.shared.web;

import edu.ddd.cp.shared.ui.ArchitectureSection;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class HomeController {

	@GetMapping("/")
	public String home(Model model) {
		model.addAttribute("sections", ArchitectureSection.values());
		model.addAttribute("pageTitle", "FastFood Network");
		return "home";
	}

}
