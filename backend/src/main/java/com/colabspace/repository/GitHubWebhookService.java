package com.colabspace.repository;

import com.colabspace.activity.ActivityEvent;
import com.colabspace.activity.ActivityEventType;
import com.colabspace.activity.ActivityRecorder;
import com.colabspace.common.ApiException;
import com.colabspace.project.ProjectAccessGuard;
import com.colabspace.project.ProjectMember;
import com.colabspace.repository.RepositoryDtos.CreateRepositoryLinkRequest;
import com.colabspace.repository.RepositoryDtos.RepositoryLinkResponse;
import com.colabspace.repository.RepositoryDtos.SimulateWebhookRequest;
import com.colabspace.repository.RepositoryDtos.WebhookIngestResponse;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class GitHubWebhookService {

    private final RepositoryLinkRepository linkRepository;
    private final ProjectAccessGuard accessGuard;
    private final ActivityRecorder activityRecorder;
    private final ObjectMapper objectMapper;

    public GitHubWebhookService(RepositoryLinkRepository linkRepository,
                                ProjectAccessGuard accessGuard,
                                ActivityRecorder activityRecorder,
                                ObjectMapper objectMapper) {
        this.linkRepository = linkRepository;
        this.accessGuard = accessGuard;
        this.activityRecorder = activityRecorder;
        this.objectMapper = objectMapper;
    }

    @Transactional(readOnly = true)
    public List<RepositoryLinkResponse> listLinks(Long projectId, Long userId) {
        accessGuard.requireMembership(projectId, userId);
        return linkRepository.findAllByProjectIdOrderByCreatedAtDesc(projectId).stream()
                .map(RepositoryLinkResponse::from)
                .toList();
    }

    @Transactional
    public RepositoryLinkResponse linkRepository(Long projectId, CreateRepositoryLinkRequest request, Long userId) {
        ProjectMember admin = accessGuard.requireAdmin(projectId, userId);
        String owner = request.repoOwner().trim();
        String name = request.repoName().trim();

        if (linkRepository.existsByProjectIdAndRepoOwnerIgnoreCaseAndRepoNameIgnoreCase(projectId, owner, name)) {
            throw ApiException.conflict("Repository is already linked to this project");
        }

        RepositoryLink link = new RepositoryLink();
        link.setProject(admin.getProject());
        link.setRepoOwner(owner);
        link.setRepoName(name);
        link.setRepoUrl("https://github.com/" + owner + "/" + name);
        link.setWebhookSecret(request.webhookSecret());
        link.setCreatedBy(admin.getUser());

        RepositoryLink saved = linkRepository.save(link);
        activityRecorder.record(
                projectId,
                admin.getUser(),
                ActivityEventType.REPO_LINKED,
                "REPOSITORY",
                saved.getId(),
                "Linked read-only repository " + owner + "/" + name,
                Map.of("repoUrl", saved.getRepoUrl())
        );
        return RepositoryLinkResponse.from(saved);
    }

    @Transactional
    public void unlinkRepository(Long projectId, Long linkId, Long userId) {
        ProjectMember admin = accessGuard.requireAdmin(projectId, userId);
        RepositoryLink link = linkRepository.findByIdAndProjectId(linkId, projectId)
                .orElseThrow(() -> ApiException.notFound("Repository link not found"));
        String slug = link.getRepoOwner() + "/" + link.getRepoName();
        linkRepository.delete(link);
        activityRecorder.record(
                projectId,
                admin.getUser(),
                ActivityEventType.REPO_UNLINKED,
                "REPOSITORY",
                linkId,
                "Unlinked repository " + slug,
                Map.of()
        );
    }

    @Transactional
    public WebhookIngestResponse simulateWebhookEvent(Long projectId,
                                                      Long linkId,
                                                      SimulateWebhookRequest request,
                                                      Long userId) {
        ProjectMember admin = accessGuard.requireAdmin(projectId, userId);
        RepositoryLink link = linkRepository.findByIdAndProjectId(linkId, projectId)
                .orElseThrow(() -> ApiException.notFound("Repository link not found"));

        String eventType = request.eventType().trim().toLowerCase();
        String actor = (request.actor() != null && !request.actor().isBlank())
                ? request.actor().trim()
                : admin.getUser().getUsername();
        String branch = (request.branch() != null && !request.branch().isBlank())
                ? request.branch().trim()
                : "main";
        String message = (request.message() != null && !request.message().isBlank())
                ? request.message().trim()
                : defaultMessageFor(eventType);

        String payload = buildDemoPayload(link, eventType, actor, branch, message);
        String signature = computeSignatureHeader(payload, link.getWebhookSecret());
        return processWebhook(projectId, eventType, signature, payload);
    }

    @Transactional
    public WebhookIngestResponse processWebhook(Long projectId,
                                                String eventType,
                                                String signatureHeader,
                                                String rawPayload) {
        if (signatureHeader == null || !signatureHeader.startsWith("sha256=")) {
            throw ApiException.unauthorized("Missing or malformed X-Hub-Signature-256 header");
        }

        JsonNode root;
        try {
            root = objectMapper.readTree(rawPayload);
        } catch (Exception ex) {
            throw ApiException.badRequest("Invalid JSON webhook payload");
        }

        RepositoryLink link = resolveMatchingLink(projectId, root);
        String expectedSignature = computeSignatureHeader(rawPayload, link.getWebhookSecret());
        boolean valid = MessageDigest.isEqual(
                expectedSignature.getBytes(StandardCharsets.UTF_8),
                signatureHeader.getBytes(StandardCharsets.UTF_8)
        );
        if (!valid) {
            throw ApiException.unauthorized("Invalid webhook HMAC signature");
        }

        String normalizedEvent = eventType == null ? "ping" : eventType.trim().toLowerCase();
        if ("ping".equals(normalizedEvent)) {
            return new WebhookIngestResponse("ignored", "ping", "Webhook ping verified", null);
        }

        String repoSlug = link.getRepoOwner() + "/" + link.getRepoName();
        String actor = root.path("sender").path("login").asText("github-user");

        ActivityEventType activityType;
        String summary;
        Map<String, Object> meta = new LinkedHashMap<>();
        meta.put("repo", repoSlug);

        switch (normalizedEvent) {
            case "push" -> {
                activityType = ActivityEventType.GITHUB_PUSH;
                String ref = root.path("ref").asText("refs/heads/main");
                String branch = ref.replace("refs/heads/", "");
                int commitsCount = root.path("commits").isArray() ? root.path("commits").size() : 1;
                String headMessage = root.path("head_commit").path("message").asText("Updated repository");
                summary = "[" + repoSlug + "] Push to " + branch + " (" + commitsCount + " commit(s)): " + headMessage;
                meta.put("branch", branch);
                meta.put("commits", commitsCount);
            }
            case "pull_request" -> {
                activityType = ActivityEventType.GITHUB_PULL_REQUEST;
                String action = root.path("action").asText("opened");
                int number = root.path("pull_request").path("number").asInt(1);
                String title = root.path("pull_request").path("title").asText("Pull Request");
                summary = "[" + repoSlug + "] PR #" + number + " " + action + ": " + title;
                meta.put("action", action);
                meta.put("prNumber", number);
            }
            case "issues" -> {
                activityType = ActivityEventType.GITHUB_ISSUE;
                String action = root.path("action").asText("opened");
                int number = root.path("issue").path("number").asInt(1);
                String title = root.path("issue").path("title").asText("Issue");
                summary = "[" + repoSlug + "] Issue #" + number + " " + action + ": " + title;
                meta.put("action", action);
                meta.put("issueNumber", number);
            }
            default -> {
                return new WebhookIngestResponse("ignored", normalizedEvent, "Unsupported event type", null);
            }
        }

        ActivityEvent recorded = activityRecorder.recordExternal(
                projectId,
                "GitHub: " + actor,
                activityType,
                "REPOSITORY",
                link.getId(),
                summary,
                meta
        );

        return new WebhookIngestResponse("processed", normalizedEvent, summary, recorded.getId());
    }

    public static String computeSignatureHeader(String payload, String secret) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            byte[] digest = mac.doFinal(payload.getBytes(StandardCharsets.UTF_8));
            return "sha256=" + HexFormat.of().formatHex(digest);
        } catch (GeneralSecurityException ex) {
            throw new IllegalStateException("Failed to compute HMAC-SHA256 signature", ex);
        }
    }

    private RepositoryLink resolveMatchingLink(Long projectId, JsonNode root) {
        List<RepositoryLink> links = linkRepository.findAllByProjectIdOrderByCreatedAtDesc(projectId);
        if (links.isEmpty()) {
            throw ApiException.notFound("No repository links configured for project");
        }
        String repoName = root.path("repository").path("name").asText("");
        String ownerLogin = root.path("repository").path("owner").path("login").asText(
                root.path("repository").path("owner").path("name").asText("")
        );
        if (!repoName.isBlank() && !ownerLogin.isBlank()) {
            return linkRepository
                    .findByProjectIdAndRepoOwnerIgnoreCaseAndRepoNameIgnoreCase(projectId, ownerLogin, repoName)
                    .orElseThrow(() -> ApiException.notFound("Repository " + ownerLogin + "/" + repoName + " is not linked"));
        }
        return links.get(0);
    }

    private String defaultMessageFor(String eventType) {
        return switch (eventType) {
            case "pull_request" -> "Add JWT auth guard and project isolation";
            case "issues" -> "Investigate overdue task notifications";
            default -> "chore: update collaboration module endpoints";
        };
    }

    private String buildDemoPayload(RepositoryLink link,
                                    String eventType,
                                    String actor,
                                    String branch,
                                    String message) {
        try {
            Map<String, Object> repo = Map.of(
                    "name", link.getRepoName(),
                    "owner", Map.of("login", link.getRepoOwner(), "name", link.getRepoOwner())
            );
            Map<String, Object> sender = Map.of("login", actor);
            Map<String, Object> payload = new LinkedHashMap<>();
            payload.put("repository", repo);
            payload.put("sender", sender);

            switch (eventType) {
                case "pull_request" -> {
                    payload.put("action", "opened");
                    payload.put("pull_request", Map.of("number", 42, "title", message));
                }
                case "issues" -> {
                    payload.put("action", "opened");
                    payload.put("issue", Map.of("number", 17, "title", message));
                }
                default -> {
                    payload.put("ref", "refs/heads/" + branch);
                    payload.put("head_commit", Map.of("message", message));
                    payload.put("commits", List.of(Map.of("message", message)));
                }
            }
            return objectMapper.writeValueAsString(payload);
        } catch (Exception ex) {
            throw new IllegalStateException("Unable to serialize simulated payload", ex);
        }
    }
}
