import React, { useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { AlertTriangle, ExternalLink, ShieldCheck, Sparkles } from 'lucide-react';
import { api } from '../../lib/api';
import type { AiAnalysisResponse, AiAnalysisType, ProjectRole } from '../../types/api';
import { Badge, Button, Card, Input, Select } from '../ui';

export function AiAssistantTab({
  projectId,
  myRole,
  onNavigateTab,
}: {
  projectId: number;
  myRole: ProjectRole;
  onNavigateTab: (tab: 'discussions' | 'tasks' | 'activity') => void;
}) {
  const queryClient = useQueryClient();
  const [analysisType, setAnalysisType] = useState<AiAnalysisType>('CATCH_UP_SUMMARY');
  const [focusQuestion, setFocusQuestion] = useState('');
  const [consentConfirmed, setConsentConfirmed] = useState(false);
  const [latestResult, setLatestResult] = useState<AiAnalysisResponse | null>(null);

  const statusQuery = useQuery({
    queryKey: ['ai-status', projectId],
    queryFn: () => api.ai.status(projectId),
  });

  const historyQuery = useQuery({
    queryKey: ['ai-history', projectId],
    queryFn: () => api.ai.history(projectId),
  });

  const enableMutation = useMutation({
    mutationFn: (aiEnabled: boolean) => api.projects.update(projectId, { aiEnabled }),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ['ai-status', projectId] });
      queryClient.invalidateQueries({ queryKey: ['project', projectId] });
    },
  });

  const analyzeMutation = useMutation({
    mutationFn: () =>
      api.ai.analyze(projectId, {
        analysisType,
        consentConfirmed,
        focusQuestion: focusQuestion.trim() || undefined,
      }),
    onSuccess: (res) => {
      setLatestResult(res);
      queryClient.invalidateQueries({ queryKey: ['ai-history', projectId] });
      queryClient.invalidateQueries({ queryKey: ['activity', projectId] });
    },
  });

  const activeResult = latestResult ?? historyQuery.data?.[0] ?? null;
  const status = statusQuery.data;

  const jumpToReference = (type: string) => {
    if (type === 'TASK') onNavigateTab('tasks');
    else if (type === 'DISCUSSION') onNavigateTab('discussions');
    else onNavigateTab('activity');
  };

  const handleAnalyze = (e: React.FormEvent) => {
    e.preventDefault();
    analyzeMutation.mutate();
  };

  return (
    <div className="space-y-6">
      <Card className="space-y-4">
        <div className="flex flex-wrap items-center justify-between gap-3">
          <div>
            <h3 className="flex items-center gap-2 font-semibold">
              <Sparkles className="h-4 w-4 text-brand-500" />
              Assistive AI Workspace Analyzer
            </h3>
            <p className="text-xs text-slate-400">
              Read-only, permission-restricted analysis. Never executes autonomous actions or edits source code.
            </p>
          </div>
          {status && (
            <div className="flex items-center gap-2">
              <Badge variant={status.projectAiEnabled ? 'green' : 'amber'}>
                Project AI: {status.projectAiEnabled ? 'Authorized' : 'Disabled'}
              </Badge>
              <Badge variant={status.liveProviderConfigured ? 'purple' : 'neutral'}>
                {status.liveProviderConfigured
                  ? `Live (${status.configuredModel})`
                  : 'Offline Fallback Analyzer'}
              </Badge>
            </div>
          )}
        </div>

        {status && !status.projectAiEnabled && (
          <div className="flex flex-wrap items-center justify-between gap-3 rounded-lg border border-amber-500/30 bg-amber-500/10 p-3 text-sm text-amber-200">
            <span>AI processing is currently disabled for this project.</span>
            {myRole === 'ADMIN' && (
              <Button variant="secondary" onClick={() => enableMutation.mutate(true)}>
                Enable AI for Project
              </Button>
            )}
          </div>
        )}

        <form onSubmit={handleAnalyze} className="space-y-4">
          <div className="grid gap-3 md:grid-cols-3">
            <div>
              <label className="mb-1 block text-xs text-slate-400">Analysis mode</label>
              <Select
                value={analysisType}
                onChange={(e) => setAnalysisType(e.target.value as AiAnalysisType)}
              >
                <option value="CATCH_UP_SUMMARY">Project Catch-Up Summary</option>
                <option value="DISCUSSION_DIGEST">Discussion & Conclusions Digest</option>
                <option value="RISKS_AND_RECOMMENDATIONS">Overdue Risks & Recommendations</option>
              </Select>
            </div>
            <div className="md:col-span-2">
              <label className="mb-1 block text-xs text-slate-400">Optional focus question</label>
              <Input
                value={focusQuestion}
                onChange={(e) => setFocusQuestion(e.target.value)}
                placeholder="e.g., What is blocking our release readiness this week?"
              />
            </div>
          </div>

          <label className="flex items-center gap-2 text-sm text-slate-300">
            <input
              type="checkbox"
              checked={consentConfirmed}
              onChange={(e) => setConsentConfirmed(e.target.checked)}
              className="rounded border-slate-700 bg-slate-900"
            />
            <ShieldCheck className="h-4 w-4 text-emerald-400" />
            I explicitly authorize sending this project&apos;s non-secret collaboration context for read-only AI summarization.
          </label>

          {analyzeMutation.error && (
            <p className="text-sm text-rose-400">{(analyzeMutation.error as Error).message}</p>
          )}

          <Button
            type="submit"
            disabled={!status?.projectAiEnabled || !consentConfirmed || analyzeMutation.isPending}
          >
            <Sparkles className="h-4 w-4" />
            {analyzeMutation.isPending ? 'Analyzing project context...' : 'Generate Analysis'}
          </Button>
        </form>
      </Card>

      {activeResult && (
        <div className="space-y-4">
          <Card className="space-y-3">
            <div className="flex flex-wrap items-center justify-between gap-2">
              <h4 className="font-semibold text-slate-100">Executive Summary</h4>
              <div className="flex items-center gap-2 text-xs text-slate-400">
                <Badge variant="blue">{activeResult.analysisType}</Badge>
                <Badge variant="neutral">{activeResult.providerUsed}</Badge>
              </div>
            </div>
            <p className="text-sm text-slate-200">{activeResult.output.executiveSummary}</p>
            {activeResult.output.highlights.length > 0 && (
              <ul className="list-disc space-y-1 pl-5 text-sm text-slate-300">
                {activeResult.output.highlights.map((item, idx) => (
                  <li key={idx}>{item}</li>
                ))}
              </ul>
            )}
          </Card>

          <div className="grid gap-4 lg:grid-cols-2">
            <Card className="space-y-3">
              <h4 className="font-semibold text-slate-100">Overdue & Unresolved Risks</h4>
              {activeResult.output.overdueAndBlockedItems.length === 0 ? (
                <p className="text-sm text-slate-400">No overdue or blocked items detected.</p>
              ) : (
                <div className="space-y-2">
                  {activeResult.output.overdueAndBlockedItems.map((risk, idx) => (
                    <div
                      key={idx}
                      className="rounded-lg border border-slate-800 bg-slate-950/60 p-3 text-sm"
                    >
                      <div className="flex items-center justify-between gap-2">
                        <span className="flex items-center gap-1.5 font-medium">
                          <AlertTriangle className="h-3.5 w-3.5 text-amber-400" />
                          {risk.label}
                        </span>
                        <Badge variant={risk.severity === 'HIGH' ? 'red' : 'amber'}>
                          {risk.severity}
                        </Badge>
                      </div>
                      <p className="mt-1 text-xs text-slate-400">{risk.reason}</p>
                    </div>
                  ))}
                </div>
              )}
            </Card>

            <Card className="space-y-3">
              <h4 className="font-semibold text-slate-100">Recommendations & Supporting Refs</h4>
              {activeResult.output.recommendations.map((rec, idx) => (
                <div
                  key={idx}
                  className="rounded-lg border border-slate-800 bg-slate-950/60 p-3 text-sm space-y-2"
                >
                  <div className="flex items-center justify-between gap-2">
                    <span className="font-medium">{rec.title}</span>
                    <Badge variant={rec.priority === 'HIGH' ? 'red' : 'blue'}>{rec.priority}</Badge>
                  </div>
                  <p className="text-xs text-slate-400">{rec.rationale}</p>
                  {rec.references.length > 0 && (
                    <div className="flex flex-wrap gap-1.5 pt-1">
                      {rec.references.map((ref, rIdx) => (
                        <button
                          key={rIdx}
                          type="button"
                          onClick={() => jumpToReference(ref.type)}
                          className="inline-flex items-center gap-1 rounded border border-slate-700 bg-slate-900 px-2 py-0.5 text-xs text-brand-500 hover:border-brand-500 cursor-pointer"
                        >
                          {ref.type} #{ref.id}: {ref.label}
                          <ExternalLink className="h-3 w-3" />
                        </button>
                      ))}
                    </div>
                  )}
                </div>
              ))}
            </Card>
          </div>
        </div>
      )}
    </div>
  );
}
