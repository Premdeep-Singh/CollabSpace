package com.colabspace.activity;

import com.colabspace.activity.ActivityDtos.ActivityEventResponse;
import com.colabspace.activity.ActivityDtos.ProjectDashboardResponse;
import com.colabspace.auth.UserPrincipal;
import java.util.List;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/projects/{projectId}")
public class ActivityController {

    private final ActivityService activityService;

    public ActivityController(ActivityService activityService) {
        this.activityService = activityService;
    }

    @GetMapping("/activity")
    public List<ActivityEventResponse> listActivity(@PathVariable Long projectId,
                                                    @RequestParam(defaultValue = "40") int limit,
                                                    @AuthenticationPrincipal UserPrincipal principal) {
        return activityService.listActivity(projectId, limit, principal.getId());
    }

    @GetMapping("/dashboard")
    public ProjectDashboardResponse dashboard(@PathVariable Long projectId,
                                              @AuthenticationPrincipal UserPrincipal principal) {
        return activityService.getDashboard(projectId, principal.getId());
    }
}
