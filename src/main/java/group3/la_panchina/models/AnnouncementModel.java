package group3.la_panchina.models;

import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

@Entity 
@Table (name = "anouncements")
public class AnnouncementModel {

    @Id 
    @GeneratedValue ( strategy = GenerationType.IDENTITY)
    private Long id;

    @NotBlank (message = "Announcement can not be empty")
    @Size (max = 280, message = "Maximun of 280 characters")
    @Column (length = 280)
    private String message;

    private LocalDateTime createdAt;


    public AnnouncementModel() {}

    public AnnouncementModel(String message){
        this.message = message;
    }

    @PrePersist 
    void onCreate() {
        if (createdAt == null) createdAt = LocalDateTime.now();
    }

    public Long getId() { return id; }

    public void setId(Long id) { this.id = id; }

    public String getMessage() { return message; }

    public void setMessage(String message) { this.message = message; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
