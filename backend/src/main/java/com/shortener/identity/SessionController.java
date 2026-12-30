package com.shortener.identity;

import com.shortener.shared.Routes;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.nio.charset.StandardCharsets;
import java.security.Principal;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.*;

@RestController
class SessionController {
    record Credentials(@NotBlank String username, @NotBlank String password) {}
    record Registration(
            @NotBlank @Pattern(regexp = "[a-zA-Z0-9_]{3,32}") String username,
            @NotBlank @Size(min = 12, max = 72) String password) {}
    record Account(String username) {}

    private final AuthenticationManager authentication;
    private final Sessions sessions;

    private final Accounts accounts;

    SessionController(AuthenticationManager authentication, Sessions sessions, Accounts accounts) {
        this.accounts = accounts;
        this.authentication = authentication;
        this.sessions = sessions;
    }

    @GetMapping(Routes.CSRF)
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void csrf(CsrfToken token) {
        token.getToken();
    }

    @PostMapping(Routes.SIGNUP)
    @ResponseStatus(HttpStatus.CREATED)
    Account signup(@Valid @RequestBody Registration registration, HttpServletResponse response) {
        if (registration.password().getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
        }
        if (!accounts.register(registration.username(), registration.password())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT);
        }
        response.addHeader(HttpHeaders.SET_COOKIE, sessions.open(registration.username()).toString());
        return new Account(registration.username());
    }

    @PostMapping(Routes.LOGIN)
    Account login(@Valid @RequestBody Credentials credentials, HttpServletResponse response) {
        var request = UsernamePasswordAuthenticationToken.unauthenticated(
                credentials.username(), credentials.password());
        var user = authentication.authenticate(request);
        response.addHeader(HttpHeaders.SET_COOKIE, sessions.open(user.getName()).toString());
        return new Account(user.getName());
    }

    @ExceptionHandler(AuthenticationException.class)
    @ResponseStatus(HttpStatus.UNAUTHORIZED)
    void invalidCredentials() {}

    @GetMapping(Routes.SESSION)
    Account current(Principal user) {
        return new Account(user.getName());
    }

    @PostMapping(Routes.LOGOUT)
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void logout(@AuthenticationPrincipal Jwt jwt, HttpServletResponse response) {
        response.addHeader(HttpHeaders.SET_COOKIE, sessions.close(jwt).toString());
    }
}
