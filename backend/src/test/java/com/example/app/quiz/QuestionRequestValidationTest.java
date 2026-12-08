package com.example.app.quiz;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;

class QuestionRequestValidationTest {

    private final Validator validator = Validation.buildDefaultValidatorFactory().getValidator();
    private static final List<String> FOUR = List.of("Zagreb", "Split", "Rijeka", "Osijek");

    private Set<String> invalidFields(QuestionRequest r) {
        return validator.validate(r).stream()
                .map(ConstraintViolation::getPropertyPath)
                .map(Object::toString)
                .collect(Collectors.toSet());
    }

    @Test
    void validRequestIsAccepted() {
        assertTrue(invalidFields(new QuestionRequest("Glavni grad Hrvatske?", FOUR, 0)).isEmpty());
    }

    @Test
    void textAndCorrectAnswerAreRequired() {
        assertEquals(Set.of("text", "correctAnswer"), invalidFields(new QuestionRequest(" ", FOUR, null)));
    }

    @Test
    void exactlyFourAnswersAreRequired() {
        assertEquals(Set.of("answers"), invalidFields(new QuestionRequest("P?", FOUR.subList(0, 3), 0)));
        assertEquals(Set.of("answers"), invalidFields(new QuestionRequest(
                "P?", List.of("a", "b", "c", "d", "e"), 0)));
        assertEquals(Set.of("answers"), invalidFields(new QuestionRequest("P?", null, 0)));
    }

    @Test
    void everyAnswerMustHaveText() {
        assertEquals(Set.of("answers[2].<list element>"),
                invalidFields(new QuestionRequest("P?", List.of("a", "b", " ", "d"), 0)));
    }

    @Test
    void correctAnswerMustPointToOneOfTheFour() {
        assertEquals(Set.of("correctAnswer"), invalidFields(new QuestionRequest("P?", FOUR, -1)));
        assertEquals(Set.of("correctAnswer"), invalidFields(new QuestionRequest("P?", FOUR, 4)));
    }
}
