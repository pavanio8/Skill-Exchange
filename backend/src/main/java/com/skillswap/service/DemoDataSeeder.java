package com.skillswap.service;

import com.skillswap.model.Skill;
import com.skillswap.model.User;
import com.skillswap.repository.SkillRepository;
import com.skillswap.repository.UserRepository;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import java.util.List;

@Component
@ConditionalOnProperty(name="app.demo-data.enabled",havingValue="true")
public class DemoDataSeeder implements ApplicationRunner {
    public static final String DEMO_PASSWORD="SkillSwapDemo2026!";

    private final UserRepository users;
    private final SkillRepository skills;
    private final PasswordEncoder passwordEncoder;

    public DemoDataSeeder(UserRepository users,SkillRepository skills,PasswordEncoder passwordEncoder) {
        this.users=users;
        this.skills=skills;
        this.passwordEncoder=passwordEncoder;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        for(DemoAccount account:accounts()) {
            User user=users.findByEmail(account.email()).orElse(null);
            if(user==null) {
                user=new User();
                user.setName(account.name());
                user.setEmail(account.email());
                user.setPassword(passwordEncoder.encode(DEMO_PASSWORD));
                user.setRole("BOTH");
                user.setSkillsToTeach(account.teaches());
                user.setSkillsToLearn(account.learns());
                user.setBio("DEMO SAMPLE account for testing SkillSwap.");
                user.setDemo(true);
                user.setDemoCode(account.code());
                user=users.save(user);
            } else if(!Boolean.TRUE.equals(user.isDemo())) {
                continue;
            }
            ensureSkill(user,account.teachSkill(),"TEACH",account.category(),"Intermediate");
            ensureSkill(user,account.learnSkill(),"LEARN",account.learnCategory(),"Beginner");
        }
    }

    private void ensureSkill(User owner,String name,String type,String category,String level) {
        boolean exists=skills.findByOwnerId(owner.getId()).stream()
            .anyMatch(skill->skill.getName().equalsIgnoreCase(name) && skill.getType().equalsIgnoreCase(type));
        if(exists) return;
        Skill skill=new Skill();
        skill.setName(name);
        skill.setType(type);
        skill.setCategory(category);
        skill.setLevel(level);
        skill.setDescription("DEMO SAMPLE listing. Use this account to explore and test exchanges.");
        skill.setOwner(owner);
        skills.save(skill);
    }

    private List<DemoAccount> accounts() {
        return List.of(
            new DemoAccount("DEMO-PYTHON-001","python.demo@example.test","DEMO — Python Developer",
                "Python, API development","Graphic design","Python programming","Programming",
                "Graphic design","Design"),
            new DemoAccount("DEMO-DESIGN-002","design.demo@example.test","DEMO — Graphic Designer",
                "Graphic design, branding","Web development","Graphic design","Design",
                "Web development","Web Development"),
            new DemoAccount("DEMO-WEB-003","web.demo@example.test","DEMO — Web Developer",
                "HTML, CSS, JavaScript","Java programming","Web development","Web Development",
                "Java programming","Programming"),
            new DemoAccount("DEMO-JAVA-004","java.demo@example.test","DEMO — Java Programmer",
                "Java, Spring Boot","UI/UX design","Java programming","Programming",
                "UI/UX design","Design"),
            new DemoAccount("DEMO-UX-005","ux.demo@example.test","DEMO — UI/UX Designer",
                "UI/UX design, prototyping","Python programming","UI/UX design","Design",
                "Python programming","Programming")
        );
    }

    private record DemoAccount(String code,String email,String name,String teaches,String learns,
                               String teachSkill,String category,String learnSkill,String learnCategory) {}
}
