package com.example.app.rolerequest;

import com.example.app.user.User;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.time.OffsetDateTime;

/** Zahtjev sudionika za ulogu Organizator; odobrava ga ili odbija administrator. */
@Entity
@Table(name = "role_request")
public class RoleRequest {

    public static final String PENDING = "pending";
    public static final String APPROVED = "approved";
    public static final String REJECTED = "rejected";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(nullable = false)
    private String status = PENDING;

    @Column(name = "requested_at", nullable = false)
    private OffsetDateTime requestedAt;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "processed_by_admin_id")
    private User processedBy;

    @Column(name = "processed_at")
    private OffsetDateTime processedAt;

    protected RoleRequest() {}

    public RoleRequest(User user, OffsetDateTime requestedAt) {
        this.user = user;
        this.requestedAt = requestedAt;
    }

    public boolean isPending() { return PENDING.equals(status); }

    /** Odluka administratora; status je {@link #APPROVED} ili {@link #REJECTED}. */
    public void decide(String status, User admin, OffsetDateTime at) {
        this.status = status;
        this.processedBy = admin;
        this.processedAt = at;
    }

    public Long getId() { return id; }
    public User getUser() { return user; }
    public String getStatus() { return status; }
    public OffsetDateTime getRequestedAt() { return requestedAt; }
    public User getProcessedBy() { return processedBy; }
    public OffsetDateTime getProcessedAt() { return processedAt; }
}
