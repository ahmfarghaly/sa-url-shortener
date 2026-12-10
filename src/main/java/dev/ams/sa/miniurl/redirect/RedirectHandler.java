package dev.ams.sa.miniurl.redirect;

import org.springframework.http.ResponseEntity;

/** Strategy for answering a resolved GET: real redirect (default) or log-only (eval profile). */
public interface RedirectHandler {
    ResponseEntity<?> handle(String shortCode, String target);
}
