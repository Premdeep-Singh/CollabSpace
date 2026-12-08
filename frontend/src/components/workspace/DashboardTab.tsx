import { useQuery } from '@tanstack/react-query';
import { AlertTriangle, CheckCircle2, Clock, MessageSquare } from 'lucide-react';
import { api } from '../../lib/api';
import { Badge, Card } from '../ui';

export function DashboardTab({ projectId }: { projectId: number }) {
  const { data, isLoading } = useQuery({
    queryKey: ['dashboard', projectId],
    queryFn: () => api.activity.dashboard(projectId),
  });

  if (isLoading || !data) {
    return <p className="text-sm text-slate-400">Loading dashboard metrics...</p>;
  }

  const totalTasks = data.todoTasks + data.inProgressTasks + data.blockedTasks + data.doneTasks;

  return (
    <div className="space-y-6">
      <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-4">
        <Card>
          <div className="flex items-center justify-between text-xs text-slate-400">
            <span>Open Discussions</span>
            <MessageSquare className="h-4 w-4 text-blue-400" />
          </div>
          <p className="mt-2 text-2xl font-bold">{data.openDiscussions}</p>
          <p className="mt-1 text-xs text-slate-500">{data.resolvedDiscussions} resolved with conclusions</p>
        </Card>

        <Card>
          <div className="flex items-center justify-between text-xs text-slate-400">
            <span>Tasks Completed</span>
            <CheckCircle2 className="h-4 w-4 text-emerald-400" />
          </div>
          <p className="mt-2 text-2xl font-bold">
            {data.doneTasks} / {totalTasks}
          </p>
          <p className="mt-1 text-xs text-slate-500">{data.inProgressTasks} in progress · {data.todoTasks} todo</p>
        </Card>

        <Card>
          <div className="flex items-center justify-between text-xs text-slate-400">
            <span>Overdue Tasks</span>
            <Clock className="h-4 w-4 text-rose-400" />
          </div>
          <p className={`mt-2 text-2xl font-bold ${data.overdueTasks > 0 ? 'text-rose-400' : ''}`}>
            {data.overdueTasks}
          </p>
          <p className="mt-1 text-xs text-slate-500">{data.blockedTasks} blocked task(s)</p>
        </Card>

        <Card>
          <div className="flex items-center justify-between text-xs text-slate-400">
            <span>Activity Events</span>
            <AlertTriangle className="h-4 w-4 text-amber-400" />
          </div>
          <p className="mt-2 text-2xl font-bold">{data.totalActivityEvents}</p>
          <p className="mt-1 text-xs text-slate-500">Collaboration + read-only repo updates</p>
        </Card>
      </div>

      <Card>
        <h3 className="mb-4 text-base font-semibold">Recent Project Timeline</h3>
        {data.recentActivity.length === 0 ? (
          <p className="text-sm text-slate-400">No activity recorded yet.</p>
        ) : (
          <div className="divide-y divide-slate-800">
            {data.recentActivity.map((event) => (
              <div key={event.id} className="flex flex-wrap items-center justify-between gap-2 py-3 text-sm">
                <div className="space-y-0.5">
                  <div className="flex items-center gap-2">
                    <Badge variant={event.eventType.startsWith('GITHUB') ? 'purple' : 'neutral'}>
                      {event.eventType}
                    </Badge>
                    <span className="text-slate-100">{event.summary}</span>
                  </div>
                  <p className="text-xs text-slate-500">by {event.actorLabel}</p>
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
