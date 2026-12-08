package com.colabspace.ai;

import com.colabspace.ai.AiContextBuilder.ActivityContext;
import com.colabspace.ai.AiContextBuilder.DiscussionContext;
import com.colabspace.ai.AiContextBuilder.ProjectContextSnapshot;
import com.colabspace.ai.AiContextBuilder.TaskContext;
import com.colabspace.ai.AiDtos.AiStructuredOutput;
import com.colabspace.ai.AiDtos.DiscussionDigestItem;
import com.colabspace.ai.AiDtos.EntityReference;
import com.colabspace.ai.AiDtos.RecommendationItem;
import com.colabspace.ai.AiDtos.RiskItem;
import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
public class OfflineFallbackAiProvider implements AiProviderClient {

    @Override
    public boolean isConfigured() {
        return true;
    }

    @Override
    public ProviderResult analyze(ProjectContextSnapshot snapshot) {
        long openDiscussions = snapshot.discussions().stream().filter(d -> "OPEN".equals(d.status())).count();
        long resolvedDiscussions = snapshot.discussions().stream().filter(d -> "RESOLVED".equals(d.status())).count();
        long overdueTasks = snapshot.tasks().stream().filter(TaskContext::overdue).count();
        long blockedTasks = snapshot.tasks().stream().filter(t -> "BLOCKED".equals(t.status())).count();
        long doneTasks = snapshot.tasks().stream().filter(t -> "DONE".equals(t.status())).count();
        long unassignedTasks = snapshot.tasks().stream()
                .filter(t -> !"DONE".equals(t.status()) && t.assigneeUsername() == null)
                .count();

        String summary = buildSummary(snapshot, openDiscussions, resolvedDiscussions,
                overdueTasks, blockedTasks, doneTasks, unassignedTasks);

        List<String> highlights = new ArrayList<>();
        highlights.add(snapshot.tasks().size() + " tracked tasks (" + doneTasks + " done, "
                + overdueTasks + " overdue, " + blockedTasks + " blocked).");
        highlights.add(snapshot.discussions().size() + " discussions (" + openDiscussions + " open, "
                + resolvedDiscussions + " with recorded conclusions).");
        if (!snapshot.recentActivity().isEmpty()) {
            ActivityContext latest = snapshot.recentActivity().get(0);
            highlights.add("Latest update: " + latest.summary());
        }
        if (snapshot.focusQuestion() != null && !snapshot.focusQuestion().isBlank()) {
            highlights.add("Focus addressed: " + snapshot.focusQuestion().trim());
        }

        List<DiscussionDigestItem> discussionDigest = snapshot.discussions().stream()
                .map(this::toDigestItem)
                .toList();

        List<RiskItem> risks = new ArrayList<>();
        for (TaskContext task : snapshot.tasks()) {
            if (task.overdue()) {
                risks.add(new RiskItem(
                        "TASK",
                        task.id(),
                        task.title(),
                        "HIGH",
                        "Overdue (" + task.priority() + " priority, status " + task.status() + ")"
                ));
            } else if ("BLOCKED".equals(task.status())) {
                risks.add(new RiskItem(
                        "TASK",
                        task.id(),
                        task.title(),
                        "MEDIUM",
                        "Currently marked BLOCKED"
                ));
            }
        }
        for (DiscussionContext d : snapshot.discussions()) {
            if ("OPEN".equals(d.status()) && d.commentCount() >= 2) {
                risks.add(new RiskItem(
                        "DISCUSSION",
                        d.id(),
                        d.title(),
                        "MEDIUM",
                        "Active discussion (" + d.commentCount() + " replies) still has no recorded conclusion"
                ));
            }
        }

        List<RecommendationItem> recommendations = buildRecommendations(snapshot, overdueTasks, blockedTasks, unassignedTasks, openDiscussions);

        return new ProviderResult(
                "offline-fallback",
                new AiStructuredOutput(summary, highlights, discussionDigest, risks, recommendations)
        );
    }

    private String buildSummary(ProjectContextSnapshot snapshot,
                                long openDiscussions,
                                long resolvedDiscussions,
                                long overdueTasks,
                                long blockedTasks,
                                long doneTasks,
                                long unassignedTasks) {
        return switch (snapshot.analysisType()) {
            case DISCUSSION_DIGEST -> String.format(
                    "Project \"%s\" has %d open and %d concluded discussions. %s",
                    snapshot.projectName(),
                    openDiscussions,
                    resolvedDiscussions,
                    openDiscussions > 0
                            ? "Review open threads and record explicit conclusions so downstream tasks stay aligned."
                            : "All current threads have recorded conclusions."
            );
            case RISKS_AND_RECOMMENDATIONS -> String.format(
                    "Risk scan for \"%s\": %d overdue task(s), %d blocked task(s), %d unassigned active task(s), and %d unresolved discussion(s).",
                    snapshot.projectName(), overdueTasks, blockedTasks, unassignedTasks, openDiscussions
            );
            case CATCH_UP_SUMMARY -> String.format(
                    "Catch-up for \"%s\": %d/%d tasks completed across %d team member(s), with %d recent activity events and %d open discussion(s).",
                    snapshot.projectName(), doneTasks, snapshot.tasks().size(),
                    snapshot.members().size(), snapshot.recentActivity().size(), openDiscussions
            );
        };
    }

    private DiscussionDigestItem toDigestItem(DiscussionContext d) {
        String takeaway;
        if (d.conclusion() != null && !d.conclusion().isBlank()) {
            takeaway = "Concluded: " + d.conclusion();
        } else if (!d.recentReplies().isEmpty()) {
            takeaway = "Open (" + d.commentCount() + " replies). Latest: "
                    + d.recentReplies().get(d.recentReplies().size() - 1);
        } else {
            takeaway = "Open thread awaiting team replies and a recorded conclusion.";
        }
        return new DiscussionDigestItem(d.id(), d.title(), d.status(), takeaway);
    }

    private List<RecommendationItem> buildRecommendations(ProjectContextSnapshot snapshot,
                                                            long overdueTasks,
                                                            long blockedTasks,
                                                            long unassignedTasks,
                                                            long openDiscussions) {
        List<RecommendationItem> recs = new ArrayList<>();

        if (overdueTasks > 0) {
            List<EntityReference> refs = snapshot.tasks().stream()
                    .filter(TaskContext::overdue)
                    .limit(3)
                    .map(t -> new EntityReference("TASK", t.id(), t.title()))
                    .toList();
            recs.add(new RecommendationItem(
                    "Triage overdue tasks",
                    overdueTasks + " task(s) are past due. Review scope or adjust due dates with assignees.",
                    "HIGH",
                    refs
            ));
        }

        if (blockedTasks > 0) {
            List<EntityReference> refs = snapshot.tasks().stream()
                    .filter(t -> "BLOCKED".equals(t.status()))
                    .limit(3)
                    .map(t -> new EntityReference("TASK", t.id(), t.title()))
                    .toList();
            recs.add(new RecommendationItem(
                    "Unblock stalled work",
                    blockedTasks + " task(s) are BLOCKED. Open a short thread or reassign dependencies.",
                    "HIGH",
                    refs
            ));
        }

        if (unassignedTasks > 0) {
            List<EntityReference> refs = snapshot.tasks().stream()
                    .filter(t -> !"DONE".equals(t.status()) && t.assigneeUsername() == null)
                    .limit(3)
                    .map(t -> new EntityReference("TASK", t.id(), t.title()))
                    .toList();
            recs.add(new RecommendationItem(
                    "Assign unowned tasks (Project Admin)",
                    unassignedTasks + " active task(s) have no assignee. A Project Admin should assign ownership.",
                    "MEDIUM",
                    refs
            ));
        }

        if (openDiscussions > 0) {
            List<EntityReference> refs = snapshot.discussions().stream()
                    .filter(d -> "OPEN".equals(d.status()))
                    .limit(3)
                    .map(d -> new EntityReference("DISCUSSION", d.id(), d.title()))
                    .toList();
            recs.add(new RecommendationItem(
                    "Record conclusions on open discussions",
                    openDiscussions + " discussion(s) remain OPEN. Capturing final decisions prevents rework.",
                    "MEDIUM",
                    refs
            ));
        }

        if (recs.isEmpty()) {
            List<EntityReference> refs = snapshot.recentActivity().stream()
                    .limit(2)
                    .map(a -> new EntityReference("ACTIVITY", a.id(), a.summary()))
                    .toList();
            recs.add(new RecommendationItem(
                    "Project execution looks healthy",
                    "No overdue, blocked, or unresolved blockers detected. Keep tracking updates via discussions and webhooks.",
                    "LOW",
                    refs
            ));
        }

        return recs;
    }
}
