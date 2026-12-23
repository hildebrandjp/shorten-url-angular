package com.shortener.links;

import java.net.URI;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.web.server.ResponseStatusException;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

class LinkServiceTest {
    private static final String URL = "https://example.com/path";
    private final LinkRepository repository = mock(LinkRepository.class);
    private final CodeGenerator generator = mock(CodeGenerator.class);
    private final LinkService service = new LinkService(repository, generator, URI.create("https://sho.rt"));

    @Test
    void retriesACollisionWithoutOverwritingTheOriginal() {
        when(generator.next()).thenReturn("taken", "fresh");
        when(repository.insert("taken", URL)).thenThrow(new DuplicateKeyException("code"));
        when(repository.insert("fresh", URL)).thenReturn(new LinkRepository.Link(1, "fresh", URL));
        assertThat(service.create(URL).shortUrl()).isEqualTo(URI.create("https://sho.rt/fresh"));
    }

    @Test
    void rejectsNonWebDestinationsBeforeWriting() {
        assertThatThrownBy(() -> service.create("file:///private")).isInstanceOf(ResponseStatusException.class);
        verifyNoInteractions(repository);
    }
}
