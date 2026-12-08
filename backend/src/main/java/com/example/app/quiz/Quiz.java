package com.example.app.quiz;

import com.example.app.user.User;
import jakarta.persistence.*;

import java.time.OffsetDateTime;

@Entity
@Table(name = "quiz")
public class Quiz {

    /** Statusi iz CHECK ograničenja u V2 migraciji. */
    public static final String OPEN = "open";              // Otvoren za prijave
    public static final String IN_PROGRESS = "in_progress"; // U tijeku
    public static final String FINISHED = "finished";      // Završen
    public static final String CANCELLED = "cancelled";    // Otkazan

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

    /**
     * Smiju li se kviz i njegova pitanja još mijenjati: samo dok je otvoren za prijave i nije počeo.
     * Kviz kojem je vrijeme početka prošlo ne smije se mijenjati, čak i ako ga zakazani posao
     * (QuizService.finishStartedQuizzes) još nije označio kao završenog.
     */
    public boolean isChangeable() {
        return OPEN.equals(status) && startsAt.isAfter(OffsetDateTime.now());
    }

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
