package com.example.gameflix.repository;

import com.example.gameflix.model.Genre;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/**
 * Spring Data access to catalog categories. Sorted reads populate the genre picker, and
 * case-insensitive name queries support duplicate checks during creation.
 */
@Repository
public interface GenreRepository extends JpaRepository<Genre, Integer> {

    /** Returns the complete picker list ordered by display name. */
    List<Genre> findAllByOrderByGenreNameAsc();

    /** Finds a genre by its display name independently of capitalization. */
    Optional<Genre> findByGenreNameIgnoreCase(String genreName);

    /** Checks for a conflicting genre name before the service attempts an insert. */
    boolean existsByGenreNameIgnoreCase(String genreName);
}