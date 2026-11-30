package group3.la_panchina.repositories;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;

import group3.la_panchina.models.AnnouncementModel;

@DataJpaTest
class AnnouncementRepositoryTest {
    @Autowired
    private AnnouncementRepository repo;

    private AnnouncementModel saved(String message, LocalDateTime createdAt) {
        AnnouncementModel a = new AnnouncementModel(message);
        a.setCreatedAt(createdAt);
        return repo.saveAndFlush(a);
    }

    @Test
    void saveAssignsAnId() {
        AnnouncementModel a = repo.saveAndFlush(new AnnouncementModel("Hello"));
        assertNotNull(a.getId());
    }

    @Test
    void createdAtIsFilledInAutomaticallyOnSave() {
        AnnouncementModel a = repo.saveAndFlush(new AnnouncementModel("Hello"));
        assertNotNull(a.getCreatedAt());
    }

    @Test
    void anExplicitCreatedAtIsKept() {
        LocalDateTime when = LocalDateTime.of(2026, 1, 15, 9, 30);
        AnnouncementModel a = saved("Old news", when);
        assertEquals(when, repo.findById(a.getId()).orElseThrow().getCreatedAt());
    }

    @Test
    void findFirstReturnsTheNewestAnnouncement() {
        saved("Oldest", LocalDateTime.of(2026, 1, 1, 9, 0));
        saved("Newest", LocalDateTime.of(2026, 3, 1, 9, 0));
        saved("Middle", LocalDateTime.of(2026, 2, 1, 9, 0));

        Optional<AnnouncementModel> latest = repo.findFirstByOrderByCreatedAtDesc();

        assertTrue(latest.isPresent());
        assertEquals("Newest", latest.get().getMessage());
    }

    @Test
    void findFirstIsEmptyWhenThereAreNoAnnouncements() {
        assertTrue(repo.findFirstByOrderByCreatedAtDesc().isEmpty());
    }

    @Test
    void findAllReturnsNewestFirst() {
        saved("Oldest", LocalDateTime.of(2026, 1, 1, 9, 0));
        saved("Newest", LocalDateTime.of(2026, 3, 1, 9, 0));
        saved("Middle", LocalDateTime.of(2026, 2, 1, 9, 0));

        List<AnnouncementModel> all = repo.findAllByOrderByCreatedAtDesc();

        assertEquals(List.of("Newest", "Middle", "Oldest"),
            all.stream().map(AnnouncementModel::getMessage).toList());
    }

    @Test
    void aMessageOfMaxLengthIsStoredFull() {
        String text = "a".repeat(280);
        AnnouncementModel a = repo.saveAndFlush(new AnnouncementModel(text));
        assertEquals(text, repo.findById(a.getId()).orElseThrow().getMessage());
    }

    @Test
    void deleteByIdRemovesTheAnnouncement() {
        AnnouncementModel a = repo.saveAndFlush(new AnnouncementModel("To delete"));

        repo.deleteById(a.getId());
        repo.flush();

        assertTrue(repo.findById(a.getId()).isEmpty());
        assertEquals(0, repo.count());
    }
}
