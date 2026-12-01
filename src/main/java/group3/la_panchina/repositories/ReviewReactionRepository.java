package group3.la_panchina.repositories;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import group3.la_panchina.models.Review;
import group3.la_panchina.models.ReviewReaction;
import group3.la_panchina.models.User;


public interface ReviewReactionRepository extends JpaRepository<ReviewReaction, Long> {
    Long countByReviewAndReaction(Review review,ReviewReaction.ReactionType reaction);
    //Answers the question: How many lIKE/DISLIKE a Review
    Optional<ReviewReaction> findByReviewAndReviewUser(Review review, User reviewUser);
    //Allows to easily find a specific reaction for a review from a specific User
    List<ReviewReaction> findByReview(Review review);
    void deleteByReview(Review review);
    void deleteByReviewUser(User reviewUser);
}
