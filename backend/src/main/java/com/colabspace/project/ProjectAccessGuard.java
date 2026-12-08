package com.colabspace.project;

import com.colabspace.common.ApiException;
import org.springframework.stereotype.Component;

@Component
public class ProjectAccessGuard {

    private final ProjectMemberRepository memberRepository;
    private final ProjectRepository projectRepository;

    public ProjectAccessGuard(ProjectMemberRepository memberRepository, ProjectRepository projectRepository) {
        this.memberRepository = memberRepository;
        this.projectRepository = projectRepository;
    }

    public ProjectMember requireMembership(Long projectId, Long userId) {
        if (!projectRepository.existsById(projectId)) {
            throw ApiException.notFound("Project not found");
        }
        return memberRepository.findMembership(projectId, userId)
                .orElseThrow(() -> ApiException.forbidden("You do not have access to this project"));
    }

    public ProjectMember requireAdmin(Long projectId, Long userId) {
        ProjectMember member = requireMembership(projectId, userId);
        if (member.getRole() != ProjectRole.ADMIN) {
            throw ApiException.forbidden("Project Admin role is required for this action");
        }
        return member;
    }
}
