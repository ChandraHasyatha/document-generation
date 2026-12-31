import axios from 'axios';
import { useEffect, useRef, useState } from 'react';
import type { ChangeEvent, FormEvent } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { ActionIcon, Alert, Button, Card, Group, Modal, Select, SimpleGrid, Stack, Table, Text, Textarea, TextInput, Title, Tooltip } from '@mantine/core';
import { notifications } from '@mantine/notifications';
import { IconEye, IconPencil, IconPlus, IconTrash } from '@tabler/icons-react';
import { templatesApi } from '../features/templates/api';
import { templatePresets, type TemplatePresetName } from '../features/templates/presets';
import type { Template, TemplateInput, TemplateType } from '../types/api';
import { getErrorMessage } from '../lib/errors';
import { formatJsonObject, parseJsonObject } from '../lib/json';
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
      <TemplateEditor initial={editing ? { name: editing.name, type: editing.type, html: editing.html, css: editing.css, sampleData: editing.sampleData } : blankTemplate} busy={create.isPending || update.isPending} onSave={save} showPresets={!editing} />
    </Modal>
    <TemplatePreview template={preview} onClose={() => setPreview(null)} />
  </Stack>;
}

export function TemplateEditor({ initial, busy, onSave, showPresets = false }: { initial: TemplateInput; busy: boolean; onSave: (value: TemplateInput) => void; showPresets?: boolean }) {
  const [value, setValue] = useState(initial);
  const [selectedPreset, setSelectedPreset] = useState<string | null>(null);
  const [draftError, setDraftError] = useState('');
  const [draftStatus, setDraftStatus] = useState<'waiting' | 'loading' | 'success' | 'error'>('waiting');
  const [pdfUrl, setPdfUrl] = useState('');
  const currentPdfUrl = useRef<string | null>(null);
  const [jsonError, setJsonError] = useState('');
  useEffect(() => {
    setValue(initial);
    setSelectedPreset(null);
    setJsonError(jsonValidationMessage(initial.sampleData));
  }, [initial.name, initial.type, initial.html, initial.css, initial.sampleData]);
  const set = (key: keyof TemplateInput, next: string) => setValue((current) => ({ ...current, [key]: next }));

  function clearPdf() {
    if (currentPdfUrl.current) URL.revokeObjectURL(currentPdfUrl.current);
    currentPdfUrl.current = null;
    setPdfUrl('');
  }

  useEffect(() => () => {
    if (currentPdfUrl.current) URL.revokeObjectURL(currentPdfUrl.current);
  }, []);

  useEffect(() => {
    let cancelled = false;
    const controller = new AbortController();
    clearPdf();
    setDraftError('');
    setDraftStatus('waiting');

    let data: Record<string, unknown>;
    try {
      data = parseJsonObject(value.sampleData);
      setJsonError('');
    } catch (caught) {
      const message = caught instanceof Error ? caught.message : 'The sample data must be a JSON object.';
      setJsonError(message);
      setDraftError(message);
      setDraftStatus('error');
      return () => { cancelled = true; controller.abort(); };
    }

    if (!value.html.trim()) {
      const message = 'HTML template is required for preview.';
      setDraftError(message);
      setDraftStatus('error');
      return () => { cancelled = true; controller.abort(); };
    }

    const timer = window.setTimeout(() => {
      setDraftStatus('loading');
      void templatesApi.previewDraft({ html: value.html, css: value.css, data }, controller.signal)
        .then((blob) => {
          if (cancelled) return;
          const url = URL.createObjectURL(blob);
          currentPdfUrl.current = url;
          setPdfUrl(url);
          setDraftError('');
          setDraftStatus('success');
        })
        .catch(async (cause: unknown) => {
          if (cancelled || controller.signal.aborted) return;
          const message = await getDraftPreviewErrorMessage(cause);
          if (cancelled) return;
          setDraftError(message);
          setDraftStatus('error');
        });
    }, 600);

    return () => {
      cancelled = true;
      window.clearTimeout(timer);
      controller.abort();
    };
  }, [value.html, value.css, value.sampleData]);

  function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    try {
      parseJsonObject(value.sampleData);
      setJsonError('');
      onSave(value);
    } catch (caught) { setJsonError(caught instanceof Error ? caught.message : 'Sample data is not valid JSON.'); }
  }

  function applyPreset(name: string | null) {
    setSelectedPreset(name);
    if (name === 'INVOICE' || name === 'CERTIFICATE') {
      const preset = templatePresets[name as TemplatePresetName];
      setValue(preset);
      setJsonError('');
    }
  }

  return <form onSubmit={submit}><Stack>
    {showPresets && <Select label="Starting preset" description="Choose a ready-to-edit invoice or certificate design." placeholder="Choose a preset" data={[{ value: 'INVOICE', label: 'Professional invoice' }, { value: 'CERTIFICATE', label: 'Certificate of achievement' }]} value={selectedPreset} onChange={applyPreset} />}
    <SimpleGrid cols={{ base: 1, sm: 2 }}><TextInput label="Template name" value={value.name} onChange={(event: ChangeEvent<HTMLInputElement>) => set('name', event.currentTarget.value)} required maxLength={255} /><Select label="Type" data={[{ value: 'INVOICE', label: 'Invoice' }, { value: 'CERTIFICATE', label: 'Certificate' }]} value={value.type} onChange={(next: string | null) => { if (next) setValue((current) => ({ ...current, type: next as TemplateType })); }} /></SimpleGrid>
    <SimpleGrid cols={{ base: 1, sm: 2 }} className="template-code-grid">
      <Textarea label="HTML template" description="Use well-formed XHTML and Mustache placeholders such as {{number}}." minRows={12} autosize value={value.html} onChange={(event: ChangeEvent<HTMLTextAreaElement>) => set('html', event.currentTarget.value)} required className="template-code-editor" />
      <Textarea label="CSS" description="Styles applied to the generated PDF." minRows={12} autosize value={value.css} onChange={(event: ChangeEvent<HTMLTextAreaElement>) => set('css', event.currentTarget.value)} className="template-code-editor" />
    </SimpleGrid>
    <SimpleGrid cols={{ base: 1, sm: 2 }} className="template-preview-grid">
      <Stack gap="xs">
        <Group justify="space-between" align="end"><Text fw={600}>Sample data</Text><Button variant="light" size="xs" onClick={() => {
          try { set('sampleData', formatJsonObject(value.sampleData)); setJsonError(''); }
          catch (caught) { setJsonError(caught instanceof Error ? caught.message : 'The value must be valid JSON.'); }
        }} disabled={Boolean(jsonError)}>Format JSON</Button></Group>
        <Textarea aria-label="Sample data (JSON object)" description="Use an object; syntax is checked as you type." minRows={12} autosize value={value.sampleData} onChange={(event: ChangeEvent<HTMLTextAreaElement>) => {
          const next = event.currentTarget.value;
          set('sampleData', next);
          setJsonError(jsonValidationMessage(next));
        }} required error={jsonError || undefined} aria-invalid={Boolean(jsonError)} />
      </Stack>
      <Stack gap="xs">
        <Text fw={600}>Live PDF preview</Text>
        <Text size="sm" c={draftStatus === 'error' ? 'red' : 'dimmed'} role="status">
          {draftStatus === 'waiting' && 'Preview updates after you pause editing.'}
          {draftStatus === 'loading' && 'Generating draft preview…'}
          {draftStatus === 'success' && 'Preview is up to date.'}
          {draftStatus === 'error' && draftError}
        </Text>
        {draftStatus === 'loading' && <Alert color="blue" title="Rendering">Building a PDF from the current unsaved draft.</Alert>}
        {pdfUrl && <iframe className="pdf-preview draft-pdf-preview" title="Live draft PDF preview" src={pdfUrl} />}
      </Stack>
    </SimpleGrid>
    <Group justify="end"><Button type="submit" loading={busy} disabled={Boolean(jsonError) || !value.name.trim() || !value.html.trim()}>{initial.name ? 'Save changes' : 'Create template'}</Button></Group>
  </Stack></form>;
}

function jsonValidationMessage(value: string): string {
  try { parseJsonObject(value); return ''; }
  catch (caught) { return caught instanceof Error ? caught.message : 'The value must be valid JSON.'; }
}

async function getDraftPreviewErrorMessage(error: unknown): Promise<string> {
  if (axios.isAxiosError(error) && error.response?.data instanceof Blob) {
    try {
      const body = JSON.parse(await error.response.data.text()) as { message?: string; fieldErrors?: Record<string, string> };
      const details = Object.values(body.fieldErrors ?? {}).join(' ');
      return details ? `${body.message ?? 'Template validation failed.'} ${details}` : body.message ?? 'Template validation failed.';
    } catch { return getErrorMessage(error, 'Draft PDF preview failed.'); }
  }
  return getErrorMessage(error, 'Draft PDF preview failed.');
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
