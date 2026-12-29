package com.payment.support_agent.page;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** What the web page needs to know. The page can read all of this, so never add a secret. */
@ConfigurationProperties("page")
public record PageSettings(String paymentServiceUrl, Auth0 auth0) {

	/** Left out when the apps use the made-up test users. */
	public record Auth0(String domain, String clientId, String audience) {
	}

	/** The addresses the page may call, besides its own. */
	public String otherAddresses() {
		return auth0 == null ? paymentServiceUrl : auth0.domain();
	}

}
