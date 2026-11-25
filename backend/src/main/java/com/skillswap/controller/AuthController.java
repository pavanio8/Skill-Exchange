package com.skillswap.controller;

import com.skillswap.model.User;
import com.skillswap.model.PasswordResetToken;
import com.skillswap.repository.PasswordResetTokenRepository;
import com.skillswap.repository.UserRepository;
import com.skillswap.security.JwtService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.http.*;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Base64;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@RestController
@RequestMapping("/api/auth")
public class AuthController {
    private static final Logger LOGGER=LoggerFactory.getLogger(AuthController.class);
    private static final SecureRandom RANDOM=new SecureRandom();
    private final UserRepository users;
    private final PasswordResetTokenRepository resetTokens;
    private final PasswordEncoder encoder;
    private final JwtService jwt;
    private final ObjectProvider<JavaMailSender> mailSenders;
    @Value("${app.admin.setup-key:}") private String adminSetupKey;
    @Value("${spring.mail.host:}") private String mailHost;
    @Value("${app.mail.from:no-reply@skillswap.local}") private String mailFrom;
    @Value("${app.frontend.base-url:http://localhost:5500}") private String frontendBaseUrl;
    public AuthController(UserRepository users,PasswordResetTokenRepository resetTokens,
                          PasswordEncoder encoder,JwtService jwt,ObjectProvider<JavaMailSender> mailSenders) {
        this.users=users; this.resetTokens=resetTokens; this.encoder=encoder; this.jwt=jwt;
        this.mailSenders=mailSenders;
    }

    public record RegisterRequest(@NotBlank @Size(max=80) String name,
                                  @Email @NotBlank @Size(max=140) String email,
                                  @NotBlank @Size(min=8,max=72) String password,
                                  @Pattern(regexp="(?i)TEACHER|LEARNER|BOTH") String role,
                                  @Size(max=1000) String skillsToTeach,
                                  @Size(max=1000) String skillsToLearn) {}
    public record LoginRequest(@Email @NotBlank String email, @NotBlank String password) {}
    public record AdminRegisterRequest(@NotBlank @Size(max=80) String name,
                                       @Email @NotBlank @Size(max=140) String email,
                                       @NotBlank @Size(min=8,max=72) String password,
                                       @NotBlank @Size(max=200) String setupKey) {}
    public record ForgotPasswordRequest(@Email @NotBlank @Size(max=140) String email) {}
    public record ResetPasswordRequest(@NotBlank @Size(max=100) String token,
                                      @NotBlank @Size(min=8,max=72) String newPassword) {}

    @PostMapping("/register")
    public ResponseEntity<?> register(@Valid @RequestBody RegisterRequest req) {
        String email=req.email().trim().toLowerCase();
        if(users.existsByEmail(email))
            return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of("error","Email already registered"));
        User u=new User(); u.setName(req.name().trim()); u.setEmail(email);
        u.setPassword(encoder.encode(req.password()));
        u.setRole(req.role()==null?"BOTH":req.role().toUpperCase());
        u.setSkillsToTeach(req.skillsToTeach());
        u.setSkillsToLearn(req.skillsToLearn());
        users.save(u);
        return ResponseEntity.status(HttpStatus.CREATED)
            .body(Map.of("token",jwt.generate(email),"message","Registration successful"));
    }

    @PostMapping("/admin/register")
    public ResponseEntity<?> registerAdmin(@Valid @RequestBody AdminRegisterRequest req) {
        if(adminSetupKey.isBlank() || !MessageDigest.isEqual(
                adminSetupKey.getBytes(StandardCharsets.UTF_8),
                req.setupKey().getBytes(StandardCharsets.UTF_8)))
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                .body(Map.of("error","Administrator sign-up key is invalid or disabled"));
        if(users.existsByRole("ADMIN"))
            return ResponseEntity.status(HttpStatus.CONFLICT)
                .body(Map.of("error","Administrator setup has already been completed"));

        String email=req.email().trim().toLowerCase();
        if(users.existsByEmail(email))
            return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of("error","Email already registered"));
        User user=new User();
        user.setName(req.name().trim());
        user.setEmail(email);
        user.setPassword(encoder.encode(req.password()));
        user.setRole("ADMIN");
        users.save(user);
        return ResponseEntity.status(HttpStatus.CREATED)
            .body(Map.of("token",jwt.generate(email),"message","Administrator account created"));
    }

    @PostMapping("/login")
    public ResponseEntity<?> login(@Valid @RequestBody LoginRequest req) {
        return users.findByEmail(req.email().trim().toLowerCase())
            .filter(u->encoder.matches(req.password(),u.getPassword()))
            .<ResponseEntity<?>>map(u->ResponseEntity.ok(Map.of(
                "token",jwt.generate(u.getEmail()),"message","Login successful")))
            .orElseGet(()->ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                .body(Map.of("error","Invalid email or password")));
    }

    @PostMapping("/forgot-password")
    public ResponseEntity<?> forgotPassword(@Valid @RequestBody ForgotPasswordRequest req) {
        JavaMailSender mailSender=mailSenders.getIfAvailable();
        if(mailHost.isBlank() || mailSender==null)
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                .body(Map.of("error","Password reset email is not configured. Configure MAIL_HOST and SMTP settings."));

        User user=users.findByEmail(req.email().trim().toLowerCase()).orElse(null);
        if(user==null)
            return ResponseEntity.accepted().body(Map.of("message","If that address is registered, a reset link will be sent."));

        byte[] randomBytes=new byte[32];
        RANDOM.nextBytes(randomBytes);
        String token=Base64.getUrlEncoder().withoutPadding().encodeToString(randomBytes);
        resetTokens.deleteByUserId(user.getId());
        PasswordResetToken resetToken=new PasswordResetToken();
        resetToken.setUser(user);
        resetToken.setTokenHash(hashToken(token));
        resetToken.setExpiresAt(LocalDateTime.now().plusMinutes(30));
        resetTokens.save(resetToken);

        String resetUrl=frontendBaseUrl.replaceAll("/+$","")+"/login.html?reset="+token;
        SimpleMailMessage email=new SimpleMailMessage();
        email.setFrom(mailFrom);
        email.setTo(user.getEmail());
        email.setSubject("Reset your SkillSwap password");
        email.setText("Use this one-time link within 30 minutes to reset your SkillSwap password:\n\n"+
            resetUrl+"\n\nIf you did not request this, you can ignore this email.");
        try {
            mailSender.send(email);
        } catch(MailException error) {
            resetTokens.delete(resetToken);
            LOGGER.error("Unable to deliver password reset email",error);
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                .body(Map.of("error","Unable to deliver the reset email. Check the SMTP configuration."));
        }
        return ResponseEntity.accepted().body(Map.of("message","If that address is registered, a reset link will be sent."));
    }

    @PostMapping("/reset-password")
    @Transactional
    public ResponseEntity<?> resetPassword(@Valid @RequestBody ResetPasswordRequest req) {
        PasswordResetToken resetToken=resetTokens
            .findByTokenHashAndExpiresAtAfter(hashToken(req.token()),LocalDateTime.now())
            .orElse(null);
        if(resetToken==null)
            return ResponseEntity.badRequest().body(Map.of("error","This password reset link is invalid or expired."));
        User user=resetToken.getUser();
        user.setPassword(encoder.encode(req.newPassword()));
        users.save(user);
        resetTokens.deleteByUserId(user.getId());
        return ResponseEntity.ok(Map.of("message","Password reset successful. You can now sign in."));
    }

    private String hashToken(String token) {
        try {
            byte[] digest=MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8));
            return Base64.getEncoder().encodeToString(digest);
        } catch(NoSuchAlgorithmException error) {
            throw new IllegalStateException("SHA-256 is required for password reset tokens",error);
        }
    }
}
