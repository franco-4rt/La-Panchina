package group3.la_panchina.repositories;

import group3.la_panchina.models.BlackoutDate;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

// Spring Data builds these queries from the method names; no SQL needed.
public interface BlackoutDateRepository extends JpaRepository<BlackoutDate, Long> {

    // Used during booking validation to see whether a date is closed, and why.
    Optional<BlackoutDate> findByDate(LocalDate date);

    // Used before inserting, so the admin gets a message instead of a database error.
    boolean existsByDate(LocalDate date);

    // Admin list, soonest closure first.
    List<BlackoutDate> findAllByOrderByDateAsc();
}