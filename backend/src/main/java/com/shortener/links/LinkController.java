package com.shortener.links;

import com.shortener.shared.Routes;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping(Routes.SHORTEN)
class LinkController {
    private static final int MAX_URL_LENGTH = 4096;

    record CreateLink(@NotBlank @Size(max = MAX_URL_LENGTH) String url) {}
    record Result(LinkService.ShortLink data, boolean success) {
        static Result success(LinkService.ShortLink link) {
            return new Result(link, true);
        }
    }

    private final LinkService links;

    LinkController(LinkService links) {
        this.links = links;
    }

    @PostMapping
    Result create(@Valid @RequestBody CreateLink request) {
        return Result.success(links.create(request.url()));
    }

    @GetMapping
    Result find(@RequestParam String code) {
        return Result.success(links.find(code));
    }
}
