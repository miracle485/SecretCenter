package com.secretcenter.exception;

public class SecretResolutionException extends RuntimeException {

    public SecretResolutionException() {
        super("Credential resolution failed");
    }
}
