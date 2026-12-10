package dev.ams.sa.miniurl.service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import dev.ams.sa.miniurl.entity.ShortUrl;
import dev.ams.sa.miniurl.repository.ShortUrlRepository;

import java.time.Instant;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class ShortUrlService {

    private static final int MAX_GENERATION_ATTEMPTS = 5;

    private final ShortUrlRepository repository;
    private final ShortCodeGenerator generator;

    @Transactional
    public ShortUrl create(String alias, String redirectUrl, Instant expiryAt) {
        String code;
        if (alias == null || alias.isBlank()) {
            code = uniqueGeneratedCode();
        } else if (repository.existsByShortCode(alias)) {
            throw new AliasTakenException(alias);
        } else {
            code = alias;
        }
        // The unique index is the final guard; a race surfaces as DataIntegrityViolationException (-> 409).
        return repository.save(new ShortUrl(code, redirectUrl, expiryAt));
    }

    /**
     * Resolves a code to its target and counts the click.
     * Expired links are soft-deleted on access and reported as gone.
     */
    @Transactional
    public Optional<String> resolve(String shortCode) {
        Optional<ShortUrl> found = repository.findByShortCodeAndDeletedFalse(shortCode);
        if (found.isEmpty()) {
            return Optional.empty();
        }
        ShortUrl url = found.get();
        if (url.isExpired(Instant.now())) {
            repository.softDelete(url.getId());
            return Optional.empty();
        }
        repository.incrementClicks(url.getId());
        return Optional.of(url.getRedirectUrl());
    }

    private String uniqueGeneratedCode() {
        for (int i = 0; i < MAX_GENERATION_ATTEMPTS; i++) {
            String code = generator.generate();
            if (!repository.existsByShortCode(code)) {
                return code;
            }
        }
        throw new IllegalStateException("Could not generate a unique short code");
    }
}
