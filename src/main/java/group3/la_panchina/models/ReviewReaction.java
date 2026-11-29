package group3.la_panchina.models;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

@Entity  
@Table (name="review_reaction",
        uniqueConstraints ={
            @UniqueConstraint(columnNames={"review_id","user_id"}) 
            //Unique Constraints make it so no elements in the table can have the same values
            //in both review_id and user_id, making eack reaction unique 
        })
public class ReviewReaction {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id; //reaction id

    @ManyToOne
    @JoinColumn(name = "review_id", nullable = false)
    private Review review; 

    @ManyToOne
    @JoinColumn(name = "user_id", nullable = false)
    private User reviewUser;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private ReactionType reaction;

    public ReviewReaction( Review review, User reviewUser, ReactionType reaction) {
        this.reaction = reaction;
        this.review = review;
        this.reviewUser = reviewUser;
    }

    public ReviewReaction() {
    }

    public Review getReview() {
        return review;
    }

    public void setReview(Review review) {
        this.review = review;
    }

    public User getReviewUser() {
        return reviewUser;
    }

    public void setReviewUser(User reviewUser) {
        this.reviewUser = reviewUser;
    }

    public ReactionType getReaction() {
        return reaction;
    }

    public void setReaction(ReactionType reaction) {
        this.reaction = reaction;
    }

    public enum ReactionType {
    LIKE,
    DISLIKE
    }    
}
