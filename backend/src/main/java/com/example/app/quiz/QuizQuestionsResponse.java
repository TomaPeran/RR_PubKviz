package com.example.app.quiz;

import java.util.List;

/** Kviz i njegova pitanja, za stranicu na kojoj organizator dodaje pitanja. */
public record QuizQuestionsResponse(QuizResponse quiz, List<QuestionResponse> questions) {}
