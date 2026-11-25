package com.skillswap.controller;

import com.skillswap.model.User;
import com.skillswap.repository.ChatMessageRepository;
import com.skillswap.repository.ExchangeRequestRepository;
import com.skillswap.repository.SkillRepository;
import com.skillswap.repository.UserRepository;
import org.springframework.http.*;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import java.util.Map;

@RestController
@RequestMapping("/api/admin")
public class AdminController {
    private final UserRepository users;
    private final SkillRepository skills;
    private final ExchangeRequestRepository requests;
    private final ChatMessageRepository messages;

    public AdminController(UserRepository users, SkillRepository skills,
                           ExchangeRequestRepository requests, ChatMessageRepository messages) {
        this.users=users;
        this.skills=skills;
        this.requests=requests;
        this.messages=messages;
    }

    @GetMapping("/overview")
    public ResponseEntity<?> overview(Authentication auth) {
        User current=users.findByEmail(auth.getName()).orElseThrow();
        if(!"ADMIN".equalsIgnoreCase(current.getRole()))
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                .body(Map.of("error","Administrator access required"));
        return ResponseEntity.ok(Map.of(
            "members",users.countByRoleNot("ADMIN"),
            "skills",skills.count(),
            "requests",requests.count(),
            "messages",messages.count()
        ));
    }
}
