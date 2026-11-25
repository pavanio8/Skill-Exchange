package com.skillswap.model;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "skills")
public class Skill {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(nullable=false, length=100) private String name;
    @Column(length=1000) private String description;
    @Column(nullable=false, length=20) private String type; // TEACH or LEARN
    @Column(length=60) private String category;
    @Column(length=40) private String level;
    @ManyToOne(fetch=FetchType.EAGER, optional=false) private User owner;
    private LocalDateTime createdAt = LocalDateTime.now();

    public Long getId(){return id;}
    public String getName(){return name;} public void setName(String v){name=v;}
    public String getDescription(){return description;} public void setDescription(String v){description=v;}
    public String getType(){return type;} public void setType(String v){type=v;}
    public String getCategory(){return category;} public void setCategory(String v){category=v;}
    public String getLevel(){return level;} public void setLevel(String v){level=v;}
    public User getOwner(){return owner;} public void setOwner(User v){owner=v;}
    public LocalDateTime getCreatedAt(){return createdAt;}
}
