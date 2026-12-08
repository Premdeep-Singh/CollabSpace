package com.colabspace.project;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;

public final class ProjectDtos {

    private ProjectDtos() {}

    public record CreateProjectRequest(
            @NotBlank @Size(min = 2, max = 140) String name,
            @Size(max = 2000) String description,
            Boolean aiEnabled
    ) {}

    public record UpdateProjectRequest(
            @Size(min = 2, max = 140) String name,
            @Size(max = 2000) String description,
            Boolean aiEnabled
    ) {}

    public record InviteMemberRequest(
            @NotBlank @Email String email,
            ProjectRole role
    ) {}

    public record UpdateMemberRoleRequest(
            @NotNull ProjectRole role
    ) {}

    public record ProjectResponse(
            Long id,
            String name,
            String description,
            boolean aiEnabled,
            ProjectRole myRole,
            long memberCount,
            Instant createdAt,
            Instant updatedAt
    ) {}

    public record MemberResponse(
            Long userId,
            String email,
            String username,
            String displayName,
            ProjectRole role,
            Instant joinedAt
    ) {
        public static MemberResponse from(ProjectMember member) {
            return new MemberResponse(
                    member.getUser().getId(),
                    member.getUser().getEmail(),
                    member.getUser().getUsername(),
                    member.getUser().getDisplayName(),
                    member.getRole(),
                    member.getJoinedAt()
            );
        }
    }
}
