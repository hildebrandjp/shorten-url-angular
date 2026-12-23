package com.shortener.links;

import java.security.SecureRandom;
import java.util.Base64;
import org.springframework.stereotype.Component;

@FunctionalInterface
interface CodeGenerator {
    String next();
}

@Component
final class RandomCodeGenerator implements CodeGenerator {
    private static final int RANDOM_BYTES = 9;
    private final SecureRandom random = new SecureRandom();

    @Override
    public String next() {
        var bytes = new byte[RANDOM_BYTES];
        random.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }
}
