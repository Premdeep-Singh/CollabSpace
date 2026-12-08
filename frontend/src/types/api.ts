export type ProjectRole = 'ADMIN' | 'MEMBER';
export type DiscussionStatus = 'OPEN' | 'RESOLVED';
export type TaskStatus = 'TODO' | 'IN_PROGRESS' | 'BLOCKED' | 'DONE';
export type TaskPriority = 'LOW' | 'MEDIUM' | 'HIGH' | 'URGENT';
export type AiAnalysisType = 'CATCH_UP_SUMMARY' | 'DISCUSSION_DIGEST' | 'RISKS_AND_RECOMMENDATIONS';

export interface User {
  id: number;
  email: string;
  username: string;
  displayName: string;
  createdAt: string;
}

export interface AuthResponse {
  token: string;
  user: User;
}

export interface Project {
  id: number;
  name: string;
  description: string | null;
  aiEnabled: boolean;
  myRole: ProjectRole;
  memberCount: number;
  createdAt: string;
  updatedAt: string;
}

export interface ProjectMember {
  userId: number;
  email: string;
  username: string;
  displayName: string;
  role: ProjectRole;
  joinedAt: string;
}

export interface AuthorSummary {
  id: number;
  username: string;
  displayName: string;
}

export interface CommentItem {
  id: number;
  discussionId: number;
  author: AuthorSummary;
  body: string;
  mentions: string[];
  createdAt: string;
}

export interface Discussion {
  id: number;
  projectId: number;
  title: string;
  body: string;
  status: DiscussionStatus;
  conclusion: string | null;
  author: AuthorSummary;
  concludedBy: AuthorSummary | null;
  concludedAt: string | null;
  commentCount: number;
  comments: CommentItem[];
  createdAt: string;
  updatedAt: string;
}

export interface Task {
  id: number;
  projectId: number;
  title: string;
  description: string | null;
  status: TaskStatus;
  priority: TaskPriority;
  assignee: AuthorSummary | null;
  createdBy: AuthorSummary;
  dueDate: string | null;
  overdue: boolean;
  createdAt: string;
  updatedAt: string;
}

export interface ActivityEvent {
  id: number;
  projectId: number;
  actorId: number | null;
  actorLabel: string;
  eventType: string;
  targetType: string | null;
  targetId: number | null;
  summary: string;
  metadataJson: string | null;
  createdAt: string;
}

export interface ProjectDashboard {
  projectId: number;
  openDiscussions: number;
  resolvedDiscussions: number;
  todoTasks: number;
  inProgressTasks: number;
  blockedTasks: number;
  doneTasks: number;
  overdueTasks: number;
  totalActivityEvents: number;
  recentActivity: ActivityEvent[];
}

export interface RepositoryLink {
  id: number;
  projectId: number;
  repoOwner: string;
  repoName: string;
  repoUrl: string;
  webhookEndpointPath: string;
  secretConfigured: boolean;
  createdAt: string;
}

export interface WebhookIngestResponse {
  status: string;
  eventType: string;
  summary: string;
  activityEventId: number | null;
}

export interface AiStatus {
  projectAiEnabled: boolean;
  liveProviderConfigured: boolean;
  configuredModel: string;
}

export interface EntityReference {
  type: string;
  id: number;
  label: string;
}

export interface AiAnalysisResponse {
  logId: number;
  projectId: number;
  analysisType: AiAnalysisType;
  providerUsed: string;
  output: {
    executiveSummary: string;
    highlights: string[];
    discussionConclusions: Array<{
      discussionId: number;
      title: string;
      status: string;
      takeaway: string;
    }>;
    overdueAndBlockedItems: Array<{
      targetType: string;
      targetId: number;
      label: string;
      severity: string;
      reason: string;
    }>;
    recommendations: Array<{
      title: string;
      rationale: string;
      priority: string;
      references: EntityReference[];
    }>;
  };
  createdAt: string;
}
