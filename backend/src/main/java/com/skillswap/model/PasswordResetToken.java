package com.skillswap.model;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name="password_reset_tokens")
public class PasswordResetToken {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY)
    private Long id;
    @ManyToOne(optional=false,fetch=FetchType.LAZY)
    private User user;
    @Column(nullable=false,unique=true,length=64)
    private String tokenHash;
    @Column(nullable=false)
    private LocalDateTime expiresAt;
    @Column(nullable=false)
    private LocalDateTime createdAt=LocalDateTime.now();

    public Long getId(){return id;}
    public User getUser(){return user;}
    public void setUser(User user){this.user=user;}
    public String getTokenHash(){return tokenHash;}
    public void setTokenHash(String tokenHash){this.tokenHash=tokenHash;}
    public LocalDateTime getExpiresAt(){return expiresAt;}
    public void setExpiresAt(LocalDateTime expiresAt){this.expiresAt=expiresAt;}
    public LocalDateTime getCreatedAt(){return createdAt;}
}
