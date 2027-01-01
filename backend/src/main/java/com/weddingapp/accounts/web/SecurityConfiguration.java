package com.weddingapp.accounts.web;

import jakarta.servlet.DispatcherType;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.CsrfConfigurer;
import org.springframework.security.config.annotation.web.configurers.LogoutConfigurer;
import org.springframework.security.config.annotation.web.configurers.RequestCacheConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.web.servlet.HandlerExceptionResolver;

/** Closes every address unless it is listed here. {@link LoginSession} starts and ends a login. */
@Configuration(proxyBeanMethods = false)
class SecurityConfiguration {

	/**
	 * @param errors sends security failures through the same error format as every other failure
	 */
	@Bean
	SecurityFilterChain securityFilterChain(HttpSecurity http, LoginSession session,
			@Qualifier("handlerExceptionResolver") HandlerExceptionResolver errors) {
		return http
			.authorizeHttpRequests(requests -> requests
				.dispatcherTypeMatchers(DispatcherType.ERROR).permitAll()
				.requestMatchers("/actuator/health").permitAll()
				// The signature in the link is the permission. Visitors may see vendors' photos too.
				.requestMatchers(HttpMethod.GET, "/api/v1/files/{id}/{size}").permitAll()
				.requestMatchers(HttpMethod.POST, "/api/v1/auth/codes", "/api/v1/auth/codes/check", "/api/v1/auth/register",
						"/api/v1/auth/login", "/api/v1/auth/logout", "/api/v1/auth/password-reset").permitAll()
				.anyRequest().authenticated())
			.securityContext(context -> context.securityContextRepository(session))
			.sessionManagement(management -> management.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
			.csrf(CsrfConfigurer::spa)
			.exceptionHandling(handling -> handling
				.authenticationEntryPoint((request, response, ex) -> errors.resolveException(request, response, null, ex))
				.accessDeniedHandler((request, response, ex) -> errors.resolveException(request, response, null, ex)))
			// There is no login page to return to, and the default would open a session for every refused visitor.
			.requestCache(RequestCacheConfigurer::disable)
			.logout(LogoutConfigurer::disable)
			.build();
	}
}
