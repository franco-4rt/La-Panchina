package group3.la_panchina.services;

import static org.hamcrest.Matchers.containsString;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import group3.la_panchina.controllers.AdminController;
import group3.la_panchina.models.User;
import group3.la_panchina.repositories.UserRepository;

@WebMvcTest(AdminController.class)
class AdminDashboardLinkTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private UserRepository userRepository;

    private MockHttpSession sessionFor(String role) {
        MockHttpSession session = new MockHttpSession();
        session.setAttribute("session_user", new User("Test", "t@test.com", "pw", role));
        return session;
    }

    @Test
    void adminDashboardShowsTheAnnouncementsLink() throws Exception {
        mockMvc.perform(get("/admin").session(sessionFor("ADMIN")))
            .andExpect(status().isOk())
            .andExpect(content().string(containsString("/admin/announcements")));
    }
}