package com.skillswap.repository;
import com.skillswap.model.Skill;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
public interface SkillRepository extends JpaRepository<Skill,Long> {
    List<Skill> findByTypeIgnoreCase(String type);
    List<Skill> findByNameContainingIgnoreCase(String name);
    List<Skill> findByOwnerId(Long ownerId);
}
