package com.colabspace.project;

import com.colabspace.auth.UserPrincipal;
import com.colabspace.project.ProjectDtos.CreateProjectRequest;
import com.colabspace.project.ProjectDtos.InviteMemberRequest;
import com.colabspace.project.ProjectDtos.MemberResponse;
import com.colabspace.project.ProjectDtos.ProjectResponse;
import com.colabspace.project.ProjectDtos.UpdateMemberRoleRequest;
import com.colabspace.project.ProjectDtos.UpdateProjectRequest;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/projects")
public class ProjectController {

    private final ProjectService projectService;

    public ProjectController(ProjectService projectService) {
        this.projectService = projectService;
    }

    @GetMapping
    public List<ProjectResponse> listProjects(@AuthenticationPrincipal UserPrincipal principal) {
        return projectService.listMyProjects(principal.getId());
    }

    @PostMapping
    public ResponseEntity<ProjectResponse> createProject(@Valid @RequestBody CreateProjectRequest request,
                                                         @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(projectService.createProject(request, principal.getId()));
    }

    @GetMapping("/{projectId}")
    public ProjectResponse getProject(@PathVariable Long projectId,
                                      @AuthenticationPrincipal UserPrincipal principal) {
        return projectService.getProject(projectId, principal.getId());
    }

    @PatchMapping("/{projectId}")
    public ProjectResponse updateProject(@PathVariable Long projectId,
                                         @Valid @RequestBody UpdateProjectRequest request,
                                         @AuthenticationPrincipal UserPrincipal principal) {
        return projectService.updateProject(projectId, request, principal.getId());
    }

    @GetMapping("/{projectId}/members")
    public List<MemberResponse> listMembers(@PathVariable Long projectId,
                                            @AuthenticationPrincipal UserPrincipal principal) {
        return projectService.listMembers(projectId, principal.getId());
    }

    @PostMapping("/{projectId}/members")
    public ResponseEntity<MemberResponse> inviteMember(@PathVariable Long projectId,
                                                       @Valid @RequestBody InviteMemberRequest request,
                                                       @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(projectService.inviteMember(projectId, request, principal.getId()));
    }

    @PatchMapping("/{projectId}/members/{memberUserId}")
    public MemberResponse updateRole(@PathVariable Long projectId,
                                     @PathVariable Long memberUserId,
                                     @Valid @RequestBody UpdateMemberRoleRequest request,
                                     @AuthenticationPrincipal UserPrincipal principal) {
        return projectService.updateMemberRole(projectId, memberUserId, request, principal.getId());
    }

    @DeleteMapping("/{projectId}/members/{memberUserId}")
    public ResponseEntity<Void> removeMember(@PathVariable Long projectId,
                                             @PathVariable Long memberUserId,
                                             @AuthenticationPrincipal UserPrincipal principal) {
        projectService.removeMember(projectId, memberUserId, principal.getId());
        return ResponseEntity.noContent().build();
    }
}
