package dev.ams.sa.miniurl.service;

public class AliasTakenException extends RuntimeException {
    public AliasTakenException(String alias) {
        super("Alias already in use: " + alias);
    }
}
