import { render, screen } from '@testing-library/react';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { MemoryRouter } from 'react-router-dom';
import { describe, expect, it, vi } from 'vitest';
import { AuthProvider } from '../lib/auth';
import { TasksTab } from '../components/workspace/TasksTab';
import { AiAssistantTab } from '../components/workspace/AiAssistantTab';

vi.mock('../lib/api', () => ({
  getStoredToken: () => null,
  setStoredToken: () => {},
  api: {
    auth: { me: vi.fn() },
    tasks: {
      list: vi.fn().mockResolvedValue([
        {
          id: 1,
          projectId: 10,
          title: 'Overdue CI pipeline check',
          description: 'Verify build steps',
          status: 'TODO',
          priority: 'URGENT',
          assignee: { id: 2, username: 'bob', displayName: 'Bob Rivera' },
          createdBy: { id: 1, username: 'alice', displayName: 'Alice Chen' },
          dueDate: '2026-01-01T00:00:00Z',
          overdue: true,
          createdAt: '2026-01-01T00:00:00Z',
          updatedAt: '2026-01-01T00:00:00Z',
        },
      ]),
    },
    ai: {
      status: vi.fn().mockResolvedValue({
        projectAiEnabled: true,
        liveProviderConfigured: false,
        configuredModel: 'gpt-4o-mini',
      }),
      history: vi.fn().mockResolvedValue([]),
      analyze: vi.fn(),
    },
  },
}));

function wrap(ui: React.ReactElement) {
  const client = new QueryClient({ defaultOptions: { queries: { retry: false } } });
  return render(
    <QueryClientProvider client={client}>
      <AuthProvider>
        <MemoryRouter>{ui}</MemoryRouter>
      </AuthProvider>
    </QueryClientProvider>,
  );
}

describe('ColabSpace Workspace UI', () => {
  it('renders task list with overdue indicator and member role guidance', async () => {
    wrap(
      <TasksTab
        projectId={10}
        myRole="MEMBER"
        members={[
          {
            userId: 1,
            email: 'alice@colabspace.dev',
            username: 'alice',
            displayName: 'Alice Chen',
            role: 'ADMIN',
            joinedAt: '2026-01-01T00:00:00Z',
          },
          {
            userId: 2,
            email: 'bob@colabspace.dev',
            username: 'bob',
            displayName: 'Bob Rivera',
            role: 'MEMBER',
            joinedAt: '2026-01-01T00:00:00Z',
          },
        ]}
      />,
    );

    expect(
      await screen.findByText(/Project Member: you can create unassigned tasks/i),
    ).toBeInTheDocument();
    expect(await screen.findByText('Overdue CI pipeline check')).toBeInTheDocument();
    expect(screen.getByText('OVERDUE')).toBeInTheDocument();
  });

  it('requires explicit consent before generating AI analysis', async () => {
    wrap(<AiAssistantTab projectId={10} myRole="ADMIN" onNavigateTab={() => {}} />);

    const analyzeBtn = await screen.findByRole('button', { name: /Generate Analysis/i });
    expect(analyzeBtn).toBeDisabled();
  });
});
