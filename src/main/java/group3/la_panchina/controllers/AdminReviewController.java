package group3.la_panchina.controllers;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.server.ResponseStatusException;

import group3.la_panchina.models.Review;
import group3.la_panchina.models.ReviewReaction;
import group3.la_panchina.models.User;
import group3.la_panchina.repositories.ReviewReactionRepository;
import group3.la_panchina.repositories.ReviewRepository;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import jakarta.transaction.Transactional;



@Controller
public class AdminReviewController {

    @Autowired
    private ReviewRepository reviewRepo;

    @Autowired 
    private ReviewReactionRepository reactionRepo;

    @GetMapping("/admin/reviews")
    public String showReviewsAdmin(HttpSession session, HttpServletResponse response,
    Model model, @RequestParam(defaultValue = "none") String sort) {

        User user = (User) session.getAttribute("session_user");

        //if not admin redirect to login
        if(user == null || !"ADMIN".equalsIgnoreCase(user.getRole())){
            return "redirect:/login";
        }

        // Prevent caching of pages (from professor)
        response.setHeader("Cache-Control", "no-cache, no-store, must-revalidate" );
        response.setHeader("Pragma", "no-cache");
        response.setHeader("Expires", "0");

        List<Review> reviews;
        switch(sort){
            case "none":
            default:
                reviews = reviewRepo.findAll(Sort.by(Sort.Order.desc("pinned")));
                sort = "none";//safety measure in case the sort changes back to none(avoid possible errors)
                break;
            case "timeAsc":
                reviews = reviewRepo.findAll(Sort.by(Sort.Order.desc("pinned"),Sort.Order.asc("updatedAt")));
                break;
            case "timeDesc":
                reviews = reviewRepo.findAll(Sort.by(Sort.Order.desc("pinned"),Sort.Order.desc( "updatedAt")));
                break;
            case "ratingAsc":
                reviews = reviewRepo.findAll(Sort.by(Sort.Order.desc("pinned"),Sort.Order.asc( "rating")));
                break;
            case "ratingDesc":
                reviews = reviewRepo.findAll(Sort.by(Sort.Order.desc("pinned"), Sort.Order.desc("updatedAt")));
                break;
            case "relevanceDesc":
                reviews = reviewRepo.findAll();
                reviews.sort((r1, r2) -> {
                    // Pinned reviews always come first
                    int pinnedComparison =
                        Boolean.compare(r2.isPinned(), r1.isPinned());

                    if (pinnedComparison != 0) {
                        return pinnedComparison;
                    }

                    // sort by likes
                    long likes1 = reactionRepo.countByReviewAndReaction(
                        r1, ReviewReaction.ReactionType.LIKE
                    );

                    long likes2 = reactionRepo.countByReviewAndReaction(
                        r2, ReviewReaction.ReactionType.LIKE
                    );

                    return Long.compare(likes2, likes1);
                });
                break; 
        }


        // iteration 3 implementation: Same as in user reviews, temporary save the number 
        // of likes and dislikes in each review.  

        Map<Long, Long> likeCounts = new HashMap<>();
        Map<Long, Long> dislikeCounts = new HashMap<>();

        for (Review review : reviews) {
            long likes = reactionRepo.countByReviewAndReaction(
                review,
                ReviewReaction.ReactionType.LIKE
            );

            long dislikes = reactionRepo.countByReviewAndReaction(
                review,
                ReviewReaction.ReactionType.DISLIKE
            );
            likeCounts.put(review.getRid(), likes);
            dislikeCounts.put(review.getRid(), dislikes);
        }


        int[] ratingCounts = new int[5];
        int totalReviews = reviews.size();
        int ratingTotal = 0;

        for (Review review : reviews) {
            int rating = review.getRating();
            if (rating >= 1 && rating <= 5) {
                ratingCounts[rating-1]++;
                ratingTotal += rating;
            }
        }

        double averageRating = 0.0;
        if (totalReviews > 0) {
            averageRating = (double) ratingTotal / totalReviews;
        }

        // Calculate percentages
        double[] ratingPercentages = new double[5];

        if (totalReviews > 0) {
            for (int i = 0; i <= 4; i++) {
                ratingPercentages[i] =
                    ((double) ratingCounts[i] / totalReviews) * 100;
            }
        }

        model.addAttribute("reviews", reviews);
        model.addAttribute("currentSort", sort);

        model.addAttribute("likeCounts", likeCounts);
        model.addAttribute("dislikeCounts", dislikeCounts);
        model.addAttribute("totalReviews", totalReviews);
        model.addAttribute("averageRating", averageRating);
        model.addAttribute("ratingCounts", ratingCounts);
        model.addAttribute("ratingPercentages", ratingPercentages);

        return "admin/review/reviews";
    }
    
    @GetMapping("/admin/delete/{rid}")
    public String showDeleteConfirmation(@PathVariable Long rid, HttpSession session, 
    HttpServletResponse response, Model model) {
       //get the role/status of the user   
        User user = (User) session.getAttribute("session_user");

        //if not admin redirect to login
        if(user == null || !"ADMIN".equalsIgnoreCase(user.getRole())){
            return "redirect:/login";
        }

        // Prevent caching of pages (from professor)
        response.setHeader("Cache-Control", "no-cache, no-store, must-revalidate" );
        response.setHeader("Pragma", "no-cache");
        response.setHeader("Expires", "0");

        Review review = reviewRepo.findById(rid)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Review not found"));
        

        model.addAttribute("review", review);

        return "admin/review/deleteR";
    }

    @PostMapping("/admin/delete/{rid}")
    @Transactional //if both deletions fall(relationship between reviews and reviewreaction),
    //  rollback al changes
    public String deleteReview(@PathVariable Long rid, HttpSession session, HttpServletResponse response) {
        
        User user = (User) session.getAttribute("session_user");

        //if not admin redirect to login
        if(user == null || !"ADMIN".equalsIgnoreCase(user.getRole())){
            return "redirect:/login";
        }

        // Prevent caching of pages (from professor)
        response.setHeader("Cache-Control", "no-cache, no-store, must-revalidate" );
        response.setHeader("Pragma", "no-cache");
        response.setHeader("Expires", "0");

        Review review = reviewRepo.findById(rid)
        .orElseThrow(() ->
            new ResponseStatusException(
                HttpStatus.NOT_FOUND,
                "Review not found"
            )
        ); //get the review so you can use it delete all its relationships in the ReviewReaction table

        reactionRepo.deleteByReview(review);
        reviewRepo.deleteById(rid);
        //can't delete the review without previously deleteing all its relationships

        return "redirect:/admin/reviews";
    }

    @PostMapping("/admin/reviews/{rid}/pin")
    public String pinReview(@PathVariable Long rid, HttpSession session, HttpServletResponse response) {
        User user = (User) session.getAttribute("session_user");

        // Only administrators can pin/unpin reviews
        if (user == null || !"ADMIN".equalsIgnoreCase(user.getRole())) {
            return "redirect:/login";
        }

        // Prevent caching of pages (from professor)
        response.setHeader("Cache-Control", "no-cache, no-store, must-revalidate");
        response.setHeader("Pragma", "no-cache");
        response.setHeader("Expires", "0");

        Review review = reviewRepo.findById(rid)
            .orElseThrow(() ->
                new ResponseStatusException(HttpStatus.NOT_FOUND, "Review not found")
            );

        review.setPinned(!review.isPinned()); //toggle the pinned status(if true->false,false->true)
        reviewRepo.save(review);
        return "redirect:/admin/reviews";
    }

}
