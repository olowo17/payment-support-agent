package com.payment.support_agent.security;

import java.util.List;
import java.util.Locale;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.InvalidBearerTokenException;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

/** Real logins. People log in with Auth0, and each request carries the token it gave them. */
@Configuration
@Profile("auth0")
public class Auth0Login {

	private static final String OUR_USERS = "auth0|";
	private static final String ROLE = "https://payment-support-agent/role";

	/** Spring checks the token first: made by our Auth0, for these apps, and not out of date. */
	@Bean
	Customizer<HttpSecurity> tokenLogin() {
		return http -> http.oauth2ResourceServer(
				server -> server.jwt(jwt -> jwt.jwtAuthenticationConverter(this::toUser)));
	}

	/** Turns "auth0|dan" into dan, the name the payments are saved under. */
	private JwtAuthenticationToken toUser(Jwt token) {
		String id = token.getSubject();
		String role = token.getClaimAsString(ROLE);
		// Another kind of login could have a dan too, and he isn't ours
		if (id == null || !id.startsWith(OUR_USERS) || role == null) {
			throw new InvalidBearerTokenException("This login isn't one of our users");
		}
		List<GrantedAuthority> roles = List.of(new SimpleGrantedAuthority("ROLE_" + role.toUpperCase(Locale.ROOT)));
		return new JwtAuthenticationToken(token, roles, id.substring(OUR_USERS.length()));
	}

}
