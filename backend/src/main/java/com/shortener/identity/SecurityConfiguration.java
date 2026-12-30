package com.shortener.identity;

import com.shortener.shared.Routes;
import jakarta.servlet.DispatcherType;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.ProviderManager;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationProvider;
import org.springframework.security.oauth2.server.resource.web.authentication.BearerTokenAuthenticationFilter;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.AnonymousAuthenticationFilter;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;
import org.springframework.security.web.authentication.session.NullAuthenticatedSessionStrategy;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;
import org.springframework.security.web.csrf.CsrfTokenRequestAttributeHandler;

@Configuration(proxyBeanMethods = false)
class SecurityConfiguration {
    @Bean
    PasswordEncoder passwords() {
        return new BCryptPasswordEncoder(12);
    }

    @Bean
    AuthenticationManager authenticationManager(Accounts accounts, PasswordEncoder passwords) {
        var provider = new DaoAuthenticationProvider(accounts);
        provider.setPasswordEncoder(passwords);
        return new ProviderManager(provider);
    }

    @Bean
    SecurityFilterChain security(HttpSecurity http, Sessions sessions, SessionSettings settings) throws Exception {
        var csrfTokens = CookieCsrfTokenRepository.withHttpOnlyFalse();
        csrfTokens.setCookieCustomizer(cookie -> cookie.secure(settings.secure()).sameSite("Strict"));
        var unauthorized = new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED);

        return http
                .sessionManagement(config -> config.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .csrf(config -> config.csrfTokenRepository(csrfTokens)
                        // Revalidating a JWT is not a new login. Keep the Angular CSRF cookie.
                        .sessionAuthenticationStrategy(new NullAuthenticatedSessionStrategy())
                        .csrfTokenRequestHandler(new CsrfTokenRequestAttributeHandler()))
                .authorizeHttpRequests(access -> access
                        .dispatcherTypeMatchers(DispatcherType.ERROR).permitAll()
                        .requestMatchers(HttpMethod.GET, Routes.SHORTEN, Routes.CSRF).permitAll()
                        .requestMatchers(HttpMethod.POST, Routes.LOGIN, Routes.SIGNUP).permitAll()
                        .requestMatchers(HttpMethod.GET, Routes.SESSION).authenticated()
                        .requestMatchers(HttpMethod.POST, Routes.SHORTEN, Routes.LOGOUT).authenticated()
                        .anyRequest().denyAll())
                .exceptionHandling(errors -> errors.authenticationEntryPoint(unauthorized))
                .addFilterBefore(cookieAuthentication(sessions, unauthorized), AnonymousAuthenticationFilter.class)
                .build();
    }

    // Register the filter directly so cookie-authenticated POSTs still require CSRF.
    private BearerTokenAuthenticationFilter cookieAuthentication(Sessions sessions, HttpStatusEntryPoint unauthorized) {
        var provider = new JwtAuthenticationProvider(sessions.decoder());
        var filter = new BearerTokenAuthenticationFilter(new ProviderManager(provider));
        filter.setAuthenticationEntryPoint(unauthorized);
        filter.setBearerTokenResolver(request -> switch (request.getRequestURI()) {
            case Routes.LOGIN, Routes.SIGNUP, Routes.CSRF -> null;
            case Routes.SHORTEN -> HttpMethod.GET.matches(request.getMethod()) ? null : sessions.read(request);
            default -> sessions.read(request);
        });
        return filter;
    }
}
