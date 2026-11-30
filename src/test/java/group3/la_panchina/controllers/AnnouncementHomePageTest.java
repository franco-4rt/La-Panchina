package group3.la_panchina.controllers;

import java.time.LocalDateTime;
import java.util.Optional;

import org.hamcrest.Matchers;
import org.junit.jupiter.api.Test;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

import group3.la_panchina.models.AnnouncementModel;
import group3.la_panchina.models.User;
import group3.la_panchina.repositories.AnnouncementRepository;
import group3.la_panchina.repositories.MenuItemRepository;

@WebMvcTest(HomeController.class)
class AnnouncementHomePageTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private MenuItemRepository menuRepo;

    @MockitoBean
    private AnnouncementRepository announcementRepo;

    private AnnouncementModel announcement(String message) {
        AnnouncementModel a = new AnnouncementModel(message);
        a.setId(1L);
        a.setCreatedAt(LocalDateTime.of(2026, 11, 28, 10, 0));
        return a;
    }

    private MockHttpSession sessionFor(String role) {
        MockHttpSession session = new MockHttpSession();
        session.setAttribute("session_user", new User("Test", "t@test.com", "pw", role));
        return session;
    }

    @Test
    void visitorWithoutLoginSeesTheLatestAnnouncement() throws Exception {
        when(announcementRepo.findFirstByOrderByCreatedAtDesc())
            .thenReturn(Optional.of(announcement("Closed on Monday")));

        mockMvc.perform(get("/"))
            .andExpect(status().isOk())
            .andExpect(view().name("index"))
            .andExpect(content().string(Matchers.containsString("announcement-section")))
            .andExpect(content().string(Matchers.containsString("Closed on Monday")));
    }

    @Test
    void loggedInCustomerSeesTheLatestAnnouncement() throws Exception {
        when(announcementRepo.findFirstByOrderByCreatedAtDesc())
            .thenReturn(Optional.of(announcement("Pizza night on Friday")));

        mockMvc.perform(get("/").session(sessionFor("CUSTOMER")))
            .andExpect(status().isOk())
            .andExpect(content().string(Matchers.containsString("Pizza night on Friday")));
    }

    @Test
    void adminAlsoSeesTheAnnouncementOnTheHomePage() throws Exception {
        when(announcementRepo.findFirstByOrderByCreatedAtDesc())
            .thenReturn(Optional.of(announcement("Staff meeting at noon")));

        mockMvc.perform(get("/").session(sessionFor("ADMIN")))
            .andExpect(content().string(Matchers.containsString("Staff meeting at noon")));
    }

    @Test
    void homePageAsksTheRepositoryForTheLatestAndPassesItToTheView() throws Exception {
        AnnouncementModel latest = announcement("Latest news");
        when(announcementRepo.findFirstByOrderByCreatedAtDesc()).thenReturn(Optional.of(latest));

        mockMvc.perform(get("/"))
            .andExpect(model().attribute("announcement", Matchers.sameInstance(latest)));
        verify(announcementRepo).findFirstByOrderByCreatedAtDesc();
    }

    @Test
    void cardShowsThePostedYear() throws Exception {
        when(announcementRepo.findFirstByOrderByCreatedAtDesc())
            .thenReturn(Optional.of(announcement("Dated news")));

        mockMvc.perform(get("/"))
            .andExpect(content().string(Matchers.containsString("2026")));
    }

    @Test
    void noCardIsRenderedWhenThereAreNoAnnouncements() throws Exception {
        when(announcementRepo.findFirstByOrderByCreatedAtDesc()).thenReturn(Optional.empty());

        mockMvc.perform(get("/"))
            .andExpect(status().isOk())
            .andExpect(model().attribute("announcement", Matchers.nullValue()))
            .andExpect(content().string(Matchers.not(Matchers.containsString("announcement-section"))));
    }

    @Test
    void announcementTextIsEscapedSoItCannotInjectHtml() throws Exception {
        when(announcementRepo.findFirstByOrderByCreatedAtDesc())
            .thenReturn(Optional.of(announcement("<script>alert(1)</script>")));

        mockMvc.perform(get("/"))
            .andExpect(content().string(Matchers.not(Matchers.containsString("<script>alert(1)</script>"))))
            .andExpect(content().string(Matchers.containsString("&lt;script&gt;alert(1)&lt;/script&gt;")));
    }

    @Test
    void customerAndVisitorGetNoDeleteControlOnTheCard() throws Exception {
        when(announcementRepo.findFirstByOrderByCreatedAtDesc())
            .thenReturn(Optional.of(announcement("Read only")));

        mockMvc.perform(get("/"))
            .andExpect(content().string(Matchers.not(Matchers.containsString("/admin/announcements/delete"))));
        mockMvc.perform(get("/").session(sessionFor("CUSTOMER")))
            .andExpect(content().string(Matchers.not(Matchers.containsString("/admin/announcements/delete"))));
    }

    @Test
    void navbarShowsTheAnnouncementsLinkToAnAdminOnly() throws Exception {
        mockMvc.perform(get("/").session(sessionFor("ADMIN")))
            .andExpect(content().string(Matchers.containsString("/admin/announcements")));
        mockMvc.perform(get("/").session(sessionFor("CUSTOMER")))
            .andExpect(content().string(Matchers.not(Matchers.containsString("/admin/announcements"))));
        mockMvc.perform(get("/"))
            .andExpect(content().string(Matchers.not(Matchers.containsString("/admin/announcements"))));
    }
}
