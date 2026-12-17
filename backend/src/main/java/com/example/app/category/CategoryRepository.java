package com.example.app.category;

import com.example.app.quiz.Question;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface CategoryRepository extends JpaRepository<Category, Long> {

    /** Sve kategorije po nazivu. */
    @Query("select c from Category c order by lower(c.name)")
    List<Category> findAllByName();

    /** Usporedba kao u indeksu uq_category_name_lower (V7), da provjera i baza jednako odlučuju. */
    @Query("select count(c) > 0 from Category c where lower(c.name) = lower(:name)")
    boolean existsByNameIgnoreCase(@Param("name") String name);

    /** Isto, ali bez kategorije koja se upravo preimenuje. */
    @Query("select count(c) > 0 from Category c where lower(c.name) = lower(:name) and c.id <> :id")
    boolean existsByNameIgnoreCaseAndIdNot(@Param("name") String name, @Param("id") Long id);

    /** Broj pitanja po kategoriji: redovi [categoryId, broj]. */
    @Query("select q.category.id, count(q) from Question q group by q.category.id")
    List<Object[]> countQuestionsPerCategory();

    @Query("select count(q) from Question q where q.category.id = :id")
    long countQuestions(@Param("id") Long id);

    /**
     * Sva pitanja kategorije (iz svih kvizova) s ponuđenim odgovorima, po tekstu pitanja. Bez "distinct":
     * Hibernate 6 sam uklanja ponovljena pitanja iz join fetch, a PostgreSQL uz distinct ne dopušta lower() u order by.
     */
    @Query("select q from Question q left join fetch q.options where q.category.id = :id "
            + "order by lower(q.text), q.id")
    List<Question> findQuestions(@Param("id") Long id);
}
