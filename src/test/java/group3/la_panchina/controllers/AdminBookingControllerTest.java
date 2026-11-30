package group3.la_panchina.controllers;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.servlet.view.InternalResourceViewResolver;

import group3.la_panchina.models.Booking;
import group3.la_panchina.models.BookingSettings;
import group3.la_panchina.models.User;
import group3.la_panchina.repositories.BookingRepository;
import group3.la_panchina.repositories.BookingSettingsRepository;
import group3.la_panchina.repositories.BlackoutDateRepository;
import group3.la_panchina.repositories.WeeklyClosureRepository;
import group3.la_panchina.models.BlackoutDate;
import group3.la_panchina.models.WeeklyClosure;

import java.time.DayOfWeek;
import java.time.LocalDate;



public class AdminBookingControllerTest {

    private MockMvc mockMvc;
    private AdminBookingController adminBookingController;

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
        adminBookingController = new AdminBookingController(
                bookingRepository, bookingSettingsRepository, blackoutDateRepository, weeklyClosureRepository);

        when(bookingSettingsRepository.findById(1L)).thenReturn(Optional.of(new BookingSettings()));

        InternalResourceViewResolver viewResolver = new InternalResourceViewResolver();
        viewResolver.setPrefix("/templates/");
        viewResolver.setSuffix(".html");

        mockMvc = MockMvcBuilders.standaloneSetup(adminBookingController)
                .setViewResolvers(viewResolver)
                .build();
    }

    // ---------- helpers ----------

    private User admin() {
        User u = new User("Admin", "admin@lapanchina.com", "secret", "ADMIN");
        u.setId(1L);
        return u;
    }

    private User customer() {
        User u = new User("Test Customer", "customer@test.com", "secret", "CUSTOMER");
        u.setId(2L);
        return u;
    }

    private MockHttpSession sessionFor(User u) {
        MockHttpSession session = new MockHttpSession();
        session.setAttribute("session_user", u);
        return session;
    }

    private Booking pendingBooking(Long id) {
        Booking b = new Booking();
        b.setId(id);
        b.setName("Test Customer");
        b.setStatus("pending");
        return b;
    }

    // ---------- Story 2.2: viewing the admin list ----------

    @Test
    void AdminBookingsAsGuestRedirectsToLogin() throws Exception {
        mockMvc.perform(get("/admin/bookings"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login"));

        verify(bookingRepository, never()).findAll();
    }

    @Test
    void AdminBookingsAsCustomerRedirectsToLogin() throws Exception {
        mockMvc.perform(get("/admin/bookings").session(sessionFor(customer())))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login"));

        verify(bookingRepository, never()).findAll();
    }

    @Test
    void AdminBookingsAsAdminReturnsAdminBookingsView() throws Exception {
        List<Booking> bookingList = List.of(pendingBooking(1L));
        when(bookingRepository.findAll()).thenReturn(bookingList);

        mockMvc.perform(get("/admin/bookings").session(sessionFor(admin())))
                .andExpect(status().isOk())
                .andExpect(view().name("admin-bookings"))
                .andExpect(model().attribute("bookings", bookingList))
                .andExpect(header().string("Cache-Control", "no-cache, no-store, must-revalidate"));

        verify(bookingRepository).findAll();
    }

    // ---------- Story 2.2: confirm / cancel ----------

    @Test
    void AdminConfirmsPendingBooking() throws Exception {
        Booking booking = pendingBooking(1L);
        when(bookingRepository.findById(1L)).thenReturn(Optional.of(booking));

        mockMvc.perform(post("/admin/bookings/1/status")
                        .param("status", "confirmed")
                        .session(sessionFor(admin())))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin/bookings"));

        assertEquals("confirmed", booking.getStatus());
        verify(bookingRepository).save(booking);
    }

    @Test
    void AdminCancelsPendingBooking() throws Exception {
        Booking booking = pendingBooking(1L);
        when(bookingRepository.findById(1L)).thenReturn(Optional.of(booking));

        mockMvc.perform(post("/admin/bookings/1/status")
                        .param("status", "cancelled")
                        .session(sessionFor(admin())))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin/bookings"));

        assertEquals("cancelled", booking.getStatus());
        verify(bookingRepository).save(booking);
    }

    // FAILURE: an arbitrary status value must never reach the database
    @Test
    void AdminInvalidStatusIsRejected() throws Exception {
        Booking booking = pendingBooking(1L);
        when(bookingRepository.findById(1L)).thenReturn(Optional.of(booking));

        mockMvc.perform(post("/admin/bookings/1/status")
                        .param("status", "banana")
                        .session(sessionFor(admin())))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin/bookings"));

        assertEquals("pending", booking.getStatus());
        verify(bookingRepository, never()).save(any());
    }

    // FAILURE (security): customer cannot change any booking status
    @Test
    void CustomerCannotUpdateBookingStatus() throws Exception {
        mockMvc.perform(post("/admin/bookings/1/status")
                        .param("status", "confirmed")
                        .session(sessionFor(customer())))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login"));

        verify(bookingRepository, never()).save(any());
    }

    // ---------- Story 2.4: admin-controlled booking window ----------

    @Test
    void AdminViewsBookingSettings() throws Exception {
        mockMvc.perform(get("/admin/bookings/settings").session(sessionFor(admin())))
                .andExpect(status().isOk())
                .andExpect(view().name("admin-booking-settings"))
                .andExpect(model().attributeExists("settings"));
    }

    @Test
    void AdminSavesValidBookingWindow() throws Exception {
        mockMvc.perform(post("/admin/bookings/settings")
                        .param("maxDaysAhead", "30")
                        .session(sessionFor(admin())))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin/bookings/settings"));

        // Capture what was actually written to the database
        ArgumentCaptor<BookingSettings> captor = ArgumentCaptor.forClass(BookingSettings.class);
        verify(bookingSettingsRepository).save(captor.capture());
        assertEquals(30, captor.getValue().getMaxDaysAhead());
    }

    @Test
    void AdminBookingWindowBelowMinimumIsRejected() throws Exception {
        mockMvc.perform(post("/admin/bookings/settings")
                        .param("maxDaysAhead", "0")
                        .session(sessionFor(admin())))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin/bookings/settings"));

        verify(bookingSettingsRepository, never()).save(any());
    }

    @Test
    void AdminBookingWindowAboveMaximumIsRejected() throws Exception {
        mockMvc.perform(post("/admin/bookings/settings")
                        .param("maxDaysAhead", "400")
                        .session(sessionFor(admin())))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin/bookings/settings"));

        verify(bookingSettingsRepository, never()).save(any());
    }

    @Test
    void CustomerCannotViewBookingSettings() throws Exception {
        mockMvc.perform(get("/admin/bookings/settings").session(sessionFor(customer())))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login"));
    }

    @Test
    void CustomerCannotSaveBookingSettings() throws Exception {
        mockMvc.perform(post("/admin/bookings/settings")
                        .param("maxDaysAhead", "30")
                        .session(sessionFor(customer())))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login"));

        verify(bookingSettingsRepository, never()).save(any());
    }

    // ---------- Story 2.14: saving and validating the party ceiling ----------

    // SUCCESS: all three rules are written to the settings row
    @Test
    void AdminSavesAllThreeBookingRules() throws Exception {
        mockMvc.perform(post("/admin/bookings/settings")
                        .param("maxDaysAhead", "45")
                        .param("maxCoversPerSlot", "30")
                        .param("maxPartySize", "10")
                        .session(sessionFor(admin())))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin/bookings/settings"));

        ArgumentCaptor<BookingSettings> captor = ArgumentCaptor.forClass(BookingSettings.class);
        verify(bookingSettingsRepository).save(captor.capture());
        assertEquals(45, captor.getValue().getMaxDaysAhead());
        assertEquals(30, captor.getValue().getMaxCoversPerSlot());
        assertEquals(10, captor.getValue().getMaxPartySize());
    }

    // FAILURE (cross-rule): a party bigger than the hour's capacity is impossible to seat
    @Test
    void PartyLargerThanHourlyCapacityIsRejected() throws Exception {
        mockMvc.perform(post("/admin/bookings/settings")
                        .param("maxDaysAhead", "60")
                        .param("maxCoversPerSlot", "8")
                        .param("maxPartySize", "12")
                        .session(sessionFor(admin())))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin/bookings/settings"));

        verify(bookingSettingsRepository, never()).save(any());
    }

    // FAILURE: zero guests is not a party
    @Test
    void PartySizeOfZeroIsRejected() throws Exception {
        mockMvc.perform(post("/admin/bookings/settings")
                        .param("maxDaysAhead", "60")
                        .param("maxCoversPerSlot", "40")
                        .param("maxPartySize", "0")
                        .session(sessionFor(admin())))
                .andExpect(status().is3xxRedirection());

        verify(bookingSettingsRepository, never()).save(any());
    }

    // ---------- Story 2.10: managing closed days ----------

    @Test
    void AdminViewsClosedDaysPage() throws Exception {
        mockMvc.perform(get("/admin/bookings/closures").session(sessionFor(admin())))
                .andExpect(status().isOk())
                .andExpect(view().name("admin-booking-closures"))
                .andExpect(model().attributeExists("weeklyClosures"))
                .andExpect(model().attributeExists("closures"))
                .andExpect(model().attributeExists("today"));
    }

    // FAILURE (security): neither a guest nor a customer may see the closures page
    @Test
    void NonAdminsCannotViewClosedDays() throws Exception {
        mockMvc.perform(get("/admin/bookings/closures"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login"));

        mockMvc.perform(get("/admin/bookings/closures").session(sessionFor(customer())))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login"));
    }

    // SUCCESS: a valid future date is stored with its reason
    @Test
    void AdminAddsClosedDate() throws Exception {
        LocalDate date = LocalDate.now().plusDays(10);

        mockMvc.perform(post("/admin/bookings/closures")
                        .param("date", date.toString())
                        .param("reason", "Private event")
                        .session(sessionFor(admin())))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin/bookings/closures"));

        ArgumentCaptor<BlackoutDate> captor = ArgumentCaptor.forClass(BlackoutDate.class);
        verify(blackoutDateRepository).save(captor.capture());
        assertEquals(date, captor.getValue().getDate());
        assertEquals("Private event", captor.getValue().getReason());
    }

    // FAILURE: a malformed date must be refused, never crash
    @Test
    void AdminCannotAddMalformedClosedDate() throws Exception {
        mockMvc.perform(post("/admin/bookings/closures")
                        .param("date", "not-a-date")
                        .param("reason", "Private event")
                        .session(sessionFor(admin())))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin/bookings/closures"));

        verify(blackoutDateRepository, never()).save(any());
    }

    // FAILURE: closing a date that has already gone by changes nothing
    @Test
    void AdminCannotAddClosedDateInThePast() throws Exception {
        mockMvc.perform(post("/admin/bookings/closures")
                        .param("date", LocalDate.now().minusDays(1).toString())
                        .param("reason", "Private event")
                        .session(sessionFor(admin())))
                .andExpect(status().is3xxRedirection());

        verify(blackoutDateRepository, never()).save(any());
    }

    // FAILURE: one closure per date, so a duplicate is refused with a message
    @Test
    void AdminCannotAddDuplicateClosedDate() throws Exception {
        LocalDate date = LocalDate.now().plusDays(10);
        when(blackoutDateRepository.existsByDate(date)).thenReturn(true);

        mockMvc.perform(post("/admin/bookings/closures")
                        .param("date", date.toString())
                        .param("reason", "Private event")
                        .session(sessionFor(admin())))
                .andExpect(status().is3xxRedirection());

        verify(blackoutDateRepository, never()).save(any());
    }

    // FAILURE: customers see the reason, so it cannot be blank
    @Test
    void AdminCannotAddClosedDateWithoutReason() throws Exception {
        mockMvc.perform(post("/admin/bookings/closures")
                        .param("date", LocalDate.now().plusDays(10).toString())
                        .param("reason", "   ")
                        .session(sessionFor(admin())))
                .andExpect(status().is3xxRedirection());

        verify(blackoutDateRepository, never()).save(any());
    }

    // SUCCESS: reopening removes the closure
    @Test
    void AdminReopensClosedDate() throws Exception {
        BlackoutDate closure = new BlackoutDate(LocalDate.now().plusDays(10), "Private event");
        closure.setId(7L);
        when(blackoutDateRepository.findById(7L)).thenReturn(Optional.of(closure));

        mockMvc.perform(post("/admin/bookings/closures/7/delete").session(sessionFor(admin())))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin/bookings/closures"));

        verify(blackoutDateRepository).delete(closure);
    }

    // FAILURE: deleting something already gone must not blow up
    @Test
    void AdminReopenMissingClosedDateDoesNothing() throws Exception {
        when(blackoutDateRepository.findById(99L)).thenReturn(Optional.empty());

        mockMvc.perform(post("/admin/bookings/closures/99/delete").session(sessionFor(admin())))
                .andExpect(status().is3xxRedirection());

        verify(blackoutDateRepository, never()).delete(any());
    }

    // SUCCESS: a weekday closure is stored as the enum plus its reason
    @Test
    void AdminAddsWeeklyClosure() throws Exception {
        mockMvc.perform(post("/admin/bookings/closures/weekly")
                        .param("dayOfWeek", "SUNDAY")
                        .param("reason", "Staff training")
                        .session(sessionFor(admin())))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin/bookings/closures"));

        ArgumentCaptor<WeeklyClosure> captor = ArgumentCaptor.forClass(WeeklyClosure.class);
        verify(weeklyClosureRepository).save(captor.capture());
        assertEquals(DayOfWeek.SUNDAY, captor.getValue().getDayOfWeek());
        assertEquals("Staff training", captor.getValue().getReason());
    }

    // FAILURE: an invented weekday name is refused, never a 500
    @Test
    void AdminCannotAddInvalidWeekday() throws Exception {
        mockMvc.perform(post("/admin/bookings/closures/weekly")
                        .param("dayOfWeek", "FUNDAY")
                        .param("reason", "Staff training")
                        .session(sessionFor(admin())))
                .andExpect(status().is3xxRedirection());

        verify(weeklyClosureRepository, never()).save(any());
    }

    // FAILURE: a weekday is either closed or open, never listed twice
    @Test
    void AdminCannotAddDuplicateWeekday() throws Exception {
        when(weeklyClosureRepository.existsByDayOfWeek(DayOfWeek.MONDAY)).thenReturn(true);

        mockMvc.perform(post("/admin/bookings/closures/weekly")
                        .param("dayOfWeek", "MONDAY")
                        .param("reason", "Regular closing day")
                        .session(sessionFor(admin())))
                .andExpect(status().is3xxRedirection());

        verify(weeklyClosureRepository, never()).save(any());
    }

    @Test
    void AdminCannotAddWeeklyClosureWithoutReason() throws Exception {
        mockMvc.perform(post("/admin/bookings/closures/weekly")
                        .param("dayOfWeek", "SUNDAY")
                        .param("reason", "  ")
                        .session(sessionFor(admin())))
                .andExpect(status().is3xxRedirection());

        verify(weeklyClosureRepository, never()).save(any());
    }

    // SUCCESS: reopening a weekday removes the recurring rule
    @Test
    void AdminReopensWeeklyClosure() throws Exception {
        WeeklyClosure closure = new WeeklyClosure(DayOfWeek.MONDAY, "Regular closing day");
        closure.setId(3L);
        when(weeklyClosureRepository.findById(3L)).thenReturn(Optional.of(closure));

        mockMvc.perform(post("/admin/bookings/closures/weekly/3/delete").session(sessionFor(admin())))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin/bookings/closures"));

        verify(weeklyClosureRepository).delete(closure);
    }

    // FAILURE (security): a customer may not change either kind of closure
    @Test
    void CustomerCannotChangeClosures() throws Exception {
        mockMvc.perform(post("/admin/bookings/closures")
                        .param("date", LocalDate.now().plusDays(10).toString())
                        .param("reason", "Private event")
                        .session(sessionFor(customer())))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login"));

        mockMvc.perform(post("/admin/bookings/closures/weekly")
                        .param("dayOfWeek", "SUNDAY")
                        .param("reason", "Staff training")
                        .session(sessionFor(customer())))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login"));

        verify(blackoutDateRepository, never()).save(any());
        verify(weeklyClosureRepository, never()).save(any());
    }
}