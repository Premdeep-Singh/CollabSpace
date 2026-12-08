import type {
  ActivityEvent,
  AiAnalysisResponse,
  AiAnalysisType,
  AiStatus,
  AuthResponse,
  CommentItem,
  Discussion,
  Project,
  ProjectDashboard,
  ProjectMember,
  ProjectRole,
  RepositoryLink,
  Task,
  TaskPriority,
  TaskStatus,
  User,
  WebhookIngestResponse,
} from '../types/api';

const API_BASE = import.meta.env.VITE_API_BASE_URL ?? '/api';
const TOKEN_KEY = 'colabspace_token';

export function getStoredToken(): string | null {
  return localStorage.getItem(TOKEN_KEY);
}

export function setStoredToken(token: string | null): void {
  if (token) {
    localStorage.setItem(TOKEN_KEY, token);
  } else {
    localStorage.removeItem(TOKEN_KEY);
  }
}

export class ApiError extends Error {
  status: number;
  constructor(status: number, message: string) {
    super(message);
    this.status = status;
  }
}

async function request<T>(path: string, options: RequestInit = {}): Promise<T> {
  const token = getStoredToken();
  const headers = new Headers(options.headers);
  if (options.body && !headers.has('Content-Type')) {
    headers.set('Content-Type', 'application/json');
  }
  if (token) {
    headers.set('Authorization', `Bearer ${token}`);
  }

  const response = await fetch(`${API_BASE}${path}`, {
    ...options,
    headers,
  });

  if (response.status === 204) {
    return undefined as T;
  }

  const text = await response.text();
  const data = text ? JSON.parse(text) : null;

  if (!response.ok) {
    const message = data?.message || data?.error || `Request failed (${response.status})`;
    throw new ApiError(response.status, message);
  }

  return data as T;
}

export const api = {
  auth: {
    register: (payload: { email: string; username: string; displayName: string; password: string }) =>
      request<AuthResponse>('/auth/register', { method: 'POST', body: JSON.stringify(payload) }),
    login: (payload: { email: string; password: string }) =>
      request<AuthResponse>('/auth/login', { method: 'POST', body: JSON.stringify(payload) }),
    me: () => request<User>('/auth/me'),
  },
  projects: {
    list: () => request<Project[]>('/projects'),
    get: (projectId: number) => request<Project>(`/projects/${projectId}`),
    create: (payload: { name: string; description?: string; aiEnabled?: boolean }) =>
      request<Project>('/projects', { method: 'POST', body: JSON.stringify(payload) }),
    update: (projectId: number, payload: { name?: string; description?: string; aiEnabled?: boolean }) =>
      request<Project>(`/projects/${projectId}`, { method: 'PATCH', body: JSON.stringify(payload) }),
    members: (projectId: number) => request<ProjectMember[]>(`/projects/${projectId}/members`),
    inviteMember: (projectId: number, payload: { email: string; role: ProjectRole }) =>
      request<ProjectMember>(`/projects/${projectId}/members`, { method: 'POST', body: JSON.stringify(payload) }),
    updateMemberRole: (projectId: number, userId: number, role: ProjectRole) =>
      request<ProjectMember>(`/projects/${projectId}/members/${userId}`, {
        method: 'PATCH',
        body: JSON.stringify({ role }),
      }),
    removeMember: (projectId: number, userId: number) =>
      request<void>(`/projects/${projectId}/members/${userId}`, { method: 'DELETE' }),
  },
  discussions: {
    list: (projectId: number) => request<Discussion[]>(`/projects/${projectId}/discussions`),
    get: (projectId: number, discussionId: number) =>
      request<Discussion>(`/projects/${projectId}/discussions/${discussionId}`),
    create: (projectId: number, payload: { title: string; body: string }) =>
      request<Discussion>(`/projects/${projectId}/discussions`, { method: 'POST', body: JSON.stringify(payload) }),
    addComment: (projectId: number, discussionId: number, body: string) =>
      request<CommentItem>(`/projects/${projectId}/discussions/${discussionId}/comments`, {
        method: 'POST',
        body: JSON.stringify({ body }),
      }),
    conclude: (projectId: number, discussionId: number, conclusion: string) =>
      request<Discussion>(`/projects/${projectId}/discussions/${discussionId}/conclusion`, {
        method: 'PATCH',
        body: JSON.stringify({ conclusion }),
      }),
    reopen: (projectId: number, discussionId: number) =>
      request<Discussion>(`/projects/${projectId}/discussions/${discussionId}/reopen`, { method: 'PATCH' }),
  },
  tasks: {
    list: (projectId: number) => request<Task[]>(`/projects/${projectId}/tasks`),
    create: (
      projectId: number,
      payload: {
        title: string;
        description?: string;
        priority?: TaskPriority;
        assigneeId?: number;
        dueDate?: string;
      },
    ) => request<Task>(`/projects/${projectId}/tasks`, { method: 'POST', body: JSON.stringify(payload) }),
    update: (
      projectId: number,
      taskId: number,
      payload: {
        title?: string;
        description?: string;
        status?: TaskStatus;
        priority?: TaskPriority;
        assigneeId?: number;
        clearAssignee?: boolean;
        dueDate?: string;
      },
    ) => request<Task>(`/projects/${projectId}/tasks/${taskId}`, { method: 'PATCH', body: JSON.stringify(payload) }),
    remove: (projectId: number, taskId: number) =>
      request<void>(`/projects/${projectId}/tasks/${taskId}`, { method: 'DELETE' }),
  },
  activity: {
    list: (projectId: number) => request<ActivityEvent[]>(`/projects/${projectId}/activity`),
    dashboard: (projectId: number) => request<ProjectDashboard>(`/projects/${projectId}/dashboard`),
  },
  repositories: {
    list: (projectId: number) => request<RepositoryLink[]>(`/projects/${projectId}/repositories`),
    link: (projectId: number, payload: { repoOwner: string; repoName: string; webhookSecret: string }) =>
      request<RepositoryLink>(`/projects/${projectId}/repositories`, {
        method: 'POST',
        body: JSON.stringify(payload),
      }),
    unlink: (projectId: number, linkId: number) =>
      request<void>(`/projects/${projectId}/repositories/${linkId}`, { method: 'DELETE' }),
    simulate: (
      projectId: number,
      linkId: number,
      payload: { eventType: string; branch?: string; message?: string; actor?: string },
    ) =>
      request<WebhookIngestResponse>(`/projects/${projectId}/repositories/${linkId}/simulate`, {
        method: 'POST',
        body: JSON.stringify(payload),
      }),
  },
  ai: {
    status: (projectId: number) => request<AiStatus>(`/projects/${projectId}/ai/status`),
    history: (projectId: number) => request<AiAnalysisResponse[]>(`/projects/${projectId}/ai/history`),
    analyze: (
      projectId: number,
      payload: { analysisType: AiAnalysisType; consentConfirmed: boolean; focusQuestion?: string },
    ) =>
      request<AiAnalysisResponse>(`/projects/${projectId}/ai/analyze`, {
        method: 'POST',
        body: JSON.stringify(payload),
      }),
  },
};
