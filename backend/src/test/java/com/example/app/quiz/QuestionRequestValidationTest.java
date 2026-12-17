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
        assertTrue(invalidFields(new QuestionRequest("Glavni grad Hrvatske?", FOUR, 0, 1L)).isEmpty());
    }

    @Test
    void textAndCorrectAnswerAreRequired() {
        assertEquals(Set.of("text", "correctAnswer"), invalidFields(new QuestionRequest(" ", FOUR, null, 1L)));
    }

    @Test
    void exactlyFourAnswersAreRequired() {
        assertEquals(Set.of("answers"), invalidFields(new QuestionRequest("P?", FOUR.subList(0, 3), 0, 1L)));
        assertEquals(Set.of("answers"), invalidFields(new QuestionRequest(
                "P?", List.of("a", "b", "c", "d", "e"), 0, 1L)));
        assertEquals(Set.of("answers"), invalidFields(new QuestionRequest("P?", null, 0, 1L)));
    }

    @Test
    void everyAnswerMustHaveText() {
        assertEquals(Set.of("answers[2].<list element>"),
                invalidFields(new QuestionRequest("P?", List.of("a", "b", " ", "d"), 0, 1L)));
    }

    @Test
    void correctAnswerMustPointToOneOfTheFour() {
        assertEquals(Set.of("correctAnswer"), invalidFields(new QuestionRequest("P?", FOUR, -1, 1L)));
        assertEquals(Set.of("correctAnswer"), invalidFields(new QuestionRequest("P?", FOUR, 4, 1L)));
    }

    @Test
    void textQuestionNeedsOnlyCorrectAnswer() {
        assertTrue(invalidFields(QuestionRequest.text("Grad na Dravi?", "Osijek", 1L)).isEmpty());
        assertEquals(Set.of("textAnswer"), invalidFields(QuestionRequest.text("P?", " ", 1L)));
        assertEquals(Set.of("textAnswer"), invalidFields(QuestionRequest.text("P?", null, 1L)));
        assertEquals(Set.of("textAnswer"), invalidFields(QuestionRequest.text("P?", "?!", 1L)));
        assertEquals(Set.of("textAnswer"), invalidFields(QuestionRequest.text("P?", "a".repeat(101), 1L)));
    }

    @Test
    void unknownTypeIsRejected() {
        assertEquals(Set.of("type"),
                invalidFields(new QuestionRequest("P?", FOUR, 0, 1L, "essay", null, null)));
    }

    @Test
    void explicitChoiceTypeKeepsChoiceRules() {
        assertTrue(invalidFields(new QuestionRequest("P?", FOUR, 0, 1L, Question.CHOICE, null, null)).isEmpty());
        assertEquals(Set.of("answers", "correctAnswer"),
                invalidFields(new QuestionRequest("P?", null, null, 1L, Question.CHOICE, null, null)));
    }

    @Test
    void categoryIsRequired() {
        assertEquals(Set.of("categoryId"), invalidFields(new QuestionRequest("P?", FOUR, 0, null)));
    }

    @Test
    void difficultyIsOptionalButMustBeOneOfThree() {
        QuestionRequest choice = new QuestionRequest("P?", FOUR, 0, 1L);
        for (String d : new String[] {Question.ELEMENTARY, Question.HIGH_SCHOOL, Question.UNIVERSITY}) {
            assertTrue(invalidFields(choice.withDifficulty(d)).isEmpty(), d);
            assertTrue(invalidFields(QuestionRequest.text("P?", "Osijek", 1L).withDifficulty(d)).isEmpty(), d);
        }
        assertEquals(Set.of("difficulty"), invalidFields(choice.withDifficulty("phd")));
        assertEquals(Set.of("difficulty", "textAnswer"),
                invalidFields(QuestionRequest.text("P?", " ", 1L).withDifficulty("")));
    }
}
