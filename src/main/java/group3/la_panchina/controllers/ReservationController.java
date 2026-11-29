package group3.la_panchina.controllers;

import group3.la_panchina.models.Booking;
import group3.la_panchina.models.BookingSettings;
import group3.la_panchina.models.User;
import group3.la_panchina.repositories.BookingRepository;
import group3.la_panchina.repositories.BookingSettingsRepository;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import jakarta.servlet.http.HttpSession;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

@Controller
@RequestMapping("/reservations")
public class ReservationController {

    private final BookingRepository bookingRepository;
    private final BookingSettingsRepository bookingSettingsRepository;

    // Constructor injection: Spring provides both repositories here
    public ReservationController(BookingRepository bookingRepository,
                                 BookingSettingsRepository bookingSettingsRepository) {
        this.bookingRepository = bookingRepository;
        this.bookingSettingsRepository = bookingSettingsRepository;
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

    // 1. SHOW THE FORM: When user visits GET /reservations
    @GetMapping
    public String showBookingForm(HttpSession session, Model model) {
        // 1. Check if user is logged in
        User user = (User) session.getAttribute("session_user");
        if (user == null) {
            return "redirect:/login"; // Redirect to login if not authenticated
        }
        // 2. Pre-fill the booking name with the logged-in user's name
        Booking booking = new Booking();
        booking.setName(user.getName());
        // Start the guest counter at a sensible value. partySize is a primitive int, so
        // without this it defaults to 0 and the form's min="1" would reject it on submit.
        booking.setPartySize(2);
        
        // Create an empty Booking object for the HTML form to bind to
        model.addAttribute("booking", booking);

        // Tell the page the admin's current rules (booking window, party cap, capacity)
        addRuleAttributes(model, currentSettings());

        return "reservations"; // Tells Spring to look for reservations.html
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

        // 3. Check if it's a Monday (Closed)
        if (booking.getDate().getDayOfWeek() == DayOfWeek.MONDAY) {
            model.addAttribute("errorMessage", "Sorry, the restaurant is closed on Mondays.");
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
}