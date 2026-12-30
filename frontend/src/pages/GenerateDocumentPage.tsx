import { useState } from 'react';
import { useMutation, useQuery } from '@tanstack/react-query';
import { Alert, Anchor, Button, Card, Group, JsonInput, Select, Stack, Text, Title } from '@mantine/core';
import { Link } from 'react-router-dom';
import { IconCircleCheck, IconInfoCircle } from '@tabler/icons-react';
import { notifications } from '@mantine/notifications';
import { templatesApi } from '../features/templates/api';
import { documentsApi } from '../features/documents/api';
import { getErrorMessage } from '../lib/errors';
import { parseJsonObject } from '../lib/json';
import { ErrorPanel, LoadingPanel } from '../components/StatePanel';
import { StatusBadge } from '../components/StatusBadge';

export function GenerateDocumentPage() {
  const [templateId, setTemplateId] = useState<string | null>(null);
  const [json, setJson] = useState('');
  const [validation, setValidation] = useState('');
  const templates = useQuery({ queryKey: ['templates'], queryFn: templatesApi.list });
  const create = useMutation({
    mutationFn: ({ id, data }: { id: number; data: Record<string, unknown> }) => documentsApi.create(id, data),
    onSuccess: (document) => { notifications.show({ color: 'green', message: `Document #${document.id} was queued.` }); setValidation(''); },
  });

  function submit() {
    if (!templateId) { setValidation('Select a template first.'); return; }
    try {
      const data = parseJsonObject(json, true);
      setValidation('');
      create.mutate({ id: Number(templateId), data });
    } catch (error) { setValidation(error instanceof Error ? error.message : 'The document data must be valid JSON.'); }
  }

  return <Stack gap="lg" maw={880}>
    <div><Text c="dimmed" size="sm">Create a PDF generation job</Text><Title order={1}>Generate document</Title></div>
    {templates.isPending ? <LoadingPanel label="Loading templates…" /> : templates.isError ? <ErrorPanel message={getErrorMessage(templates.error)} onRetry={() => void templates.refetch()} /> : templates.data.length === 0 ? <Alert icon={<IconInfoCircle size={18} />} title="A template is required">Create a template before submitting a document. <Anchor component={Link} to="/templates">Open templates</Anchor></Alert> : <Card withBorder radius="md" p="lg"><Stack>
      <Select label="Template" placeholder="Choose a template" data={templates.data.map((template) => ({ value: String(template.id), label: `${template.name} · ${template.type}` }))} value={templateId} onChange={(next: string | null) => setTemplateId(next)} searchable required />
      <JsonInput label="Document data" description="Enter a non-empty JSON object. The template placeholders use these property names." minRows={12} autosize formatOnBlur validationError="Enter valid JSON" value={json} onChange={setJson} placeholder={'{\n  "number": "INV-1002",\n  "customer": { "name": "Ada Lovelace" }\n}'} />
      {validation && <Text c="red" size="sm">{validation}</Text>}
      {create.isError && <Alert color="red" title="Could not queue document">{getErrorMessage(create.error)}</Alert>}
      <Group justify="end"><Button onClick={submit} loading={create.isPending}>Queue PDF generation</Button></Group>
    </Stack></Card>}
    {create.isSuccess && <Card withBorder radius="md" p="lg"><Group><IconCircleCheck color="var(--mantine-color-green-7)" /><div><Text fw={600}>Generation request accepted</Text><Text size="sm" c="dimmed">Document #{create.data.id} is now in the queue.</Text></div><StatusBadge status={create.data.status} /><Button component={Link} to={`/documents/${create.data.id}`} variant="light" ml="auto">View status</Button></Group></Card>}
  </Stack>;
}
