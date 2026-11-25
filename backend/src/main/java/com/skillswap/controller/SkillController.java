package com.skillswap.controller;

import com.skillswap.model.*;
import com.skillswap.repository.*;
import org.springframework.http.*;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import java.util.*;

@RestController
@RequestMapping("/api/skills")
public class SkillController {
    private final SkillRepository skills; private final UserRepository users;
    public SkillController(SkillRepository skills,UserRepository users){this.skills=skills;this.users=users;}
    public record SkillRequest(String name,String description,String type,String level,String category) {}

    @PostMapping
    public ResponseEntity<?> create(Authentication auth,@RequestBody SkillRequest req) {
        if(req.name()==null || req.name().isBlank() ||
           req.type()==null || !List.of("TEACH","LEARN").contains(req.type().toUpperCase()))
            return ResponseEntity.badRequest().body(Map.of("error","Provide a skill name and type TEACH or LEARN"));
        Skill s=new Skill(); s.setName(req.name().trim()); s.setDescription(req.description());
        s.setType(req.type().toUpperCase()); s.setLevel(req.level()); s.setCategory(req.category());
        s.setOwner(users.findByEmail(auth.getName()).orElseThrow());
        return ResponseEntity.status(HttpStatus.CREATED).body(skills.save(s));
    }
    @GetMapping
    public List<Skill> list(@RequestParam(required=false) String type,
                            @RequestParam(required=false) String search,
                            @RequestParam(required=false) String category) {
        return skills.findAll().stream()
            .filter(s->type==null || type.isBlank() || s.getType().equalsIgnoreCase(type))
            .filter(s->search==null || search.isBlank() || s.getName().toLowerCase().contains(search.toLowerCase()))
            .filter(s->category==null || category.isBlank() || (s.getCategory()!=null && s.getCategory().toLowerCase().contains(category.toLowerCase())))
            .toList();
    }
    @GetMapping("/mine")
    public List<Skill> mine(Authentication auth) {
        User u=users.findByEmail(auth.getName()).orElseThrow();
        return skills.findByOwnerId(u.getId());
    }
    @PutMapping("/{id}")
    public ResponseEntity<?> update(@PathVariable Long id,@RequestBody SkillRequest req,Authentication auth) {
        Skill s=skills.findById(id).orElse(null);
        if(s==null) return ResponseEntity.notFound().build();
        if(!s.getOwner().getEmail().equals(auth.getName())) return ResponseEntity.status(403).build();
        if(req.name()==null || req.name().isBlank())
            return ResponseEntity.badRequest().body(Map.of("error","Provide a skill name"));
        s.setName(req.name().trim());
        s.setDescription(req.description());
        s.setCategory(req.category());
        s.setLevel(req.level());
        return ResponseEntity.ok(skills.save(s));
    }
    @DeleteMapping("/{id}")
    public ResponseEntity<?> delete(@PathVariable Long id,Authentication auth) {
        Skill s=skills.findById(id).orElse(null);
        if(s==null) return ResponseEntity.notFound().build();
        if(!s.getOwner().getEmail().equals(auth.getName())) return ResponseEntity.status(403).build();
        skills.delete(s); return ResponseEntity.noContent().build();
    }
}
