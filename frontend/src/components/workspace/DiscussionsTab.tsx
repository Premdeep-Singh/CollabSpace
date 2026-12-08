import React, { useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { CheckCircle2, MessageSquarePlus, RotateCcw } from 'lucide-react';
import { api } from '../../lib/api';
import { Badge, Button, Card, Input, Textarea } from '../ui';

export function DiscussionsTab({ projectId }: { projectId: number }) {
  const queryClient = useQueryClient();
  const [selectedId, setSelectedId] = useState<number | null>(null);
  const [filter, setFilter] = useState<'ALL' | 'OPEN' | 'RESOLVED'>('ALL');
  const [title, setTitle] = useState('');
  const [body, setBody] = useState('');
  const [showNew, setShowNew] = useState(false);
  const [replyBody, setReplyBody] = useState('');
  const [conclusionText, setConclusionText] = useState('');

  const listQuery = useQuery({
    queryKey: ['discussions', projectId],
    queryFn: () => api.discussions.list(projectId),
  });

  const activeId = selectedId ?? listQuery.data?.[0]?.id ?? null;

  const detailQuery = useQuery({
    queryKey: ['discussion', projectId, activeId],
    queryFn: () => api.discussions.get(projectId, activeId!),
    enabled: activeId !== null,
  });

  const refreshAll = () => {
    queryClient.invalidateQueries({ queryKey: ['discussions', projectId] });
    if (activeId) {
      queryClient.invalidateQueries({ queryKey: ['discussion', projectId, activeId] });
    }
    queryClient.invalidateQueries({ queryKey: ['dashboard', projectId] });
    queryClient.invalidateQueries({ queryKey: ['activity', projectId] });
  };

  const createMutation = useMutation({
    mutationFn: (payload: { title: string; body: string }) => api.discussions.create(projectId, payload),
    onSuccess: (created) => {
      setTitle('');
      setBody('');
      setShowNew(false);
      setSelectedId(created.id);
      refreshAll();
    },
  });

  const commentMutation = useMutation({
    mutationFn: (text: string) => api.discussions.addComment(projectId, activeId!, text),
    onSuccess: () => {
      setReplyBody('');
      refreshAll();
    },
  });

  const concludeMutation = useMutation({
    mutationFn: (conclusion: string) => api.discussions.conclude(projectId, activeId!, conclusion),
    onSuccess: () => {
      setConclusionText('');
      refreshAll();
    },
  });

  const reopenMutation = useMutation({
    mutationFn: () => api.discussions.reopen(projectId, activeId!),
    onSuccess: refreshAll,
  });

  const filtered = (listQuery.data ?? []).filter((d) => filter === 'ALL' || d.status === filter);
  const detail = detailQuery.data;

  const handleCreate = (e: React.FormEvent) => {
    e.preventDefault();
    if (!title.trim() || !body.trim()) return;
    createMutation.mutate({ title: title.trim(), body: body.trim() });
  };

  return (
    <div className="space-y-5">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div className="flex gap-2">
          {(['ALL', 'OPEN', 'RESOLVED'] as const).map((status) => (
            <Button
              key={status}
              variant={filter === status ? 'primary' : 'secondary'}
              className="py-1.5 text-xs"
              onClick={() => setFilter(status)}
            >
              {status}
            </Button>
          ))}
        </div>
        <Button onClick={() => setShowNew((v) => !v)}>
          <MessageSquarePlus className="h-4 w-4" />
          New Discussion
        </Button>
      </div>

      {showNew && (
        <Card>
          <form onSubmit={handleCreate} className="space-y-3">
            <h3 className="font-semibold">Start a technical discussion</h3>
            <Input
              required
              value={title}
              onChange={(e) => setTitle(e.target.value)}
              placeholder="Topic title (e.g., API pagination & caching approach)"
            />
            <Textarea
              required
              rows={3}
              value={body}
              onChange={(e) => setBody(e.target.value)}
              placeholder="Context, tradeoffs, and open questions..."
            />
            <div className="flex gap-2">
              <Button type="submit" disabled={createMutation.isPending}>
                Create Thread
              </Button>
              <Button type="button" variant="ghost" onClick={() => setShowNew(false)}>
                Cancel
              </Button>
            </div>
          </form>
        </Card>
      )}

      <div className="grid gap-5 lg:grid-cols-12">
        <div className="space-y-3 lg:col-span-5">
          {filtered.length === 0 ? (
            <Card>
              <p className="text-sm text-slate-400">No discussions match the current filter.</p>
            </Card>
          ) : (
            filtered.map((item) => (
              <button
                key={item.id}
                type="button"
                onClick={() => setSelectedId(item.id)}
                className={`w-full text-left rounded-xl border p-4 transition-colors cursor-pointer ${
                  activeId === item.id
                    ? 'border-brand-500 bg-slate-900'
                    : 'border-slate-800 bg-slate-900/50 hover:border-slate-700'
                }`}
              >
                <div className="flex items-start justify-between gap-2">
                  <h4 className="font-medium text-slate-100">{item.title}</h4>
                  <Badge variant={item.status === 'RESOLVED' ? 'green' : 'amber'}>{item.status}</Badge>
                </div>
                <p className="mt-1 line-clamp-2 text-xs text-slate-400">{item.body}</p>
                <p className="mt-2 text-xs text-slate-500">
                  @{item.author.username} · {item.commentCount} replies
                </p>
              </button>
            ))
          )}
        </div>

        <div className="lg:col-span-7">
          {detail ? (
            <Card className="space-y-5">
              <div className="flex flex-wrap items-start justify-between gap-2">
                <div>
                  <div className="flex items-center gap-2">
                    <h3 className="text-lg font-semibold">{detail.title}</h3>
                    <Badge variant={detail.status === 'RESOLVED' ? 'green' : 'amber'}>
                      {detail.status}
                    </Badge>
                  </div>
                  <p className="mt-1 text-xs text-slate-400">
                    Opened by {detail.author.displayName} (@{detail.author.username}) on{' '}
                    {new Date(detail.createdAt).toLocaleString()}
                  </p>
                </div>
                {detail.status === 'RESOLVED' && (
                  <Button
                    variant="secondary"
                    className="py-1 text-xs"
                    onClick={() => reopenMutation.mutate()}
                  >
                    <RotateCcw className="h-3.5 w-3.5" />
                    Reopen
                  </Button>
                )}
              </div>

              <p className="whitespace-pre-wrap text-sm text-slate-200">{detail.body}</p>

              {detail.conclusion && (
                <div className="rounded-lg border border-emerald-500/30 bg-emerald-500/10 p-3.5">
                  <div className="flex items-center gap-1.5 text-xs font-semibold text-emerald-300">
                    <CheckCircle2 className="h-4 w-4" />
                    Recorded Conclusion
                  </div>
                  <p className="mt-1 text-sm text-emerald-100">{detail.conclusion}</p>
                  {detail.concludedBy && (
                    <p className="mt-1 text-xs text-emerald-300/70">
                      Recorded by @{detail.concludedBy.username}
                    </p>
                  )}
                </div>
              )}

              <div className="space-y-3 border-t border-slate-800 pt-4">
                <h4 className="text-sm font-semibold text-slate-300">
                  Replies ({detail.comments.length})
                </h4>
                {detail.comments.map((comment) => (
                  <div key={comment.id} className="rounded-lg border border-slate-800 bg-slate-950/60 p-3">
                    <div className="flex items-center justify-between text-xs text-slate-400">
                      <span>
                        <strong className="text-slate-200">{comment.author.displayName}</strong> (@
                        {comment.author.username})
                      </span>
                      <span>{new Date(comment.createdAt).toLocaleString()}</span>
                    </div>
                    <p className="mt-1.5 text-sm text-slate-200">{comment.body}</p>
                    {comment.mentions.length > 0 && (
                      <div className="mt-2 flex flex-wrap gap-1">
                        {comment.mentions.map((m) => (
                          <Badge key={m} variant="blue">
                            @{m}
                          </Badge>
                        ))}
                      </div>
                    )}
                  </div>
                ))}

                <form
                  onSubmit={(e) => {
                    e.preventDefault();
                    if (!replyBody.trim()) return;
                    commentMutation.mutate(replyBody.trim());
                  }}
                  className="flex gap-2"
                >
                  <Input
                    value={replyBody}
                    onChange={(e) => setReplyBody(e.target.value)}
                    placeholder="Write a reply... (use @username to mention teammates)"
                  />
                  <Button type="submit" disabled={commentMutation.isPending}>
                    Reply
                  </Button>
                </form>
              </div>

              {detail.status === 'OPEN' && (
                <form
                  onSubmit={(e) => {
                    e.preventDefault();
                    if (!conclusionText.trim()) return;
                    concludeMutation.mutate(conclusionText.trim());
                  }}
                  className="space-y-2 border-t border-slate-800 pt-4"
                >
                  <label className="block text-xs font-medium text-slate-400">
                    Record conclusion & resolve thread
                  </label>
                  <div className="flex gap-2">
                    <Input
                      value={conclusionText}
                      onChange={(e) => setConclusionText(e.target.value)}
                      placeholder="Final decision or agreed next step..."
                    />
                    <Button type="submit" disabled={concludeMutation.isPending}>
                      Record Conclusion
                    </Button>
                  </div>
                </form>
              )}
            </Card>
          ) : (
            <Card>
              <p className="text-sm text-slate-400">Select a discussion thread to inspect replies and conclusions.</p>
            </Card>
          )}
        </div>
      </div>
    </div>
  );
}
