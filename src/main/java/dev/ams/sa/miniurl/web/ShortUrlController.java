package dev.ams.sa.miniurl.web;

import dev.ams.sa.miniurl.entity.ShortUrl;
import dev.ams.sa.miniurl.redirect.RedirectHandler;
import dev.ams.sa.miniurl.service.ShortUrlService;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;

@RestController
public class ShortUrlController {

    private final ShortUrlService service;
    private final RedirectHandler redirectHandler;
    private final String baseUrl;

    public ShortUrlController(ShortUrlService service,
                              RedirectHandler redirectHandler,
                              @Value("${miniurl.base-url}") String baseUrl) {
        this.service = service;
        this.redirectHandler = redirectHandler;
        this.baseUrl = baseUrl.endsWith("/") ? baseUrl.substring(0, baseUrl.length() - 1) : baseUrl;
    }

    @PostMapping("/shorten")
    public ResponseEntity<ShortenResponse> shorten(@Valid @RequestBody ShortenRequest request) {
        ShortUrl created = service.create(request.alias(), request.redirectUrl(), request.expiryAt().toInstant());
        String shortUrl = baseUrl + "/" + created.getShortCode();
        return ResponseEntity.created(URI.create(shortUrl))
                .body(new ShortenResponse(shortUrl, created.getShortCode()));
    }

    @GetMapping("/{shortCode:[A-Za-z0-9_-]{1,32}}")
    public ResponseEntity<?> redirect(@PathVariable String shortCode) {
        return service.resolve(shortCode)
                .<ResponseEntity<?>>map(target -> redirectHandler.handle(shortCode, target))
                .orElseGet(() -> ResponseEntity.status(HttpStatus.NOT_FOUND).build());
    }
}
