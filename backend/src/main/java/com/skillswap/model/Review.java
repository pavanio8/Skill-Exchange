package com.skillswap.model;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name="reviews")
public class Review {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY)
    private Long id;
    @ManyToOne(optional=false, fetch=FetchType.EAGER) private User reviewer;
    @ManyToOne(optional=false, fetch=FetchType.EAGER) private User reviewedUser;
    @Column(nullable=false) private Integer rating;
    @Column(length=1000) private String comment;
    private LocalDateTime createdAt=LocalDateTime.now();

    public Long getId(){return id;}
    public User getReviewer(){return reviewer;} public void setReviewer(User v){reviewer=v;}
    public User getReviewedUser(){return reviewedUser;} public void setReviewedUser(User v){reviewedUser=v;}
    public Integer getRating(){return rating;} public void setRating(Integer v){rating=v;}
    public String getComment(){return comment;} public void setComment(String v){comment=v;}
    public LocalDateTime getCreatedAt(){return createdAt;}
}
