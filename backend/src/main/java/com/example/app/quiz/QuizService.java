package com.example.app.quiz;

import com.example.app.auth.CurrentUser;
import com.example.app.user.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class QuizService {

    private final QuizRepository quizzes;
    private final UserRepository users;

    public QuizService(QuizRepository quizzes, UserRepository users) {
        this.quizzes = quizzes;
        this.users = users;
    }

    /** Sprema novi kviz povezan s prijavljenim organizatorom, sa statusom "Otvoren za prijave". */
    @Transactional
    public QuizResponse create(CreateQuizRequest request, CurrentUser organizer) {
        String description = request.description() == null || request.description().isBlank()
                ? null
                : request.description().trim();

        Quiz quiz = new Quiz(
                users.getReferenceById(organizer.id()),
                request.name().trim(),
                description,
                request.startsAt(),
                request.location().trim(),
                request.maxTeams());
        return QuizResponse.from(quizzes.save(quiz));
    }

    /** Kvizovi koje je kreirao ovaj organizator. */
    @Transactional(readOnly = true)
    public List<QuizResponse> mine(CurrentUser organizer) {
        return quizzes.findByOrganizerIdOrderByStartsAtAsc(organizer.id()).stream()
                .map(QuizResponse::from)
                .toList();
    }
}
