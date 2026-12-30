import { useEffect, useState } from 'react';
import type { ChangeEvent, FormEvent } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { ActionIcon, Button, Card, Group, Modal, Select, SimpleGrid, Stack, Table, Text, Textarea, TextInput, Title, Tooltip } from '@mantine/core';
import { notifications } from '@mantine/notifications';
import { IconEye, IconPencil, IconPlus, IconTrash } from '@tabler/icons-react';
import { templatesApi } from '../features/templates/api';
import type { Template, TemplateInput, TemplateType } from '../types/api';
import { getErrorMessage } from '../lib/errors';
import { parseJsonObject } from '../lib/json';
import { EmptyPanel, ErrorPanel, LoadingPanel } from '../components/StatePanel';

const blankTemplate: TemplateInput = { name: '', type: 'INVOICE', html: '<h1>Invoice {{number}}</h1>', css: 'body { font-family: sans-serif; }', sampleData: '{\n  "number": "INV-1001"\n}' };

export function TemplatesPage() {
  const client = useQueryClient();
  const templates = useQuery({ queryKey: ['templates'], queryFn: templatesApi.list });
  const [editing, setEditing] = useState<Template | null>(null);
  const [formOpen, setFormOpen] = useState(false);
  const [preview, setPreview] = useState<Template | null>(null);
  const create = useMutation({ mutationFn: templatesApi.create, onSuccess: () => { notifications.show({ color: 'green', message: 'Template created.' }); void client.invalidateQueries({ queryKey: ['templates'] }); setFormOpen(false); } });
  const update = useMutation({ mutationFn: ({ id, input }: { id: number; input: TemplateInput }) => templatesApi.update(id, input), onSuccess: () => { notifications.show({ color: 'green', message: 'Template updated.' }); void client.invalidateQueries({ queryKey: ['templates'] }); setFormOpen(false); setEditing(null); } });
  const remove = useMutation({ mutationFn: templatesApi.remove, onSuccess: () => { notifications.show({ color: 'green', message: 'Template deleted.' }); void client.invalidateQueries({ queryKey: ['templates'] }); } });

  function save(input: TemplateInput) {
    if (editing) update.mutate({ id: editing.id, input });
    else create.mutate(input);
  }

  return <Stack gap="lg">
    <Group justify="space-between" align="end"><div><Text c="dimmed" size="sm">Reusable layouts</Text><Title order={1}>Templates</Title></div><Button leftSection={<IconPlus size={16} />} onClick={() => { setEditing(null); setFormOpen(true); }}>New template</Button></Group>
    {templates.isPending ? <LoadingPanel label="Loading templates…" /> : templates.isError ? <ErrorPanel message={getErrorMessage(templates.error)} onRetry={() => void templates.refetch()} /> : templates.data.length === 0 ? <EmptyPanel title="No templates yet" detail="Create your first HTML template to start generating documents." action={<Button onClick={() => setFormOpen(true)}>Create template</Button>} /> : <Card withBorder radius="md" p={0}><Table.ScrollContainer minWidth={700}><Table verticalSpacing="md" highlightOnHover><Table.Thead><Table.Tr><Table.Th>Name</Table.Th><Table.Th>Type</Table.Th><Table.Th>Updated</Table.Th><Table.Th ta="right">Actions</Table.Th></Table.Tr></Table.Thead><Table.Tbody>{templates.data.map((template) => <Table.Tr key={template.id}><Table.Td><Text fw={600}>{template.name}</Text><Text size="xs" c="dimmed">ID {template.id}</Text></Table.Td><Table.Td>{template.type}</Table.Td><Table.Td>{new Date(template.updatedAt).toLocaleDateString()}</Table.Td><Table.Td><Group justify="end" gap="xs"><Tooltip label="Preview PDF"><ActionIcon variant="subtle" aria-label={`Preview ${template.name}`} onClick={() => setPreview(template)}><IconEye size={17} /></ActionIcon></Tooltip><Tooltip label="Edit"><ActionIcon variant="subtle" aria-label={`Edit ${template.name}`} onClick={() => { setEditing(template); setFormOpen(true); }}><IconPencil size={17} /></ActionIcon></Tooltip><Tooltip label="Delete"><ActionIcon variant="subtle" color="red" aria-label={`Delete ${template.name}`} loading={remove.isPending} onClick={() => { if (window.confirm(`Delete template “${template.name}”?`)) remove.mutate(template.id); }}><IconTrash size={17} /></ActionIcon></Tooltip></Group></Table.Td></Table.Tr>)}</Table.Tbody></Table></Table.ScrollContainer></Card>}
    {(create.isError || update.isError || remove.isError) && <Text c="red">{getErrorMessage(create.error ?? update.error ?? remove.error)}</Text>}
    <Modal opened={formOpen} onClose={() => { setFormOpen(false); setEditing(null); }} title={editing ? 'Edit template' : 'Create template'} size="xl" centered>
      <TemplateEditor initial={editing ? { name: editing.name, type: editing.type, html: editing.html, css: editing.css, sampleData: editing.sampleData } : blankTemplate} busy={create.isPending || update.isPending} onSave={save} />
    </Modal>
    <TemplatePreview template={preview} onClose={() => setPreview(null)} />
  </Stack>;
}

function TemplateEditor({ initial, busy, onSave }: { initial: TemplateInput; busy: boolean; onSave: (value: TemplateInput) => void }) {
  const [value, setValue] = useState(initial);
  const [error, setError] = useState('');
  useEffect(() => { setValue(initial); setError(''); }, [initial]);
  const set = (key: keyof TemplateInput, next: string) => setValue((current) => ({ ...current, [key]: next }));

  function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    try {
      parseJsonObject(value.sampleData);
      setError('');
      onSave(value);
    } catch (caught) { setError(caught instanceof Error ? caught.message : 'Sample data is not valid JSON.'); }
  }

  return <form onSubmit={submit}><Stack>
    <SimpleGrid cols={{ base: 1, sm: 2 }}><TextInput label="Template name" value={value.name} onChange={(event: ChangeEvent<HTMLInputElement>) => set('name', event.currentTarget.value)} required maxLength={255} /><Select label="Type" data={[{ value: 'INVOICE', label: 'Invoice' }, { value: 'CERTIFICATE', label: 'Certificate' }]} value={value.type} onChange={(next: string | null) => { if (next) setValue((current) => ({ ...current, type: next as TemplateType })); }} /></SimpleGrid>
    <Textarea label="HTML template" description="Use Mustache placeholders such as {{number}}." minRows={8} autosize value={value.html} onChange={(event: ChangeEvent<HTMLTextAreaElement>) => set('html', event.currentTarget.value)} required />
    <Textarea label="CSS" minRows={3} autosize value={value.css} onChange={(event: ChangeEvent<HTMLTextAreaElement>) => set('css', event.currentTarget.value)} />
    <Textarea label="Sample data (JSON object)" minRows={5} autosize value={value.sampleData} onChange={(event: ChangeEvent<HTMLTextAreaElement>) => set('sampleData', event.currentTarget.value)} required />
    {error && <Text c="red" size="sm">{error}</Text>}
    <Group justify="end"><Button type="submit" loading={busy}>{initial.name ? 'Save changes' : 'Create template'}</Button></Group>
  </Stack></form>;
}

function TemplatePreview({ template, onClose }: { template: Template | null; onClose: () => void }) {
  const [json, setJson] = useState('');
  const [pdfUrl, setPdfUrl] = useState('');
  const [error, setError] = useState('');
  const preview = useMutation({ mutationFn: async () => {
    if (!template) throw new Error('Choose a template.');
    const data = parseJsonObject(json);
    return templatesApi.preview(template.id, data);
  }, onSuccess: (blob) => { if (pdfUrl) URL.revokeObjectURL(pdfUrl); setPdfUrl(URL.createObjectURL(blob)); setError(''); }, onError: (cause) => setError(getErrorMessage(cause, 'Check the JSON data and try again.')) });
  useEffect(() => { if (template) { setJson(template.sampleData); setPdfUrl(''); setError(''); preview.reset(); } }, [template]);
  useEffect(() => () => { if (pdfUrl) URL.revokeObjectURL(pdfUrl); }, [pdfUrl]);

  return <Modal opened={Boolean(template)} onClose={onClose} title={`Preview ${template?.name ?? 'template'}`} size="xl" centered>
    <Stack><Textarea label="Preview data (JSON)" value={json} onChange={(event: ChangeEvent<HTMLTextAreaElement>) => setJson(event.currentTarget.value)} minRows={5} autosize /><Group><Button loading={preview.isPending} onClick={() => preview.mutate()}>Generate preview PDF</Button>{error && <Text c="red" size="sm">{error}</Text>}</Group>{pdfUrl && <iframe className="pdf-preview" title="Template PDF preview" src={pdfUrl} />}</Stack>
  </Modal>;
}
