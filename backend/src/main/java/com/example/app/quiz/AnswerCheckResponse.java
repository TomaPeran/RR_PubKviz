package com.example.app.quiz;

/** Rezultat provjere upisanog odgovora; točan odgovor se ne vraća. */
public record AnswerCheckResponse(boolean correct) {}
