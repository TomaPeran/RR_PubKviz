package com.example.app.quiz;

import com.example.app.user.User;
import jakarta.persistence.*;

import java.time.Duration;
import java.time.OffsetDateTime;

@Entity
@Table(name = "quiz")
public class Quiz {

    /** Statusi iz CHECK ograničenja (V2, "closed" dodan u V8). */
    public static final String OPEN = "open";              // Otvoren za prijave
    public static final String IN_PROGRESS = "in_progress"; // U tijeku
    public static final String FINISHED = "finished";      // Završen
    public static final String CANCELLED = "cancelled";    // Otkazan
    public static final String CLOSED = "closed";          // Zatvoren: nije pokrenut u roku

    /** Koliko nakon zakazanog početka organizator još smije pokrenuti kviz. */
    public static final Duration START_GRACE = Duration.ofMinutes(30);

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "organizer_id", nullable = false)
    private User organizer;

    @Column(nullable = false)
    private String name;

    private String description;

    @Column(name = "starts_at", nullable = false)
    private OffsetDateTime startsAt;

    @Column(nullable = false)
    private String location;

    @Column(name = "max_teams", nullable = false)
    private Long maxTeams;

    @Column(nullable = false)
    private String status = OPEN;

    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt = OffsetDateTime.now();

    /** Kod za pridruživanje timova (QR kod), jedinstven; null dok ga organizator ne zatraži. */
    @Column(name = "join_code")
    private String joinCode;

    /** Redni broj pitanja koje je trenutno na prezentaciji; null prije prvog pitanja. */
    @Column(name = "current_position")
    private Long currentPosition;

    @Column(name = "answer_revealed", nullable = false)
    private boolean answerRevealed;

    protected Quiz() {}

    public Quiz(User organizer, String name, String description, OffsetDateTime startsAt,
                String location, long maxTeams) {
        this.organizer = organizer;
        this.name = name;
        this.description = description;
        this.startsAt = startsAt;
        this.location = location;
        this.maxTeams = maxTeams;
    }

    public Long getId() { return id; }
    public User getOrganizer() { return organizer; }
    public String getName() { return name; }
    public String getDescription() { return description; }
    public OffsetDateTime getStartsAt() { return startsAt; }
    public String getLocation() { return location; }
    public Long getMaxTeams() { return maxTeams; }
    public String getStatus() { return status; }
    public OffsetDateTime getCreatedAt() { return createdAt; }
    public String getJoinCode() { return joinCode; }
    public Long getCurrentPosition() { return currentPosition; }
    public boolean isAnswerRevealed() { return answerRevealed; }

    /** Dodjeljuje kod za pridruživanje (QR kod). Pravila su u LiveService. */
    public void assignJoinCode(String code) { this.joinCode = code; }

    /** Prezentacija: koje je pitanje na ekranu i je li točan odgovor otkriven. Pravila su u LiveService. */
    public void showQuestion(long position, boolean revealed) {
        this.currentPosition = position;
        this.answerRevealed = revealed;
    }

    /** Smiju li se timovi pridružiti QR kodom: otvoren kviz koji organizator još može pokrenuti. */
    public boolean isJoinable() { return isStartable(); }

    /**
     * Smiju li se kviz i njegova pitanja još mijenjati: samo dok je otvoren za prijave i nije počeo.
     * Kviz kojem je vrijeme početka prošlo ne smije se mijenjati, čak i ako ga organizator još nije pokrenuo.
     * Pokretanjem (status "in_progress") ovo postaje false, pa se zatvaraju i prijave timova.
     */
    public boolean isChangeable() {
        return OPEN.equals(status) && startsAt.isAfter(OffsetDateTime.now());
    }

    /** Smije li se kviz pokrenuti: otvoren je, a od zakazanog početka nije prošlo više od START_GRACE. */
    public boolean isStartable() {
        return OPEN.equals(status) && !OffsetDateTime.now().isAfter(startsAt.plus(START_GRACE));
    }

    /** Pokreće kviz (status "in_progress"). Pravila tko i kada smije pokrenuti su u QuizService. */
    public void start() { this.status = IN_PROGRESS; }

    /** Završava kviz (status "finished"); bodovi se nakon toga više ne mijenjaju. Pravila su u QuizService. */
    public void finish() { this.status = FINISHED; }

    /** Mijenja podatke kviza. Pravila tko i kada smije uređivati su u QuizService. */
    public void update(String name, String description, OffsetDateTime startsAt, String location, long maxTeams) {
        this.name = name;
        this.description = description;
        this.startsAt = startsAt;
        this.location = location;
        this.maxTeams = maxTeams;
    }

    /** Otkazuje kviz (status "cancelled"). Pravila tko i kada smije otkazati su u QuizService. */
    public void cancel() { this.status = CANCELLED; }
}
