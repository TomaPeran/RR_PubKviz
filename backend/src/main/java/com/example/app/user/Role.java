package com.example.app.user;

import jakarta.persistence.*;

@Entity
@Table(name = "role")
public class Role {

    public static final String ADMINISTRATOR = "Administrator";
    public static final String ORGANIZER = "Organizer";
    public static final String PARTICIPANT = "Participant";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private String name;

    protected Role() {}

    public Role(String name) {
        this.name = name;
    }

    public Long getId() { return id; }
    public String getName() { return name; }
}
