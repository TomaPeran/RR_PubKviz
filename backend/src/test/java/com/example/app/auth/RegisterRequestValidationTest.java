package com.example.app.auth;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.Test;

import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;

class RegisterRequestValidationTest {

    private final Validator validator = Validation.buildDefaultValidatorFactory().getValidator();

    private Set<String> invalidFields(RegisterRequest r) {
        return validator.validate(r).stream()
                .map(ConstraintViolation::getPropertyPath)
                .map(Object::toString)
                .collect(Collectors.toSet());
    }

    @Test
    void validRequestIsAccepted() {
        assertTrue(invalidFields(new RegisterRequest(
                "Ana Anić", "ana", "ana@example.com", "lozinka123", "lozinka123")).isEmpty());
    }

    @Test
    void emptyRequiredFieldsAreRejected() {
        assertEquals(Set.of("name", "username", "email", "password", "confirmPassword"),
                invalidFields(new RegisterRequest(" ", "", "", "", "")));
    }

    @Test
    void badEmailFormatIsRejected() {
        assertEquals(Set.of("email"), invalidFields(new RegisterRequest(
                "Ana", "ana", "ana@example", "lozinka123", "lozinka123")));
        assertEquals(Set.of("email"), invalidFields(new RegisterRequest(
                "Ana", "ana", "ana.example.com", "lozinka123", "lozinka123")));
    }

    @Test
    void shortPasswordIsRejected() {
        assertEquals(Set.of("password"), invalidFields(new RegisterRequest(
                "Ana", "ana", "ana@example.com", "kratka", "kratka")));
    }

    @Test
    void usernameWithSpacesIsRejected() {
        assertEquals(Set.of("username"), invalidFields(new RegisterRequest(
                "Ana", "ana anic", "ana@example.com", "lozinka123", "lozinka123")));
    }
}
