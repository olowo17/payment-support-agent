package com.payment.support_agent.page;

import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/** Two small helpers for the web page in the static folder. */
@RestController
@RequiredArgsConstructor
public class PageController {

	private final PageSettings settings;

	public record Me(String name, String role) {
	}

	@GetMapping("/page/settings")
	public PageSettings settings() {
		return settings;
	}

	/** Only decides which part of the page to show. The apps still check every request. */
	@GetMapping("/page/me")
	public Me me(Authentication login) {
		boolean staff = login.getAuthorities().stream().anyMatch(role -> "ROLE_STAFF".equals(role.getAuthority()));
		return new Me(login.getName(), staff ? "staff" : "customer");
	}

}
