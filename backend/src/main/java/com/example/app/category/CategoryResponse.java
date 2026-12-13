package com.example.app.category;

/** Kategorija i koliko pitanja (u svim kvizovima) je koristi. */
public record CategoryResponse(Long id, String name, long questionCount) {
    static CategoryResponse from(Category c, long questionCount) {
        return new CategoryResponse(c.getId(), c.getName(), questionCount);
    }
}
