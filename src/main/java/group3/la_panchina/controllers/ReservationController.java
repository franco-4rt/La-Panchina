package group3.la_panchina.controllers;

import group3.la_panchina.models.Booking;
import group3.la_panchina.models.BookingSettings;
import group3.la_panchina.models.User;
import group3.la_panchina.repositories.BookingRepository;
import group3.la_panchina.repositories.BookingSettingsRepository;
import group3.la_panchina.models.BookingAvailability;
import group3.la_panchina.models.BlackoutDate;
import group3.la_panchina.repositories.BlackoutDateRepository;
import group3.la_panchina.models.WeeklyClosure;
import group3.la_panchina.repositories.WeeklyClosureRepository;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ResponseBody;
import jakarta.servlet.http.HttpSession;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Locale;
import java.util.LinkedHashMap;
import java.util.Map;
import java.time.format.TextStyle;




@Controller
@RequestMapping("/reservations")
public class ReservationController {

    // Opening hour is the same every day; the closing hour varies (see lastBookingHour).
    private static final int OPEN_HOUR = 8;

    // Formats used for the panel. Locale.ENGLISH keeps "7:00 PM" / "Friday 20 November"
    // consistent regardless of the server's default locale.
    private static final DateTimeFormatter SLOT_LABEL =
            DateTimeFormatter.ofPattern("h:mm a", Locale.ENGLISH);
    private static final DateTimeFormatter DAY_LABEL =
            DateTimeFormatter.ofPattern("EEEE d MMMM", Locale.ENGLISH);

    private final BookingRepository bookingRepository;
    private final BookingSettingsRepository bookingSettingsRepository;
    private final BlackoutDateRepository blackoutDateRepository;
    private final WeeklyClosureRepository weeklyClosureRepository;

    // Constructor injection: Spring provides all four repositories here
    public ReservationController(BookingRepository bookingRepository,
                                 BookingSettingsRepository bookingSettingsRepository,
                                 BlackoutDateRepository blackoutDateRepository,
                                 WeeklyClosureRepository weeklyClosureRepository) {
        this.bookingRepository = bookingRepository;
        this.bookingSettingsRepository = bookingSettingsRepository;
        this.blackoutDateRepository = blackoutDateRepository;
        this.weeklyClosureRepository = weeklyClosureRepository;
    }

    // Helper: read the admin's settings, or fall back to defaults if no row exists yet.
    // Note: this never writes to the database, so it is safe to call on every request.
    private BookingSettings currentSettings() {
        return bookingSettingsRepository.findById(1L).orElse(new BookingSettings());
    }

    // Helper: put the admin's booking rules onto the model so reservations.html can
    // cap its inputs and print the rules in plain language.
    // Every path that renders reservations.html must call this, otherwise the page
    // loses its max attributes and silently stops limiting the inputs.
    private void addRuleAttributes(Model model, BookingSettings settings) {
        model.addAttribute("maxDaysAhead", settings.getMaxDaysAhead());
        model.addAttribute("maxPartySize", settings.getMaxPartySize());
        model.addAttribute("capacity", settings.getMaxCoversPerSlot());
        // Boundaries for the browser's date picker, computed from the admin's window.
        model.addAttribute("minDate", LocalDate.now().toString());
        model.addAttribute("maxDate", LocalDate.now().plusDays(settings.getMaxDaysAhead()).toString());
    }

    // 1. SHOW THE FORM: GET /reservations
    @GetMapping
    public String showBookingForm(HttpSession session, Model model) {
        User user = (User) session.getAttribute("session_user");
        if (user == null) {
            return "redirect:/login";
        }

        BookingSettings settings = currentSettings();
        addRuleAttributes(model, settings);

        // Open on the first day the customer can actually still book.
        LocalDate viewDate = firstBookableDate(settings);

        Booking booking = new Booking();
        booking.setName(user.getName());
        booking.setDate(viewDate);
        booking.setPartySize(2);   // primitive int would otherwise start at 0, which min="1" rejects
        model.addAttribute("booking", booking);

        addFormValues(model, booking);
        addAvailabilityAttributes(model, viewDate, settings);
        return "reservations";
    }

    // 2. HANDLE SUBMISSION: When user submits the form (POST /reservations)
    @PostMapping
    public String submitBooking(@ModelAttribute Booking booking, HttpSession session, Model model) {
        // 0. Double-check session on POST
        User user = (User) session.getAttribute("session_user");
        if (user == null) {
            return "redirect:/login";
        }

        // Re-add the rules on every return path below, so a rejected form still
        // shows the correct limits instead of an unbounded input.
        BookingSettings settings = currentSettings();
        addRuleAttributes(model, settings);

        // Re-fill the form with exactly what they typed, so a rejected submission
        // never loses their date, time or party size.
        addFormValues(model, booking);

        // Rebuild the panel for the day they tried to book, so a rejected form still
        // shows the seats beside it instead of an empty box.
        LocalDate panelDate = booking.getDate() != null ? booking.getDate() : firstBookableDate(settings);
        addAvailabilityAttributes(model, panelDate, settings);

        // --- VALIDATION LOGIC ---

        // 1. Check if date is missing or in the past
        if (booking.getDate() == null || booking.getDate().isBefore(LocalDate.now())) {
            model.addAttribute("errorMessage", "Please select a future date.");
            model.addAttribute("booking", booking);
            return "reservations";
        }

        // 2. NEW: Check the admin-controlled future booking limit
        LocalDate latestAllowed = LocalDate.now().plusDays(settings.getMaxDaysAhead());
        if (booking.getDate().isAfter(latestAllowed)) {
            model.addAttribute("errorMessage",
                    "Bookings can only be made up to " + settings.getMaxDaysAhead() + " days in advance.");
            model.addAttribute("booking", booking);
            return "reservations";
        }

        // 3. Check the weekly closing days the admin has configured (Monday by default).
        String weeklyReason = weeklyClosureReason(booking.getDate());
        if (weeklyReason != null) {
            model.addAttribute("errorMessage",
                    "Sorry, we are closed every "
                    + booking.getDate().getDayOfWeek().getDisplayName(TextStyle.FULL, Locale.ENGLISH)
                    + ": " + weeklyReason + ". Please choose another day.");
            model.addAttribute("booking", booking);
            return "reservations";
        }

        // 3b. Check the admin's one-off closures (private events, holidays, maintenance).
        //     The same lookup drives the panel, so a greyed-out day and a refused
        //     submission always agree on the reason.
        String closureReason = blackoutReason(booking.getDate());
        if (closureReason != null) {
            model.addAttribute("errorMessage",
                    "Sorry, we are closed on that date: " + closureReason + ". Please choose another day.");
            model.addAttribute("booking", booking);
            return "reservations";
        }        
    
        // 4. Check a time was actually provided
        if (booking.getTime() == null) {
            model.addAttribute("errorMessage", "Please select a time.");
            model.addAttribute("booking", booking);
            return "reservations";
        }

        // 5. Check Opening Hours (with 1-hour cutoff before closing)
        LocalTime time = booking.getTime();
        DayOfWeek day = booking.getDate().getDayOfWeek();
        boolean validTime;

        if (day == DayOfWeek.SUNDAY) {
            // Sunday: closes 20:00, last booking 19:00
            validTime = !time.isBefore(LocalTime.of(8, 0)) && !time.isAfter(LocalTime.of(19, 0));
        } else {
            // Tue-Sat: closes 22:00, last booking 21:00
            validTime = !time.isBefore(LocalTime.of(8, 0)) && !time.isAfter(LocalTime.of(21, 0));
        }

        if (!validTime) {
            model.addAttribute("errorMessage", "Please select a time within our opening hours (bookings close 1 hour before closing).");
            model.addAttribute("booking", booking);
            return "reservations";
        }

        // 5b. If the booking is for today, the chosen hour must not have already begun.
        //     Uses the same rule as the panel's "passed" status, so what the customer
        //     sees greyed out is exactly what the server refuses.
        if (booking.getDate().equals(LocalDate.now())) {
            LocalTime slotStart = time.withMinute(0).withSecond(0).withNano(0);
            if (!slotStart.isAfter(LocalTime.now())) {
                model.addAttribute("errorMessage",
                        "That hour has already started. Please choose a later time today, or another day.");
                model.addAttribute("booking", booking);
                return "reservations";
            }
        }

        // 6. Validate party size on the server too (never trust the browser's min/max).
        //    The ceiling comes from BookingSettings, so the restaurant can change it
        //    from the admin page without anyone editing this file.
        int maxParty = settings.getMaxPartySize();

        if (booking.getPartySize() < 1) {
            model.addAttribute("errorMessage", "Please tell us how many guests are coming (at least 1).");
            model.addAttribute("booking", booking);
            return "reservations";
        }

        if (booking.getPartySize() > maxParty) {
            // Point large groups at the phone number rather than a dead end.
            model.addAttribute("errorMessage",
                    "The largest party we can seat online is " + maxParty
                    + " guests. For a bigger group please call us on +52 951 635 3912.");
            model.addAttribute("booking", booking);
            return "reservations";
        }

        // 7. Check remaining seats in this time slot (Story 2.9)
        int capacity = settings.getMaxCoversPerSlot();
        int alreadyBooked = seatsBookedInSlot(booking.getDate(), booking.getTime());
        int seatsLeft = capacity - alreadyBooked;

        if (booking.getPartySize() > seatsLeft) {
            String slotLabel = String.format("%02d:00", booking.getTime().getHour());
            if (seatsLeft <= 0) {
                model.addAttribute("errorMessage",
                        "Sorry, the " + slotLabel + " slot on that date is fully booked. Please choose another time.");
            } else {
                model.addAttribute("errorMessage",
                        "Sorry, only " + seatsLeft + " seat(s) left in the " + slotLabel
                        + " slot on that date. Please reduce your party size or choose another time.");
            }
            model.addAttribute("booking", booking);
            return "reservations";
        }

        // --- IF ALL GOOD, SAVE ---
        booking.setUser(user);
        bookingRepository.save(booking);
        return "redirect:/reservations?success=true";
    }

    // 3. SHOW MY BOOKINGS: When logged-in user visits GET /reservations/my-bookings
    @GetMapping("/my-bookings")
    public String showMyBookings(HttpSession session, Model model) {
        User user = (User) session.getAttribute("session_user");
        if (user == null) {
            return "redirect:/login";
        }

        List<Booking> myBookings = bookingRepository.findByUserOrderByDateDesc(user);
        model.addAttribute("bookings", myBookings);

        return "my-bookings";
    }

    // 4. CANCEL MY BOOKING: Customer cancels their own pending booking
    @PostMapping("/my-bookings/{id}/cancel")
    public String cancelMyBooking(@PathVariable Long id,
                                  HttpSession session,
                                  RedirectAttributes redirectAttributes) {
        // 1. Check if user is logged in
        User user = (User) session.getAttribute("session_user");
        if (user == null) {
            return "redirect:/login";
        }

        // 2. Find the booking
        Booking booking = bookingRepository.findById(id).orElse(null);

        // 3. Security & Business Logic Checks
        if (booking != null) {
            // Check if the booking actually belongs to this logged-in user
            if (booking.getUser().getId().equals(user.getId())) {
                // Check if the booking is still pending
                if ("pending".equalsIgnoreCase(booking.getStatus())) {
                    booking.setStatus("cancelled");
                    bookingRepository.save(booking);
                    redirectAttributes.addFlashAttribute("successMessage", "Your booking has been successfully cancelled.");
                } else {
                    redirectAttributes.addFlashAttribute("errorMessage", "Only pending bookings can be cancelled.");
                }
            } else {
                redirectAttributes.addFlashAttribute("errorMessage", "You are not authorized to cancel this booking.");
            }
        } else {
            redirectAttributes.addFlashAttribute("errorMessage", "Booking not found.");
        }

        // 4. Redirect back to the my-bookings page
        return "redirect:/reservations/my-bookings";
    }

    // Availability panel helpers
    /** Last hour a booking may start: one hour before closing. */
    private int lastBookingHour(LocalDate date) {
        return date.getDayOfWeek() == DayOfWeek.SUNDAY ? 19 : 21;
    }

    /**
     * The admin's reason for closing this date, or null if it is not closed.
     * Kept in one place so validation and the panel can never disagree.
     */
    private String blackoutReason(LocalDate date) {
        BlackoutDate closure = blackoutDateRepository.findByDate(date).orElse(null);
        return closure == null ? null : closure.getReason();
    }

    /**
     * The admin's reason for closing this weekday every week, or null if it is open.
     * Replaces the old hardcoded DayOfWeek.MONDAY check.
     */
    private String weeklyClosureReason(LocalDate date) {
        WeeklyClosure closure = weeklyClosureRepository.findByDayOfWeek(date.getDayOfWeek()).orElse(null);
        return closure == null ? null : closure.getReason();
    }

    /** A day nobody can book: a weekly closing day, an admin closure, in the past, or beyond the window. */
    private boolean isClosedDay(LocalDate date, BookingSettings settings) {
        return weeklyClosureReason(date) != null
                || blackoutReason(date) != null
                || date.isBefore(LocalDate.now())
                || date.isAfter(LocalDate.now().plusDays(settings.getMaxDaysAhead()));
    }

    /** Plain-language explanation shown in the panel when a whole day is unavailable. */
    private String closedReason(LocalDate date, BookingSettings settings) {
        String weekly = weeklyClosureReason(date);
        if (weekly != null) {
            return "Closed every "
                    + date.getDayOfWeek().getDisplayName(TextStyle.FULL, Locale.ENGLISH)
                    + ": " + weekly;
        }
        String closure = blackoutReason(date);
        if (closure != null) {
            return "Closed on this date: " + closure;
        }
        if (date.isBefore(LocalDate.now())) {
            return "That date has already passed.";
        }
        if (date.isAfter(LocalDate.now().plusDays(settings.getMaxDaysAhead()))) {
            return "That date is more than " + settings.getMaxDaysAhead() + " days away.";
        }
        return "";
    }

    /**
     * Builds one row per bookable hour for the given date.
     * Cancelled bookings are ignored by seatsBookedInSlot, so cancelling frees seats here too.
     */
    private List<BookingAvailability> buildAvailability(LocalDate date, BookingSettings settings) {
        List<BookingAvailability> slots = new ArrayList<>();
        if (date == null) {
            return slots;
        }

        boolean closed = isClosedDay(date, settings);
        int capacity = settings.getMaxCoversPerSlot();
        int lastHour = lastBookingHour(date);
        boolean isToday = date.equals(LocalDate.now());
        LocalTime now = LocalTime.now();

        for (int hour = OPEN_HOUR; hour <= lastHour; hour++) {
            LocalTime slotStart = LocalTime.of(hour, 0);

            // No point querying the database for a day nobody can book.
            int booked = closed ? 0 : seatsBookedInSlot(date, slotStart);
            int seatsLeft = closed ? 0 : Math.max(0, capacity - booked);

            String status;
            if (closed) {
                status = "closed";
            } else if (isToday && !slotStart.isAfter(now)) {
                // The hour has already begun, so we cannot seat a new party in it.
                status = "passed";
            } else if (seatsLeft <= 0) {
                status = "full";
            } else if (seatsLeft <= Math.max(1, capacity / 4)) {
                status = "filling";   // last quarter of the seats -- warn the customer
            } else {
                status = "open";
            }

            slots.add(new BookingAvailability(
                    hour,
                    String.format("%02d:00", hour),
                    SLOT_LABEL.format(slotStart),
                    capacity, booked, seatsLeft, status));
        }
        return slots;
    }

    /**
     * The date the form opens on: today if it is still bookable, otherwise the next
     * open day inside the admin's window. Loop is bounded by the window (max 365).
     */
    private LocalDate firstBookableDate(BookingSettings settings) {
        LocalDate today = LocalDate.now();
        LocalDate latest = today.plusDays(settings.getMaxDaysAhead());
        LocalDate candidate = today;

        while (!candidate.isAfter(latest)) {
            if (weeklyClosureReason(candidate) == null) {
                boolean stillTimeToday = !candidate.equals(today)
                        || LocalTime.now().isBefore(LocalTime.of(lastBookingHour(candidate), 0));
                if (stillTimeToday) {
                    return candidate;
                }
            }
            candidate = candidate.plusDays(1);
        }
        return latest;
    }

    /**
     * Everything the read-only seats panel needs. Called on the initial GET and on every
     * rejected POST, so the panel is never left empty after a validation error.
     */
    private void addAvailabilityAttributes(Model model, LocalDate date, BookingSettings settings) {
        model.addAttribute("availability", buildAvailability(date, settings));
        model.addAttribute("availabilityDateLabel", DAY_LABEL.format(date));
        model.addAttribute("closedReason", closedReason(date, settings));
    }

    /**
     * Renders the form's values as exact strings the browser inputs require
     * ("2026-11-20" for date, "19:30" for time). We format these ourselves and render
     * them with th:value instead of th:field, because letting Spring's conversion
     * service choose the text produced values the date/time inputs rejected, which
     * emptied the boxes after a page reload.
     */
    private void addFormValues(Model model, Booking booking) {
        model.addAttribute("formName", booking.getName() == null ? "" : booking.getName());
        model.addAttribute("formDate", booking.getDate() == null ? "" : booking.getDate().toString());
        model.addAttribute("formTime", booking.getTime() == null ? ""
                : String.format("%02d:%02d", booking.getTime().getHour(), booking.getTime().getMinute()));
        model.addAttribute("formParty", booking.getPartySize());
    }

    // Helper: total seats already held in the same clock-hour slot.
    // A slot is the hour block the booking starts in (19:00 and 19:30 share the 19:00 slot).
    // Cancelled bookings do not hold seats.
    private int seatsBookedInSlot(LocalDate date, LocalTime time) {
        LocalTime slotStart = time.withMinute(0).withSecond(0).withNano(0);
        LocalTime slotEnd = slotStart.plusHours(1); // latest booking is 21:00, so no midnight wrap

        List<Booking> inSlot = bookingRepository
                .findByDateAndTimeGreaterThanEqualAndTimeLessThan(date, slotStart, slotEnd);

        int seats = 0;
        for (Booking b : inSlot) {
            if (!"cancelled".equalsIgnoreCase(b.getStatus())) {
                seats += b.getPartySize();
            }
        }
        return seats;
    }

    /**
     * JSON feed used only to repaint the seats panel when the customer changes the date.
     * The form itself is never reloaded, so nothing the customer has typed can be lost.
     * Returns 401 for guests and 400 for an unparseable date rather than ever throwing.
     */
    @GetMapping("/availability")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> availability(@RequestParam String date,
                                                            HttpSession session) {
        if (session.getAttribute("session_user") == null) {
            return ResponseEntity.status(401).build();
        }

        LocalDate parsed;
        try {
            parsed = LocalDate.parse(date);
        } catch (Exception ex) {
            return ResponseEntity.badRequest().build();
        }

        BookingSettings settings = currentSettings();
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("dateLabel", DAY_LABEL.format(parsed));
        body.put("closedReason", closedReason(parsed, settings));
        body.put("slots", buildAvailability(parsed, settings));
        return ResponseEntity.ok(body);
    }
}