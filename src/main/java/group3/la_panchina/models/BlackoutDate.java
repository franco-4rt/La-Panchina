package group3.la_panchina.models;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.LocalDate;

/**
 * A single date the restaurant has closed on top of its normal weekly schedule
 * (private event, public holiday, maintenance, etc.).
 *
 * Repeating weekly closures live in their own table (see WeeklyClosure); these are
 * the one-off exceptions an admin adds at runtime. Both are checked during booking.
 * Only whole days are supported, closing part of a day would need start/end times
 * and overlap checking, and is left as future work.
 *
 * Closing a date blocks NEW bookings only. Bookings already made for that date are
 * left untouched; an admin cancels those by hand from the bookings list.
 */
@Entity
@Table(name = "blackout_dates")
public class BlackoutDate {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // One closure per date. The unique constraint is the real guarantee; the
    // controller also checks first so the admin gets a friendly message.
    @Column(nullable = false, unique = true)
    private LocalDate date;

    // Shown to customers on the booking page, e.g. "Closed on this date: Private event".
    @Column(nullable = false, length = 120)
    private String reason;

    // JPA requires a no-argument constructor
    public BlackoutDate() {
    }

    public BlackoutDate(LocalDate date, String reason) {
        this.date = date;
        this.reason = reason;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public LocalDate getDate() { return date; }
    public void setDate(LocalDate date) { this.date = date; }

    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
}