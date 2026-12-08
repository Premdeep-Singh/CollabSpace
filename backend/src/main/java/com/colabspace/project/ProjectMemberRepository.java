package com.colabspace.project;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface ProjectMemberRepository extends JpaRepository<ProjectMember, Long> {

    @Query("select pm from ProjectMember pm join fetch pm.user where pm.project.id = :projectId order by pm.joinedAt asc")
    List<ProjectMember> findAllByProjectIdWithUser(Long projectId);

    @Query("select pm from ProjectMember pm join fetch pm.project join fetch pm.user where pm.project.id = :projectId and pm.user.id = :userId")
    Optional<ProjectMember> findMembership(Long projectId, Long userId);

    boolean existsByProjectIdAndUserId(Long projectId, Long userId);
    long countByProjectIdAndRole(Long projectId, ProjectRole role);
    long countByProjectId(Long projectId);
}
