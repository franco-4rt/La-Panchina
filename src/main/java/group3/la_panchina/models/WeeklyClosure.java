package group3.la_panchina.models;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.DayOfWeek;

/**
 * A weekday the restaurant closes every week, e.g. every Monday.
 *
 * This replaces the hardcoded "closed on Mondays" rule that used to live in
 * ReservationController. Monday is inserted on first startup by BookingDataSetup,
 * so the behaviour is unchanged out of the box but an admin can now reopen it
 * or close any other weekday too.
 *
 * One-off closures (a private event on a specific date) are a separate table:
 * see BlackoutDate. The two are checked independently during booking.
 */
@Entity
@Table(name = "weekly_closures")
public class WeeklyClosure {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // Stored as text ("MONDAY") so the database stays readable by hand.
    // Unique: a weekday is either closed or open, never both.
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, unique = true, length = 10)
    private DayOfWeek dayOfWeek;

    // Shown to customers on the booking page.
    @Column(nullable = false, length = 120)
    private String reason;

    // JPA requires a no-argument constructor
    public WeeklyClosure() {
    }

    public WeeklyClosure(DayOfWeek dayOfWeek, String reason) {
        this.dayOfWeek = dayOfWeek;
        this.reason = reason;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public DayOfWeek getDayOfWeek() { return dayOfWeek; }
    public void setDayOfWeek(DayOfWeek dayOfWeek) { this.dayOfWeek = dayOfWeek; }

    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
}