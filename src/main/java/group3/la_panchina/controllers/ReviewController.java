package group3.la_panchina.controllers;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

import group3.la_panchina.models.Review;
import group3.la_panchina.models.ReviewReaction;
import group3.la_panchina.models.ReviewReaction.ReactionType;
import group3.la_panchina.models.User;
import group3.la_panchina.repositories.ReviewReactionRepository;
import group3.la_panchina.repositories.ReviewRepository;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;


@Controller //This controller will be for customer functions
public class ReviewController{
    @Autowired
    private ReviewRepository reviewRepo;

    @Autowired 
    private ReviewReactionRepository reactionRepo;

    @GetMapping("/reviews")
    public String seeReviews(Model model,  HttpSession session,
    HttpServletResponse response, @RequestParam(defaultValue = "none") String sort) {
        User user = (User) session.getAttribute("session_user");
        //check whether the user already has a review(if he has only allow him to edit previous review)
        boolean hasReview = false;
        if(user != null ){
            hasReview = (reviewRepo.findByAppUser(user) != null);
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

    //Like/Dislike section
        //Use a HashMap where the review Id is the map and the value is the count of likes/dislike
        //for easy access and temporary storage before sending it to the page.
        Map<Long, Long> likeCounts = new HashMap<>();
        Map<Long, Long> dislikeCounts = new HashMap<>();
        Map<Long,ReactionType> userReactions = new HashMap<>();
        //Save all the user reactions as to display already existing ones if the exist
        // as to highlight this fact in the html page.

         for (Review review : reviews) {
            long likes = reactionRepo.countByReviewAndReaction(
                review, ReactionType.LIKE);
            likeCounts.put(review.getRid(), likes);
            // add the number of likes to the hash table where the key is the review

            long dislikes = reactionRepo.countByReviewAndReaction(
                review, ReactionType.DISLIKE
            );
            dislikeCounts.put(review.getRid(), dislikes);
            // add the number of dislikes to the hashtable of likes

            if (user != null) {
                Optional<ReviewReaction> existingReaction =
                    reactionRepo.findByReviewAndReviewUser(review, user);
                if (existingReaction.isPresent()) {
                    userReactions.put(
                        review.getRid(), existingReaction.get().getReaction()
                    );
                }
            }
        }

        model.addAttribute("reviews",reviews);
        model.addAttribute("hasReview", hasReview);
        model.addAttribute("currentSort", sort);
    //LIKE/DISLIKE INFORMATION
        model.addAttribute("likeCounts", likeCounts);
        model.addAttribute("dislikeCounts", dislikeCounts);
        model.addAttribute("userReactions", userReactions);

        return "customers/review/reviews";
    }

    @PostMapping("/reviews/{rid}/reaction")
    public String reactToReview(@PathVariable Long rid, @RequestParam ReactionType reaction, 
    HttpServletResponse response, HttpSession session){
        
        User user = (User) session.getAttribute("session_user");

        if(user == null){
            return "redirect:/login";//must be a logged in user to LIKE/DISLIKE A USER
        }
        // Prevent caching of pages (from professor)
        response.setHeader("Cache-Control", "no-cache, no-store, must-revalidate" );
        response.setHeader("Pragma", "no-cache");
        response.setHeader("Expires", "0");

        Review review = reviewRepo.findById(rid)
            .orElseThrow(() -> new RuntimeException("Review not found")); 
            //if review.IsEmpty() = true, then stop excecuting the request and throw an exception

            //check whether the user already has a reaction for this review
            Optional<ReviewReaction> existingReaction = reactionRepo.findByReviewAndReviewUser(review, user);

            //User has no reaction for that specific review
            if(existingReaction.isEmpty()){
                ReviewReaction newReaction = new ReviewReaction(review, user, reaction);
                reactionRepo.save(newReaction);
            }

            else{ //User must have a reaction for this specific review
                ReviewReaction currentReaction = existingReaction.get();

                if(currentReaction.getReaction() == reaction){//user clicked once more the same reaction
                    reactionRepo.delete(currentReaction);
                }
                else{
                    currentReaction.setReaction(reaction);
                    reactionRepo.save(currentReaction);
                }
            }
        return "redirect:/reviews";
    }

    @GetMapping("/reviews/create")
    public String createReviewForm(Model model, HttpServletResponse response, HttpSession session) {
        //whether the user is logged in as a customer(guests won't be able to add reviews)
        User user = (User) session.getAttribute("session_user");

        //if not logged in redirect to login
        if(user == null){
            return "redirect:/login";
        }

        boolean hasReview = (reviewRepo.findByAppUser(user) != null);

        if (hasReview) {
            return "redirect:/reviews";
        }

        // Prevent caching of pages (from professor)
        response.setHeader("Cache-Control", "no-cache, no-store, must-revalidate" );
        response.setHeader("Pragma", "no-cache");
        response.setHeader("Expires", "0");

        model.addAttribute("reviewS", new Review());
        return "customers/review/createR";
    }

    @PostMapping("/reviews/create")
    public String submitcreateForm(@Valid @ModelAttribute("reviewS") Review rev,
    BindingResult bind, HttpServletResponse response, HttpSession session){
        
        User user = (User) session.getAttribute("session_user");

        //if not logged in redirect to login
        if(user == null){
            return "redirect:/login";
        }

        boolean hasReview = (reviewRepo.findByAppUser(user) != null); //check if a review with that username exist
        if (hasReview) {
            return "redirect:/reviews";
        }
        // Prevent caching of pages (from professor)
        response.setHeader("Cache-Control", "no-cache, no-store, must-revalidate" );
        response.setHeader("Pragma", "no-cache");
        response.setHeader("Expires", "0");
        
        if(bind.hasErrors()){
            return "customers/review/createR";
        }
        else{
            rev.setUser(user);
            rev.onUpdate();
            reviewRepo.save(rev);
            return "redirect:/reviews";
        }
    }

    @GetMapping("/reviews/edit")
    public String editReviewForm(Model model, HttpServletResponse response, HttpSession session) {
        //whether the user is logged in as a customer(guests won't be able to add reviews)
        User user = (User) session.getAttribute("session_user");

        //if not logged in redirect to login
        if(user == null){
            return "redirect:/login";
        }

        boolean hasNoReview = (reviewRepo.findByAppUser(user) == null);

        if (hasNoReview) {
            return "redirect:/reviews";
        }

        // Prevent caching of pages (from professor)
        response.setHeader("Cache-Control", "no-cache, no-store, must-revalidate" );
        response.setHeader("Pragma", "no-cache");
        response.setHeader("Expires", "0");

        model.addAttribute("reviewS", new Review());
        return "customers/review/updateR";
    }

    @PostMapping("/reviews/edit")
    public String submiteditForm(@Valid @ModelAttribute("reviewS") Review rev,
    BindingResult bind, HttpServletResponse response, HttpSession session){
        
        User user = (User) session.getAttribute("session_user");

        //if not logged in redirect to login
        if(user == null){
            return "redirect:/login";
        }

        boolean hasNoReview = (reviewRepo.findByAppUser(user) == null); //check if it has a review
        if (hasNoReview) {
            return "redirect:/reviews";
        }
        // Prevent caching of pages (from professor)
        response.setHeader("Cache-Control", "no-cache, no-store, must-revalidate" );
        response.setHeader("Pragma", "no-cache");
        response.setHeader("Expires", "0");
        
        if(bind.hasErrors()){
            return "customers/review/updateR";
        }
        else{
            Review nrev = reviewRepo.findByAppUser(user); //get an already existing review made by the user
            nrev.setRating(rev.getRating());
            nrev.setComment(rev.getComment());
            nrev.onUpdate();
            reviewRepo.save(nrev);
            return "redirect:/reviews";
        }
    }
    



}
