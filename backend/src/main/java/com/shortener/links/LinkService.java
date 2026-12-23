package com.shortener.links;

import java.net.URI;
import java.util.Set;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
class LinkService {
    private static final int MAX_ATTEMPTS = 3;
    private static final Set<String> WEB_SCHEMES = Set.of("http", "https");

    record ShortLink(long urlId, String urlCode, String longUrl, URI shortUrl, boolean active) {}

    private final LinkRepository links;
    private final CodeGenerator codes;
    private final URI origin;

    LinkService(LinkRepository links, CodeGenerator codes, @Value("${app.public-url}") URI origin) {
        if (!isWebUrl(origin)
                || !Set.of("", "/").contains(origin.getPath())
                || origin.getQuery() != null || origin.getFragment() != null) {
            throw new IllegalArgumentException("PUBLIC_URL must be an HTTP(S) origin");
        }
        this.links = links;
        this.codes = codes;
        this.origin = origin;
    }

    ShortLink create(String destination) {
        try {
            if (!isWebUrl(URI.create(destination))) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
            }
        } catch (IllegalArgumentException invalidUri) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
        }
        for (int attempt = 0; attempt < MAX_ATTEMPTS; attempt++) {
            try {
                return present(links.insert(codes.next(), destination));
            } catch (DuplicateKeyException collision) {
                // The unique constraint decides concurrent inserts atomically.
            }
        }
        throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE);
    }

    ShortLink find(String code) {
        return links.find(code).map(this::present)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
    }

    private ShortLink present(LinkRepository.Link link) {
        return new ShortLink(link.id(), link.code(), link.destination(), origin.resolve(link.code()), true);
    }

    private static boolean isWebUrl(URI url) {
        return url.getHost() != null && url.getUserInfo() == null && WEB_SCHEMES.contains(url.getScheme());
    }
}
