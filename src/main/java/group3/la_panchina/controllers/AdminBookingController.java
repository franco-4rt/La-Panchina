package group3.la_panchina.controllers;

import group3.la_panchina.models.Booking;
import group3.la_panchina.models.BookingSettings;
import group3.la_panchina.models.User;
import group3.la_panchina.repositories.BookingRepository;
import group3.la_panchina.repositories.BookingSettingsRepository;
import group3.la_panchina.models.BlackoutDate;
import group3.la_panchina.repositories.BlackoutDateRepository;
import group3.la_panchina.models.WeeklyClosure;
import group3.la_panchina.repositories.WeeklyClosureRepository;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import jakarta.servlet.http.HttpSession;
import jakarta.servlet.http.HttpServletResponse;

import java.util.List;
import java.time.LocalDate;
import java.time.DayOfWeek;
import java.time.format.TextStyle;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Locale;


@Controller
@RequestMapping("/admin")
public class AdminBookingController {

    private final BookingRepository bookingRepository;
    private final BookingSettingsRepository bookingSettingsRepository;
    private final BlackoutDateRepository blackoutDateRepository;
    private final WeeklyClosureRepository weeklyClosureRepository;

    public AdminBookingController(BookingRepository bookingRepository,
                                  BookingSettingsRepository bookingSettingsRepository,
                                  BlackoutDateRepository blackoutDateRepository,
                                  WeeklyClosureRepository weeklyClosureRepository) {
        this.bookingRepository = bookingRepository;
        this.bookingSettingsRepository = bookingSettingsRepository;
        this.blackoutDateRepository = blackoutDateRepository;
        this.weeklyClosureRepository = weeklyClosureRepository;
    }

    // Small helper so we don't repeat the admin role check four times
    private boolean isNotAdmin(HttpSession session) {
        User user = (User) session.getAttribute("session_user");
        return user == null || !"ADMIN".equalsIgnoreCase(user.getRole());
    }

    // Prevent caching of authenticated pages (matching teammate's pattern)
    private void noCache(HttpServletResponse response) {
        response.setHeader("Cache-Control", "no-cache, no-store, must-revalidate");
        response.setHeader("Pragma", "no-cache");
        response.setHeader("Expires", "0");
    }

    // When admin visits /admin/bookings
    @GetMapping("/bookings")
    public String viewAllBookings(HttpSession session, HttpServletResponse response, Model model) {
        if (isNotAdmin(session)) {
            return "redirect:/login";
        }
        noCache(response);

        List<Booking> bookings = bookingRepository.findAll();
        model.addAttribute("bookings", bookings);

        return "admin-bookings";
    }

    // UPDATE STATUS: When admin clicks Confirm or Cancel
    @PostMapping("/bookings/{id}/status")
    public String updateBookingStatus(@PathVariable Long id,
                                      @RequestParam String status,
                                      HttpSession session,
                                      HttpServletResponse response,
                                      RedirectAttributes redirectAttributes) {
        if (isNotAdmin(session)) {
            return "redirect:/login";
        }
        noCache(response);

        Booking booking = bookingRepository.findById(id).orElse(null);
        if (booking == null) {
            redirectAttributes.addFlashAttribute("errorMessage", "Booking not found.");
        } else if ("confirmed".equalsIgnoreCase(status) || "cancelled".equalsIgnoreCase(status)) {
            booking.setStatus(status.toLowerCase());
            bookingRepository.save(booking);
            redirectAttributes.addFlashAttribute("successMessage", "Booking #" + id + " is now " + status.toLowerCase() + ".");
        } else {
            redirectAttributes.addFlashAttribute("errorMessage", "Invalid status value.");
        }

        return "redirect:/admin/bookings";
    }

    // ---------------------------------------------------------------------
    // Closed dates
    // one-off closures on top of the weekly schedule

    // LIST CLOSURES: admin sees the weekly closing days and the one-off closed dates
    @GetMapping("/bookings/closures")
    public String listClosures(HttpSession session, HttpServletResponse response, Model model) {
        if (isNotAdmin(session)) {
            return "redirect:/login";
        }
        noCache(response);

        // Sort Monday-to-Sunday in Java: the enum is stored as text, so a database
        // ORDER BY would give alphabetical order (Friday, Monday, Saturday...).
        List<WeeklyClosure> weekly = new ArrayList<>(weeklyClosureRepository.findAll());
        weekly.sort(Comparator.comparingInt(c -> c.getDayOfWeek().getValue()));

        model.addAttribute("weeklyClosures", weekly);
        model.addAttribute("closures", blackoutDateRepository.findAllByOrderByDateAsc());
        // Stops the date picker offering days that have already gone by.
        model.addAttribute("today", LocalDate.now().toString());
        return "admin-booking-closures";
    }

    // ADD WEEKLY CLOSURE: admin closes a weekday every week
    @PostMapping("/bookings/closures/weekly")
    public String addWeeklyClosure(@RequestParam String dayOfWeek,
                                   @RequestParam(required = false) String reason,
                                   HttpSession session,
                                   HttpServletResponse response,
                                   RedirectAttributes redirectAttributes) {
        if (isNotAdmin(session)) {
            return "redirect:/login";
        }
        noCache(response);

        // A tampered or empty value must give a friendly message, never a 500.
        DayOfWeek day;
        try {
            day = DayOfWeek.valueOf(dayOfWeek.trim().toUpperCase(Locale.ENGLISH));
        } catch (Exception ex) {
            redirectAttributes.addFlashAttribute("errorMessage", "Please choose a day of the week.");
            return "redirect:/admin/bookings/closures";
        }

        if (weeklyClosureRepository.existsByDayOfWeek(day)) {
            redirectAttributes.addFlashAttribute("errorMessage",
                    "That weekday is already closed. Reopen it first if you want to change the reason.");
            return "redirect:/admin/bookings/closures";
        }

        String trimmed = reason == null ? "" : reason.trim();
        if (trimmed.isEmpty()) {
            redirectAttributes.addFlashAttribute("errorMessage",
                    "Please give a short reason, so customers know why that weekday is closed.");
            return "redirect:/admin/bookings/closures";
        }
        if (trimmed.length() > 120) {
            trimmed = trimmed.substring(0, 120);
        }

        weeklyClosureRepository.save(new WeeklyClosure(day, trimmed));
        redirectAttributes.addFlashAttribute("successMessage",
                "Closed every " + day.getDisplayName(TextStyle.FULL, Locale.ENGLISH) + " — " + trimmed);
        return "redirect:/admin/bookings/closures";
    }

    // REMOVE WEEKLY CLOSURE: admin reopens a weekday
    @PostMapping("/bookings/closures/weekly/{id}/delete")
    public String deleteWeeklyClosure(@PathVariable Long id,
                                      HttpSession session,
                                      HttpServletResponse response,
                                      RedirectAttributes redirectAttributes) {
        if (isNotAdmin(session)) {
            return "redirect:/login";
        }
        noCache(response);

        WeeklyClosure closure = weeklyClosureRepository.findById(id).orElse(null);
        if (closure == null) {
            redirectAttributes.addFlashAttribute("errorMessage", "That weekly closure no longer exists.");
        } else {
            String dayName = closure.getDayOfWeek().getDisplayName(TextStyle.FULL, Locale.ENGLISH);
            weeklyClosureRepository.delete(closure);
            redirectAttributes.addFlashAttribute("successMessage",
                    "Reopened every " + dayName + ". Customers can book that weekday again.");
        }
        return "redirect:/admin/bookings/closures";
    }

    // ADD CLOSURE: admin closes one specific date
    @PostMapping("/bookings/closures")
    public String addClosure(@RequestParam String date,
                             @RequestParam(required = false) String reason,
                             HttpSession session,
                             HttpServletResponse response,
                             RedirectAttributes redirectAttributes) {
        if (isNotAdmin(session)) {
            return "redirect:/login";
        }
        noCache(response);

        // A hand-edited or malformed date must give a friendly message, never a 500.
        LocalDate parsed;
        try {
            parsed = LocalDate.parse(date);
        } catch (Exception ex) {
            redirectAttributes.addFlashAttribute("errorMessage", "Please choose a valid date.");
            return "redirect:/admin/bookings/closures";
        }

        if (parsed.isBefore(LocalDate.now())) {
            redirectAttributes.addFlashAttribute("errorMessage",
                    "That date has already passed, so closing it would change nothing.");
            return "redirect:/admin/bookings/closures";
        }

        // Check before inserting so the admin gets an explanation rather than a database error.
        if (blackoutDateRepository.existsByDate(parsed)) {
            redirectAttributes.addFlashAttribute("errorMessage",
                    "That date is already closed. Remove it first if you want to change the reason.");
            return "redirect:/admin/bookings/closures";
        }

        // The reason is shown to customers, so it must say something and stay short.
        String trimmed = reason == null ? "" : reason.trim();
        if (trimmed.isEmpty()) {
            redirectAttributes.addFlashAttribute("errorMessage",
                    "Please give a short reason, so customers know why that date is closed.");
            return "redirect:/admin/bookings/closures";
        }
        if (trimmed.length() > 120) {
            trimmed = trimmed.substring(0, 120);
        }

        blackoutDateRepository.save(new BlackoutDate(parsed, trimmed));
        redirectAttributes.addFlashAttribute("successMessage",
                "Closed " + parsed + " — " + trimmed + ". Existing bookings on that date are unchanged.");
        return "redirect:/admin/bookings/closures";
    }

    // REMOVE CLOSURE: admin reopens a date
    @PostMapping("/bookings/closures/{id}/delete")
    public String deleteClosure(@PathVariable Long id,
                                HttpSession session,
                                HttpServletResponse response,
                                RedirectAttributes redirectAttributes) {
        if (isNotAdmin(session)) {
            return "redirect:/login";
        }
        noCache(response);

        BlackoutDate closure = blackoutDateRepository.findById(id).orElse(null);
        if (closure == null) {
            redirectAttributes.addFlashAttribute("errorMessage", "That closure no longer exists.");
        } else {
            blackoutDateRepository.delete(closure);
            redirectAttributes.addFlashAttribute("successMessage",
                    "Reopened " + closure.getDate() + ". Customers can book it again.");
        }
        return "redirect:/admin/bookings/closures";
    }    

    // SHOW SETTINGS: admin views the booking rules page
    @GetMapping("/bookings/settings")
    public String showBookingSettings(HttpSession session, HttpServletResponse response, Model model) {
        if (isNotAdmin(session)) {
            return "redirect:/login";
        }
        noCache(response);

        BookingSettings settings = bookingSettingsRepository.findById(1L).orElse(new BookingSettings());
        model.addAttribute("settings", settings);

        return "admin-booking-settings";
    }

    // SAVE SETTINGS: admin updates the booking window, hourly capacity and party cap.
    // maxCoversPerSlot / maxPartySize have defaults so older callers (and older tests)
    // that only send maxDaysAhead still work instead of failing with a 400.
    @PostMapping("/bookings/settings")
    public String saveBookingSettings(@RequestParam int maxDaysAhead,
                                      @RequestParam(defaultValue = "40") int maxCoversPerSlot,
                                      @RequestParam(defaultValue = "20") int maxPartySize,
                                      HttpSession session,
                                      HttpServletResponse response,
                                      RedirectAttributes redirectAttributes) {
        if (isNotAdmin(session)) {
            return "redirect:/login";
        }
        noCache(response);

        // Business rule: keep the booking window sane (1 day to 1 year)
        if (maxDaysAhead < 1 || maxDaysAhead > 365) {
            redirectAttributes.addFlashAttribute("errorMessage", "Days ahead must be between 1 and 365.");
            return "redirect:/admin/bookings/settings";
        }

        // Business rule: hourly capacity must be a realistic positive number
        if (maxCoversPerSlot < 1 || maxCoversPerSlot > 500) {
            redirectAttributes.addFlashAttribute("errorMessage", "Guests per hour must be between 1 and 500.");
            return "redirect:/admin/bookings/settings";
        }

        // Business rule: a single party must be a realistic size
        if (maxPartySize < 1 || maxPartySize > 100) {
            redirectAttributes.addFlashAttribute("errorMessage", "Biggest party must be between 1 and 100 guests.");
            return "redirect:/admin/bookings/settings";
        }

        // Cross-rule: one party can never be larger than the whole hour's capacity,
        // otherwise the biggest allowed booking could never actually be accepted.
        if (maxPartySize > maxCoversPerSlot) {
            redirectAttributes.addFlashAttribute("errorMessage",
                    "Biggest party (" + maxPartySize + ") can't be larger than the guests we seat in one hour ("
                    + maxCoversPerSlot + "). Raise the hourly guests, or lower the biggest party.");
            return "redirect:/admin/bookings/settings";
        }

        BookingSettings settings = bookingSettingsRepository.findById(1L).orElse(new BookingSettings());
        settings.setMaxDaysAhead(maxDaysAhead);
        settings.setMaxCoversPerSlot(maxCoversPerSlot);
        settings.setMaxPartySize(maxPartySize);
        bookingSettingsRepository.save(settings);

        // Confirmation written in plain language so the admin can sanity-check what they just set.
        redirectAttributes.addFlashAttribute("successMessage",
                "Saved. Customers can book up to " + maxDaysAhead + " days ahead, in parties of up to "
                + maxPartySize + ", and " + maxCoversPerSlot + " guests are seated each hour.");

        return "redirect:/admin/bookings/settings";
    }
}