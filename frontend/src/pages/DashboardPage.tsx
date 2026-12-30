import { useQuery } from '@tanstack/react-query';
import { Anchor, Card, Group, SimpleGrid, Skeleton, Stack, Table, Text, Title } from '@mantine/core';
import { Link } from 'react-router-dom';
import { documentsApi } from '../features/documents/api';
import { getErrorMessage } from '../lib/errors';
import { ErrorPanel, EmptyPanel } from '../components/StatePanel';
import { StatusBadge } from '../components/StatusBadge';
import type { DocumentStatus } from '../types/api';

const states: DocumentStatus[] = ['READY', 'QUEUED', 'RENDERING', 'FAILED'];

export function DashboardPage() {
  const dashboard = useQuery({
    queryKey: ['dashboard'],
    queryFn: async () => {
      const [all, ...counts] = await Promise.all([
        documentsApi.list({ page: 0, size: 6 }),
        ...states.map((status) => documentsApi.list({ page: 0, size: 1, status })),
      ]);
      return { recent: all.content, total: all.totalElements, counts: Object.fromEntries(states.map((state, index) => [state, counts[index]?.totalElements ?? 0])) as Record<DocumentStatus, number> };
    },
    refetchInterval: 8_000,
  });

  return <Stack gap="lg">
    <Group justify="space-between" align="end"><div><Text c="dimmed" size="sm">Workspace overview</Text><Title order={1}>Dashboard</Title></div><Anchor component={Link} to="/documents">View document history →</Anchor></Group>
    {dashboard.isPending ? <SimpleGrid cols={{ base: 1, xs: 2, md: 5 }}>{Array.from({ length: 5 }, (_, i) => <Skeleton key={i} height={110} radius="md" />)}</SimpleGrid> : dashboard.isError ? <ErrorPanel message={getErrorMessage(dashboard.error)} onRetry={() => void dashboard.refetch()} /> : <>
      <SimpleGrid cols={{ base: 1, xs: 2, md: 5 }}>
        <MetricCard label="Total documents" value={dashboard.data.total} accent="blue" />
        {states.map((state) => <MetricCard key={state} label={state.toLowerCase()} value={dashboard.data.counts[state]} accent={state === 'READY' ? 'green' : state === 'FAILED' ? 'red' : state === 'RENDERING' ? 'grape' : 'cyan'} />)}
      </SimpleGrid>
      <Card withBorder radius="md" p="lg">
        <Group justify="space-between" mb="md"><div><Title order={3}>Recent activity</Title><Text size="sm" c="dimmed">Latest document generation requests</Text></div><Anchor component={Link} to="/documents">See all</Anchor></Group>
        {dashboard.data.recent.length === 0 ? <EmptyPanel title="No activity yet" detail="Create a document to see its generation progress here." /> : <Table.ScrollContainer minWidth={620}><Table verticalSpacing="sm"><Table.Thead><Table.Tr><Table.Th>Document</Table.Th><Table.Th>Template</Table.Th><Table.Th>Status</Table.Th><Table.Th>Created</Table.Th></Table.Tr></Table.Thead><Table.Tbody>{dashboard.data.recent.map((doc) => <Table.Tr key={doc.id}><Table.Td><Anchor component={Link} to={`/documents/${doc.id}`}>#{doc.id}</Anchor></Table.Td><Table.Td>Template {doc.templateId}</Table.Td><Table.Td><StatusBadge status={doc.status} /></Table.Td><Table.Td>{new Date(doc.createdAt).toLocaleString()}</Table.Td></Table.Tr>)}</Table.Tbody></Table></Table.ScrollContainer>}
      </Card>
    </>}
  </Stack>;
}

function MetricCard({ label, value, accent }: { label: string; value: number; accent: string }) {
  return <Card withBorder radius="md" p="md" className="metric-card"><Text size="sm" c="dimmed" tt="capitalize">{label}</Text><Title order={2} mt={6} c={`${accent}.7`}>{value}</Title></Card>;
}
