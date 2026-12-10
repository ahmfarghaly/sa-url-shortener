package dev.ams.sa.miniurl.redirect;

import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;

import java.net.URI;

@Component
@Profile("!eval")
public class HttpRedirectHandler implements RedirectHandler {

    @Override
    public ResponseEntity<?> handle(String shortCode, String target) {
        return ResponseEntity.status(HttpStatus.FOUND).location(URI.create(target)).build();
    }
}
