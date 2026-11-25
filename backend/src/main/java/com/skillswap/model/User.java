package com.skillswap.model;

import jakarta.persistence.*;
import com.fasterxml.jackson.annotation.JsonIgnore;
import java.time.LocalDateTime;

@Entity
@Table(name = "users")
public class User {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(nullable = false, length = 80) private String name;
    @Column(nullable = false, unique = true, length = 140) private String email;
    @JsonIgnore @Column(nullable = false) private String password;
    @Column(nullable = false, length = 20) private String role = "BOTH";
    @Column(length = 1000) private String skillsToTeach;
    @Column(length = 1000) private String skillsToLearn;
    @Column(length = 500) private String bio;
    @Column(length = 120) private String location;
    @Column(length = 500) private String profileImageUrl;
    @Column(length = 40, unique = true) private String demoCode;
    @Column private Boolean demo = false;
    private LocalDateTime createdAt = LocalDateTime.now();

    public Long getId(){ return id; }
    public String getName(){ return name; }
    public void setName(String name){ this.name=name; }
    public String getEmail(){ return email; }
    public void setEmail(String email){ this.email=email; }
    public String getPassword(){ return password; }
    public void setPassword(String password){ this.password=password; }
    public String getRole(){ return role; }
    public void setRole(String role){ this.role=role; }
    public String getSkillsToTeach(){ return skillsToTeach; }
    public void setSkillsToTeach(String skillsToTeach){ this.skillsToTeach=skillsToTeach; }
    public String getSkillsToLearn(){ return skillsToLearn; }
    public void setSkillsToLearn(String skillsToLearn){ this.skillsToLearn=skillsToLearn; }
    public String getBio(){ return bio; }
    public void setBio(String bio){ this.bio=bio; }
    public String getLocation(){ return location; }
    public void setLocation(String location){ this.location=location; }
    public String getProfileImageUrl(){ return profileImageUrl; }
    public void setProfileImageUrl(String profileImageUrl){ this.profileImageUrl=profileImageUrl; }
    public String getDemoCode(){ return demoCode; }
    public void setDemoCode(String demoCode){ this.demoCode=demoCode; }
    public Boolean isDemo(){ return demo; }
    public void setDemo(Boolean demo){ this.demo=demo; }
    public LocalDateTime getCreatedAt(){ return createdAt; }
}
