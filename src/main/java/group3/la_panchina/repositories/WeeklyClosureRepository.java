package group3.la_panchina.repositories;

import group3.la_panchina.models.WeeklyClosure;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.DayOfWeek;
import java.util.Optional;

public interface WeeklyClosureRepository extends JpaRepository<WeeklyClosure, Long> {

    // Used during booking validation to see whether this weekday is closed, and why.
    Optional<WeeklyClosure> findByDayOfWeek(DayOfWeek dayOfWeek);

    // Used before inserting, so the admin gets a message instead of a database error.
    boolean existsByDayOfWeek(DayOfWeek dayOfWeek);

    // NOTE: there is deliberately no findAllByOrderByDayOfWeekAsc here. The enum is
    // stored as text, so the database would sort it alphabetically (Friday, Monday...).
    // The controller sorts by DayOfWeek.getValue() instead, giving Monday-to-Sunday.
}