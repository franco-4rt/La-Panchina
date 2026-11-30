package group3.la_panchina.repositories;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import group3.la_panchina.models.AnnouncementModel;

public interface  AnnouncementRepository extends JpaRepository<AnnouncementModel, Long> {
    Optional<AnnouncementModel> findFirstByOrderByCreatedAtDesc();
    List<AnnouncementModel> findAllByOrderByCreatedAtDesc();
    
}
