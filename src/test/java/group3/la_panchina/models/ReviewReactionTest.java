package group3.la_panchina.models;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.dao.DataIntegrityViolationException;

import group3.la_panchina.repositories.ReviewReactionRepository;
import group3.la_panchina.repositories.ReviewRepository;
import group3.la_panchina.repositories.UserRepository;

@DataJpaTest 
class ReviewReactionTest {

    @Autowired
    private ReviewReactionRepository reactionRepo;

    @Autowired
    private UserRepository userRepo;

    @Autowired
    private ReviewRepository reviewRepo;

    private User createCustomer() {
        return new User(
            "Test Customer",
            "customer@email.com",
            "password",
            "CUSTOMER"
        );
    }

    private Review createReview(User user) {
        return new Review(user, "Test", 5);
    }

    // Test that a reaction correctly stores its review, user, and reaction type.
    @Test
    void testReactionConstructorAndGetters() {
        User user = createCustomer();
        Review review = createReview(user);

        ReviewReaction reaction = new ReviewReaction(
            review,
            user,
            ReviewReaction.ReactionType.LIKE
        );

        assertEquals(review, reaction.getReview());
        assertEquals(user, reaction.getReviewUser());
        assertEquals(
            ReviewReaction.ReactionType.LIKE,
            reaction.getReaction()
        );
    }

    // Checks that the reaction setter can change a LIKE to a DISLIKE.
    @Test
    void testReactionCanChange() {
        User user = createCustomer();
        Review review = createReview(user);

        ReviewReaction reaction = new ReviewReaction(
            review,
            user,
            ReviewReaction.ReactionType.LIKE
        );

        reaction.setReaction(ReviewReaction.ReactionType.DISLIKE);

        assertEquals(
            ReviewReaction.ReactionType.DISLIKE,
            reaction.getReaction()
        );
    }

    //Test that no both reviewreaction can have the same review and user as elements.
    @Test
    void testCannotCreateTwoReactionsForSameUserAndReview() {
        User user = createCustomer();
        user.setPhone("111111111111"); 
        user = userRepo.saveAndFlush(user);

        Review review = createReview(user);
        review = reviewRepo.saveAndFlush(review);
        

        ReviewReaction firstReaction = new ReviewReaction(review, user, ReviewReaction.ReactionType.LIKE);
        ReviewReaction secondReaction = new ReviewReaction(review, user, ReviewReaction.ReactionType.DISLIKE );

        reactionRepo.saveAndFlush(firstReaction);
        assertThrows(
            DataIntegrityViolationException.class, () -> reactionRepo.saveAndFlush(secondReaction));
    }
}