package dev.ams.sa.miniurl.web;

import com.fasterxml.jackson.annotation.JsonAlias;
import jakarta.validation.constraints.Future;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.OffsetDateTime;

public record ShortenRequest(
        @Pattern(regexp = "[A-Za-z0-9_-]{3,32}", message = "alias must be 3-32 chars of [A-Za-z0-9_-]")
        String alias,

        @NotBlank
        @Size(max = 8000)
        @Pattern(regexp = "(?i)^https?://.+", message = "redirectUrl must be an http(s) URL")
        @JsonAlias("redirect_url")
        String redirectUrl,

        @NotNull
        @Future
        @JsonAlias("expiry_at")
        OffsetDateTime expiryAt
) {
}
