package com.example.app.team;

import com.example.app.quiz.AvailableQuizResponse;

/** Potvrda prijave: prijavljeni tim i kviz s novim brojem slobodnih mjesta. */
public record TeamRegistrationResponse(Long teamId, String teamName, AvailableQuizResponse quiz) {

    /** Tim koji korisnik vodi i je li već prijavljen na kviz (za odabir tima na stranici kviza). */
    public record LedTeam(Long id, String name, boolean registered) {}
}
