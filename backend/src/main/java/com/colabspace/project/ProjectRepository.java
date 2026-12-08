package com.colabspace.project;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface ProjectRepository extends JpaRepository<Project, Long> {
    @Query("select pm.project from ProjectMember pm where pm.user.id = :userId order by pm.project.updatedAt desc")
    List<Project> findAllByMemberUserId(Long userId);
}
