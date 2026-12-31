import { MantineProvider } from '@mantine/core';
import { act, cleanup, fireEvent, render, screen, waitFor } from '@testing-library/react';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { TemplateEditor } from './TemplatesPage';

const { list, create, update, remove, preview, previewDraft } = vi.hoisted(() => ({
  list: vi.fn(),
  create: vi.fn(),
  update: vi.fn(),
  remove: vi.fn(),
  preview: vi.fn(),
  previewDraft: vi.fn(),
}));

vi.mock('../features/templates/api', () => ({
  templatesApi: { list, create, update, remove, preview, previewDraft },
}));

function renderEditor(onSave = vi.fn()) {
  const initial = {
    name: '', type: 'INVOICE' as const,
    html: '<h1>Invoice {{number}}</h1>',
    css: 'body { font-family: sans-serif; }',
    sampleData: '{\n  "number": "INV-1001"\n}',
  };
  render(<MantineProvider><TemplateEditor initial={initial} busy={false} onSave={onSave} /></MantineProvider>);
  return onSave;
}

describe('TemplatesPage editor', () => {
  afterEach(() => {
    cleanup();
    vi.useRealTimers();
  });

  beforeEach(() => {
    vi.clearAllMocks();
    list.mockResolvedValue([]);
    create.mockResolvedValue({ id: 1 });
    update.mockResolvedValue({ id: 1 });
    remove.mockResolvedValue(undefined);
    preview.mockResolvedValue(new Blob(['%PDF saved preview']));
    previewDraft.mockResolvedValue(new Blob(['%PDF draft preview']));
  });

  it('renders HTML and CSS editors in the responsive two-column code grid', () => {
    renderEditor();
    const html = screen.getByRole('textbox', { name: /HTML template/ });
    const css = screen.getByLabelText('CSS');
    const grid = html.closest('.template-code-grid');

    expect(grid).not.toBeNull();
    expect(grid).toContainElement(css);
    expect(grid).toHaveClass('template-code-grid');
  });

  it('lets a new template start from an editable certificate preset', async () => {
    const initial = {
      name: '', type: 'INVOICE' as const, html: '<h1>Invoice {{number}}</h1>', css: '', sampleData: '{"number":"INV-1"}',
    };
    render(<MantineProvider><TemplateEditor initial={initial} busy={false} onSave={vi.fn()} showPresets /></MantineProvider>);
    fireEvent.click(screen.getByRole('textbox', { name: 'Starting preset' }));
    fireEvent.click(await screen.findByRole('option', { name: 'Certificate of achievement' }));

    expect((screen.getByRole('textbox', { name: /HTML template/ }) as HTMLTextAreaElement).value)
      .toContain('{{certificateTitle}}');
    expect((screen.getByRole('textbox', { name: 'Sample data (JSON object)' }) as HTMLTextAreaElement).value)
      .toContain('Jordan Rivera');
  });

  it('lets a new template start from the invoice preset with item and tax sample data', async () => {
    const initial = {
      name: '', type: 'INVOICE' as const, html: '<h1>Invoice {{number}}</h1>', css: '', sampleData: '{"number":"INV-1"}',
    };
    render(<MantineProvider><TemplateEditor initial={initial} busy={false} onSave={vi.fn()} showPresets /></MantineProvider>);
    fireEvent.click(screen.getByRole('textbox', { name: 'Starting preset' }));
    fireEvent.click(await screen.findByRole('option', { name: 'Professional invoice' }));

    expect((screen.getByRole('textbox', { name: /HTML template/ }) as HTMLTextAreaElement).value)
      .toContain('{{#items}}');
    const sample = JSON.parse((screen.getByRole('textbox', { name: 'Sample data (JSON object)' }) as HTMLTextAreaElement).value) as {
      items: unknown[]; taxRate: number;
    };
    expect(sample.items).toHaveLength(2);
    expect(sample.taxRate).toBe(8.5);
  });

  it('shows JSON syntax errors immediately and prevents saving invalid JSON', () => {
    const onSave = renderEditor();
    const sample = screen.getByRole('textbox', { name: 'Sample data (JSON object)' });
    fireEvent.change(sample, { target: { value: '{broken' } });

    expect(screen.getAllByText('The value must be valid JSON.').length).toBeGreaterThan(0);
    const saveButton = sample.closest('form')?.querySelector<HTMLButtonElement>('button[type="submit"]');
    if (!saveButton) throw new Error('Template save button was not rendered.');
    expect(saveButton).toBeDisabled();
    expect(onSave).not.toHaveBeenCalled();
    expect(previewDraft).not.toHaveBeenCalled();
  });

  it('formats valid JSON in the sample editor', () => {
    renderEditor();
    const sample = screen.getByRole('textbox', { name: 'Sample data (JSON object)' });
    fireEvent.change(sample, { target: { value: '{"number":"INV-88","customer":{"name":"Ada"}}' } });
    fireEvent.click(screen.getByRole('button', { name: 'Format JSON' }));

    expect(sample).toHaveValue(JSON.stringify({ number: 'INV-88', customer: { name: 'Ada' } }, null, 2));
  });

  it('debounces draft preview and displays the PDF generated from unsaved editor values', async () => {
    let resolvePreview: ((blob: Blob) => void) | undefined;
    previewDraft.mockImplementation(() => new Promise<Blob>((resolve) => { resolvePreview = resolve; }));
    renderEditor();
    const html = screen.getByRole('textbox', { name: /HTML template/ });
    const css = screen.getByLabelText('CSS');
    const sample = screen.getByRole('textbox', { name: 'Sample data (JSON object)' });
    fireEvent.change(html, { target: { value: '<h1>Unsaved {{number}}</h1>' } });
    fireEvent.change(css, { target: { value: 'h1 { color: navy; }' } });
    fireEvent.change(sample, { target: { value: '{"number":"DRAFT-9"}' } });
    expect(previewDraft).not.toHaveBeenCalled();

    await new Promise((resolve) => window.setTimeout(resolve, 700));
    expect(previewDraft).toHaveBeenCalledTimes(1);
    expect(previewDraft).toHaveBeenCalledWith({
      html: '<h1>Unsaved {{number}}</h1>',
      css: 'h1 { color: navy; }',
      data: { number: 'DRAFT-9' },
    }, expect.any(AbortSignal));
    await waitFor(() => expect(screen.getByRole('status')).toHaveTextContent('Generating draft preview'));

    await act(async () => {
      resolvePreview?.(new Blob(['%PDF unsaved']));
      await Promise.resolve();
    });
    expect(screen.getByTitle('Live draft PDF preview')).toHaveAttribute('src', expect.stringMatching(/^blob:test-/));
    expect(screen.getByRole('status')).toHaveTextContent('Preview is up to date.');
  }, 15000);

  it('shows backend XHTML and placeholder validation errors', async () => {
    previewDraft.mockRejectedValue(new Error('Template is missing customer.name at line 2, column 4.'));
    renderEditor();

    expect(await screen.findByText(/missing customer.name at line 2, column 4/, {}, { timeout: 2000 }))
      .toBeInTheDocument();
    expect(screen.queryByTitle('Live draft PDF preview')).not.toBeInTheDocument();
  });
});
