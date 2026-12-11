package com.example.app.team;

import com.example.app.user.User;
import jakarta.persistence.*;

import java.time.OffsetDateTime;
import java.util.LinkedHashSet;
import java.util.Set;

@Entity
@Table(name = "team")
public class Team {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String name;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "leader_id", nullable = false)
    private User leader;

    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt = OffsetDateTime.now();

    /** Članovi tima, uključujući voditelja (tablica team_member). */
    @ManyToMany
    @JoinTable(name = "team_member",
            joinColumns = @JoinColumn(name = "team_id"),
            inverseJoinColumns = @JoinColumn(name = "user_id"))
    private Set<User> members = new LinkedHashSet<>();

    protected Team() {}

    /** Novi tim; korisnik koji ga kreira postaje voditelj i prvi član. */
    public Team(String name, User leader) {
        this.name = name;
        this.leader = leader;
        this.members.add(leader);
    }

    public boolean isLedBy(Long userId) {
        return leader.getId().equals(userId);
    }

    public boolean hasMember(Long userId) {
        return members.stream().anyMatch(m -> m.getId().equals(userId));
    }

    void addMember(User user) { members.add(user); }

    void removeMember(Long userId) { members.removeIf(m -> m.getId().equals(userId)); }

    public Long getId() { return id; }
    public String getName() { return name; }
    public User getLeader() { return leader; }
    public OffsetDateTime getCreatedAt() { return createdAt; }
    public Set<User> getMembers() { return members; }
}
