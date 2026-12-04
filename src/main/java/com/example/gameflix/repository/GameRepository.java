package com.example.gameflix.repository;

import com.example.gameflix.model.Game;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/**
 * Supports catalog filters built by GameService and game lookups for both catalog and admin
 * pages. The entity graphs fetch genre associations with the chosen game records.
 */
@Repository
public interface GameRepository extends
        JpaRepository<Game, Integer>,
        JpaSpecificationExecutor<Game> {

    /**
     * Loads every game with its genres. Callers needing visibility filters or an explicit
     * order use the specification overload.
     */
    @Override
    @EntityGraph(attributePaths = "genres")
    List<Game> findAll();

    /**
     * Loads one game and its genres regardless of status. The service decides whether an
     * inactive title can be returned.
     */
    @Override
    @EntityGraph(attributePaths = "genres")
    Optional<Game> findById(Integer gameId);

    /**
     * Applies the service's combined filter predicates and sort order while fetching the
     * genres needed in each result.
     */
    @Override
    @EntityGraph(attributePaths = "genres")
    List<Game> findAll(
            Specification<Game> specification,
            Sort sort
    );
}