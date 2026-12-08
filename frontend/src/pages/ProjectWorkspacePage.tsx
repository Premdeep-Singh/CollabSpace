import { useState } from 'react';
import { Link, useParams } from 'react-router-dom';
import { useQuery } from '@tanstack/react-query';
import {
  Activity,
  ArrowLeft,
  CheckSquare,
  LayoutDashboard,
  MessageSquare,
  Sparkles,
  Users,
} from 'lucide-react';
import { api } from '../lib/api';
import { useAuth } from '../lib/auth';
import { Badge, Button, Card } from '../components/ui';
import { DashboardTab } from '../components/workspace/DashboardTab';
import { DiscussionsTab } from '../components/workspace/DiscussionsTab';
import { TasksTab } from '../components/workspace/TasksTab';
import { ActivityAndReposTab } from '../components/workspace/ActivityAndReposTab';
import { AiAssistantTab } from '../components/workspace/AiAssistantTab';
import { MembersTab } from '../components/workspace/MembersTab';

type WorkspaceTab = 'dashboard' | 'discussions' | 'tasks' | 'activity' | 'ai' | 'members';

export function ProjectWorkspacePage() {
  const { projectId } = useParams();
  const numericProjectId = Number(projectId);
  const { user, logout } = useAuth();
  const [tab, setTab] = useState<WorkspaceTab>('dashboard');

  const projectQuery = useQuery({
    queryKey: ['project', numericProjectId],
    queryFn: () => api.projects.get(numericProjectId),
    enabled: Number.isFinite(numericProjectId),
  });

  const membersQuery = useQuery({
    queryKey: ['members', numericProjectId],
    queryFn: () => api.projects.members(numericProjectId),
    enabled: Number.isFinite(numericProjectId),
  });

  if (projectQuery.isLoading) {
    return <div className="p-8 text-sm text-slate-400">Loading project workspace...</div>;
  }

  if (projectQuery.error || !projectQuery.data) {
    return (
      <div className="mx-auto max-w-2xl p-8">
        <Card className="space-y-4">
          <h2 className="text-lg font-semibold text-rose-400">Unable to load project</h2>
          <p className="text-sm text-slate-400">
            {(projectQuery.error as Error)?.message ?? 'Project not found or access denied.'}
          </p>
          <Link to="/projects">
            <Button variant="secondary">Back to Projects</Button>
          </Link>
        </Card>
      </div>
    );
  }

  const project = projectQuery.data;
  const members = membersQuery.data ?? [];

  const navItems: Array<{ id: WorkspaceTab; label: string; icon: React.ReactNode }> = [
    { id: 'dashboard', label: 'Dashboard', icon: <LayoutDashboard className="h-4 w-4" /> },
    { id: 'discussions', label: 'Discussions', icon: <MessageSquare className="h-4 w-4" /> },
    { id: 'tasks', label: 'Tasks', icon: <CheckSquare className="h-4 w-4" /> },
    { id: 'activity', label: 'Activity & Repos', icon: <Activity className="h-4 w-4" /> },
    { id: 'ai', label: 'AI Assistant', icon: <Sparkles className="h-4 w-4" /> },
    { id: 'members', label: 'Members', icon: <Users className="h-4 w-4" /> },
  ];

  return (
    <div className="min-h-screen bg-slate-950">
      <header className="border-b border-slate-800 bg-slate-900/60">
        <div className="mx-auto flex max-w-6xl flex-wrap items-center justify-between gap-4 px-6 py-4">
          <div className="flex items-center gap-4">
            <Link
              to="/projects"
              className="inline-flex items-center gap-1.5 text-sm text-slate-400 hover:text-slate-100"
            >
              <ArrowLeft className="h-4 w-4" />
              Projects
            </Link>
            <div className="h-5 w-px bg-slate-800" />
            <div>
              <div className="flex items-center gap-2">
                <h1 className="text-lg font-semibold">{project.name}</h1>
                <Badge variant={project.myRole === 'ADMIN' ? 'purple' : 'blue'}>
                  {project.myRole}
                </Badge>
              </div>
              {project.description && (
                <p className="text-xs text-slate-400">{project.description}</p>
              )}
            </div>
          </div>

          <div className="flex items-center gap-3">
            <span className="text-xs text-slate-400">@{user?.username}</span>
            <Button variant="secondary" className="py-1.5 text-xs" onClick={logout}>
              Sign out
            </Button>
          </div>
        </div>

        <nav className="mx-auto flex max-w-6xl gap-1 overflow-x-auto px-6">
          {navItems.map((item) => (
            <button
              key={item.id}
              type="button"
              onClick={() => setTab(item.id)}
              className={`inline-flex items-center gap-2 border-b-2 px-3.5 py-2.5 text-sm font-medium transition-colors cursor-pointer whitespace-nowrap ${
                tab === item.id
                  ? 'border-brand-500 text-slate-100'
                  : 'border-transparent text-slate-400 hover:text-slate-200'
              }`}
            >
              {item.icon}
              {item.label}
            </button>
          ))}
        </nav>
      </header>

      <main className="mx-auto max-w-6xl px-6 py-6">
        {tab === 'dashboard' && <DashboardTab projectId={numericProjectId} />}
        {tab === 'discussions' && <DiscussionsTab projectId={numericProjectId} />}
        {tab === 'tasks' && (
          <TasksTab projectId={numericProjectId} myRole={project.myRole} members={members} />
        )}
        {tab === 'activity' && (
          <ActivityAndReposTab projectId={numericProjectId} myRole={project.myRole} />
        )}
        {tab === 'ai' && (
          <AiAssistantTab
            projectId={numericProjectId}
            myRole={project.myRole}
            onNavigateTab={(next) => setTab(next)}
          />
        )}
        {tab === 'members' && <MembersTab project={project} members={members} />}
      </main>
    </div>
  );
}
