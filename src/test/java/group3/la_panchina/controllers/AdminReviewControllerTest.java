package group3.la_panchina.controllers;
    
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import org.junit.jupiter.api.Test;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.data.domain.Sort;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

import group3.la_panchina.models.Review;
import group3.la_panchina.models.ReviewReaction;
import group3.la_panchina.models.User;
import group3.la_panchina.repositories.ReviewReactionRepository;
import group3.la_panchina.repositories.ReviewRepository;


@WebMvcTest(AdminReviewController.class)
public class AdminReviewControllerTest {
    
    @Autowired
    private MockMvc mockMvc;
    
    @MockitoBean
    private ReviewRepository reviewRepo;

    @MockitoBean
    private ReviewReactionRepository reactionRepo;
    
    // method to create an admin user
    private User createAdmin() {
    return new User(
            "Admin",
            "admin@lapanchina.com",
            "password",
            "ADMIN"
        );
    }

    private User createCustomer() {
    return new User(
            "customer",
            "customer@gmail.com",
            "password",
            "CUSTOMER"
        );
    }
    

    private Review createReview() {
        Review rev = new Review(createCustomer(), "Great restaurant!", 5);
        rev.setRId(1L);
        return rev;
    }

    private ReviewReaction createReaction(Review rev){
        ReviewReaction react = new ReviewReaction();
        react.setReviewUser(createCustomer());
        react.setReview(rev);
        return react;
    }

    @Test //test whether a guest can access a Admin review page, it should redirect to loggin
    void testShowReviewsWithoutLogin() throws Exception {
        mockMvc.perform(get("/admin/reviews"))
            .andExpect(status().is3xxRedirection())
            .andExpect(redirectedUrl("/login"));

        verify(reviewRepo, never()).findAll(Sort.by(Sort.Order.desc("pinned")));
    }

    //Test that a customer can't access a Admin review page, it should redirect 
    // to login(which will redirect to the index)
    @Test
    void testShowReviewsAsNonAdmin() throws Exception {
        mockMvc.perform(get("/admin/reviews")
            .sessionAttr("session_user", createCustomer()))
            .andExpect(status().is3xxRedirection())
            .andExpect(redirectedUrl("/login"));

        verify(reviewRepo, never()).findAll(Sort.by(Sort.Order.desc("pinned")));
    }

    //Test that the admin can access the review management page
    //we expect the page to load and the model to have all the reviews
    @Test
    void testShowReviewsAsAdmin() throws Exception {
        Review review1 = createReview();
        review1.setRId(1L);
        Review review2 = createReview();
        review2.setRId(2L);
        Review review3 = createReview();
        review3.setRId(3L);

        List<Review> reviews = List.of(review1, review2, review3);

        when(reviewRepo.findAll(Sort.by(Sort.Order.desc("pinned")))).thenReturn(reviews);

        mockMvc.perform(get("/admin/reviews")
            .sessionAttr("session_user", createAdmin()))
            .andExpect(status().isOk())
            .andExpect(view().name("admin/review/reviews"))
            .andExpect(model().attribute("reviews", reviews));

        verify(reviewRepo).findAll(Sort.by(Sort.Order.desc("pinned")));
    }

    //test whether any user that is not a admin can enter the delete confirmation page
    //expected to be redirected to login
    @Test
    void testDeleteConfirmationWithoutLogin() throws Exception {
        mockMvc.perform(get("/admin/delete/1"))
            .andExpect(status().is3xxRedirection())
            .andExpect(redirectedUrl("/login"));

        verify(reviewRepo, never()).findById(anyLong());
    }

    @Test
    void testDeleteConfirmationAsCustomer() throws Exception {
        mockMvc.perform(get("/admin/delete/1")
            .sessionAttr("session_user", createCustomer()))
            .andExpect(status().is3xxRedirection())
            .andExpect(redirectedUrl("/login"));

        verify(reviewRepo, never()).findById(anyLong());
    }

    //Test That an Amdincan see Deletion Confirmation
    //we expect the review to be retrieved and added to the model
    @Test
    void testDeleteConfirmationAsAdmin() throws Exception {
        Review review = createReview();

        when(reviewRepo.findById(1L)).thenReturn(Optional.of(review));

        mockMvc.perform(get("/admin/delete/1")
            .sessionAttr("session_user", createAdmin()))
            .andExpect(status().isOk())
            .andExpect(view().name("admin/review/deleteR"))
            .andExpect(model().attribute("review", review));
        verify(reviewRepo).findById(1L);
    }

    //Test that an error happens if the review doesnt exist with that id
    //Should return an error of not found 
    @Test
    void testDeleteConfirmationReviewNotFound() throws Exception {
        when(reviewRepo.findById(1L)).thenReturn(Optional.empty());

        mockMvc.perform(get("/admin/delete/1")
            .sessionAttr("session_user", createAdmin()))
            .andExpect(status().isNotFound());
    }
    
    //Test what happens if you try to use the delete command as a non-admin
    //we expect a redirection to login and no changes in the database
    @Test
    void testDeleteReviewAsNonAdmin() throws Exception {
        mockMvc.perform(post("/admin/delete/1")
            .sessionAttr("session_user", createCustomer()))
            .andExpect(status().is3xxRedirection())
            .andExpect(redirectedUrl("/login"));
        verify(reviewRepo, never()).deleteById(anyLong());
    }

    //Test what happens if you try to delete a review as an admin
    //deletes the entry from the database
    @Test
    void testDeleteReviewAsAdmin() throws Exception {
        Review review = createReview();

        when(reviewRepo.findById(1L))
            .thenReturn(Optional.of(review));
        mockMvc.perform(post("/admin/delete/1")
            .sessionAttr("session_user", createAdmin()))
        .andExpect(status().is3xxRedirection())
        .andExpect(redirectedUrl("/admin/reviews"));

        verify(reviewRepo).deleteById(1L);
    }

//Iteration 2 Tests
    //The following 4 tests are made to check that an admin can sort the table as intended in the user sotries
    //acceptance criteria.
    @Test
    void testAdminCanSortReviewsByRatingAscending() throws Exception {
        User admin = createAdmin();
        Review review1 = createReview();
        review1.setRId(1L);
        Review review2 = createReview();
        review2.setRId(2L);
        Review review3 = createReview();
        review3.setRId(3L);
        List<Review> reviews = List.of(review1, review2, review3);

        when(reviewRepo.findAll(
            Sort.by(Sort.Order.desc("pinned"),Sort.Order.asc("rating"))
        )).thenReturn(reviews);

        mockMvc.perform(get("/admin/reviews")
            .sessionAttr("session_user", admin)
            .param("sort", "ratingAsc"))
        .andExpect(status().isOk())
        .andExpect(view().name("admin/review/reviews"))
        .andExpect(model().attribute("reviews", reviews))
        .andExpect(model().attribute("currentSort", "ratingAsc"));
        verify(reviewRepo).findAll(
            Sort.by(Sort.Order.desc("pinned"),Sort.Order.asc("rating"))
        );
    }

    @Test
    void testAdminCanSortReviewsByRatingDescending() throws Exception {
        User admin = createAdmin();
        Review review1 = createReview();
        review1.setRId(1L);
        Review review2 = createReview();
        review2.setRId(2L);
        Review review3 = createReview();
        review3.setRId(3L);
        List<Review> reviews = List.of(review1, review2, review3);

        when(reviewRepo.findAll(
            Sort.by(Sort.Order.desc("pinned"),Sort.Order.desc("rating"))
        )).thenReturn(reviews);

        mockMvc.perform(get("/admin/reviews")
            .sessionAttr("session_user", admin)
            .param("sort", "ratingDesc"))
        .andExpect(status().isOk())
        .andExpect(view().name("admin/review/reviews"))
        .andExpect(model().attribute("reviews", reviews))
        .andExpect(model().attribute("currentSort", "ratingDesc"));
        verify(reviewRepo).findAll(
            Sort.by(Sort.Order.desc("pinned"),Sort.Order.desc("rating"))
        );
    }

    @Test
    void testAdminCanSortReviewsByOldestUpdatedFirst() throws Exception {
        User admin = createAdmin();
        Review review1 = createReview();
        review1.setRId(1L);
        Review review2 = createReview();
        review2.setRId(2L);
        Review review3 = createReview();
        review3.setRId(3L);
        List<Review> reviews = List.of(review1, review2, review3);

        when(reviewRepo.findAll(
            Sort.by(Sort.Order.desc("pinned"),Sort.Order.asc("updatedAt"))
        )).thenReturn(reviews);

        mockMvc.perform(get("/admin/reviews")
            .sessionAttr("session_user", admin)
            .param("sort", "timeAsc"))
        .andExpect(status().isOk())
        .andExpect(view().name("admin/review/reviews"))
        .andExpect(model().attribute("reviews", reviews))
        .andExpect(model().attribute("currentSort", "timeAsc"));
        verify(reviewRepo).findAll(Sort.by(Sort.Order.desc("pinned"),Sort.Order.asc("updatedAt")));
    }

    @Test
    void testAdminCanSortReviewsByNewestUpdatedFirst() throws Exception {
        User admin = createAdmin();
        Review review1 = createReview();
        review1.setRId(1L);
        Review review2 = createReview();
        review2.setRId(2L);
        Review review3 = createReview();
        review3.setRId(3L);
        List<Review> reviews = List.of(review1, review2, review3);


        when(reviewRepo.findAll(
            Sort.by(Sort.Order.desc("pinned"),Sort.Order.desc("updatedAt"))
        )).thenReturn(reviews);

        mockMvc.perform(get("/admin/reviews")
            .sessionAttr("session_user", admin)
            .param("sort", "timeDesc"))
        .andExpect(status().isOk())
        .andExpect(view().name("admin/review/reviews"))
        .andExpect(model().attribute("reviews", reviews))
        .andExpect(model().attribute("currentSort", "timeDesc"));
        verify(reviewRepo).findAll(
            Sort.by(Sort.Order.desc("pinned"),Sort.Order.desc("updatedAt"))
        );
    }

    //Iteration 3 -------------------------------------------------------------------------------------------

    //If a ReviewReaction is related to a Review:
    // deleting the Review -> delete the ReviewReaction with that rid
    @Test
    void testDeleteReviewAlsoDeletesAssociatedReactions() throws Exception {
        Review review = createReview();

        when(reviewRepo.findById(1L))
            .thenReturn(Optional.of(review));

        mockMvc.perform(post("/admin/delete/1")
            .sessionAttr("session_user", createAdmin()))
            .andExpect(status().is3xxRedirection())
            .andExpect(redirectedUrl("/admin/reviews"));

        verify(reactionRepo).deleteByReview(review);
        verify(reviewRepo).deleteById(1L);
    }

    // Checks that an administrator can pin a review.
    @Test
    void testAdminCanPinReview() throws Exception {
        User admin = createAdmin();
        Review review = createReview();

        //review.setRId(1L);
        //review.setPinned(false); 
        when(reviewRepo.findById(1L))
        .thenReturn(Optional.of(review));

        mockMvc.perform(post("/admin/reviews/1/pin")
            .sessionAttr("session_user", admin))
            .andExpect(status().is3xxRedirection())
            .andExpect(redirectedUrl("/admin/reviews"));
        assertTrue(review.isPinned());
        verify(reviewRepo).save(review);
    }

    // Checks that an administrator can unpin a previously pinned review.
    @Test
    void testAdminCanUnpinReview() throws Exception {
        User admin = createAdmin();
        Review review = createReview();

        //review.setRId(1L);
        review.setPinned(true);

        when(reviewRepo.findById(1L))
        .thenReturn(Optional.of(review));

        mockMvc.perform(post("/admin/reviews/1/pin")
            .sessionAttr("session_user", admin))
            .andExpect(status().is3xxRedirection())
            .andExpect(redirectedUrl("/admin/reviews"));
        assertFalse(review.isPinned());
        verify(reviewRepo).save(review);
    }

    // Checks that a regular customer cannot pin a review.
    @Test
    void testCustomerCannotPinReview() throws Exception {
        User customer = createCustomer();

        mockMvc.perform(post("/admin/reviews/1/pin")
            .sessionAttr("session_user", customer))
            .andExpect(status().is3xxRedirection())
            .andExpect(redirectedUrl("/login"));

        verify(reviewRepo, never()).save(any());
    }

    // Checks that a guest cannot pin a review.
    @Test
    void testGuestCannotPinReview() throws Exception {
        mockMvc.perform(post("/admin/reviews/1/pin"))
            .andExpect(status().is3xxRedirection())
            .andExpect(redirectedUrl("/login"));
        verify(reviewRepo, never()).save(any());
    }

    // Checks that an administrator can view the review statistics.
    @Test
    void testAdminCanViewReviewStatistics() throws Exception {
        User admin = createAdmin();
        Review review1 = createReview();
        review1.setRId(1L);
        Review review2 = createReview();
        review2.setRId(2L);
        Review review3 = createReview();
        review3.setRId(3L);
        List<Review> reviews = List.of(review1, review2, review3);

        when(reviewRepo.findAll(Sort.by(Sort.Order.desc("pinned")))).thenReturn(reviews);

        mockMvc.perform(get("/admin/reviews")
            .sessionAttr("session_user", admin))
            .andExpect(status().isOk())
            .andExpect(view().name("admin/review/reviews"))
            .andExpect(model().attribute("totalReviews", 3))
            .andExpect(model().attribute("averageRating", 5.0));
    }

    // Checks that the statistics contain the correct number of reviews for each rating from 1 to 5 stars.
    @Test
    void testAdminReviewStatisticsContainRatingCounts() throws Exception {
        User admin = createAdmin();
        Review review1 = createReview();
        review1.setRId(1L);
        Review review2 = createReview();
        review2.setRId(2L);
        Review review3 = createReview();
        review3.setRId(3L);
        List<Review> reviews = List.of(review1, review2, review3);


        when(reviewRepo.findAll(Sort.by(Sort.Order.desc("pinned")))).thenReturn(reviews);

        mockMvc.perform(get("/admin/reviews")
            .sessionAttr("session_user", admin))
            .andExpect(status().isOk())
            .andExpect(model().attribute("totalReviews", 3))
            .andExpect(model().attribute("averageRating", 15.0 / 3.0))
            .andExpect(model().attribute(
                "ratingCounts",
                new int[]{0, 0, 0, 0, 3}
            ));
    }

    // Checks that a customer cannot access the review statistics page.
    @Test
    void testCustomerCannotViewReviewStatistics() throws Exception {
        User customer = createCustomer();

        mockMvc.perform(get("/admin/reviews")
            .sessionAttr("session_user", customer))
            .andExpect(status().is3xxRedirection())
            .andExpect(redirectedUrl("/login"));
    }

    // Checks that a guest(Not logged-in user) cannot access the review statistics page.
    @Test
    void testGuestCannotViewReviewStatistics() throws Exception {
        mockMvc.perform(get("/admin/reviews"))
            .andExpect(status().is3xxRedirection())
            .andExpect(redirectedUrl("/login"));
    }
}
