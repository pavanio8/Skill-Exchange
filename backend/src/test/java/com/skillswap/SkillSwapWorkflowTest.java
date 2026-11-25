package com.skillswap;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.junit.jupiter.api.AfterAll;
import java.awt.image.BufferedImage;
import javax.imageio.ImageIO;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.*;
import java.nio.charset.StandardCharsets;
import java.util.Comparator;
import java.util.UUID;
import java.util.stream.Stream;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = {
    "spring.datasource.url=jdbc:h2:mem:skillswap;DB_CLOSE_DELAY=-1;MODE=MySQL",
    "spring.datasource.username=sa",
    "spring.datasource.password=",
    "spring.datasource.driver-class-name=org.h2.Driver",
    "spring.jpa.hibernate.ddl-auto=create-drop",
    "app.admin.setup-key=test-admin-setup-key",
    "app.cors.allowed-origins=http://localhost:5500"
})
@AutoConfigureMockMvc
class SkillSwapWorkflowTest {
    private static final Path uploadDirectory=Paths.get(System.getProperty("java.io.tmpdir"),
        "skillswap-workflow-"+UUID.randomUUID()).toAbsolutePath();

    @DynamicPropertySource
    static void uploadDirectoryProperty(DynamicPropertyRegistry registry) {
        registry.add("app.uploads.directory",uploadDirectory::toString);
    }

    @AfterAll
    static void cleanUploadedTestFiles() throws IOException {
        if(!Files.exists(uploadDirectory)) return;
        try(Stream<Path> paths=Files.walk(uploadDirectory)) {
            for(Path path:paths.sorted(Comparator.reverseOrder()).toList()) Files.deleteIfExists(path);
        }
    }

    @Autowired private MockMvc mvc;
    @Autowired private ObjectMapper objectMapper;

    @Test
    void registrationLoginExchangeNotificationsAndMessagingWorkTogether() throws Exception {
        mvc.perform(post("/api/auth/admin/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(new AdminRegisterPayload(
                    "Administrator", "admin@example.test", "password-123", "wrong-key"))))
            .andExpect(status().isForbidden());
        registerAdmin();
        String adminToken = login("admin@example.test");
        mvc.perform(post("/api/auth/admin/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(new AdminRegisterPayload(
                    "Second Admin", "second-admin@example.test", "password-123", "test-admin-setup-key"))))
            .andExpect(status().isConflict());

        register("Learner", "learner@example.test", "LEARNER", "Guitar");
        register("Teacher", "teacher@example.test", "TEACHER", "Piano");

        String learnerToken = login("learner@example.test");
        String teacherToken = login("teacher@example.test");
        long learnerId = profileId(learnerToken);
        long teacherId = profileId(teacherToken);

        MvcResult skillResult = mvc.perform(post("/api/skills")
                .header("Authorization", bearer(teacherToken))
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"name":"Guitar","description":"Beginner lessons","type":"TEACH","category":"Music","level":"Intermediate"}
                    """))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.owner.password").doesNotExist())
            .andReturn();
        long skillId = json(skillResult).get("id").asLong();

        MvcResult requestResult = mvc.perform(post("/api/requests")
                .header("Authorization", bearer(learnerToken))
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(new ExchangePayload(teacherId, skillId, "I would love to learn."))))
            .andExpect(status().isCreated())
            .andReturn();
        long requestId = json(requestResult).get("id").asLong();

        MvcResult incomingNotification = mvc.perform(get("/api/notifications")
                .header("Authorization", bearer(teacherToken)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[0].message", containsString("sent you a request")))
            .andReturn();
        long notificationId = json(incomingNotification).get(0).get("id").asLong();
        mvc.perform(patch("/api/notifications/{id}/read", notificationId)
                .header("Authorization", bearer(teacherToken)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.read").value(true));

        mvc.perform(patch("/api/requests/{id}", requestId)
                .header("Authorization", bearer(teacherToken))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"status\":\"ACCEPTED\"}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("ACCEPTED"));
        mvc.perform(get("/api/notifications")
                .header("Authorization", bearer(learnerToken)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[0].message", containsString("accepted your skill exchange request")));

        mvc.perform(post("/api/messages")
                .header("Authorization", bearer(learnerToken))
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(new MessagePayload(teacherId, "Let’s set up a time."))))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.sender.password").doesNotExist())
            .andExpect(jsonPath("$.content").value("Let’s set up a time."));

        mvc.perform(post("/api/messages")
                .header("Authorization", bearer(teacherToken))
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(new MessagePayload(learnerId, "Tuesday works for me."))))
            .andExpect(status().isCreated());

        mvc.perform(get("/api/messages/with/{id}", learnerId)
                .header("Authorization", bearer(teacherToken)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[0].content").value("Let’s set up a time."))
            .andExpect(jsonPath("$[1].content").value("Tuesday works for me."));

        mvc.perform(get("/api/messages/conversations")
                .header("Authorization", bearer(learnerToken)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$", hasSize(1)))
            .andExpect(jsonPath("$[0].userId").value(teacherId))
            .andExpect(jsonPath("$[0].userName").value("Teacher"))
            .andExpect(jsonPath("$[0].latestMessage").value("Tuesday works for me."))
            .andExpect(jsonPath("$[0].unreadCount").value(1));
        mvc.perform(get("/api/messages/with/{id}", teacherId)
                .header("Authorization", bearer(learnerToken)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[1].read").value(true));
        mvc.perform(get("/api/messages/conversations")
                .header("Authorization", bearer(learnerToken)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[0].unreadCount").value(0));

        mvc.perform(post("/api/reviews")
                .header("Authorization", bearer(learnerToken))
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(new ReviewPayload(teacherId, 5, "Clear and helpful."))))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.rating").value(5));
        mvc.perform(get("/api/reviews/user/{id}", teacherId)
                .header("Authorization", bearer(learnerToken)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[0].reviewer.name").value("Learner"));

        mvc.perform(put("/api/users/me")
                .header("Authorization", bearer(learnerToken))
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(
                    new ProfileUpdatePayload("Learner Updated", "Curious about music.", "Auckland"))))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.name").value("Learner Updated"))
            .andExpect(jsonPath("$.location").value("Auckland"));

        mvc.perform(get("/api/users/search")
                .param("query", "Teacher")
                .header("Authorization", bearer(learnerToken)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$", hasSize(1)))
            .andExpect(jsonPath("$[0].name").value("Teacher"))
            .andExpect(jsonPath("$[0].email").doesNotExist());
        mvc.perform(put("/api/users/me/password")
                .header("Authorization", bearer(learnerToken))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"currentPassword\":\"wrong-password\",\"newPassword\":\"new-password-123\"}"))
            .andExpect(status().isUnauthorized());
        mvc.perform(put("/api/users/me/password")
                .header("Authorization", bearer(learnerToken))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"currentPassword\":\"password-123\",\"newPassword\":\"new-password-123\"}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.message").value("Password updated"));
        mvc.perform(post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(new LoginPayload("learner@example.test", "new-password-123"))))
            .andExpect(status().isOk());
        mvc.perform(post("/api/auth/forgot-password")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"learner@example.test\"}"))
            .andExpect(status().isServiceUnavailable());
        mvc.perform(multipart("/api/users/me/avatar")
                .file(new MockMultipartFile("avatar","not-an-image.png","image/png",
                    "not an image".getBytes(StandardCharsets.UTF_8)))
                .header("Authorization", bearer(learnerToken)))
            .andExpect(status().isBadRequest());
        ByteArrayOutputStream pngBytes=new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(1,1,BufferedImage.TYPE_INT_RGB),"png",pngBytes);
        MvcResult avatarResult=mvc.perform(multipart("/api/users/me/avatar")
                .file(new MockMultipartFile("avatar","avatar.png","image/png",pngBytes.toByteArray()))
                .header("Authorization", bearer(learnerToken)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.profileImageUrl").value(org.hamcrest.Matchers.startsWith("/uploads/avatars/")))
            .andReturn();
        String avatarUrl=json(avatarResult).get("profileImageUrl").asText();
        mvc.perform(get(avatarUrl))
            .andExpect(status().isOk())
            .andExpect(content().contentTypeCompatibleWith(MediaType.IMAGE_PNG));

        mvc.perform(get("/api/skills")
                .param("type", "TEACH")
                .param("search", "Guitar")
                .param("category", "Music")
                .header("Authorization", bearer(learnerToken)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$", hasSize(1)));
        mvc.perform(put("/api/skills/{id}", skillId)
                .header("Authorization", bearer(teacherToken))
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(
                    new SkillPayload("Acoustic guitar", "Updated lessons", "Music", "Advanced"))))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.name").value("Acoustic guitar"));

        mvc.perform(get("/api/users/me")
                .header("Authorization", bearer(learnerToken)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.role").value("LEARNER"))
            .andExpect(jsonPath("$.skillsToLearn").value("Guitar"))
            .andExpect(jsonPath("$.password").doesNotExist());

        mvc.perform(get("/api/admin/overview")
                .header("Authorization", bearer(adminToken)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.members").value(2))
            .andExpect(jsonPath("$.skills").value(1))
            .andExpect(jsonPath("$.requests").value(1))
            .andExpect(jsonPath("$.messages").value(2));
        mvc.perform(get("/api/admin/overview")
                .header("Authorization", bearer(learnerToken)))
            .andExpect(status().isForbidden());
        mvc.perform(get("/api/users")
                .header("Authorization", bearer(learnerToken)))
            .andExpect(status().isForbidden());

        MvcResult pendingRequest = mvc.perform(post("/api/requests")
                .header("Authorization", bearer(learnerToken))
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(new ExchangePayload(teacherId, skillId, "A second exchange."))))
            .andExpect(status().isCreated())
            .andReturn();
        long pendingRequestId = json(pendingRequest).get("id").asLong();
        mvc.perform(delete("/api/requests/{id}", pendingRequestId)
                .header("Authorization", bearer(teacherToken)))
            .andExpect(status().isForbidden());
        mvc.perform(delete("/api/requests/{id}", pendingRequestId)
                .header("Authorization", bearer(learnerToken)))
            .andExpect(status().isNoContent());

        MvcResult extraSkill = mvc.perform(post("/api/skills")
                .header("Authorization", bearer(teacherToken))
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"name":"Watercolor","description":"Painting basics","type":"TEACH","category":"Art","level":"Beginner"}
                    """))
            .andExpect(status().isCreated())
            .andReturn();
        long extraSkillId = json(extraSkill).get("id").asLong();
        mvc.perform(delete("/api/skills/{id}", extraSkillId)
                .header("Authorization", bearer(teacherToken)))
            .andExpect(status().isNoContent());
        mvc.perform(get("/api/skills/mine")
                .header("Authorization", bearer(teacherToken)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$", hasSize(1)));
    }

    private void registerAdmin() throws Exception {
        mvc.perform(post("/api/auth/admin/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(new AdminRegisterPayload(
                    "Administrator", "admin@example.test", "password-123", "test-admin-setup-key"))))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.token").isNotEmpty());
    }

    private void register(String name, String email, String role, String skillsToLearn) throws Exception {
        mvc.perform(post("/api/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(new RegisterPayload(name, email, "password-123", role, skillsToLearn))))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.token").isNotEmpty());
    }

    private String login(String email) throws Exception {
        MvcResult result = mvc.perform(post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(new LoginPayload(email, "password-123"))))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.token").isNotEmpty())
            .andReturn();
        return json(result).get("token").asText();
    }

    private long profileId(String token) throws Exception {
        MvcResult result = mvc.perform(get("/api/users/me")
                .header("Authorization", bearer(token)))
            .andExpect(status().isOk())
            .andReturn();
        return json(result).get("id").asLong();
    }

    private JsonNode json(MvcResult result) throws Exception {
        return objectMapper.readTree(result.getResponse().getContentAsString());
    }

    private String bearer(String token) {
        return "Bearer " + token;
    }

    private record RegisterPayload(String name, String email, String password, String role, String skillsToLearn) {}
    private record LoginPayload(String email, String password) {}
    private record AdminRegisterPayload(String name, String email, String password, String setupKey) {}
    private record ExchangePayload(long receiverId, long skillId, String message) {}
    private record MessagePayload(long receiverId, String content) {}
    private record ReviewPayload(long reviewedUserId, int rating, String comment) {}
    private record ProfileUpdatePayload(String name, String bio, String location) {}
    private record SkillPayload(String name, String description, String category, String level) {}
}
