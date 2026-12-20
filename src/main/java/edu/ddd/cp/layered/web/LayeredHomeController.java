package edu.ddd.cp.layered.web;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;

/**
 * Entry point of the layered slice. Users land directly in the working section.
 */
@Controller
@RequestMapping("/layered")
public class LayeredHomeController {

	@GetMapping({"", "/"})
	public String home() {
		return "redirect:/layered/inventory";
	}

}
