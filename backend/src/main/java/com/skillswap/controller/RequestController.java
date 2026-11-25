package com.skillswap.controller;

import com.skillswap.model.*;
import com.skillswap.repository.*;
import com.skillswap.service.NotificationService;
import org.springframework.http.*;
import org.springframework.security.core.Authentication;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import java.util.*;

@RestController
@RequestMapping("/api/requests")
public class RequestController {
    private final ExchangeRequestRepository requests; private final UserRepository users;
    private final SkillRepository skills; private final NotificationService notifications;
    public RequestController(ExchangeRequestRepository r,UserRepository u,SkillRepository s,NotificationService n){
        requests=r;users=u;skills=s;notifications=n;
    }
    public record NewRequest(Long receiverId,Long skillId,String message) {}
    public record StatusUpdate(String status) {}

    @PostMapping
    @Transactional
    public ResponseEntity<?> create(Authentication auth,@RequestBody NewRequest req) {
        User sender=users.findByEmail(auth.getName()).orElseThrow();
        User receiver=users.findById(req.receiverId()).orElse(null);
        if(receiver==null) return ResponseEntity.badRequest().body(Map.of("error","Receiver not found"));
        if(sender.getId().equals(receiver.getId())) return ResponseEntity.badRequest().body(Map.of("error","Cannot request your own skill"));
        ExchangeRequest r=new ExchangeRequest(); r.setRequester(sender); r.setReceiver(receiver);
        r.setMessage(req.message()); if(req.skillId()!=null) {
            Skill skill=skills.findById(req.skillId()).orElse(null);
            if(skill==null) return ResponseEntity.badRequest().body(Map.of("error","Skill not found"));
            r.setSkill(skill);
        }
        ExchangeRequest saved=requests.save(r);
        String skillName=saved.getSkill()==null?"a skill exchange":saved.getSkill().getName();
        notifications.create(receiver,sender.getName()+" sent you a request about "+skillName+".");
        return ResponseEntity.status(HttpStatus.CREATED).body(saved);
    }
    @GetMapping
    public List<ExchangeRequest> mine(Authentication auth) {
        User u=users.findByEmail(auth.getName()).orElseThrow();
        return requests.findByRequesterIdOrReceiverId(u.getId(),u.getId());
    }
    @PatchMapping("/{id}")
    @Transactional
    public ResponseEntity<?> update(@PathVariable Long id,@RequestBody StatusUpdate req,Authentication auth) {
        ExchangeRequest r=requests.findById(id).orElse(null);
        if(r==null) return ResponseEntity.notFound().build();
        if(!r.getReceiver().getEmail().equals(auth.getName()))
            return ResponseEntity.status(403).body(Map.of("error","Only the receiver can respond"));
        String status=req.status()==null?"":req.status().toUpperCase();
        if(!List.of("ACCEPTED","REJECTED").contains(status))
            return ResponseEntity.badRequest().body(Map.of("error","Status must be ACCEPTED or REJECTED"));
        r.setStatus(status);
        ExchangeRequest saved=requests.save(r);
        notifications.create(saved.getRequester(),saved.getReceiver().getName()+" "+status.toLowerCase()+" your skill exchange request.");
        return ResponseEntity.ok(saved);
    }

    @DeleteMapping("/{id}")
    @Transactional
    public ResponseEntity<?> cancel(@PathVariable Long id,Authentication auth) {
        ExchangeRequest request=requests.findById(id).orElse(null);
        if(request==null) return ResponseEntity.notFound().build();
        if(!request.getRequester().getEmail().equals(auth.getName()))
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                .body(Map.of("error","Only the requester can cancel this request"));
        if(!"PENDING".equalsIgnoreCase(request.getStatus()))
            return ResponseEntity.status(HttpStatus.CONFLICT)
                .body(Map.of("error","Only pending requests can be cancelled"));
        requests.delete(request);
        return ResponseEntity.noContent().build();
    }
}
