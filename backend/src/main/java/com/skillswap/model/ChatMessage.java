package com.skillswap.model;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name="chat_messages")
public class ChatMessage {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY)
    private Long id;
    @ManyToOne(optional=false, fetch=FetchType.EAGER) private User sender;
    @ManyToOne(optional=false, fetch=FetchType.EAGER) private User receiver;
    @Column(nullable=false, length=2000) private String content;
    @Column(nullable=false, columnDefinition="boolean default false") private boolean read = false;
    private LocalDateTime sentAt=LocalDateTime.now();

    public Long getId(){return id;}
    public User getSender(){return sender;} public void setSender(User v){sender=v;}
    public User getReceiver(){return receiver;} public void setReceiver(User v){receiver=v;}
    public String getContent(){return content;} public void setContent(String v){content=v;}
    public boolean isRead(){return read;} public void setRead(boolean v){read=v;}
    public LocalDateTime getSentAt(){return sentAt;}
}
