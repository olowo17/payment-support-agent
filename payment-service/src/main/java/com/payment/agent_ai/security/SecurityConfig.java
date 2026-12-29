package com.payment.agent_ai.security;

import jakarta.servlet.DispatcherType;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;

/** What each person can do. How they log in is set in TestUsers and Auth0Login. */
@Configuration
public class SecurityConfig {

	@Bean
	SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
		return http
				.authorizeHttpRequests(requests -> requests
						// Lets Spring show its own error responses, such as a 400
						.dispatcherTypeMatchers(DispatcherType.ERROR).permitAll()
						.requestMatchers(HttpMethod.POST, "/payments/*/refund-claims").hasRole("CUSTOMER")
						.requestMatchers(HttpMethod.GET, "/payments", "/payments/*/timeline").hasRole("CUSTOMER")
						.requestMatchers("/payments/**", "/refund-claims/**").hasRole("STAFF")
						.requestMatchers("/mcp").hasRole("CUSTOMER")
						// Anything new stays closed until someone adds a rule for it
						.anyRequest().denyAll())
				.sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
				// Safe to leave off: the page adds the login to each request itself, so another site can't use it
				.csrf(csrf -> csrf.disable())
				.build();
	}

}
