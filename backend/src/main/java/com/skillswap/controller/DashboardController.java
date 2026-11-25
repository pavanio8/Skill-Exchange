package com.skillswap.controller;

import com.skillswap.model.User;
import com.skillswap.repository.*;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import java.util.*;

@RestController
@RequestMapping("/api/dashboard")
public class DashboardController {
    private final UserRepository users; private final SkillRepository skills;
    private final ExchangeRequestRepository requests; private final ReviewRepository reviews;
    public DashboardController(UserRepository u,SkillRepository s,ExchangeRequestRepository r,ReviewRepository v){
        users=u;skills=s;requests=r;reviews=v;
    }
    @GetMapping
    public Map<String,Object> summary(Authentication auth) {
        User u=users.findByEmail(auth.getName()).orElseThrow();
        var req=requests.findByRequesterIdOrReceiverId(u.getId(),u.getId());
        return Map.of("user",Map.of("id",u.getId(),"name",u.getName(),"email",u.getEmail()),
            "mySkills",skills.findByOwnerId(u.getId()).size(),
            "totalUsers",users.count(),"totalSkills",skills.count(),
            "myRequests",req.size(),"myReviews",reviews.findByReviewedUserId(u.getId()).size());
    }
}
