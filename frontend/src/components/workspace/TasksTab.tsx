import React, { useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { AlertCircle, Plus, Trash2 } from 'lucide-react';
import { api } from '../../lib/api';
import { useAuth } from '../../lib/auth';
import type { ProjectMember, ProjectRole, Task, TaskPriority, TaskStatus } from '../../types/api';
import { Badge, Button, Card, Input, Select, Textarea } from '../ui';

const STATUS_OPTIONS: TaskStatus[] = ['TODO', 'IN_PROGRESS', 'BLOCKED', 'DONE'];
const PRIORITY_OPTIONS: TaskPriority[] = ['LOW', 'MEDIUM', 'HIGH', 'URGENT'];

export function TasksTab({
  projectId,
  myRole,
  members,
}: {
  projectId: number;
  myRole: ProjectRole;
  members: ProjectMember[];
}) {
  const { user } = useAuth();
  const queryClient = useQueryClient();
  const isAdmin = myRole === 'ADMIN';

  const [showNew, setShowNew] = useState(false);
  const [title, setTitle] = useState('');
  const [description, setDescription] = useState('');
  const [priority, setPriority] = useState<TaskPriority>('MEDIUM');
  const [assigneeId, setAssigneeId] = useState<string>('');
  const [dueDate, setDueDate] = useState('');
  const [actionError, setActionError] = useState<string | null>(null);

  const tasksQuery = useQuery({
    queryKey: ['tasks', projectId],
    queryFn: () => api.tasks.list(projectId),
  });

  const refreshAll = () => {
    queryClient.invalidateQueries({ queryKey: ['tasks', projectId] });
    queryClient.invalidateQueries({ queryKey: ['dashboard', projectId] });
    queryClient.invalidateQueries({ queryKey: ['activity', projectId] });
  };

  const createMutation = useMutation({
    mutationFn: (payload: {
      title: string;
      description?: string;
      priority: TaskPriority;
      assigneeId?: number;
      dueDate?: string;
    }) => api.tasks.create(projectId, payload),
    onSuccess: () => {
      setTitle('');
      setDescription('');
      setPriority('MEDIUM');
      setAssigneeId('');
      setDueDate('');
      setShowNew(false);
      setActionError(null);
      refreshAll();
    },
    onError: (err: Error) => setActionError(err.message),
  });

  const updateMutation = useMutation({
    mutationFn: ({
      taskId,
      payload,
    }: {
      taskId: number;
      payload: { status?: TaskStatus; assigneeId?: number; clearAssignee?: boolean };
    }) => api.tasks.update(projectId, taskId, payload),
    onSuccess: () => {
      setActionError(null);
      refreshAll();
    },
    onError: (err: Error) => setActionError(err.message),
  });

  const deleteMutation = useMutation({
    mutationFn: (taskId: number) => api.tasks.remove(projectId, taskId),
    onSuccess: refreshAll,
  });

  const handleCreate = (e: React.FormEvent) => {
    e.preventDefault();
    if (!title.trim()) return;
    createMutation.mutate({
      title: title.trim(),
      description: description.trim() || undefined,
      priority,
      assigneeId: isAdmin && assigneeId ? Number(assigneeId) : undefined,
      dueDate: dueDate ? new Date(`${dueDate}T23:59:59Z`).toISOString() : undefined,
    });
  };

  const canChangeStatus = (task: Task) =>
    isAdmin || (task.assignee !== null && task.assignee.id === user?.id);

  const priorityBadge = (p: TaskPriority) => {
    if (p === 'URGENT' || p === 'HIGH') return 'red';
    if (p === 'MEDIUM') return 'amber';
    return 'neutral';
  };

  const statusBadge = (s: TaskStatus) => {
    if (s === 'DONE') return 'green';
    if (s === 'BLOCKED') return 'red';
    if (s === 'IN_PROGRESS') return 'blue';
    return 'neutral';
  };

  return (
    <div className="space-y-5">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <p className="text-xs text-slate-400">
          {isAdmin
            ? 'Project Admin: you can create, assign, edit, and update any task.'
            : 'Project Member: you can create unassigned tasks and update status on tasks assigned to you.'}
        </p>
        <Button onClick={() => setShowNew((v) => !v)}>
          <Plus className="h-4 w-4" />
          New Task
        </Button>
      </div>

      {actionError && (
        <div className="rounded-lg border border-rose-500/40 bg-rose-500/10 px-3 py-2 text-sm text-rose-300">
          {actionError}
        </div>
      )}

      {showNew && (
        <Card>
          <form onSubmit={handleCreate} className="space-y-4">
            <h3 className="font-semibold">Create Task</h3>
            <div className="grid gap-3 md:grid-cols-2">
              <div className="md:col-span-2">
                <label className="mb-1 block text-xs text-slate-400">Title</label>
                <Input
                  required
                  value={title}
                  onChange={(e) => setTitle(e.target.value)}
                  placeholder="Implement webhook signature validation"
                />
              </div>
              <div className="md:col-span-2">
                <label className="mb-1 block text-xs text-slate-400">Description</label>
                <Textarea
                  rows={2}
                  value={description}
                  onChange={(e) => setDescription(e.target.value)}
                  placeholder="Acceptance criteria..."
                />
              </div>
              <div>
                <label className="mb-1 block text-xs text-slate-400">Priority</label>
                <Select value={priority} onChange={(e) => setPriority(e.target.value as TaskPriority)}>
                  {PRIORITY_OPTIONS.map((p) => (
                    <option key={p} value={p}>
                      {p}
                    </option>
                  ))}
                </Select>
              </div>
              <div>
                <label className="mb-1 block text-xs text-slate-400">Due date</label>
                <Input type="date" value={dueDate} onChange={(e) => setDueDate(e.target.value)} />
              </div>
              <div className="md:col-span-2">
                <label className="mb-1 block text-xs text-slate-400">
                  Assignee {isAdmin ? '' : '(Admin-only)'}
                </label>
                <Select
                  disabled={!isAdmin}
                  value={assigneeId}
                  onChange={(e) => setAssigneeId(e.target.value)}
                >
                  <option value="">Unassigned</option>
                  {members.map((m) => (
                    <option key={m.userId} value={m.userId}>
                      {m.displayName} (@{m.username}) — {m.role}
                    </option>
                  ))}
                </Select>
              </div>
            </div>
            <div className="flex gap-2">
              <Button type="submit" disabled={createMutation.isPending}>
                Create Task
              </Button>
              <Button type="button" variant="ghost" onClick={() => setShowNew(false)}>
                Cancel
              </Button>
            </div>
          </form>
        </Card>
      )}

      {tasksQuery.isLoading ? (
        <p className="text-sm text-slate-400">Loading tasks...</p>
      ) : (tasksQuery.data ?? []).length === 0 ? (
        <Card>
          <p className="text-sm text-slate-400">No tasks in this project yet.</p>
        </Card>
      ) : (
        <div className="space-y-3">
          {(tasksQuery.data ?? []).map((task) => (
            <Card key={task.id} className="flex flex-col gap-4 md:flex-row md:items-center md:justify-between">
              <div className="space-y-1.5">
                <div className="flex flex-wrap items-center gap-2">
                  <span className="text-xs font-mono text-slate-500">#{task.id}</span>
                  <h4 className="font-semibold text-slate-100">{task.title}</h4>
                  <Badge variant={statusBadge(task.status)}>{task.status}</Badge>
                  <Badge variant={priorityBadge(task.priority)}>{task.priority}</Badge>
                  {task.overdue && (
                    <Badge variant="red">
                      <AlertCircle className="mr-1 h-3 w-3" />
                      OVERDUE
                    </Badge>
                  )}
                </div>
                {task.description && <p className="text-sm text-slate-400">{task.description}</p>}
                <p className="text-xs text-slate-500">
                  Assignee: {task.assignee ? `@${task.assignee.username}` : 'Unassigned'}
                  {task.dueDate ? ` · Due ${new Date(task.dueDate).toLocaleDateString()}` : ''}
                </p>
              </div>

              <div className="flex flex-wrap items-center gap-2">
                <Select
                  aria-label={`Status for ${task.title}`}
                  className="w-36 py-1.5 text-xs"
                  disabled={!canChangeStatus(task)}
                  value={task.status}
                  onChange={(e) =>
                    updateMutation.mutate({
                      taskId: task.id,
                      payload: { status: e.target.value as TaskStatus },
                    })
                  }
                >
                  {STATUS_OPTIONS.map((s) => (
                    <option key={s} value={s}>
                      {s}
                    </option>
                  ))}
                </Select>

                {isAdmin && (
                  <>
                    <Select
                      aria-label={`Assignee for ${task.title}`}
                      className="w-44 py-1.5 text-xs"
                      value={task.assignee?.id ?? ''}
                      onChange={(e) => {
                        const val = e.target.value;
                        updateMutation.mutate({
                          taskId: task.id,
                          payload: val ? { assigneeId: Number(val) } : { clearAssignee: true },
                        });
                      }}
                    >
                      <option value="">Unassigned</option>
                      {members.map((m) => (
                        <option key={m.userId} value={m.userId}>
                          @{m.username}
                        </option>
                      ))}
                    </Select>

                    <Button
                      variant="ghost"
                      className="px-2 py-1.5 text-rose-400 hover:text-rose-300"
                      onClick={() => deleteMutation.mutate(task.id)}
                      title="Delete task"
                    >
                      <Trash2 className="h-4 w-4" />
                    </Button>
                  </>
                )}
              </div>
            </Card>
          ))}
        </div>
      )}
    </div>
  );
}
