package com.example.app.quiz;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.Test;

import java.time.OffsetDateTime;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;

class CreateQuizRequestValidationTest {

    private final Validator validator = Validation.buildDefaultValidatorFactory().getValidator();
    private static final OffsetDateTime NEXT_WEEK = OffsetDateTime.now().plusDays(7);

    private Set<String> invalidFields(CreateQuizRequest r) {
        return validator.validate(r).stream()
                .map(ConstraintViolation::getPropertyPath)
                .map(Object::toString)
                .collect(Collectors.toSet());
    }

    @Test
    void validRequestIsAccepted() {
        assertTrue(invalidFields(new CreateQuizRequest(
                "Božićni kviz", "Opća kultura", NEXT_WEEK, "Pub Cedar", 12L)).isEmpty());
    }

    @Test
    void descriptionIsOptional() {
        assertTrue(invalidFields(new CreateQuizRequest("Kviz", null, NEXT_WEEK, "Pub", 5L)).isEmpty());
        assertTrue(invalidFields(new CreateQuizRequest("Kviz", "", NEXT_WEEK, "Pub", 5L)).isEmpty());
    }

    @Test
    void allOtherFieldsAreRequired() {
        assertEquals(Set.of("name", "startsAt", "location", "maxTeams"),
                invalidFields(new CreateQuizRequest(" ", null, null, "", null)));
    }

    @Test
    void dateInThePastIsRejected() {
        assertEquals(Set.of("startsAt"), invalidFields(new CreateQuizRequest(
                "Kviz", null, OffsetDateTime.now().minusHours(1), "Pub", 5L)));
    }

    @Test
    void maxTeamsMustBePositive() {
        assertEquals(Set.of("maxTeams"), invalidFields(new CreateQuizRequest("Kviz", null, NEXT_WEEK, "Pub", 0L)));
        assertEquals(Set.of("maxTeams"), invalidFields(new CreateQuizRequest("Kviz", null, NEXT_WEEK, "Pub", -3L)));
    }
}
