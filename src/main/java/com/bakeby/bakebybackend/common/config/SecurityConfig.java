package com.bakeby.bakebybackend.common.config;

import com.bakeby.bakebybackend.common.web.ApiPaths;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;

/**
 * Default-deny security: every request needs authentication except the single public allow-list
 * below. Stateless, so CSRF protection is off (no cookies, no session).
 */
@Configuration
@EnableWebSecurity
@RequiredArgsConstructor
public class SecurityConfig {

  /**
   * The only routes anyone may call without a token, GET only: the store list and the nearby-store
   * search. Any other method on them still needs a token.
   */
  static final String[] PUBLIC_GET = {ApiPaths.V1 + "/stores", ApiPaths.V1 + "/stores/nearby"};

  private final RestAuthenticationEntryPoint authenticationEntryPoint;

  @Bean
  SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
    http.csrf(AbstractHttpConfigurer::disable)
        .httpBasic(AbstractHttpConfigurer::disable)
        .formLogin(AbstractHttpConfigurer::disable)
        .sessionManagement(
            session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
        .exceptionHandling(
            exceptions -> exceptions.authenticationEntryPoint(authenticationEntryPoint))
        .authorizeHttpRequests(auth ->
            auth.requestMatchers(HttpMethod.GET, PUBLIC_GET)
                .permitAll()
                .anyRequest()
                .authenticated());
    return http.build();
  }
}
