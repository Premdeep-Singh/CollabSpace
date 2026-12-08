import React, { useState } from 'react';
import { Link } from 'react-router-dom';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { FolderKanban, LogOut, Plus, Sparkles, Users } from 'lucide-react';
import { api } from '../lib/api';
import { useAuth } from '../lib/auth';
import { Badge, Button, Card, Input, Textarea } from '../components/ui';

export function ProjectsPage() {
  const { user, logout } = useAuth();
  const queryClient = useQueryClient();
  const [showCreate, setShowCreate] = useState(false);
  const [name, setName] = useState('');
  const [description, setDescription] = useState('');
  const [aiEnabled, setAiEnabled] = useState(true);

  const projectsQuery = useQuery({
    queryKey: ['projects'],
    queryFn: api.projects.list,
  });

  const createMutation = useMutation({
    mutationFn: api.projects.create,
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ['projects'] });
      setName('');
      setDescription('');
      setShowCreate(false);
    },
  });

  const handleCreate = (e: React.FormEvent) => {
    e.preventDefault();
    if (!name.trim()) return;
    createMutation.mutate({ name: name.trim(), description: description.trim() || undefined, aiEnabled });
  };

  return (
    <div className="min-h-screen bg-slate-950">
      <header className="border-b border-slate-800 bg-slate-900/60">
        <div className="mx-auto flex max-w-6xl items-center justify-between px-6 py-4">
          <div className="flex items-center gap-3">
            <div className="flex h-9 w-9 items-center justify-center rounded-lg bg-brand-500/20 text-brand-500 border border-brand-500/30">
              <FolderKanban className="h-5 w-5" />
            </div>
            <div>
              <h1 className="text-lg font-semibold">ColabSpace</h1>
              <p className="text-xs text-slate-400">Project Workspaces</p>
            </div>
          </div>

          <div className="flex items-center gap-4">
            <span className="text-sm text-slate-300">
              {user?.displayName} <span className="text-slate-500">(@{user?.username})</span>
            </span>
            <Button variant="secondary" onClick={logout}>
              <LogOut className="h-4 w-4" />
              Sign out
            </Button>
          </div>
        </div>
      </header>

      <main className="mx-auto max-w-6xl px-6 py-8 space-y-6">
        <div className="flex flex-wrap items-center justify-between gap-4">
          <div>
            <h2 className="text-2xl font-bold tracking-tight">Your Projects</h2>
            <p className="text-sm text-slate-400">
              Each project is an isolated collaboration and authorization boundary.
            </p>
          </div>
          <Button onClick={() => setShowCreate((v) => !v)}>
            <Plus className="h-4 w-4" />
            New Project
          </Button>
        </div>

        {showCreate && (
          <Card>
            <form onSubmit={handleCreate} className="space-y-4">
              <h3 className="font-semibold">Create a new project</h3>
              {createMutation.error && (
                <p className="text-sm text-rose-400">{(createMutation.error as Error).message}</p>
              )}
              <div>
                <label className="mb-1 block text-xs font-medium text-slate-400">Project name</label>
                <Input
                  required
                  value={name}
                  onChange={(e) => setName(e.target.value)}
                  placeholder="Checkout Service v2"
                />
              </div>
              <div>
                <label className="mb-1 block text-xs font-medium text-slate-400">Description</label>
                <Textarea
                  rows={2}
                  value={description}
                  onChange={(e) => setDescription(e.target.value)}
                  placeholder="Scope, goals, and repository context..."
                />
              </div>
              <label className="flex items-center gap-2 text-sm text-slate-300">
                <input
                  type="checkbox"
                  checked={aiEnabled}
                  onChange={(e) => setAiEnabled(e.target.checked)}
                  className="rounded border-slate-700 bg-slate-900"
                />
                Enable assistive AI processing for this project (requires per-run user consent)
              </label>
              <div className="flex gap-2">
                <Button type="submit" disabled={createMutation.isPending}>
                  {createMutation.isPending ? 'Creating...' : 'Create Project'}
                </Button>
                <Button type="button" variant="ghost" onClick={() => setShowCreate(false)}>
                  Cancel
                </Button>
              </div>
            </form>
          </Card>
        )}

        {projectsQuery.isLoading ? (
          <p className="text-sm text-slate-400">Loading projects...</p>
        ) : projectsQuery.data && projectsQuery.data.length > 0 ? (
          <div className="grid gap-4 md:grid-cols-2 lg:grid-cols-3">
            {projectsQuery.data.map((project) => (
              <Link key={project.id} to={`/projects/${project.id}`} className="group block">
                <Card className="h-full transition-colors group-hover:border-brand-500/60">
                  <div className="flex items-start justify-between gap-2">
                    <h3 className="font-semibold text-slate-100 group-hover:text-brand-500">
                      {project.name}
                    </h3>
                    <Badge variant={project.myRole === 'ADMIN' ? 'purple' : 'blue'}>
                      {project.myRole}
                    </Badge>
                  </div>
                  <p className="mt-2 line-clamp-2 text-sm text-slate-400">
                    {project.description || 'No description provided.'}
                  </p>
                  <div className="mt-4 flex items-center justify-between border-t border-slate-800 pt-3 text-xs text-slate-400">
                    <span className="inline-flex items-center gap-1">
                      <Users className="h-3.5 w-3.5" />
                      {project.memberCount} member(s)
                    </span>
                    <span className="inline-flex items-center gap-1">
                      <Sparkles className="h-3.5 w-3.5" />
                      AI: {project.aiEnabled ? 'Enabled' : 'Off'}
                    </span>
                  </div>
                </Card>
              </Link>
            ))}
          </div>
        ) : (
          <Card>
            <p className="text-sm text-slate-400">
              You are not a member of any projects yet. Create one above to get started.
            </p>
          </Card>
        )}
      </main>
    </div>
  );
}
