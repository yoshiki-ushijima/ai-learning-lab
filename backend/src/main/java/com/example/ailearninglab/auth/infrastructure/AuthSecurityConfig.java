/** 概要: 認証APIのSecurityFilterChain・セッションCookie・CSRF・期限フィルタを組み立てる。How: 標準Security部品を使い、業務固有の期限判定だけを追加する。 */
package com.example.ailearninglab.auth.infrastructure;

import com.example.ailearninglab.auth.application.LoginSessionRegistrar;
import com.example.ailearninglab.auth.application.SessionActivityPolicy;
import com.example.ailearninglab.shared.presentation.ApiError;
import java.time.Clock;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpStatus;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.context.SecurityContextHolderFilter;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.security.web.csrf.CsrfTokenRequestAttributeHandler;
import tools.jackson.databind.ObjectMapper;

@Configuration
@EnableWebSecurity
public class AuthSecurityConfig {
  @Bean
  PasswordEncoder passwordEncoder() {
    return new BCryptPasswordEncoder(10);
  }

  @Bean
  Clock clock() {
    return Clock.systemUTC();
  }

  @Bean
  SessionCsrfTokenRepository csrfTokenRepository(
      @Value("${app.auth.secure-cookie:false}") boolean secureCookie) {
    return new SessionCsrfTokenRepository(secureCookie);
  }

  @Bean
  SecurityContextRepository securityContextRepository() {
    return new HttpSessionSecurityContextRepository();
  }

  @Bean
  LoginSessionRegistrar loginSessionRegistrar(
      SecurityContextRepository securityContextRepository,
      SessionCsrfTokenRepository csrfTokenRepository) {
    return new LoginSessionRegistrar(securityContextRepository, csrfTokenRepository);
  }

  @Bean
  SessionExpiryFilter sessionExpiryFilter(
      SessionActivityPolicy policy,
      Clock clock,
      ObjectMapper objectMapper,
      SessionCsrfTokenRepository csrfTokenRepository) {
    return new SessionExpiryFilter(policy, clock, objectMapper, csrfTokenRepository);
  }

  @Bean
  SecurityFilterChain securityFilterChain(
      HttpSecurity http,
      SecurityContextRepository securityContextRepository,
      SessionCsrfTokenRepository csrfTokenRepository,
      SessionExpiryFilter sessionExpiryFilter,
      ObjectMapper objectMapper)
      throws Exception {
    AuthenticationEntryPoint unauthenticated =
        (request, response, error) ->
            ApiError.write(response, objectMapper, 401, ApiError.of("UNAUTHENTICATED"));
    AccessDeniedHandler forbidden =
        (request, response, error) ->
            ApiError.write(
                response, objectMapper, HttpStatus.FORBIDDEN.value(), ApiError.of("FORBIDDEN"));

    http.csrf(
            csrf ->
                csrf.csrfTokenRepository(csrfTokenRepository)
                    .csrfTokenRequestHandler(new CsrfTokenRequestAttributeHandler())
                    .ignoringRequestMatchers("/api/auth/login"))
        .securityContext(context -> context.securityContextRepository(securityContextRepository))
        .sessionManagement(
            session ->
                session
                    .sessionCreationPolicy(SessionCreationPolicy.IF_REQUIRED)
                    .sessionFixation(fixation -> fixation.none()))
        .requestCache(cache -> cache.disable())
        .authorizeHttpRequests(
            auth ->
                auth.requestMatchers("/api/auth/login", "/api/auth/csrf")
                    .permitAll()
                    .requestMatchers("/api/**")
                    .authenticated()
                    .anyRequest()
                    .permitAll())
        .exceptionHandling(
            exceptions ->
                exceptions.authenticationEntryPoint(unauthenticated).accessDeniedHandler(forbidden))
        .addFilterAfter(sessionExpiryFilter, SecurityContextHolderFilter.class)
        .formLogin(form -> form.disable())
        .httpBasic(basic -> basic.disable())
        .logout(logout -> logout.disable());

    return http.build();
  }
}
