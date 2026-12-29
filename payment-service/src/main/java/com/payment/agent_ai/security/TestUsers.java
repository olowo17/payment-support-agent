package com.payment.agent_ai.security;

import java.util.stream.Stream;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

/** Made-up users for local use: the customers from SeedData, and sam from the support team. */
@Configuration
@Profile("!auth0")
public class TestUsers {

	/** Spring adds this to the rules in SecurityConfig. */
	@Bean
	Customizer<HttpSecurity> passwordLogin() {
		return http -> http.httpBasic(Customizer.withDefaults()).cors(Customizer.withDefaults());
	}

	/** Lets the web page on port 8081 call this app. Online, both share one address, so it isn't needed. */
	@Bean
	CorsConfigurationSource corsConfigurationSource() {
		CorsConfiguration page = new CorsConfiguration();
		page.addAllowedOrigin("http://localhost:8081");
		page.addAllowedMethod("*");
		page.addAllowedHeader("*");
		UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
		source.registerCorsConfiguration("/**", page);
		return source;
	}

	@Bean
	PasswordEncoder passwordEncoder() {
		return PasswordEncoderFactories.createDelegatingPasswordEncoder();
	}

	@Bean
	UserDetailsService userDetailsService(PasswordEncoder passwordEncoder, @Value("${test-users.password}") String password) {
		String encoded = passwordEncoder.encode(password);
		InMemoryUserDetailsManager users = new InMemoryUserDetailsManager(user("sam", encoded, "STAFF"));
		Stream.of("alice", "ben", "chloe", "dan", "ella")
				.forEach(customer -> users.createUser(user(customer, encoded, "CUSTOMER")));
		return users;
	}

	private UserDetails user(String name, String encodedPassword, String role) {
		return User.withUsername(name).password(encodedPassword).roles(role).build();
	}

}
