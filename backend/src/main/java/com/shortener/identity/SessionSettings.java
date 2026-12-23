package com.shortener.identity;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties("app.auth")
record SessionSettings(
        @NotBlank String username,
        @NotBlank @Pattern(regexp = "[$]2[aby][$][0-9]{2}[$][./A-Za-z0-9]{53}") String passwordHash,
        boolean secure,
        Duration lifetime) {
    SessionSettings {
        if (lifetime == null || !lifetime.isPositive()) {
            throw new IllegalArgumentException("SESSION_LIFETIME must be positive");
        }
    }
}
