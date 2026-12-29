package com.payment.support_agent.security;

import com.payment.support_agent.page.PageSettings;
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
	SecurityFilterChain securityFilterChain(HttpSecurity http, PageSettings page) throws Exception {
		return http
				.authorizeHttpRequests(requests -> requests
						// Lets Spring show its own error responses, such as a 400
						.dispatcherTypeMatchers(DispatcherType.ERROR).permitAll()
						.requestMatchers(HttpMethod.POST, "/support/chat").hasRole("CUSTOMER")
						.requestMatchers(HttpMethod.POST, "/refund-claims/*/review").hasRole("STAFF")
						.requestMatchers("/page/me").authenticated()
						// The web page itself. It has nothing private in it
						.requestMatchers(HttpMethod.GET, "/", "/index.html", "/page/**").permitAll()
						// Anything new stays closed until someone adds a rule for it
						.anyRequest().denyAll())
				// The page can only run its own scripts, and only talk to our apps and Auth0
				.headers(headers -> headers.contentSecurityPolicy(policy -> policy.policyDirectives(
						"default-src 'self'; connect-src 'self' " + page.otherAddresses()
								+ "; worker-src blob:; frame-ancestors 'none'")))
				.sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
				// Safe to leave off: the page adds the login to each request itself, so another site can't use it
				.csrf(csrf -> csrf.disable())
				.build();
	}

}
