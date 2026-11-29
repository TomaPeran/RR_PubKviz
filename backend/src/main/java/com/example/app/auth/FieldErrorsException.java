package com.example.app.auth;

import org.springframework.http.HttpStatus;

import java.util.Map;

/** Greška vezana uz konkretna polja forme, npr. {"email": "E-mail je već registriran"}. */
public class FieldErrorsException extends RuntimeException {

    private final HttpStatus status;
    private final Map<String, String> errors;

    public FieldErrorsException(HttpStatus status, Map<String, String> errors) {
        super(errors.toString());
        this.status = status;
        this.errors = Map.copyOf(errors);
    }

    public HttpStatus getStatus() { return status; }
    public Map<String, String> getErrors() { return errors; }
}
