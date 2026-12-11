package com.example.app.quiz;

import com.example.app.auth.FieldErrorsException;
import com.example.app.user.User;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class AvailableQuizServiceTest {

    private QuizRepository quizzes;
    private AvailableQuizService service;
    private User organizer;

    @BeforeEach
    void setUp() {
        quizzes = mock(QuizRepository.class);
        organizer = mock(User.class);
        when(organizer.getName()).thenReturn("Organizer Test");
        service = new AvailableQuizService(quizzes);
    }

    private Quiz quiz(long id, long maxTeams) {
        Quiz q = spy(new Quiz(organizer, "Kviz " + id, "Opis", OffsetDateTime.now().plusDays(id), "Pub", maxTeams));
        doReturn(id).when(q).getId();
        return q;
    }

    @Test
    void listAsksOnlyForUpcomingOpenQuizzes() {
        when(quizzes.findByStatusAndStartsAtAfterOrderByStartsAtAsc(eq(Quiz.OPEN), any())).thenReturn(List.of());

        assertEquals(List.of(), service.list());

        verify(quizzes).findByStatusAndStartsAtAfterOrderByStartsAtAsc(eq(Quiz.OPEN),
                argThat(t -> !t.isAfter(OffsetDateTime.now()) && t.isAfter(OffsetDateTime.now().minusMinutes(1))));
        verify(quizzes, never()).countActiveRegistrations(any()); // prazan popis: bez upita "in ()"
    }

    @Test
    void freeSpotsAreMaxTeamsMinusActiveRegistrations() {
        Quiz first = quiz(1, 10);
        Quiz second = quiz(2, 4);
        Quiz third = quiz(3, 6);
        when(quizzes.findByStatusAndStartsAtAfterOrderByStartsAtAsc(eq(Quiz.OPEN), any()))
                .thenReturn(List.of(first, second, third));
        when(quizzes.countActiveRegistrations(List.of(1L, 2L, 3L)))
                .thenReturn(List.<Object[]>of(new Object[]{1L, 3L}, new Object[]{2L, 4L}));

        List<AvailableQuizResponse> list = service.list();

        assertEquals(List.of(1L, 2L, 3L), list.stream().map(AvailableQuizResponse::id).toList());
        assertEquals(List.of(7L, 0L, 6L), list.stream().map(AvailableQuizResponse::freeSpots).toList());
        assertEquals(List.of(false, true, false), list.stream().map(AvailableQuizResponse::full).toList());
        assertEquals("Organizer Test", list.get(0).organizerName());
    }

    @Test
    void freeSpotsNeverGoBelowZero() {
        Quiz quiz = quiz(1, 2);
        when(quizzes.findWithOrganizerById(1L)).thenReturn(Optional.of(quiz));
        when(quizzes.countActiveRegistrations(List.of(1L))).thenReturn(List.<Object[]>of(new Object[]{1L, 5L}));

        AvailableQuizResponse details = service.details(1L);

        assertEquals(0, details.freeSpots());
        assertTrue(details.full());
    }

    @Test
    void detailsShowDescriptionAndStatus() {
        Quiz quiz = quiz(1, 8);
        when(quizzes.findWithOrganizerById(1L)).thenReturn(Optional.of(quiz));
        when(quizzes.countActiveRegistrations(List.of(1L))).thenReturn(List.of());

        AvailableQuizResponse details = service.details(1L);

        assertEquals("Opis", details.description());
        assertEquals(Quiz.OPEN, details.status());
        assertEquals(8, details.freeSpots());
    }

    @Test
    void unknownQuizIsNotFound() {
        when(quizzes.findWithOrganizerById(99L)).thenReturn(Optional.empty());

        FieldErrorsException e = assertThrows(FieldErrorsException.class, () -> service.details(99L));

        assertEquals(HttpStatus.NOT_FOUND, e.getStatus());
    }
}
