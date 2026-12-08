import React, { useState } from 'react';
import { useMutation, useQueryClient } from '@tanstack/react-query';
import { UserPlus, UserX } from 'lucide-react';
import { api } from '../../lib/api';
import type { Project, ProjectMember, ProjectRole } from '../../types/api';
import { Badge, Button, Card, Input, Select } from '../ui';

export function MembersTab({
  project,
  members,
}: {
  project: Project;
  members: ProjectMember[];
}) {
  const isAdmin = project.myRole === 'ADMIN';
  const queryClient = useQueryClient();
  const [email, setEmail] = useState('');
  const [role, setRole] = useState<ProjectRole>('MEMBER');
  const [error, setError] = useState<string | null>(null);

  const refresh = () => {
    queryClient.invalidateQueries({ queryKey: ['members', project.id] });
    queryClient.invalidateQueries({ queryKey: ['project', project.id] });
    queryClient.invalidateQueries({ queryKey: ['ai-status', project.id] });
  };

  const inviteMutation = useMutation({
    mutationFn: (payload: { email: string; role: ProjectRole }) =>
      api.projects.inviteMember(project.id, payload),
    onSuccess: () => {
      setEmail('');
      setError(null);
      refresh();
    },
    onError: (err: Error) => setError(err.message),
  });

  const roleMutation = useMutation({
    mutationFn: ({ userId, nextRole }: { userId: number; nextRole: ProjectRole }) =>
      api.projects.updateMemberRole(project.id, userId, nextRole),
    onSuccess: () => {
      setError(null);
      refresh();
    },
    onError: (err: Error) => setError(err.message),
  });

  const removeMutation = useMutation({
    mutationFn: (userId: number) => api.projects.removeMember(project.id, userId),
    onSuccess: () => {
      setError(null);
      refresh();
    },
    onError: (err: Error) => setError(err.message),
  });

  const toggleAiMutation = useMutation({
    mutationFn: (aiEnabled: boolean) => api.projects.update(project.id, { aiEnabled }),
    onSuccess: refresh,
  });

  const handleInvite = (e: React.FormEvent) => {
    e.preventDefault();
    if (!email.trim()) return;
    inviteMutation.mutate({ email: email.trim(), role });
  };

  return (
    <div className="space-y-6">
      {isAdmin && (
        <Card className="flex flex-wrap items-center justify-between gap-4">
          <div>
            <h3 className="font-semibold">Project AI Authorization</h3>
            <p className="text-xs text-slate-400">
              Controls whether project members can run read-only AI summaries on this project.
            </p>
          </div>
          <Button
            variant={project.aiEnabled ? 'secondary' : 'primary'}
            onClick={() => toggleAiMutation.mutate(!project.aiEnabled)}
          >
            {project.aiEnabled ? 'Disable AI Processing' : 'Enable AI Processing'}
          </Button>
        </Card>
      )}

      <Card className="space-y-4">
        <h3 className="font-semibold">Project Members ({members.length})</h3>
        {error && (
          <div className="rounded-lg border border-rose-500/40 bg-rose-500/10 px-3 py-2 text-sm text-rose-300">
            {error}
          </div>
        )}

        {isAdmin && (
          <form onSubmit={handleInvite} className="grid gap-3 md:grid-cols-4">
            <Input
              type="email"
              required
              className="md:col-span-2"
              value={email}
              onChange={(e) => setEmail(e.target.value)}
              placeholder="Registered user email (e.g. bob@colabspace.dev)"
            />
            <Select value={role} onChange={(e) => setRole(e.target.value as ProjectRole)}>
              <option value="MEMBER">MEMBER</option>
              <option value="ADMIN">ADMIN</option>
            </Select>
            <Button type="submit" disabled={inviteMutation.isPending}>
              <UserPlus className="h-4 w-4" />
              Add Member
            </Button>
          </form>
        )}

        <div className="divide-y divide-slate-800">
          {members.map((m) => (
            <div key={m.userId} className="flex flex-wrap items-center justify-between gap-3 py-3">
              <div>
                <p className="font-medium text-slate-100">
                  {m.displayName} <span className="text-xs text-slate-400">(@{m.username})</span>
                </p>
                <p className="text-xs text-slate-500">{m.email}</p>
              </div>
              <div className="flex items-center gap-2">
                {isAdmin ? (
                  <>
                    <Select
                      className="w-32 py-1 text-xs"
                      value={m.role}
                      onChange={(e) =>
                        roleMutation.mutate({
                          userId: m.userId,
                          nextRole: e.target.value as ProjectRole,
                        })
                      }
                    >
                      <option value="ADMIN">ADMIN</option>
                      <option value="MEMBER">MEMBER</option>
                    </Select>
                    <Button
                      variant="ghost"
                      className="px-2 py-1 text-rose-400"
                      onClick={() => removeMutation.mutate(m.userId)}
                      title="Remove member"
                    >
                      <UserX className="h-4 w-4" />
                    </Button>
                  </>
                ) : (
                  <Badge variant={m.role === 'ADMIN' ? 'purple' : 'blue'}>{m.role}</Badge>
                )}
              </div>
            </div>
          ))}
        </div>
      </Card>
    </div>
  );
}
