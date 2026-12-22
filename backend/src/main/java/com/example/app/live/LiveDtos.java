package com.example.app.live;

import com.fasterxml.jackson.annotation.JsonInclude;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.OffsetDateTime;
import java.util.List;

/** Zahtjevi i odgovori za igranje s mobitela (QR kod, pridruživanje, odgovori, prezentacija). */
public final class LiveDtos {

    private LiveDtos() {}

    /** Organizator: kod za QR i koliko je timova prijavljeno. */
    public record JoinCodeResponse(Long quizId, String quizName, String code, String status, boolean joinable,
                                   long registeredTeams, long maxTeams) {}

    /** Stranica za pridruživanje (javna): o kojem je kvizu riječ i može li se pridružiti. */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record JoinInfoResponse(Long quizId, String quizName, OffsetDateTime startsAt, String location,
                                   boolean joinable, String reason, long freeSpots,
                                   /** Naziv tima ako je ovaj preglednik već pridružen kvizu. */ String joinedTeam) {}

    public record JoinRequest(
            @NotBlank(message = "Upiši naziv tima")
            @Size(max = 100, message = "Naziv tima može imati najviše 100 znakova")
            String teamName
    ) {}

    public record JoinResponse(Long quizId, String quizName, String teamName) {}

    /** Odgovor s mobitela: {@code choice} (0–3) za ponuđene odgovore ili {@code text} za upis. */
    public record AnswerRequest(
            @NotNull(message = "Pitanje je obavezno") Long questionId,
            Integer choice,
            @Size(max = 100, message = "Odgovor može imati najviše 100 znakova") String text
    ) {}

    /**
     * Što mobitel prikazuje: trenutno pitanje i odgovor tima. Točan odgovor ({@code correctAnswer} /
     * {@code textAnswer}) i je li tim pogodio ({@code myCorrect}) šalju se tek kad organizator otkrije odgovor.
     */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record LiveStateResponse(Long quizId, String quizName, String status, String teamName,
                                    int totalQuestions, Current current) {

        @JsonInclude(JsonInclude.Include.NON_NULL)
        public record Current(Long id, Long position, String text, String type, String categoryName,
                              List<String> answers, String answerMask, boolean revealed,
                              Integer myChoice, String myText, Boolean myCorrect,
                              Integer correctAnswer, String textAnswer) {}
    }

    /** Organizator (prezentacija): koje je pitanje na ekranu i je li odgovor otkriven. */
    public record PresentRequest(
            @NotNull(message = "Pitanje je obavezno") @Min(value = 1, message = "Pitanje ne postoji") Long position,
            boolean revealed
    ) {}

    /** Organizator: koliko je timova odgovorilo na trenutno pitanje. */
    public record LiveStatsResponse(Long position, boolean revealed, long answered, long teams) {}
}
