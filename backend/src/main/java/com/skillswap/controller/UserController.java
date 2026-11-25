package com.skillswap.controller;

import com.skillswap.model.User;
import com.skillswap.repository.UserRepository;
import org.springframework.http.*;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import java.io.*;
import java.nio.file.*;
import java.util.*;

@RestController
@RequestMapping("/api/users")
public class UserController {
    private final UserRepository users;
    private final PasswordEncoder passwordEncoder;
    @Value("${app.uploads.directory:uploads}") private String uploadsDirectory;

    public UserController(UserRepository users,PasswordEncoder passwordEncoder){
        this.users=users;
        this.passwordEncoder=passwordEncoder;
    }

    public record ProfileUpdate(String name, String bio, String location) {}
    public record PasswordUpdate(String currentPassword, String newPassword) {}
    private Map<String,Object> safe(User u) {
        Map<String,Object> m=new LinkedHashMap<>();
        m.put("id",u.getId()); m.put("name",u.getName()); m.put("email",u.getEmail());
        m.put("role",u.getRole()); m.put("skillsToTeach",u.getSkillsToTeach());
        m.put("skillsToLearn",u.getSkillsToLearn());
        m.put("bio",u.getBio()); m.put("location",u.getLocation()); m.put("createdAt",u.getCreatedAt());
        m.put("profileImageUrl",u.getProfileImageUrl());
        m.put("demo",Boolean.TRUE.equals(u.isDemo())); m.put("demoCode",u.getDemoCode());
        return m;
    }
    private Map<String,Object> publicProfile(User u) {
        Map<String,Object> m=safe(u);
        m.remove("email");
        return m;
    }

    @GetMapping("/me")
    public Map<String,Object> me(Authentication auth) {
        return safe(users.findByEmail(auth.getName()).orElseThrow());
    }
    @PutMapping("/me")
    public Map<String,Object> update(Authentication auth,@RequestBody ProfileUpdate req) {
        User u=users.findByEmail(auth.getName()).orElseThrow();
        if(req.name()!=null && !req.name().isBlank()) u.setName(req.name().trim());
        u.setBio(req.bio()); u.setLocation(req.location());
        return safe(users.save(u));
    }

    @PutMapping("/me/password")
    public ResponseEntity<?> updatePassword(Authentication auth,@RequestBody PasswordUpdate req) {
        if(req.currentPassword()==null || req.newPassword()==null ||
           req.newPassword().length()<8 || req.newPassword().length()>72)
            return ResponseEntity.badRequest().body(Map.of("error","New password must contain 8 to 72 characters"));
        User user=users.findByEmail(auth.getName()).orElseThrow();
        if(!passwordEncoder.matches(req.currentPassword(),user.getPassword()))
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                .body(Map.of("error","Current password is incorrect"));
        user.setPassword(passwordEncoder.encode(req.newPassword()));
        users.save(user);
        return ResponseEntity.ok(Map.of("message","Password updated"));
    }

    @PostMapping(value="/me/avatar",consumes=MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<?> uploadAvatar(Authentication auth,@RequestParam("avatar") MultipartFile avatar) {
        if(avatar.isEmpty() || avatar.getSize()>5*1024*1024)
            return ResponseEntity.badRequest().body(Map.of("error","Choose an image smaller than 5 MB"));
        byte[] content;
        try {
            content=avatar.getBytes();
        } catch(IOException error) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(Map.of("error","Unable to read the uploaded image"));
        }

        String extension;
        try(ImageInputStream input=ImageIO.createImageInputStream(new ByteArrayInputStream(content))) {
            if(input==null) return ResponseEntity.badRequest().body(Map.of("error","Upload a valid PNG or JPEG image"));
            Iterator<ImageReader> readers=ImageIO.getImageReaders(input);
            if(!readers.hasNext()) return ResponseEntity.badRequest().body(Map.of("error","Upload a valid PNG or JPEG image"));
            ImageReader reader=readers.next();
            try {
                reader.setInput(input,true,true);
                int width=reader.getWidth(0);
                int height=reader.getHeight(0);
                String format=reader.getFormatName().toLowerCase(Locale.ROOT);
                if(width<1 || height<1 || width>4096 || height>4096)
                    return ResponseEntity.badRequest().body(Map.of("error","Image dimensions must not exceed 4096 by 4096"));
                if("png".equals(format) && "image/png".equalsIgnoreCase(avatar.getContentType())) extension=".png";
                else if(("jpeg".equals(format) || "jpg".equals(format)) &&
                        "image/jpeg".equalsIgnoreCase(avatar.getContentType())) extension=".jpg";
                else return ResponseEntity.badRequest().body(Map.of("error","Upload a PNG or JPEG image"));
            } finally {
                reader.dispose();
            }
        } catch(IOException error) {
            return ResponseEntity.badRequest().body(Map.of("error","Upload a valid PNG or JPEG image"));
        }

        String fileName=UUID.randomUUID()+extension;
        Path root=Paths.get(uploadsDirectory).toAbsolutePath().normalize();
        Path avatars=root.resolve("avatars").normalize();
        Path destination=avatars.resolve(fileName).normalize();
        if(!destination.startsWith(avatars))
            return ResponseEntity.badRequest().body(Map.of("error","Invalid image path"));
        try {
            Files.createDirectories(avatars);
            Files.write(destination,content,StandardOpenOption.CREATE_NEW,StandardOpenOption.WRITE);
        } catch(IOException error) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(Map.of("error","Unable to store the uploaded image"));
        }

        User user=users.findByEmail(auth.getName()).orElseThrow();
        user.setProfileImageUrl("/uploads/avatars/"+fileName);
        return ResponseEntity.ok(safe(users.save(user)));
    }

    @GetMapping("/search")
    public List<Map<String,Object>> search(@RequestParam(defaultValue="") String query,Authentication auth) {
        User current=users.findByEmail(auth.getName()).orElseThrow();
        String term=query.trim().toLowerCase(Locale.ROOT);
        return users.findAll().stream()
            .filter(user->!user.getId().equals(current.getId()))
            .filter(user->!"ADMIN".equalsIgnoreCase(user.getRole()))
            .filter(user->term.isEmpty() ||
                contains(user.getName(),term) ||
                contains(user.getSkillsToTeach(),term) ||
                contains(user.getSkillsToLearn(),term))
            .limit(100)
            .map(this::publicProfile)
            .toList();
    }

    private boolean contains(String value,String term) {
        return value!=null && value.toLowerCase(Locale.ROOT).contains(term);
    }

    @GetMapping
    public ResponseEntity<?> all(Authentication auth) {
        User current=users.findByEmail(auth.getName()).orElseThrow();
        if(!"ADMIN".equalsIgnoreCase(current.getRole()))
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                .body(Map.of("error","Administrator access required"));
        return ResponseEntity.ok(users.findAll().stream().map(this::safe).toList());
    }
    @GetMapping("/{id}")
    public ResponseEntity<?> byId(@PathVariable Long id) {
        return users.findById(id).<ResponseEntity<?>>map(u->ResponseEntity.ok(publicProfile(u)))
            .orElseGet(()->ResponseEntity.notFound().build());
    }
}
