package group3.la_panchina.models;

import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

@Entity 
@Table (name="review")
public class Review { 

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long rid; //review id

    @OneToOne //One review can only be associated to One user
    @JoinColumn(name = "user_id", nullable = false, unique = true)
    private User appUser;

    @NotNull(message = "Choose a valid rating")
    @Min(value = 1, message = "Choose a Number between 1-5")
    @Max(value = 5, message = "choose a Number between 1-5")
    private Integer rating;

    @Size(max = 500, message = "Characters must not exceed 500 characters")
    private String comment;

    @Column(nullable = false) //to prevent any accidents/errors this column will not be 
    // allowed to have a null value.
    private boolean pinned = false;


    private LocalDateTime createdAt;
    private LocalDateTime updatedAt; 

    @PrePersist // runs before being first inserted in the database
    protected void onCreate(){ // iteration1 used two LocalDateTime.now making it so that the
        //value of createdAt and updatedAt will never be the same values ever. So it was changed
        LocalDateTime now = LocalDateTime.now();
        createdAt = now;
        updatedAt = now;
    }

    //iteration 3: update is no longer done automatically as to not disturb the db when changing
    // the pinned variable.
    public void onUpdate(){
        updatedAt = LocalDateTime.now();
    }

    public Review(){
    }

    public Review(User appUser, String comment, Integer rating) {
        this.appUser = appUser;
        this.comment = comment;
        this.rating = rating;
    }

    public Long getRid() {
        return rid;
    }

    public User getAppUser() {
            return appUser;
    }

    public String getComment(){
        return comment;
    }

    public Integer getRating(){
        return rating;
    }

    public LocalDateTime getCreatedAt(){
        return createdAt;
    }

    public LocalDateTime getUpdatedAt(){
        return updatedAt;
    }

    public boolean isPinned() {
        return pinned;
    }

    public void setRId(Long rid) {
        this.rid = rid;
    }

    public void setUser(User appUser){
        this.appUser = appUser;
    }

    public void setRating(Integer rating){
        this.rating = rating;
    }

    public void setComment(String comment){
        this.comment = comment;
    }

    public void setPinned(boolean pinned) {
        this.pinned = pinned;
    }


}
