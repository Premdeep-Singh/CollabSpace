package com.colabspace;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.colabspace.repository.GitHubWebhookService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ColabSpaceIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    private record AuthSession(Long userId, String token, String email, String username) {}

    private AuthSession registerUser(String prefix) throws Exception {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        String email = prefix + "." + suffix + "@colabspace.test";
        String username = prefix + "_" + suffix;
        String body = objectMapper.writeValueAsString(Map.of(
                "email", email,
                "username", username,
                "displayName", prefix + " Tester",
                "password", "SecurePass123!"
        ));
        MvcResult result = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andReturn();
        JsonNode json = objectMapper.readTree(result.getResponse().getContentAsString());
        return new AuthSession(
                json.path("user").path("id").asLong(),
                json.path("token").asText(),
                email,
                username
        );
    }

    private Long createProject(AuthSession owner, String name, boolean aiEnabled) throws Exception {
        String body = objectMapper.writeValueAsString(Map.of(
                "name", name,
                "description", "Integration test project",
                "aiEnabled", aiEnabled
        ));
        MvcResult result = mockMvc.perform(post("/api/projects")
                        .header("Authorization", "Bearer " + owner.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.myRole", is("ADMIN")))
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).path("id").asLong();
    }

    private void inviteMember(AuthSession admin, Long projectId, String email, String role) throws Exception {
        String body = objectMapper.writeValueAsString(Map.of("email", email, "role", role));
        mockMvc.perform(post("/api/projects/" + projectId + "/members")
                        .header("Authorization", "Bearer " + admin.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated());
    }

    @Test
    void enforcesProjectLevelIsolationAcrossUsers() throws Exception {
        AuthSession alice = registerUser("alice");
        AuthSession outsider = registerUser("outsider");
        Long projectId = createProject(alice, "Private Project", false);

        mockMvc.perform(get("/api/projects/" + projectId)
                        .header("Authorization", "Bearer " + outsider.token()))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/projects/" + projectId + "/tasks")
                        .header("Authorization", "Bearer " + outsider.token()))
                .andExpect(status().isForbidden());
    }

    @Test
    void enforcesAdminOnlyTaskAssignmentAndMemberStatusUpdates() throws Exception {
        AuthSession admin = registerUser("admin");
        AuthSession member = registerUser("member");
        Long projectId = createProject(admin, "Task RBAC Project", false);
        inviteMember(admin, projectId, member.email(), "MEMBER");

        // Member cannot assign a task when creating
        String memberAssignAttempt = objectMapper.writeValueAsString(Map.of(
                "title", "Unauthorized assign",
                "priority", "HIGH",
                "assigneeId", member.userId()
        ));
        mockMvc.perform(post("/api/projects/" + projectId + "/tasks")
                        .header("Authorization", "Bearer " + member.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(memberAssignAttempt))
                .andExpect(status().isForbidden());

        // Admin creates and assigns a task to member
        String adminCreate = objectMapper.writeValueAsString(Map.of(
                "title", "Implement RBAC check",
                "priority", "HIGH",
                "assigneeId", member.userId(),
                "dueDate", Instant.now().minus(1, ChronoUnit.DAYS).toString()
        ));
        MvcResult taskResult = mockMvc.perform(post("/api/projects/" + projectId + "/tasks")
                        .header("Authorization", "Bearer " + admin.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(adminCreate))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.overdue", is(true)))
                .andReturn();
        Long taskId = objectMapper.readTree(taskResult.getResponse().getContentAsString()).path("id").asLong();

        // Member CAN update status on their assigned task
        mockMvc.perform(patch("/api/projects/" + projectId + "/tasks/" + taskId)
                        .header("Authorization", "Bearer " + member.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"IN_PROGRESS\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status", is("IN_PROGRESS")));

        // Member CANNOT reassign the task
        mockMvc.perform(patch("/api/projects/" + projectId + "/tasks/" + taskId)
                        .header("Authorization", "Bearer " + member.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"assigneeId\":" + admin.userId() + "}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void handlesDiscussionMentionsAndConclusions() throws Exception {
        AuthSession admin = registerUser("lead");
        AuthSession dev = registerUser("dev");
        Long projectId = createProject(admin, "Architecture Project", false);
        inviteMember(admin, projectId, dev.email(), "MEMBER");

        MvcResult created = mockMvc.perform(post("/api/projects/" + projectId + "/discussions")
                        .header("Authorization", "Bearer " + admin.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"API Auth Strategy\",\"body\":\"Use stateless JWT tokens.\"}"))
                .andExpect(status().isCreated())
                .andReturn();
        Long discussionId = objectMapper.readTree(created.getResponse().getContentAsString()).path("id").asLong();

        mockMvc.perform(post("/api/projects/" + projectId + "/discussions/" + discussionId + "/comments")
                        .header("Authorization", "Bearer " + admin.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"body\":\"@" + dev.username() + " please review the token expiry.\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.mentions", hasSize(1)))
                .andExpect(jsonPath("$.mentions[0]", is(dev.username())));

        mockMvc.perform(patch("/api/projects/" + projectId + "/discussions/" + discussionId + "/conclusion")
                        .header("Authorization", "Bearer " + dev.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"conclusion\":\"Adopted 24h JWT bearer tokens with Spring Security.\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status", is("RESOLVED")))
                .andExpect(jsonPath("$.conclusion", containsString("24h JWT")));
    }

    @Test
    void validatesGitHubWebhookHmacSignatureAndSimulator() throws Exception {
        AuthSession admin = registerUser("wh_admin");
        Long projectId = createProject(admin, "Webhook Project", false);

        String secret = "super-secret-webhook-key-123";
        MvcResult linkRes = mockMvc.perform(post("/api/projects/" + projectId + "/repositories")
                        .header("Authorization", "Bearer " + admin.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "repoOwner", "acme",
                                "repoName", "colab-demo",
                                "webhookSecret", secret
                        ))))
                .andExpect(status().isCreated())
                .andReturn();
        Long linkId = objectMapper.readTree(linkRes.getResponse().getContentAsString()).path("id").asLong();

        String payload = "{\"repository\":{\"name\":\"colab-demo\",\"owner\":{\"login\":\"acme\"}},\"sender\":{\"login\":\"alice\"},\"ref\":\"refs/heads/main\",\"head_commit\":{\"message\":\"feat: webhook check\"},\"commits\":[{\"message\":\"feat: webhook check\"}]}";

        // Reject invalid signature
        mockMvc.perform(post("/api/webhooks/github/" + projectId)
                        .header("X-GitHub-Event", "push")
                        .header("X-Hub-Signature-256", "sha256=deadbeef")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isUnauthorized());

        // Accept valid signature
        String validSig = GitHubWebhookService.computeSignatureHeader(payload, secret);
        mockMvc.perform(post("/api/webhooks/github/" + projectId)
                        .header("X-GitHub-Event", "push")
                        .header("X-Hub-Signature-256", validSig)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status", is("processed")))
                .andExpect(jsonPath("$.summary", containsString("acme/colab-demo")));

        // Demo simulator also produces a verified activity event
        mockMvc.perform(post("/api/projects/" + projectId + "/repositories/" + linkId + "/simulate")
                        .header("Authorization", "Bearer " + admin.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"eventType\":\"pull_request\",\"message\":\"Add read-only GitHub webhook guide\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status", is("processed")))
                .andExpect(jsonPath("$.eventType", is("pull_request")));
    }

    @Test
    void enforcesExplicitAiAuthorizationAndReturnsStructuredOutput() throws Exception {
        AuthSession admin = registerUser("ai_admin");
        Long projectId = createProject(admin, "AI Project", false);

        // Disabled at project level -> 403
        mockMvc.perform(post("/api/projects/" + projectId + "/ai/analyze")
                        .header("Authorization", "Bearer " + admin.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"analysisType\":\"CATCH_UP_SUMMARY\",\"consentConfirmed\":true}"))
                .andExpect(status().isForbidden());

        // Admin enables AI
        mockMvc.perform(patch("/api/projects/" + projectId)
                        .header("Authorization", "Bearer " + admin.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"aiEnabled\":true}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.aiEnabled", is(true)));

        // Missing explicit consent -> 400
        mockMvc.perform(post("/api/projects/" + projectId + "/ai/analyze")
                        .header("Authorization", "Bearer " + admin.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"analysisType\":\"CATCH_UP_SUMMARY\",\"consentConfirmed\":false}"))
                .andExpect(status().isBadRequest());

        // Create an overdue task and run AI analysis with explicit consent
        mockMvc.perform(post("/api/projects/" + projectId + "/tasks")
                        .header("Authorization", "Bearer " + admin.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "title", "Overdue release checklist",
                                "priority", "URGENT",
                                "dueDate", Instant.now().minus(2, ChronoUnit.DAYS).toString()
                        ))))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/projects/" + projectId + "/ai/analyze")
                        .header("Authorization", "Bearer " + admin.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"analysisType\":\"RISKS_AND_RECOMMENDATIONS\",\"consentConfirmed\":true}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.providerUsed", is("offline-fallback")))
                .andExpect(jsonPath("$.output.overdueAndBlockedItems", hasSize(1)))
                .andExpect(jsonPath("$.output.recommendations[0].references[0].type", is("TASK")));
    }
}
