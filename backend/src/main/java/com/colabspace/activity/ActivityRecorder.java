package com.colabspace.activity;

import com.colabspace.auth.User;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.Map;
import org.springframework.stereotype.Component;

@Component
public class ActivityRecorder {

    private final ActivityEventRepository repository;
    private final ObjectMapper objectMapper;

    public ActivityRecorder(ActivityEventRepository repository, ObjectMapper objectMapper) {
        this.repository = repository;
        this.objectMapper = objectMapper;
    }

    public ActivityEvent record(Long projectId,
                                User actor,
                                ActivityEventType eventType,
                                String targetType,
                                Long targetId,
                                String summary,
                                Map<String, Object> metadata) {
        String label = actor != null ? actor.getDisplayName() + " (@" + actor.getUsername() + ")" : "System";
        return recordRaw(projectId, actor != null ? actor.getId() : null, label, eventType, targetType, targetId, summary, metadata);
    }

    public ActivityEvent recordExternal(Long projectId,
                                        String actorLabel,
                                        ActivityEventType eventType,
                                        String targetType,
                                        Long targetId,
                                        String summary,
                                        Map<String, Object> metadata) {
        return recordRaw(projectId, null, actorLabel, eventType, targetType, targetId, summary, metadata);
    }

    private ActivityEvent recordRaw(Long projectId,
                                    Long actorId,
                                    String actorLabel,
                                    ActivityEventType eventType,
                                    String targetType,
                                    Long targetId,
                                    String summary,
                                    Map<String, Object> metadata) {
        ActivityEvent event = new ActivityEvent();
        event.setProjectId(projectId);
        event.setActorId(actorId);
        event.setActorLabel(actorLabel);
        event.setEventType(eventType);
        event.setTargetType(targetType);
        event.setTargetId(targetId);
        event.setSummary(summary);
        if (metadata != null && !metadata.isEmpty()) {
            try {
                event.setMetadataJson(objectMapper.writeValueAsString(metadata));
            } catch (JsonProcessingException ignored) {
                event.setMetadataJson("{}");
            }
        }
        return repository.save(event);
    }
}
