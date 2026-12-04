// [AI-Assisted] Page and asset route security from the GameFlix page-management and subscription
// updates.

package com.example.gameflix.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;

/**
 * Registers the first security filter chain for the Thymeleaf pages and their static
 * assets. The browser can load these shells before it has a bearer token. The separate API
 * chain checks the token and role when the page requests data or admin controls.
 */
@Configuration(proxyBeanMethods = false)
public class GameFlixPageSecurity {

    /**
     * Keep these shell and asset patterns aligned with their MVC routes. Administrative
     * fragments under {@code /api/admin} belong to the API chain.
     */
    private static final String[] PAGE_PATHS = {
            "/register", "/games", "/games/{gameId:[0-9]+}", "/account", "/plans",
            "/plans/{planId:[0-9]+}/subscribe",
            "/admin/games", "/admin/games/new", "/admin/games/{gameId:[0-9]+}/edit",
            "/admin/genres", "/admin/genres/new", "/admin/genres/{genreId:[0-9]+}/edit",
            "/admin/plans", "/admin/plans/new", "/admin/plans/{planId:[0-9]+}/edit",
            "/gameflix-ui/**"
    };

    /**
     * Matches only the listed paths and permits GET and HEAD without creating an HTTP
     * session. Other HTTP methods on these paths are denied. Requests outside the list
     * continue to the API security configuration.
     */
    @Bean
    @Order(1)
    public SecurityFilterChain gameFlixPageFilterChain(HttpSecurity http) throws Exception {
        http.securityMatcher(PAGE_PATHS)
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .requestCache(cache -> cache.disable())
                .authorizeHttpRequests(requests -> requests
                        .requestMatchers(HttpMethod.GET, PAGE_PATHS).permitAll()
                        .requestMatchers(HttpMethod.HEAD, PAGE_PATHS).permitAll()
                        .anyRequest().denyAll());
        return http.build();
    }
}
