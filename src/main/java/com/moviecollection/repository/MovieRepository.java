package com.moviecollection.repository;

import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import com.moviecollection.entity.Movie;
import com.moviecollection.entity.WatchStatus;

@Repository
public interface MovieRepository extends JpaRepository<Movie, Long> {

    // ---------- Method-name queries: Spring builds the query from the method name ----------

    // Movies whose title contains the given text (case-insensitive)
    Page<Movie> findByTitleContainingIgnoreCase(String title, Pageable pageable);

    // Same as above, but only movies with the given watch status
    Page<Movie> findByTitleContainingIgnoreCaseAndWatchStatus(String title, WatchStatus watchStatus, Pageable pageable);

    // All movies of one director
    List<Movie> findByDirectorId(Long directorId);

    // Movies of one director that have the given watch status
    List<Movie> findByDirectorIdAndWatchStatus(Long directorId, WatchStatus watchStatus);

    // Movies that have the genre with the given id (used to detach a genre before deleting it)
    List<Movie> findByGenresId(Long genreId);

    // ---------- Custom @Query methods: we write the JPQL ourselves ----------

    // Movies rated at least minRating (movies without a rating are left out)
    @Query("SELECT m FROM Movie m WHERE m.rating >= :minRating")
    List<Movie> findTopRated(@Param("minRating") Integer minRating, Sort sort);

    // Movies that have a genre with the given name (case-insensitive)
    @Query("SELECT DISTINCT m FROM Movie m JOIN m.genres genre WHERE LOWER(genre.name) = LOWER(:genreName)")
    List<Movie> findByGenreName(@Param("genreName") String genreName);
}
