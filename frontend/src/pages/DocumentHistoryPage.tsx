import { useState } from 'react';
import { useQuery } from '@tanstack/react-query';
import { Alert, Anchor, Button, Card, Group, Pagination, Select, SimpleGrid, Stack, Table, Text, TextInput, Title } from '@mantine/core';
import { Link } from 'react-router-dom';
import { documentsApi } from '../features/documents/api';
import { templatesApi } from '../features/templates/api';
import { getErrorMessage } from '../lib/errors';
import { EmptyPanel, ErrorPanel, LoadingPanel } from '../components/StatePanel';
import { StatusBadge } from '../components/StatusBadge';
import type { DocumentStatus } from '../types/api';

const statusOptions = ['QUEUED', 'RENDERING', 'READY', 'FAILED'];

export function DocumentHistoryPage() {
  const [page, setPage] = useState(0);
  const [status, setStatus] = useState<string | null>(null);
  const [templateId, setTemplateId] = useState<string | null>(null);
  const [startDate, setStartDate] = useState('');
  const [endDate, setEndDate] = useState('');
  const invalidDateRange = Boolean(startDate && endDate && startDate > endDate);
  const templates = useQuery({ queryKey: ['templates'], queryFn: templatesApi.list });
  const documents = useQuery({
    queryKey: ['documents', page, status, templateId, startDate, endDate],
    queryFn: () => documentsApi.list({
      page,
      size: 10,
      ...(status ? { status: status as DocumentStatus } : {}),
      ...(templateId ? { templateId: Number(templateId) } : {}),
      ...(startDate ? { startDate } : {}),
      ...(endDate ? { endDate } : {}),
    }),
    refetchInterval: 5_000,
    enabled: !invalidDateRange,
  });

  function updateStatus(value: string | null) { setStatus(value); setPage(0); }
  function updateTemplate(value: string | null) { setTemplateId(value); setPage(0); }
  function updateStartDate(value: string) { setStartDate(value); setPage(0); }
  function updateEndDate(value: string) { setEndDate(value); setPage(0); }

  return <Stack gap="lg">
    <div><Text c="dimmed" size="sm">Track asynchronous jobs</Text><Title order={1}>Document history</Title></div>
    <Card withBorder radius="md" p="md"><SimpleGrid cols={{ base: 1, sm: 2, lg: 5 }}>
      <Select label="Status" placeholder="All statuses" clearable data={statusOptions} value={status} onChange={updateStatus} />
      <Select label="Template" placeholder="All templates" clearable searchable data={(templates.data ?? []).map((template) => ({ value: String(template.id), label: template.name }))} value={templateId} onChange={updateTemplate} disabled={templates.isLoading || templates.isError} />
      <TextInput label="From Date" type="date" value={startDate} onChange={(event) => updateStartDate(event.currentTarget.value)} />
      <TextInput label="To Date" type="date" value={endDate} onChange={(event) => updateEndDate(event.currentTarget.value)} />
      <Button variant="light" onClick={() => { setStatus(null); setTemplateId(null); setStartDate(''); setEndDate(''); setPage(0); }}>Clear filters</Button>
    </SimpleGrid></Card>
    {invalidDateRange ? <Alert color="red" title="Invalid date range" role="alert">From Date cannot be after To Date.</Alert> : documents.isPending ? <LoadingPanel label="Loading documents…" /> : documents.isError ? <ErrorPanel message={getErrorMessage(documents.error)} onRetry={() => void documents.refetch()} /> : documents.data.content.length === 0 ? <EmptyPanel title="No documents found" detail="Try a different filter or queue a new document." action={<Button component={Link} to="/generate">Generate document</Button>} /> : <>
      <Card withBorder radius="md" p={0}><Table.ScrollContainer minWidth={760}><Table verticalSpacing="sm" highlightOnHover><Table.Thead><Table.Tr><Table.Th>ID</Table.Th><Table.Th>Template</Table.Th><Table.Th>Status</Table.Th><Table.Th>Pages</Table.Th><Table.Th>Created</Table.Th><Table.Th ta="right">Details</Table.Th></Table.Tr></Table.Thead><Table.Tbody>{documents.data.content.map((doc) => <Table.Tr key={doc.id}><Table.Td fw={600}>#{doc.id}</Table.Td><Table.Td>{templates.data?.find((item) => item.id === doc.templateId)?.name ?? `Template ${doc.templateId}`}</Table.Td><Table.Td><StatusBadge status={doc.status} /></Table.Td><Table.Td>{doc.pages ?? '—'}</Table.Td><Table.Td>{new Date(doc.createdAt).toLocaleString()}</Table.Td><Table.Td ta="right"><Anchor component={Link} to={`/documents/${doc.id}`}>Open</Anchor></Table.Td></Table.Tr>)}</Table.Tbody></Table></Table.ScrollContainer></Card>
      <Group justify="space-between"><Text size="sm" c="dimmed">{documents.data.totalElements} documents</Text>{documents.data.totalPages > 1 && <Pagination value={page + 1} total={documents.data.totalPages} onChange={(next: number) => setPage(next - 1)} />}</Group>
    </>}
  </Stack>;
}
