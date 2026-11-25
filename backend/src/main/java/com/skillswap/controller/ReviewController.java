package com.skillswap.controller;

import com.skillswap.model.*;
import com.skillswap.repository.*;
import org.springframework.http.*;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import java.util.*;

@RestController
@RequestMapping("/api/reviews")
public class ReviewController {
    private final ReviewRepository reviews; private final UserRepository users;
    public ReviewController(ReviewRepository r,UserRepository u){reviews=r;users=u;}
    public record ReviewRequest(Long reviewedUserId,Integer rating,String comment) {}
    @PostMapping
    public ResponseEntity<?> create(Authentication auth,@RequestBody ReviewRequest req) {
        if(req.rating()==null || req.rating()<1 || req.rating()>5)
            return ResponseEntity.badRequest().body(Map.of("error","Rating must be between 1 and 5"));
        User reviewer=users.findByEmail(auth.getName()).orElseThrow();
        User target=users.findById(req.reviewedUserId()).orElse(null);
        if(target==null) return ResponseEntity.badRequest().body(Map.of("error","User not found"));
        if(target.getId().equals(reviewer.getId())) return ResponseEntity.badRequest().body(Map.of("error","You cannot review yourself"));
        Review r=new Review(); r.setReviewer(reviewer); r.setReviewedUser(target);
        r.setRating(req.rating()); r.setComment(req.comment());
        return ResponseEntity.status(HttpStatus.CREATED).body(reviews.save(r));
    }
    @GetMapping("/user/{userId}")
    public List<Review> byUser(@PathVariable Long userId){return reviews.findByReviewedUserId(userId);}
}
