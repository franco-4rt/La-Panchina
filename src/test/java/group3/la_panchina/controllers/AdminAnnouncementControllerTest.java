package group3.la_panchina.controllers;

import java.time.LocalDateTime;
import java.util.List;

import org.hamcrest.Matchers;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

import group3.la_panchina.models.AnnouncementModel;
import group3.la_panchina.models.User;
import group3.la_panchina.repositories.AnnouncementRepository;

@WebMvcTest(AdminAnnouncementController.class)
class AdminAnnouncementControllerTest {

    @Autowired
    private MockMvc mockMvc;
    
    @MockitoBean
    private AnnouncementRepository repo;
    
    private MockHttpSession sessionFor(String role) {
        MockHttpSession session = new MockHttpSession();
        session.setAttribute("session_user", new User("Test", "t@test.com", "pw", role));
        return session;
    }

    private MockHttpServletRequestBuilder postAs(String role, String message) {
        return post("/admin/announcements")
        .session(sessionFor(role))
        .param ("message", message);
    }

    @Test 
    void listRedirectsToLoginWhenLoggedOut() throws Exception {
        mockMvc.perform(get("/admin/announcements"))
            .andExpect(redirectedUrl("/login"));
        verifyNoInteractions(repo);
    }

    @Test 
    void listRedirectsToLoginForCustomer() throws Exception {
        mockMvc.perform(get("/admin/announcements").session(sessionFor("CUSTOMER")))
            .andExpect(redirectedUrl("/login"));
        verifyNoInteractions(repo);
    }

    @Test
    void postBlockedForCustomer() throws Exception {
        mockMvc.perform(postAs("CUSTOMER", "Hacked"))
            .andExpect(redirectedUrl("/login"));
        verify(repo, never()).save(any());
    }

    @Test 
    void postIsBlockedWhenLoggedOut() throws Exception {
        mockMvc.perform(post("/admin/announcements").param("message", "Hacked"))
            .andExpect(redirectedUrl("/login"));
        verify(repo, never()).save(any());
    }

    @Test 
    void deleteIsBlockedForCustomer() throws Exception {
        mockMvc.perform(post("/admin/announcements/delete/5").session(sessionFor("CUSTOMER")))
            .andExpect(redirectedUrl("/login"));
        verify(repo, never()).save(any());
    }

    @Test 
    void deleteIsBlockedWhenLoggedOut() throws Exception {
        mockMvc.perform(post("/admin/announcements/delete/5").session(sessionFor("CUSTOMER")))
            .andExpect(redirectedUrl("/login"));
        verify(repo, never()).save(any());
    }

    @Test
    void adminSeesExistingAnnouncementsInTheList() throws Exception {
        AnnouncementModel existing = new AnnouncementModel("Closed on Monday");
        existing.setId(7L);
        existing.setCreatedAt(LocalDateTime.of(2026, 11, 28, 10, 0));
        when(repo.findAllByOrderByCreatedAtDesc()).thenReturn(List.of(existing));

        mockMvc.perform(get("/admin/announcements").session(sessionFor("ADMIN")))
            .andExpect(status().isOk())
            .andExpect(content().string(Matchers.containsString("Closed on Monday")));
    }

    @Test
    void validPostSavesTheMessageAndRedirectsToTheList() throws Exception {
        mockMvc.perform(postAs("ADMIN", "Pizza night on Friday"))
            .andExpect(redirectedUrl("/admin/announcements"));

        ArgumentCaptor<AnnouncementModel> captor = ArgumentCaptor.forClass(AnnouncementModel.class);
        verify(repo).save(captor.capture());
        assertEquals("Pizza night on Friday", captor.getValue().getMessage());
    }

    @Test
    void postIgnoresIdSentByClient() throws Exception {
        mockMvc.perform(postAs("ADMIN", "Hello").param("id", "99"))
            .andExpect(redirectedUrl("/admin/announcements"));

        ArgumentCaptor<AnnouncementModel> captor = ArgumentCaptor.forClass(AnnouncementModel.class);
        verify(repo).save(captor.capture());
        assertNull(captor.getValue().getId());
    }

    @Test
    void messageOfMaxIsSaved() throws Exception {
        mockMvc.perform(postAs("ADMIN", "a".repeat(280)))
            .andExpect(redirectedUrl("/admin/announcements"));
        verify(repo).save(any(AnnouncementModel.class));
    }

    @Test
    void blankMessageReShowsTheFormWithAnError() throws Exception {
        mockMvc.perform(postAs("ADMIN", ""))
            .andExpect(status().isOk())
            .andExpect(view().name("adminAnnouncements"))
            .andExpect(model().attributeHasFieldErrors("announcement", "message"));
        verify(repo, never()).save(any());
    }

    @Test
    void whitespaceOnlyMessageIsRejected() throws Exception {
        mockMvc.perform(postAs("ADMIN", "     "))
            .andExpect(view().name("adminAnnouncements"))
            .andExpect(model().attributeHasFieldErrors("announcement", "message"));
        verify(repo, never()).save(any());
    }

    @Test
    void missingMessageIsRejected() throws Exception {
        mockMvc.perform(post("/admin/announcements").session(sessionFor("ADMIN")))
            .andExpect(view().name("adminAnnouncements"))
            .andExpect(model().attributeHasFieldErrors("announcement", "message"));
        verify(repo, never()).save(any());
    }

    @Test
    void messageOverMaxiIsRejected() throws Exception {
        mockMvc.perform(postAs("ADMIN", "a".repeat(281)))
            .andExpect(view().name("adminAnnouncements"))
            .andExpect(model().attributeHasFieldErrors("announcement", "message"));
        verify(repo, never()).save(any());
    }

    @Test
    void deleteRemovesAndRedirectsToTheList() throws Exception {
        mockMvc.perform(post("/admin/announcements/delete/5").session(sessionFor("ADMIN")))
            .andExpect(redirectedUrl("/admin/announcements"));
        verify(repo).deleteById(5L);
    }
}
