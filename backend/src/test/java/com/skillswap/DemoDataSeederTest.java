package com.skillswap;

import com.skillswap.repository.SkillRepository;
import com.skillswap.repository.UserRepository;
import com.skillswap.service.DemoDataSeeder;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import org.springframework.http.MediaType;

@SpringBootTest(properties = {
    "spring.datasource.url=jdbc:h2:mem:skillswap_demo;DB_CLOSE_DELAY=-1;MODE=MySQL",
    "spring.datasource.username=sa",
    "spring.datasource.password=",
    "spring.datasource.driver-class-name=org.h2.Driver",
    "spring.jpa.hibernate.ddl-auto=create-drop",
    "app.demo-data.enabled=true",
    "app.cors.allowed-origins=http://localhost:5500"
})
@AutoConfigureMockMvc
class DemoDataSeederTest {
    @Autowired private UserRepository users;
    @Autowired private SkillRepository skills;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private MockMvc mvc;

    @Test
    void seedsLabeledDatabaseBackedDemoAccountsAndSkills() throws Exception {
        assertThat(users.findAll()).hasSize(5);
        var python=users.findByEmail("python.demo@example.test").orElseThrow();
        assertThat(python.isDemo()).isTrue();
        assertThat(python.getDemoCode()).isEqualTo("DEMO-PYTHON-001");
        assertThat(passwordEncoder.matches(DemoDataSeeder.DEMO_PASSWORD,python.getPassword())).isTrue();
        assertThat(skills.findByOwnerId(python.getId()))
            .extracting(skill->skill.getType())
            .containsExactlyInAnyOrder("TEACH","LEARN");

        mvc.perform(post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"email":"python.demo@example.test","password":"SkillSwapDemo2026!"}
                    """))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.token").isNotEmpty());
    }
}
