package dev.ams.sa.miniurl.redirect;

import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Profile;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;

import java.util.Map;

/** eval profile: no redirect, just log it and return 200 so load tests never hit the target sites. */
@Slf4j
@Component
@Profile("eval")
public class LoggingRedirectHandler implements RedirectHandler {

    @Override
    public ResponseEntity<?> handle(String shortCode, String target) {
        log.info("[eval] redirect {} -> {}", shortCode, target);
        return ResponseEntity.ok(Map.of("shortCode", shortCode, "redirectUrl", target));
    }
}
