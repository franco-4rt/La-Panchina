package group3.la_panchina.models;

/**
 * One clock-hour slot's availability, shown in the panel beside the booking form.
 *
 * This is NOT a database entity. It is calculated on each request from the bookings
 * already stored for that date, so it can never drift out of sync with the real data.
 *
 * A "slot" is the clock hour a booking starts in: 19:00 and 19:30 both belong to the
 * 19:00 slot and share its seats. This assumes roughly a one-hour seating. Detecting
 * overlap by actual dining duration would be a future improvement.
 */
public class BookingAvailability {

    private final int hour;        // 19
    private final String time;     // "19:00"  -- feeds the form's time input
    private final String label;    // "7:00 PM" -- what a human reads
    private final int capacity;    // seats the restaurant holds in one hour
    private final int booked;      // seats already held (pending + confirmed)
    private final int seatsLeft;   // capacity - booked, never negative
    private final String status;   // open | filling | full | passed | closed

    public BookingAvailability(int hour, String time, String label,
                               int capacity, int booked, int seatsLeft, String status) {
        this.hour = hour;
        this.time = time;
        this.label = label;
        this.capacity = capacity;
        this.booked = booked;
        this.seatsLeft = seatsLeft;
        this.status = status;
    }

    public int getHour() { return hour; }
    public String getTime() { return time; }
    public String getLabel() { return label; }
    public int getCapacity() { return capacity; }
    public int getBooked() { return booked; }
    public int getSeatsLeft() { return seatsLeft; }
    public String getStatus() { return status; }

    /**
     * Only these two states can actually be booked. The template uses this to decide
     * whether to render the row as a link, so the rule lives in one place.
     * Thymeleaf reads this as ${slot.bookable}.
     */
    public boolean isBookable() {
        return "open".equals(status) || "filling".equals(status);
    }

    /**
     * How full the hour is, 0-100, for the little usage bar.
     * Guarded against a zero capacity so the template never divides by zero.
     */
    public int getUsedPercent() {
        if (capacity <= 0) {
            return 100;
        }
        return Math.min(100, (booked * 100) / capacity);
    }
}