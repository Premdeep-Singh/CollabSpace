package com.colabspace.project;

import com.colabspace.activity.ActivityEventType;
import com.colabspace.activity.ActivityRecorder;
import com.colabspace.auth.User;
import com.colabspace.auth.UserRepository;
import com.colabspace.common.ApiException;
import com.colabspace.project.ProjectDtos.CreateProjectRequest;
import com.colabspace.project.ProjectDtos.InviteMemberRequest;
import com.colabspace.project.ProjectDtos.MemberResponse;
import com.colabspace.project.ProjectDtos.ProjectResponse;
import com.colabspace.project.ProjectDtos.UpdateMemberRoleRequest;
import com.colabspace.project.ProjectDtos.UpdateProjectRequest;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ProjectService {

    private final ProjectRepository projectRepository;
    private final ProjectMemberRepository memberRepository;
    private final UserRepository userRepository;
    private final ProjectAccessGuard accessGuard;
    private final ActivityRecorder activityRecorder;

    public ProjectService(ProjectRepository projectRepository,
                          ProjectMemberRepository memberRepository,
                          UserRepository userRepository,
                          ProjectAccessGuard accessGuard,
                          ActivityRecorder activityRecorder) {
        this.projectRepository = projectRepository;
        this.memberRepository = memberRepository;
        this.userRepository = userRepository;
        this.accessGuard = accessGuard;
        this.activityRecorder = activityRecorder;
    }

    @Transactional(readOnly = true)
    public List<ProjectResponse> listMyProjects(Long userId) {
        return projectRepository.findAllByMemberUserId(userId).stream()
                .map(project -> {
                    ProjectMember member = memberRepository.findMembership(project.getId(), userId).orElseThrow();
                    return toResponse(project, member.getRole());
                })
                .toList();
    }

    @Transactional(readOnly = true)
    public ProjectResponse getProject(Long projectId, Long userId) {
        ProjectMember member = accessGuard.requireMembership(projectId, userId);
        return toResponse(member.getProject(), member.getRole());
    }

    @Transactional
    public ProjectResponse createProject(CreateProjectRequest request, Long userId) {
        User creator = userRepository.findById(userId)
                .orElseThrow(() -> ApiException.notFound("User not found"));

        Project project = new Project();
        project.setName(request.name().trim());
        project.setDescription(request.description() != null ? request.description().trim() : null);
        project.setAiEnabled(Boolean.TRUE.equals(request.aiEnabled()));
        project.setCreatedBy(creator);
        Project saved = projectRepository.save(project);

        ProjectMember adminMembership = new ProjectMember();
        adminMembership.setProject(saved);
        adminMembership.setUser(creator);
        adminMembership.setRole(ProjectRole.ADMIN);
        memberRepository.save(adminMembership);

        activityRecorder.record(
                saved.getId(),
                creator,
                ActivityEventType.PROJECT_CREATED,
                "PROJECT",
                saved.getId(),
                "Created project \"" + saved.getName() + "\"",
                Map.of("aiEnabled", saved.isAiEnabled())
        );

        return toResponse(saved, ProjectRole.ADMIN);
    }

    @Transactional
    public ProjectResponse updateProject(Long projectId, UpdateProjectRequest request, Long userId) {
        ProjectMember actorMember = accessGuard.requireAdmin(projectId, userId);
        Project project = actorMember.getProject();

        if (request.name() != null && !request.name().isBlank()) {
            project.setName(request.name().trim());
        }
        if (request.description() != null) {
            project.setDescription(request.description().trim());
        }
        if (request.aiEnabled() != null) {
            project.setAiEnabled(request.aiEnabled());
        }

        Project saved = projectRepository.save(project);
        activityRecorder.record(
                saved.getId(),
                actorMember.getUser(),
                ActivityEventType.PROJECT_UPDATED,
                "PROJECT",
                saved.getId(),
                "Updated project settings (AI enabled: " + saved.isAiEnabled() + ")",
                Map.of("aiEnabled", saved.isAiEnabled())
        );
        return toResponse(saved, ProjectRole.ADMIN);
    }

    @Transactional(readOnly = true)
    public List<MemberResponse> listMembers(Long projectId, Long userId) {
        accessGuard.requireMembership(projectId, userId);
        return memberRepository.findAllByProjectIdWithUser(projectId).stream()
                .map(MemberResponse::from)
                .toList();
    }

    @Transactional
    public MemberResponse inviteMember(Long projectId, InviteMemberRequest request, Long userId) {
        ProjectMember actorMember = accessGuard.requireAdmin(projectId, userId);
        User targetUser = userRepository.findByEmailIgnoreCase(request.email().trim())
                .orElseThrow(() -> ApiException.notFound("No registered user found with email: " + request.email()));

        if (memberRepository.existsByProjectIdAndUserId(projectId, targetUser.getId())) {
            throw ApiException.conflict("User is already a member of this project");
        }

        ProjectRole role = request.role() != null ? request.role() : ProjectRole.MEMBER;
        ProjectMember newMember = new ProjectMember();
        newMember.setProject(actorMember.getProject());
        newMember.setUser(targetUser);
        newMember.setRole(role);
        ProjectMember saved = memberRepository.save(newMember);

        activityRecorder.record(
                projectId,
                actorMember.getUser(),
                ActivityEventType.MEMBER_ADDED,
                "MEMBER",
                targetUser.getId(),
                "Added " + targetUser.getDisplayName() + " (@" + targetUser.getUsername() + ") as " + role,
                Map.of("role", role.name(), "memberEmail", targetUser.getEmail())
        );

        return MemberResponse.from(saved);
    }

    @Transactional
    public MemberResponse updateMemberRole(Long projectId, Long targetUserId, UpdateMemberRoleRequest request, Long userId) {
        ProjectMember actorMember = accessGuard.requireAdmin(projectId, userId);
        ProjectMember targetMember = memberRepository.findMembership(projectId, targetUserId)
                .orElseThrow(() -> ApiException.notFound("Member not found in project"));

        if (targetMember.getRole() == ProjectRole.ADMIN && request.role() == ProjectRole.MEMBER) {
            long adminCount = memberRepository.countByProjectIdAndRole(projectId, ProjectRole.ADMIN);
            if (adminCount <= 1) {
                throw ApiException.badRequest("Project must retain at least one Project Admin");
            }
        }

        targetMember.setRole(request.role());
        ProjectMember saved = memberRepository.save(targetMember);

        activityRecorder.record(
                projectId,
                actorMember.getUser(),
                ActivityEventType.MEMBER_ROLE_UPDATED,
                "MEMBER",
                targetUserId,
                "Updated " + targetMember.getUser().getDisplayName() + "'s role to " + request.role(),
                Map.of("role", request.role().name())
        );

        return MemberResponse.from(saved);
    }

    @Transactional
    public void removeMember(Long projectId, Long targetUserId, Long userId) {
        ProjectMember actorMember = accessGuard.requireAdmin(projectId, userId);
        ProjectMember targetMember = memberRepository.findMembership(projectId, targetUserId)
                .orElseThrow(() -> ApiException.notFound("Member not found in project"));

        if (targetMember.getRole() == ProjectRole.ADMIN
                && memberRepository.countByProjectIdAndRole(projectId, ProjectRole.ADMIN) <= 1) {
            throw ApiException.badRequest("Cannot remove the last Project Admin");
        }

        String label = targetMember.getUser().getDisplayName();
        memberRepository.delete(targetMember);

        activityRecorder.record(
                projectId,
                actorMember.getUser(),
                ActivityEventType.MEMBER_REMOVED,
                "MEMBER",
                targetUserId,
                "Removed " + label + " from the project",
                Map.of()
        );
    }

    private ProjectResponse toResponse(Project project, ProjectRole myRole) {
        return new ProjectResponse(
                project.getId(),
                project.getName(),
                project.getDescription(),
                project.isAiEnabled(),
                myRole,
                memberRepository.countByProjectId(project.getId()),
                project.getCreatedAt(),
                project.getUpdatedAt()
        );
    }
}
