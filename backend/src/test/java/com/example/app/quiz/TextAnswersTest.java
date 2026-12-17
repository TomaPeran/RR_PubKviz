package com.example.app.quiz;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class TextAnswersTest {

    @Test
    void sameAnswerMatches() {
        assertTrue(TextAnswers.matches("Zagreb", "Zagreb"));
    }

    @Test
    void caseAndSpacesAreIgnored() {
        assertTrue(TextAnswers.matches("  zAGREB ", "Zagreb"));
        assertTrue(TextAnswers.matches("novi   sad", "Novi Sad"));
    }

    @Test
    void croatianLettersMatchWithoutDiacritics() {
        assertTrue(TextAnswers.matches("cakovec", "Čakovec"));
        assertTrue(TextAnswers.matches("Dakovo", "Đakovo"));
        assertTrue(TextAnswers.matches("Đakovo", "dakovo"));
        assertTrue(TextAnswers.matches("Šibenik", "šibenik"));
    }

    @Test
    void differentAnswerDoesNotMatch() {
        assertFalse(TextAnswers.matches("Split", "Zagreb"));
        assertFalse(TextAnswers.matches("Zagre", "Zagreb"));
        assertFalse(TextAnswers.matches("NoviSad", "Novi Sad"));
        assertFalse(TextAnswers.matches(null, "Zagreb"));
    }

    @Test
    void maskHasOneDashPerLetterAndKeepsWordBreaks() {
        assertEquals("______", TextAnswers.mask("Zagreb"));
        assertEquals("____ ___", TextAnswers.mask("Novi Sad"));
        assertEquals("_______", TextAnswers.mask("Čakovec "), "hrvatska slova su jedno slovo, rubni razmaci se miču");
        assertEquals("______-_______", TextAnswers.mask("Austro-Ugarska"));
        assertEquals("____", TextAnswers.mask("1991"));
        assertEquals("___ ___", TextAnswers.mask("Big   Ben"));
    }

    @Test
    void answerMustHaveALetterOrDigit() {
        assertTrue(TextAnswers.hasLetterOrDigit("A"));
        assertFalse(TextAnswers.hasLetterOrDigit(" - "));
    }
}
