package com.secretcenter.exception;

public class SecretNotFoundException extends RuntimeException {

    public SecretNotFoundException(String name) {
        super("Secret with name '%s' was not found".formatted(name));
    }
}
