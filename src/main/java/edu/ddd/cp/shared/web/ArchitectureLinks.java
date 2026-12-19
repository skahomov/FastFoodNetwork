package edu.ddd.cp.shared.web;

import jakarta.servlet.http.HttpServletRequest;

import org.springframework.stereotype.Component;

@Component
public class ArchitectureLinks {

	/**
	 * Builds the link to the equivalent page of the other architecture, preserving
	 * the section path and query string. Used by the UI architecture switcher.
	 */
	public String switchUrl(Architecture current, HttpServletRequest request) {
		String path = request.getRequestURI();
		String prefix = current.path();
		String remainder = path.startsWith(prefix) ? path.substring(prefix.length()) : "";
		StringBuilder target = new StringBuilder(current.other().path()).append(remainder);
		if (request.getQueryString() != null && !request.getQueryString().isEmpty()) {
			target.append('?').append(request.getQueryString());
		}
		return target.toString();
	}

}
