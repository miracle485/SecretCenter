package com.secretcenter.exception;

public class DuplicateSecretException extends RuntimeException {

    public DuplicateSecretException(String name) {
        super("Secret with name '%s' already exists".formatted(name));
    }
}
