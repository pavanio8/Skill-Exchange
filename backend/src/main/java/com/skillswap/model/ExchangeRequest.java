package com.skillswap.model;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name="exchange_requests")
public class ExchangeRequest {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY)
    private Long id;
    @ManyToOne(optional=false, fetch=FetchType.EAGER) private User requester;
    @ManyToOne(optional=false, fetch=FetchType.EAGER) private User receiver;
    @ManyToOne(fetch=FetchType.EAGER) private Skill skill;
    @Column(length=1000) private String message;
    @Column(nullable=false, length=20) private String status = "PENDING";
    private LocalDateTime createdAt = LocalDateTime.now();

    public Long getId(){return id;}
    public User getRequester(){return requester;} public void setRequester(User v){requester=v;}
    public User getReceiver(){return receiver;} public void setReceiver(User v){receiver=v;}
    public Skill getSkill(){return skill;} public void setSkill(Skill v){skill=v;}
    public String getMessage(){return message;} public void setMessage(String v){message=v;}
    public String getStatus(){return status;} public void setStatus(String v){status=v;}
    public LocalDateTime getCreatedAt(){return createdAt;}
}
