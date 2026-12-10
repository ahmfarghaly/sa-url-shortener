package dev.ams.sa.miniurl.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import dev.ams.sa.miniurl.entity.ShortUrl;

import java.util.Optional;

public interface ShortUrlRepository extends JpaRepository<ShortUrl, Long> {

    Optional<ShortUrl> findByShortCodeAndDeletedFalse(String shortCode);

    boolean existsByShortCode(String shortCode);

    /** Atomic increment in the DB, avoids lost updates under concurrent GETs. */
    @Modifying
    @Query("update ShortUrl s set s.clicks = s.clicks + 1 where s.id = :id")
    int incrementClicks(@Param("id") Long id);

    @Modifying
    @Query("update ShortUrl s set s.deleted = true where s.id = :id")
    int softDelete(@Param("id") Long id);
}
