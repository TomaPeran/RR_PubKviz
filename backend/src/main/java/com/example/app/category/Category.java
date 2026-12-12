package com.example.app.category;

import jakarta.persistence.*;

/** Kategorija pitanja (npr. "Povijest"). Zajednička je svim organizatorima. */
@Entity
@Table(name = "category")
public class Category {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private String name;

    protected Category() {}

    public Category(String name) {
        this.name = name;
    }

    void rename(String name) { this.name = name; }

    public Long getId() { return id; }
    public String getName() { return name; }
}
