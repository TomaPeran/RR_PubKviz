package com.example.app.quiz;

import com.example.app.auth.CurrentUser;
import com.example.app.user.Role;
import com.example.app.user.User;
import com.example.app.user.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.OffsetDateTime;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class QuizServiceTest {

    private static final CurrentUser ORGANIZER = new CurrentUser(2L, "Organizer Test", "organizer", "org@example.com", Role.ORGANIZER);
    private static final OffsetDateTime NEXT_WEEK = OffsetDateTime.now().plusDays(7);

    private QuizRepository quizzes;
    private UserRepository users;
    private User organizerEntity;
    private QuizService service;

    @BeforeEach
    void setUp() {
        quizzes = mock(QuizRepository.class);
        users = mock(UserRepository.class);
        organizerEntity = mock(User.class);
        when(organizerEntity.getId()).thenReturn(2L);
        when(users.getReferenceById(2L)).thenReturn(organizerEntity);
        when(quizzes.save(any(Quiz.class))).thenAnswer(inv -> inv.getArgument(0));
        service = new QuizService(quizzes, users);
    }

    private Quiz saved() {
        ArgumentCaptor<Quiz> captor = ArgumentCaptor.forClass(Quiz.class);
        verify(quizzes).save(captor.capture());
        return captor.getValue();
    }

    @Test
    void newQuizIsLinkedToOrganizerWhoCreatedIt() {
        QuizResponse response = service.create(
                new CreateQuizRequest("Božićni kviz", "Opća kultura", NEXT_WEEK, "Pub Cedar", 12L), ORGANIZER);

        assertSame(organizerEntity, saved().getOrganizer());
        assertEquals(2L, response.organizerId());
    }

    @Test
    void newQuizIsOpenForRegistrations() {
        QuizResponse response = service.create(
                new CreateQuizRequest("Kviz", null, NEXT_WEEK, "Pub", 8L), ORGANIZER);

        assertEquals(Quiz.OPEN, saved().getStatus());
        assertEquals("open", response.status());
    }

    @Test
    void textIsTrimmedAndBlankDescriptionStoredAsEmpty() {
        service.create(new CreateQuizRequest("  Kviz  ", "   ", NEXT_WEEK, "  Pub  ", 8L), ORGANIZER);

        Quiz quiz = saved();
        assertEquals("Kviz", quiz.getName());
        assertEquals("Pub", quiz.getLocation());
        assertNull(quiz.getDescription());
        assertEquals(8L, quiz.getMaxTeams());
        assertEquals(NEXT_WEEK, quiz.getStartsAt());
    }
}
