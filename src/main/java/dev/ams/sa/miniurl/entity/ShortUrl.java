package dev.ams.sa.miniurl.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

@Entity
@Table(name = "short_url", indexes = @Index(name = "ux_short_url_short_code", columnList = "short_code", unique = true))
@Getter
@Setter
@NoArgsConstructor
public class ShortUrl {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "short_code", nullable = false, length = 32)
    private String shortCode;

    @Column(name = "redirect_url", nullable = false, length = 8000)
    private String redirectUrl;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "expiry_at", nullable = false)
    private Instant expiryAt;

    @Column(nullable = false)
    private long clicks;

    @Column(nullable = false)
    private boolean deleted;

    public ShortUrl(String shortCode, String redirectUrl, Instant expiryAt) {
        this.shortCode = shortCode;
        this.redirectUrl = redirectUrl;
        this.expiryAt = expiryAt;
        this.createdAt = Instant.now();
    }

    public boolean isExpired(Instant now) {
        return !expiryAt.isAfter(now);
    }
}
