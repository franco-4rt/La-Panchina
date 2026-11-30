package group3.la_panchina.controllers;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assumptions.assumeTrue;
import static org.mockito.ArgumentMatchers.eq;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.ui.ExtendedModelMap;
import org.springframework.ui.Model;
import org.springframework.web.servlet.view.InternalResourceViewResolver;
import org.springframework.http.ResponseEntity;

import group3.la_panchina.models.Booking;
import group3.la_panchina.models.BookingSettings;
import group3.la_panchina.models.User;
import group3.la_panchina.repositories.BookingRepository;
import group3.la_panchina.repositories.BookingSettingsRepository;
import group3.la_panchina.models.BookingAvailability;
import group3.la_panchina.repositories.BlackoutDateRepository;
import group3.la_panchina.models.WeeklyClosure;
import group3.la_panchina.repositories.WeeklyClosureRepository;
import group3.la_panchina.models.BlackoutDate;



public class ReservationControllerTest {

    private MockMvc mockMvc;
    private ReservationController reservationController;

    @Mock
    private BookingRepository bookingRepository;

    @Mock
    private BookingSettingsRepository bookingSettingsRepository;

    @Mock
    private BlackoutDateRepository blackoutDateRepository;

    @Mock
    private WeeklyClosureRepository weeklyClosureRepository;

    @BeforeEach
    void setUp() {
        MockitoAnnotations.openMocks(this);
        reservationController = new ReservationController(
                bookingRepository, bookingSettingsRepository, blackoutDateRepository, weeklyClosureRepository);

        // Default settings row: 60 days ahead
        when(bookingSettingsRepository.findById(1L)).thenReturn(Optional.of(new BookingSettings()));

        // Matches the seeded production state: Monday is a weekly closing day.
        when(weeklyClosureRepository.findByDayOfWeek(DayOfWeek.MONDAY))
                .thenReturn(Optional.of(new WeeklyClosure(DayOfWeek.MONDAY, "Regular closing day")));

        // Prevents standalone MockMvc from throwing a "Circular view path" error
        InternalResourceViewResolver viewResolver = new InternalResourceViewResolver();
        viewResolver.setPrefix("/templates/");
        viewResolver.setSuffix(".html");

        mockMvc = MockMvcBuilders.standaloneSetup(reservationController)
                .setViewResolvers(viewResolver)
                .build();
    }

    // ---------- helpers ----------

    private User customer(Long id) {
        User u = new User("Test Customer", "customer@test.com", "secret", "CUSTOMER");
        u.setId(id);
        return u;
    }

    private MockHttpSession sessionFor(User u) {
        MockHttpSession session = new MockHttpSession();
        session.setAttribute("session_user", u);
        return session;
    }

    // A date 2 days out, nudged forward if it lands on a Monday (restaurant closed)
    private LocalDate nextOpenDate() {
        LocalDate d = LocalDate.now().plusDays(2);
        if (d.getDayOfWeek() == DayOfWeek.MONDAY) {
            d = d.plusDays(1);
        }
        return d;
    }

    private Booking validBooking() {
        Booking b = new Booking();
        b.setName("Test Customer");
        b.setDate(nextOpenDate());
        b.setTime(LocalTime.of(12, 0));
        b.setPartySize(4);
        return b;
    }

    private Booking bookingOwnedBy(User owner, String status) {
        Booking b = validBooking();
        b.setId(5L);
        b.setUser(owner);
        b.setStatus(status);
        return b;
    }

    // ---------- Story 2.1: booking form access ----------

    // FAILURE: guest cannot open the booking form
    @Test
    void ReservationFormAsGuestRedirectsToLogin() throws Exception {
        mockMvc.perform(get("/reservations"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login"));
    }

    // SUCCESS: customer sees the form, plus the admin's booking window
    @Test
    void ReservationFormAsCustomerReturnsReservationsView() throws Exception {
        mockMvc.perform(get("/reservations").session(sessionFor(customer(1L))))
                .andExpect(status().isOk())
                .andExpect(view().name("reservations"))
                .andExpect(model().attributeExists("booking"))
                .andExpect(model().attribute("maxDaysAhead", 60))
                .andExpect(model().attributeExists("maxDate"));
    }

    // ---------- Story 2.1: my-bookings page ----------

    // FAILURE: guest cannot view booking history
    @Test
    void MyBookingsAsGuestRedirectsToLogin() throws Exception {
        mockMvc.perform(get("/reservations/my-bookings"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login"));

        verify(bookingRepository, never()).findByUserOrderByDateDesc(any());
    }

    // SUCCESS: history is queried using the SESSION user, so only their rows come back
    @Test
    void MyBookingsAsCustomerQueriesOnlyTheirOwnBookings() throws Exception {
        User customer = customer(1L);
        List<Booking> mine = List.of(bookingOwnedBy(customer, "pending"));
        when(bookingRepository.findByUserOrderByDateDesc(customer)).thenReturn(mine);

        mockMvc.perform(get("/reservations/my-bookings").session(sessionFor(customer)))
                .andExpect(status().isOk())
                .andExpect(view().name("my-bookings"))
                .andExpect(model().attribute("bookings", mine));

        // This is the assertion that proves data scoping: the query used THIS user
        verify(bookingRepository).findByUserOrderByDateDesc(customer);
    }

    // ---------- Story 2.3: customer cancels own pending booking ----------

    // FAILURE: guest cannot cancel anything
    @Test
    void CancelAsGuestRedirectsToLogin() throws Exception {
        mockMvc.perform(post("/reservations/my-bookings/5/cancel"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login"));

        verify(bookingRepository, never()).save(any());
    }

    // SUCCESS: owner cancels a pending booking
    @Test
    void CancelOwnPendingBookingSucceeds() throws Exception {
        User customer = customer(1L);
        Booking booking = bookingOwnedBy(customer, "pending");
        when(bookingRepository.findById(5L)).thenReturn(Optional.of(booking));

        mockMvc.perform(post("/reservations/my-bookings/5/cancel").session(sessionFor(customer)))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/reservations/my-bookings"));

        assertEquals("cancelled", booking.getStatus());
        verify(bookingRepository).save(booking);
    }

    // FAILURE: an already-confirmed booking cannot be cancelled by the customer
    @Test
    void CancelConfirmedBookingIsRejected() throws Exception {
        User customer = customer(1L);
        Booking booking = bookingOwnedBy(customer, "confirmed");
        when(bookingRepository.findById(5L)).thenReturn(Optional.of(booking));

        mockMvc.perform(post("/reservations/my-bookings/5/cancel").session(sessionFor(customer)))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/reservations/my-bookings"));

        assertEquals("confirmed", booking.getStatus());
        verify(bookingRepository, never()).save(any());
    }

    // FAILURE (security): a customer cannot cancel somebody else's booking
    @Test
    void CancelAnotherUsersBookingIsRejected() throws Exception {
        User owner = customer(2L);      // booking belongs to user 2
        User attacker = customer(1L);   // logged in as user 1
        Booking booking = bookingOwnedBy(owner, "pending");
        when(bookingRepository.findById(5L)).thenReturn(Optional.of(booking));

        mockMvc.perform(post("/reservations/my-bookings/5/cancel").session(sessionFor(attacker)))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/reservations/my-bookings"));

        assertEquals("pending", booking.getStatus());
        verify(bookingRepository, never()).save(any());
    }

    // FAILURE: cancelling a booking id that does not exist
    @Test
    void CancelNonexistentBookingIsRejected() throws Exception {
        when(bookingRepository.findById(99L)).thenReturn(Optional.empty());

        mockMvc.perform(post("/reservations/my-bookings/99/cancel").session(sessionFor(customer(1L))))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/reservations/my-bookings"));

        verify(bookingRepository, never()).save(any());
    }

    // ---------- Story 2.4 + Iteration 1 rules: submission validation ----------
    // These call the controller method directly. Form binding of LocalDate/LocalTime
    // depends on MVC conversion config, so testing the method keeps these assertions
    // focused on the business rules themselves.

    // FAILURE: date beyond the admin-controlled window
    @Test
    void SubmitBookingBeyondAdminWindowIsRejected() {
        BookingSettings settings = new BookingSettings();
        settings.setMaxDaysAhead(7);
        when(bookingSettingsRepository.findById(1L)).thenReturn(Optional.of(settings));

        Booking booking = validBooking();
        booking.setDate(LocalDate.now().plusDays(30)); // outside the 7-day window

        Model model = new ExtendedModelMap();
        String view = reservationController.submitBooking(booking, sessionFor(customer(1L)), model);

        assertEquals("reservations", view);
        assertNotNull(model.getAttribute("errorMessage"));
        verify(bookingRepository, never()).save(any());
    }

    // SUCCESS: date inside the admin-controlled window is saved and linked to the user
    @Test
    void SubmitBookingWithinAdminWindowIsSaved() {
        BookingSettings settings = new BookingSettings();
        settings.setMaxDaysAhead(7);
        when(bookingSettingsRepository.findById(1L)).thenReturn(Optional.of(settings));

        User customer = customer(1L);
        Booking booking = validBooking(); // 2-3 days out, midday, party of 4

        Model model = new ExtendedModelMap();
        String view = reservationController.submitBooking(booking, sessionFor(customer), model);

        assertEquals("redirect:/reservations?success=true", view);
        assertEquals(customer, booking.getUser());
        verify(bookingRepository).save(booking);
    }

    // FAILURE: party size bypassing the HTML min/max is still caught server-side
    @Test
    void SubmitBookingWithInvalidPartySizeIsRejected() {
        Booking booking = validBooking();
        booking.setPartySize(0);

        Model model = new ExtendedModelMap();
        String view = reservationController.submitBooking(booking, sessionFor(customer(1L)), model);

        assertEquals("reservations", view);
        assertNotNull(model.getAttribute("errorMessage"));
        verify(bookingRepository, never()).save(any());
    }

    // FAILURE: Monday is still rejected (Iteration 1 rule, regression guard)
    @Test
    void SubmitBookingOnMondayIsRejected() {
        LocalDate monday = LocalDate.now().with(DayOfWeek.MONDAY).plusWeeks(1);
        Booking booking = validBooking();
        booking.setDate(monday);

        Model model = new ExtendedModelMap();
        String view = reservationController.submitBooking(booking, sessionFor(customer(1L)), model);

        assertEquals("reservations", view);
        assertNotNull(model.getAttribute("errorMessage"));
        verify(bookingRepository, never()).save(any());
    }

    // ---------- Story 2.14: the party ceiling is whatever the admin configured ----------

    // FAILURE: one guest over the admin's limit, with the limit named in the message
    @Test
    void PartySizeAboveAdminLimitIsRejected() {
        BookingSettings settings = new BookingSettings();
        settings.setMaxPartySize(6);
        when(bookingSettingsRepository.findById(1L)).thenReturn(Optional.of(settings));

        Booking booking = validBooking();
        booking.setPartySize(7);

        Model model = new ExtendedModelMap();
        String view = reservationController.submitBooking(booking, sessionFor(customer(1L)), model);

        assertEquals("reservations", view);
        assertNotNull(model.getAttribute("errorMessage"));
        verify(bookingRepository, never()).save(any());
    }

    // SUCCESS: exactly at the admin's limit is allowed (boundary check)
    @Test
    void PartySizeAtAdminLimitIsAccepted() {
        BookingSettings settings = new BookingSettings();
        settings.setMaxPartySize(6);
        when(bookingSettingsRepository.findById(1L)).thenReturn(Optional.of(settings));

        Booking booking = validBooking();
        booking.setPartySize(6);

        Model model = new ExtendedModelMap();
        String view = reservationController.submitBooking(booking, sessionFor(customer(1L)), model);

        assertEquals("redirect:/reservations?success=true", view);
        verify(bookingRepository).save(booking);
    }

    // ---------- helper for the availability tests ----------

    /** Finds the row for a given clock hour, so tests do not depend on row order. */
    private BookingAvailability slotAt(List<BookingAvailability> slots, int hour) {
        for (BookingAvailability s : slots) {
            if (s.getHour() == hour) { return s; }
        }
        throw new AssertionError("No slot for hour " + hour);
    }

    @SuppressWarnings("unchecked")
    private List<BookingAvailability> slotsFrom(ResponseEntity<Map<String, Object>> response) {
        return (List<BookingAvailability>) response.getBody().get("slots");
    }

    // ---------- Story 2.9: capacity is shared across one clock hour ----------

    // FAILURE: a 19:30 booking must see the seats already held by a 19:00 booking
    @Test
    void CapacityIsSharedAcrossTheSameClockHour() {
        BookingSettings settings = new BookingSettings();
        settings.setMaxCoversPerSlot(6);
        when(bookingSettingsRepository.findById(1L)).thenReturn(Optional.of(settings));

        LocalDate date = nextOpenDate();
        Booking earlier = validBooking();
        earlier.setDate(date);
        earlier.setTime(LocalTime.of(19, 0));
        earlier.setPartySize(4);
        earlier.setStatus("pending");
        when(bookingRepository.findByDateAndTimeGreaterThanEqualAndTimeLessThan(
                eq(date), eq(LocalTime.of(19, 0)), eq(LocalTime.of(20, 0))))
                .thenReturn(List.of(earlier));

        Booking attempt = validBooking();
        attempt.setDate(date);
        attempt.setTime(LocalTime.of(19, 30));   // different minute, same hour
        attempt.setPartySize(4);

        Model model = new ExtendedModelMap();
        String view = reservationController.submitBooking(attempt, sessionFor(customer(1L)), model);

        assertEquals("reservations", view);
        assertTrue(String.valueOf(model.getAttribute("errorMessage")).contains("only 2"));
        verify(bookingRepository, never()).save(any());
    }

    // SUCCESS: cancelling releases the seats, so a cancelled booking holds nothing
    @Test
    void CancelledBookingsDoNotHoldSeats() {
        BookingSettings settings = new BookingSettings();
        settings.setMaxCoversPerSlot(6);
        when(bookingSettingsRepository.findById(1L)).thenReturn(Optional.of(settings));

        Booking cancelled = validBooking();
        cancelled.setPartySize(6);
        cancelled.setStatus("cancelled");
        when(bookingRepository.findByDateAndTimeGreaterThanEqualAndTimeLessThan(any(), any(), any()))
                .thenReturn(List.of(cancelled));

        Booking attempt = validBooking();
        attempt.setPartySize(6);

        Model model = new ExtendedModelMap();
        String view = reservationController.submitBooking(attempt, sessionFor(customer(1L)), model);

        assertEquals("redirect:/reservations?success=true", view);
        verify(bookingRepository).save(attempt);
    }

    // ---------- Story 2.15: the availability feed ----------

    // SUCCESS: one row per bookable hour, ending at the day's last booking hour
    @Test
    void AvailabilityFeedCoversEveryBookableHour() {
        LocalDate date = nextOpenDate();

        ResponseEntity<Map<String, Object>> response =
                reservationController.availability(date.toString(), sessionFor(customer(1L)));

        assertEquals(200, response.getStatusCode().value());
        assertEquals("", response.getBody().get("closedReason"));

        List<BookingAvailability> slots = slotsFrom(response);
        int lastHour = date.getDayOfWeek() == DayOfWeek.SUNDAY ? 19 : 21;
        assertEquals(lastHour - 8 + 1, slots.size());
        assertEquals("08:00", slots.get(0).getTime());
    }

    // FAILURE: a closed weekday explains itself instead of returning bookable rows
    @Test
    void AvailabilityFeedMarksMondayClosed() {
        LocalDate monday = LocalDate.now().with(DayOfWeek.MONDAY).plusWeeks(1);

        ResponseEntity<Map<String, Object>> response =
                reservationController.availability(monday.toString(), sessionFor(customer(1L)));

        assertEquals(200, response.getStatusCode().value());
        assertTrue(String.valueOf(response.getBody().get("closedReason")).contains("Monday"));
        for (BookingAvailability s : slotsFrom(response)) {
            assertFalse(s.isBookable());
        }
    }

    // FAILURE: guests get 401 and a malformed date gets 400, never a 500
    @Test
    void AvailabilityFeedRejectsGuestsAndBadDates() {
        assertEquals(401, reservationController
                .availability(LocalDate.now().toString(), new MockHttpSession()).getStatusCode().value());
        assertEquals(400, reservationController
                .availability("not-a-date", sessionFor(customer(1L))).getStatusCode().value());
    }

    // SUCCESS: the feed subtracts seats already held in that hour
    @Test
    void AvailabilityFeedSubtractsBookedSeats() {
        BookingSettings settings = new BookingSettings();
        settings.setMaxCoversPerSlot(10);
        when(bookingSettingsRepository.findById(1L)).thenReturn(Optional.of(settings));

        LocalDate date = nextOpenDate();
        Booking held = validBooking();
        held.setDate(date);
        held.setTime(LocalTime.of(12, 0));
        held.setPartySize(4);
        held.setStatus("confirmed");
        when(bookingRepository.findByDateAndTimeGreaterThanEqualAndTimeLessThan(
                eq(date), eq(LocalTime.of(12, 0)), eq(LocalTime.of(13, 0))))
                .thenReturn(List.of(held));

        List<BookingAvailability> slots = slotsFrom(
                reservationController.availability(date.toString(), sessionFor(customer(1L))));

        assertEquals(6, slotAt(slots, 12).getSeatsLeft());
        assertEquals(10, slotAt(slots, 13).getSeatsLeft());   // neighbouring hour untouched
    }

    // SUCCESS: hours already begun today are not bookable; later hours still are.
    // Asserted as a property so the test is correct at any time of day it runs.
    @Test
    void TodaysStartedHoursAreNotBookable() {
        assumeTrue(LocalDate.now().getDayOfWeek() != DayOfWeek.MONDAY,
                "today is a closed weekday, so every hour is unavailable anyway");

        int currentHour = LocalTime.now().getHour();
        List<BookingAvailability> slots = slotsFrom(
                reservationController.availability(LocalDate.now().toString(), sessionFor(customer(1L))));

        for (BookingAvailability s : slots) {
            if (s.getHour() <= currentHour) {
                assertFalse(s.isBookable(), "hour " + s.getHour() + " has already started");
            } else {
                assertTrue(s.isBookable(), "hour " + s.getHour() + " is still ahead");
            }
        }
    }

    // ---------- Story 2.15: the bug fix -- an hour already begun cannot be booked ----------

    @Test
    void BookingAnHourAlreadyStartedTodayIsRejected() {
        // 08:00 is always inside opening hours; it has certainly begun once it is 09:00.
        assumeTrue(LocalTime.now().getHour() >= 9, "no opening hour has started yet today");
        assumeTrue(LocalDate.now().getDayOfWeek() != DayOfWeek.MONDAY, "restaurant closed today");

        Booking attempt = validBooking();
        attempt.setDate(LocalDate.now());
        attempt.setTime(LocalTime.of(8, 0));

        Model model = new ExtendedModelMap();
        String view = reservationController.submitBooking(attempt, sessionFor(customer(1L)), model);

        assertEquals("reservations", view);
        assertTrue(String.valueOf(model.getAttribute("errorMessage")).contains("already started"));
        verify(bookingRepository, never()).save(any());
    }

    // ---------- Story 2.15: guards the fix for the wiped input boxes ----------

    // The form must always arrive with its own values and a populated panel,
    // otherwise the date/time boxes render empty.
    @Test
    void BookingFormArrivesWithPanelAndPrefilledValues() throws Exception {
        mockMvc.perform(get("/reservations").session(sessionFor(customer(1L))))
                .andExpect(status().isOk())
                .andExpect(model().attributeExists("availability"))
                .andExpect(model().attributeExists("availabilityDateLabel"))
                .andExpect(model().attributeExists("closedReason"))
                .andExpect(model().attributeExists("formDate"))
                .andExpect(model().attributeExists("formTime"))
                .andExpect(model().attribute("formParty", 2));
    }

    // ---------- Story 2.10: one-off closed dates and weekly closures ----------

    // FAILURE: a date the admin closed cannot be booked, and the reason is named
    @Test
    void BlackoutDateBlocksBooking() {
        LocalDate date = nextOpenDate();
        when(blackoutDateRepository.findByDate(date))
                .thenReturn(Optional.of(new BlackoutDate(date, "Private event")));

        Booking attempt = validBooking();
        attempt.setDate(date);

        Model model = new ExtendedModelMap();
        String view = reservationController.submitBooking(attempt, sessionFor(customer(1L)), model);

        assertEquals("reservations", view);
        assertTrue(String.valueOf(model.getAttribute("errorMessage")).contains("Private event"));
        verify(bookingRepository, never()).save(any());
    }

    // FAILURE: the panel explains the closure instead of offering hours
    @Test
    void BlackoutDateAppearsInAvailabilityFeed() {
        LocalDate date = nextOpenDate();
        when(blackoutDateRepository.findByDate(date))
                .thenReturn(Optional.of(new BlackoutDate(date, "Private event")));

        ResponseEntity<Map<String, Object>> response =
                reservationController.availability(date.toString(), sessionFor(customer(1L)));

        assertEquals(200, response.getStatusCode().value());
        assertTrue(String.valueOf(response.getBody().get("closedReason")).contains("Private event"));
        for (BookingAvailability s : slotsFrom(response)) {
            assertFalse(s.isBookable());
        }
    }

    // FAILURE: any weekday the admin closes is refused, not just Monday
    @Test
    void CustomWeeklyClosureBlocksBooking() {
        when(weeklyClosureRepository.findByDayOfWeek(DayOfWeek.SUNDAY))
                .thenReturn(Optional.of(new WeeklyClosure(DayOfWeek.SUNDAY, "Staff training")));

        LocalDate sunday = LocalDate.now().with(DayOfWeek.SUNDAY).plusWeeks(1);
        Booking attempt = validBooking();
        attempt.setDate(sunday);
        attempt.setTime(LocalTime.of(12, 0));

        Model model = new ExtendedModelMap();
        String view = reservationController.submitBooking(attempt, sessionFor(customer(1L)), model);

        assertEquals("reservations", view);
        assertTrue(String.valueOf(model.getAttribute("errorMessage")).contains("Staff training"));
        verify(bookingRepository, never()).save(any());
    }

    // FAILURE: the panel names the custom weekday closure too
    @Test
    void CustomWeeklyClosureAppearsInAvailabilityFeed() {
        when(weeklyClosureRepository.findByDayOfWeek(DayOfWeek.SUNDAY))
                .thenReturn(Optional.of(new WeeklyClosure(DayOfWeek.SUNDAY, "Staff training")));

        LocalDate sunday = LocalDate.now().with(DayOfWeek.SUNDAY).plusWeeks(1);
        ResponseEntity<Map<String, Object>> response =
                reservationController.availability(sunday.toString(), sessionFor(customer(1L)));

        String reason = String.valueOf(response.getBody().get("closedReason"));
        assertTrue(reason.contains("Sunday"));
        assertTrue(reason.contains("Staff training"));
    }

    // SUCCESS: the weekday rule genuinely comes from the database now. Reopening
    // Monday makes it bookable -- something the old hardcoded check could never do.
    @Test
    void ReopenedWeekdayCanBeBooked() {
        when(weeklyClosureRepository.findByDayOfWeek(DayOfWeek.MONDAY)).thenReturn(Optional.empty());

        LocalDate monday = LocalDate.now().with(DayOfWeek.MONDAY).plusWeeks(1);
        Booking attempt = validBooking();
        attempt.setDate(monday);
        attempt.setTime(LocalTime.of(12, 0));

        Model model = new ExtendedModelMap();
        String view = reservationController.submitBooking(attempt, sessionFor(customer(1L)), model);

        assertEquals("redirect:/reservations?success=true", view);
        verify(bookingRepository).save(attempt);
    }
}