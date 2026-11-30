package group3.la_panchina.config;

import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

import group3.la_panchina.models.WeeklyClosure;
import group3.la_panchina.repositories.WeeklyClosureRepository;

import java.time.DayOfWeek;

/**
 * Seeds the booking rules that used to be hardcoded, so the restaurant behaves
 * the same as before on a fresh database but everything is now editable.
 *
 * Runs once at startup, after the schema is created.
 */
@Component
public class BookingDataSetup implements CommandLineRunner {

    private final WeeklyClosureRepository weeklyClosureRepository;

    public BookingDataSetup(WeeklyClosureRepository weeklyClosureRepository) {
        this.weeklyClosureRepository = weeklyClosureRepository;
    }

    @Override
    public void run(String... args) {
        // Only seed an untouched table. If we checked "is Monday missing?" instead,
        // an admin who deliberately reopened Monday would get it closed again on
        // every restart.
        // Known edge case: if an admin reopens ALL seven weekdays, the table is empty
        // again and Monday is re-seeded on the next restart. Documented, not hidden.
        if (weeklyClosureRepository.count() == 0) {
            weeklyClosureRepository.save(new WeeklyClosure(DayOfWeek.MONDAY, "Regular closing day"));
            System.out.println("Booking setup: Monday closed by default (editable on the Closed Days page).");
        }
    }
}