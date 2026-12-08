import React, { useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { GitBranch, Play, Shield, Trash2 } from 'lucide-react';
import { api } from '../../lib/api';
import type { ProjectRole } from '../../types/api';
import { Badge, Button, Card, Input, Select } from '../ui';

export function ActivityAndReposTab({
  projectId,
  myRole,
}: {
  projectId: number;
  myRole: ProjectRole;
}) {
  const isAdmin = myRole === 'ADMIN';
  const queryClient = useQueryClient();
  const [repoOwner, setRepoOwner] = useState('');
  const [repoName, setRepoName] = useState('');
  const [webhookSecret, setWebhookSecret] = useState('');
  const [simEventType, setSimEventType] = useState('push');
  const [simBranch, setSimBranch] = useState('main');
  const [simMessage, setSimMessage] = useState('feat: add read-only webhook activity integration');
  const [feedback, setFeedback] = useState<string | null>(null);

  const activityQuery = useQuery({
    queryKey: ['activity', projectId],
    queryFn: () => api.activity.list(projectId),
  });

  const reposQuery = useQuery({
    queryKey: ['repositories', projectId],
    queryFn: () => api.repositories.list(projectId),
  });

  const refresh = () => {
    queryClient.invalidateQueries({ queryKey: ['repositories', projectId] });
    queryClient.invalidateQueries({ queryKey: ['activity', projectId] });
    queryClient.invalidateQueries({ queryKey: ['dashboard', projectId] });
  };

  const linkMutation = useMutation({
    mutationFn: (payload: { repoOwner: string; repoName: string; webhookSecret: string }) =>
      api.repositories.link(projectId, payload),
    onSuccess: () => {
      setRepoOwner('');
      setRepoName('');
      setWebhookSecret('');
      setFeedback('Read-only repository linked.');
      refresh();
    },
    onError: (err: Error) => setFeedback(err.message),
  });

  const unlinkMutation = useMutation({
    mutationFn: (linkId: number) => api.repositories.unlink(projectId, linkId),
    onSuccess: refresh,
  });

  const simulateMutation = useMutation({
    mutationFn: (linkId: number) =>
      api.repositories.simulate(projectId, linkId, {
        eventType: simEventType,
        branch: simBranch,
        message: simMessage,
      }),
    onSuccess: (res) => {
      setFeedback(`Simulated ${res.eventType} verified via HMAC-SHA256: ${res.summary}`);
      refresh();
    },
    onError: (err: Error) => setFeedback(err.message),
  });

  const handleLink = (e: React.FormEvent) => {
    e.preventDefault();
    linkMutation.mutate({ repoOwner, repoName, webhookSecret });
  };

  return (
    <div className="space-y-6">
      <Card className="space-y-4">
        <div className="flex flex-wrap items-center justify-between gap-2">
          <div>
            <h3 className="flex items-center gap-2 font-semibold">
              <GitBranch className="h-4 w-4 text-violet-400" />
              Read-Only GitHub Repository Links
            </h3>
            <p className="text-xs text-slate-400">
              No repository access tokens are stored. Incoming webhooks are verified via HMAC-SHA256 (
              <code>X-Hub-Signature-256</code>).
            </p>
          </div>
          <Badge variant="purple">
            <Shield className="mr-1 h-3 w-3" />
            Read-only · Zero PATs
          </Badge>
        </div>

        {feedback && (
          <div className="rounded-lg border border-blue-500/30 bg-blue-500/10 px-3 py-2 text-xs text-blue-200">
            {feedback}
          </div>
        )}

        {(reposQuery.data ?? []).map((repo) => (
          <div
            key={repo.id}
            className="rounded-lg border border-slate-800 bg-slate-950/60 p-4 space-y-3"
          >
            <div className="flex flex-wrap items-center justify-between gap-2">
              <div>
                <a
                  href={repo.repoUrl}
                  target="_blank"
                  rel="noreferrer"
                  className="font-medium text-brand-500 hover:underline"
                >
                  {repo.repoOwner}/{repo.repoName}
                </a>
                <p className="text-xs text-slate-400">
                  Webhook endpoint: <code>POST {repo.webhookEndpointPath}</code>
                </p>
              </div>
              {isAdmin && (
                <Button
                  variant="ghost"
                  className="text-rose-400"
                  onClick={() => unlinkMutation.mutate(repo.id)}
                >
                  <Trash2 className="h-4 w-4" />
                </Button>
              )}
            </div>

            {isAdmin && (
              <div className="grid gap-2 border-t border-slate-800 pt-3 md:grid-cols-4">
                <Select value={simEventType} onChange={(e) => setSimEventType(e.target.value)}>
                  <option value="push">push</option>
                  <option value="pull_request">pull_request</option>
                  <option value="issues">issues</option>
                </Select>
                <Input
                  value={simBranch}
                  onChange={(e) => setSimBranch(e.target.value)}
                  placeholder="Branch (e.g. main)"
                />
                <Input
                  value={simMessage}
                  onChange={(e) => setSimMessage(e.target.value)}
                  placeholder="Commit / PR title"
                />
                <Button
                  variant="secondary"
                  disabled={simulateMutation.isPending}
                  onClick={() => simulateMutation.mutate(repo.id)}
                >
                  <Play className="h-3.5 w-3.5" />
                  Simulate HMAC Event
                </Button>
              </div>
            )}
          </div>
        ))}

        {isAdmin && (
          <form onSubmit={handleLink} className="grid gap-3 border-t border-slate-800 pt-4 md:grid-cols-4">
            <Input
              required
              value={repoOwner}
              onChange={(e) => setRepoOwner(e.target.value)}
              placeholder="Owner (e.g. acme)"
            />
            <Input
              required
              value={repoName}
              onChange={(e) => setRepoName(e.target.value)}
              placeholder="Repo (e.g. api-core)"
            />
            <Input
              required
              minLength={12}
              type="password"
              value={webhookSecret}
              onChange={(e) => setWebhookSecret(e.target.value)}
              placeholder="Webhook secret (12+ chars)"
            />
            <Button type="submit" disabled={linkMutation.isPending}>
              Link Repository
            </Button>
          </form>
        )}
      </Card>

      <Card>
        <h3 className="mb-4 font-semibold">Centralized Activity Timeline</h3>
        {(activityQuery.data ?? []).length === 0 ? (
          <p className="text-sm text-slate-400">No events recorded yet.</p>
        ) : (
          <div className="divide-y divide-slate-800">
            {(activityQuery.data ?? []).map((event) => (
              <div key={event.id} className="flex flex-wrap items-center justify-between gap-2 py-3 text-sm">
                <div>
                  <div className="flex items-center gap-2">
                    <Badge variant={event.eventType.startsWith('GITHUB') ? 'purple' : 'blue'}>
                      {event.eventType}
                    </Badge>
                    <span>{event.summary}</span>
                  </div>
                  <p className="mt-0.5 text-xs text-slate-500">Actor: {event.actorLabel}</p>
                </div>
                <span className="text-xs text-slate-500">
                  {new Date(event.createdAt).toLocaleString()}
                </span>
              </div>
            ))}
          </div>
        )}
      </Card>
    </div>
  );
}
