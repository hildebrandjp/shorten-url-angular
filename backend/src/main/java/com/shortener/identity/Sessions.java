package com.shortener.identity;

import com.nimbusds.jose.jwk.source.ImmutableSecret;
import jakarta.servlet.http.HttpServletRequest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import javax.crypto.KeyGenerator;
import org.springframework.http.ResponseCookie;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.security.oauth2.server.resource.BearerTokenErrors;
import org.springframework.stereotype.Service;
import org.springframework.web.util.WebUtils;

@Service
final class Sessions {
    private static final String COOKIE = "SHORTENER_SESSION";
    private static final MacAlgorithm ALGORITHM = MacAlgorithm.HS256;
    private static final int KEY_BITS = 256;

    private final Map<String, Instant> active = new ConcurrentHashMap<>();
    private final SessionSettings settings;
    private final JwtEncoder encoder;
    private final NimbusJwtDecoder decoder;

    Sessions(SessionSettings settings) throws NoSuchAlgorithmException {
        this.settings = settings;
        // The signing key and session IDs share the same process lifetime.
        var generator = KeyGenerator.getInstance("HmacSHA256");
        generator.init(KEY_BITS);
        var key = generator.generateKey();
        encoder = new NimbusJwtEncoder(new ImmutableSecret<>(key));
        decoder = NimbusJwtDecoder.withSecretKey(key).macAlgorithm(ALGORITHM).build();
        decoder.setJwtValidator(new DelegatingOAuth2TokenValidator<>(
                JwtValidators.createDefault(), this::validateSession));
    }

    private OAuth2TokenValidatorResult validateSession(Jwt jwt) {
        var expiry = jwt.getId() == null ? null : active.get(jwt.getId());
        return expiry != null && expiry.isAfter(Instant.now())
                    ? OAuth2TokenValidatorResult.success()
                    : OAuth2TokenValidatorResult.failure(BearerTokenErrors.invalidToken("Inactive session"));
    }

    JwtDecoder decoder() {
        return decoder;
    }

    String read(HttpServletRequest request) {
        var cookie = WebUtils.getCookie(request, COOKIE);
        return cookie == null ? null : cookie.getValue();
    }

    ResponseCookie open(String username) {
        var now = Instant.now();
        active.values().removeIf(expiry -> !expiry.isAfter(now));
        var claims = JwtClaimsSet.builder()
                .subject(username)
                .id(UUID.randomUUID().toString())
                .issuedAt(now)
                .expiresAt(now.plus(settings.lifetime()))
                .build();
        var header = JwsHeader.with(ALGORITHM).build();
        var token = encoder.encode(JwtEncoderParameters.from(header, claims));
        active.put(claims.getId(), claims.getExpiresAt());
        return cookie(token.getTokenValue()).build();
    }

    ResponseCookie close(Jwt token) {
        active.remove(token.getId());
        return cookie("").maxAge(0).build();
    }

    private ResponseCookie.ResponseCookieBuilder cookie(String value) {
        return ResponseCookie.from(COOKIE, value)
                .httpOnly(true).secure(settings.secure()).sameSite("Strict").path("/");
    }
}
