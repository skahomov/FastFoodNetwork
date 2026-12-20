package edu.ddd.cp.hexagonal.adapter.in.web;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;

/**
 * Entry point of the hexagonal slice. Users land directly in the working section.
 */
@Controller
@RequestMapping("/hexagonal")
public class HexagonalHomeController {

	@GetMapping({"", "/"})
	public String home() {
		return "redirect:/hexagonal/inventory";
	}

}
