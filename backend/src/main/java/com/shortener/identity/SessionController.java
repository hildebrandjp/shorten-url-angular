package com.shortener.identity;

import com.shortener.shared.Routes;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import java.security.Principal;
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
    record Account(String username) {}

    private final AuthenticationManager authentication;
    private final Sessions sessions;

    SessionController(AuthenticationManager authentication, Sessions sessions) {
        this.authentication = authentication;
        this.sessions = sessions;
    }

    @GetMapping(Routes.CSRF)
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void csrf(CsrfToken token) {
        token.getToken();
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
