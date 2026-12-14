package com.example.app.team;

import com.example.app.quiz.Quiz;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface TeamRegistrationRepository extends JpaRepository<TeamRegistration, Long> {

    /** Prijava tima na kviz u bilo kojem statusu (par tim–kviz je jedinstven u bazi). */
    Optional<TeamRegistration> findByTeamIdAndQuizId(Long teamId, Long quizId);

    /** Id-jevi timova koje korisnik vodi, a aktivno su prijavljeni na kviz. */
    @Query("select r.team.id from TeamRegistration r where r.quiz.id = :quizId and r.team.leader.id = :userId "
            + "and r.status = '" + TeamRegistration.ACTIVE + "'")
    List<Long> findTeamIdsLedByUserForQuiz(@Param("quizId") Long quizId, @Param("userId") Long userId);

    /** Prijave na kviz u danom statusu, zajedno s timom, po nazivu tima. */
    @EntityGraph(attributePaths = "team")
    List<TeamRegistration> findByQuizIdAndStatusOrderByTeamNameAsc(Long quizId, String status);

    /** Prijave na kviz u danom statusu, redom prijave, s timom, voditeljem i članovima (za broj članova). */
    @EntityGraph(attributePaths = {"team", "team.leader", "team.members"})
    List<TeamRegistration> findByQuizIdAndStatusOrderByRegisteredAtAsc(Long quizId, String status);

    /**
     * Aktivne prijave na završene kvizove za timove u kojima je korisnik član (i one koje vodi), najnoviji kviz prvi.
     * Filtar po članu je u podupitu, kao u TeamRepository.findByMember.
     */
    @Query("select r from TeamRegistration r join fetch r.quiz q join fetch r.team t "
            + "where r.status = '" + TeamRegistration.ACTIVE + "' and q.status = '" + Quiz.FINISHED + "' "
            + "and t.id in (select t2.id from Team t2 join t2.members m where m.id = :userId) "
            + "order by q.startsAt desc, lower(t.name)")
    List<TeamRegistration> findFinishedForMember(@Param("userId") Long userId);

    @EntityGraph(attributePaths = "team")
    Optional<TeamRegistration> findByIdAndQuizIdAndStatus(Long id, Long quizId, String status);
}
