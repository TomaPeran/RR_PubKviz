package com.example.app.quiz;

import com.example.app.auth.FieldErrorsException;
import com.example.app.user.Role;
import com.example.app.user.User;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class AdminQuizServiceTest {

    private final QuizRepository quizzes = mock(QuizRepository.class);
    private final AdminQuizService service = new AdminQuizService(quizzes);
    private final User organizer = new User("Ana Org", "ana", "ana@example.com", "hash", new Role(Role.ORGANIZER));

    private Quiz quiz(String name) {
        return new Quiz(organizer, name, null, OffsetDateTime.parse("2026-12-20T20:00:00+01:00"), "Pub", 8L);
    }

    @Test
    void withoutFilterListsAllQuizzesWithOrganizerDateAndStatus() {
        Quiz running = quiz("Božićni kviz");
        running.start();
        when(quizzes.findAllByOrderByStartsAtDescIdDesc()).thenReturn(List.of(running, quiz("Pub kviz")));

        List<AdminQuizResponse> result = service.all(null);

        assertEquals(List.of("Božićni kviz", "Pub kviz"), result.stream().map(AdminQuizResponse::name).toList());
        assertEquals("Ana Org", result.get(0).organizerName());
        assertEquals(OffsetDateTime.parse("2026-12-20T20:00:00+01:00"), result.get(0).startsAt());
        assertEquals(Quiz.IN_PROGRESS, result.get(0).status());
        assertEquals(Quiz.OPEN, result.get(1).status());
        verify(quizzes, never()).findByStatusOrderByStartsAtDescIdDesc(any());
    }

    @Test
    void filtersByEachStatus() {
        for (String status : List.of(Quiz.OPEN, Quiz.IN_PROGRESS, Quiz.FINISHED, Quiz.CANCELLED)) {
            service.all(status);
            verify(quizzes).findByStatusOrderByStartsAtDescIdDesc(status);
        }
    }

    @Test
    void blankFilterMeansAll() {
        service.all(" ");

        verify(quizzes).findAllByOrderByStartsAtDescIdDesc();
    }

    @Test
    void unknownStatusIsRejected() {
        FieldErrorsException e = assertThrows(FieldErrorsException.class, () -> service.all("deleted"));

        assertEquals(HttpStatus.BAD_REQUEST, e.getStatus());
        assertEquals(Map.of("status", AdminQuizService.UNKNOWN_STATUS), e.getErrors());
        verifyNoInteractions(quizzes);
    }
}
