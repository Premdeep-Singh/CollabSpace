package com.colabspace.activity;

import java.time.Instant;
import java.util.List;

public final class ActivityDtos {

    private ActivityDtos() {}

    public record ActivityEventResponse(
            Long id,
            Long projectId,
            Long actorId,
            String actorLabel,
            ActivityEventType eventType,
            String targetType,
            Long targetId,
            String summary,
            String metadataJson,
            Instant createdAt
    ) {
        public static ActivityEventResponse from(ActivityEvent event) {
            return new ActivityEventResponse(
                    event.getId(),
                    event.getProjectId(),
                    event.getActorId(),
                    event.getActorLabel(),
                    event.getEventType(),
                    event.getTargetType(),
                    event.getTargetId(),
                    event.getSummary(),
                    event.getMetadataJson(),
                    event.getCreatedAt()
            );
        }
    }

    public record ProjectDashboardResponse(
            Long projectId,
            long openDiscussions,
            long resolvedDiscussions,
            long todoTasks,
            long inProgressTasks,
            long blockedTasks,
            long doneTasks,
            long overdueTasks,
            long totalActivityEvents,
            List<ActivityEventResponse> recentActivity
    ) {}
}
