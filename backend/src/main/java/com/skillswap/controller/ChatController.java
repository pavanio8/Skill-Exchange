package com.skillswap.controller;

import com.skillswap.model.*;
import com.skillswap.repository.*;
import com.skillswap.service.NotificationService;
import org.springframework.http.*;
import org.springframework.security.core.Authentication;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import java.time.LocalDateTime;
import java.util.*;

@RestController
@RequestMapping("/api/messages")
public class ChatController {
    private final ChatMessageRepository messages; private final UserRepository users;
    private final NotificationService notifications;
    public ChatController(ChatMessageRepository m,UserRepository u,NotificationService n){
        messages=m;users=u;notifications=n;
    }
    public record SendMessage(Long receiverId,String content) {}
    public record ConversationSummary(Long userId,String userName,String userProfileImageUrl,
                                     String latestMessage,LocalDateTime sentAt,long unreadCount,
                                     boolean userDemo,String userDemoCode) {}

    @GetMapping("/conversations")
    public List<ConversationSummary> conversations(Authentication auth) {
        User currentUser=users.findByEmail(auth.getName()).orElseThrow();
        Map<Long,ConversationSummary> latestByUser=new LinkedHashMap<>();
        for(ChatMessage message:messages.findBySenderIdOrReceiverIdOrderBySentAtDescIdDesc(
                currentUser.getId(),currentUser.getId())) {
            User otherUser=message.getSender().getId().equals(currentUser.getId())
                ? message.getReceiver() : message.getSender();
            latestByUser.putIfAbsent(otherUser.getId(),new ConversationSummary(
                otherUser.getId(),otherUser.getName(),otherUser.getProfileImageUrl(),
                message.getContent(),message.getSentAt(),
                messages.countBySenderIdAndReceiverIdAndReadFalse(otherUser.getId(),currentUser.getId()),
                Boolean.TRUE.equals(otherUser.isDemo()),otherUser.getDemoCode()));
        }
        return new ArrayList<>(latestByUser.values());
    }

    @PostMapping
    @Transactional
    public ResponseEntity<?> send(Authentication auth,@RequestBody SendMessage req) {
        if(req.content()==null || req.content().isBlank() || req.content().length()>2000)
            return ResponseEntity.badRequest().body(Map.of("error","Message must contain 1 to 2000 characters"));
        User sender=users.findByEmail(auth.getName()).orElseThrow();
        User receiver=users.findById(req.receiverId()).orElse(null);
        if(receiver==null) return ResponseEntity.badRequest().body(Map.of("error","Receiver not found"));
        ChatMessage m=new ChatMessage(); m.setSender(sender); m.setReceiver(receiver); m.setContent(req.content().trim());
        ChatMessage saved=messages.save(m);
        notifications.create(receiver,"New message from "+sender.getName()+".");
        return ResponseEntity.status(HttpStatus.CREATED).body(saved);
    }
    @GetMapping("/with/{userId}")
    @Transactional
    public List<ChatMessage> conversation(Authentication auth,@PathVariable Long userId) {
        User me=users.findByEmail(auth.getName()).orElseThrow();
        if(!users.existsById(userId))
            throw new org.springframework.web.server.ResponseStatusException(HttpStatus.NOT_FOUND,"User not found");
        List<ChatMessage> conversation=messages.findBySenderIdAndReceiverIdOrSenderIdAndReceiverIdOrderBySentAtAsc(
            me.getId(),userId,userId,me.getId());
        conversation.stream()
            .filter(message->message.getReceiver().getId().equals(me.getId()) &&
                             message.getSender().getId().equals(userId) && !message.isRead())
            .forEach(message->message.setRead(true));
        messages.saveAll(conversation);
        return conversation;
    }
}
