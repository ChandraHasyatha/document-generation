import { MantineProvider } from '@mantine/core';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { cleanup, fireEvent, render, screen, waitFor } from '@testing-library/react';
import { MemoryRouter } from 'react-router-dom';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { GenerateDocumentPage } from './GenerateDocumentPage';

const { listTemplates, createDocument } = vi.hoisted(() => ({
  listTemplates: vi.fn(),
  createDocument: vi.fn(),
}));

vi.mock('../features/templates/api', () => ({ templatesApi: { list: listTemplates } }));
vi.mock('../features/documents/api', () => ({ documentsApi: { create: createDocument } }));

function renderPage() {
  const queryClient = new QueryClient({ defaultOptions: { queries: { retry: false } } });
  return render(<MemoryRouter><MantineProvider><QueryClientProvider client={queryClient}><GenerateDocumentPage /></QueryClientProvider></MantineProvider></MemoryRouter>);
}

describe('GenerateDocumentPage', () => {
  afterEach(cleanup);

  beforeEach(() => {
    vi.clearAllMocks();
    listTemplates.mockResolvedValue([{ id: 7, name: 'Invoice', type: 'INVOICE' }]);
    createDocument.mockResolvedValue({ id: 82, status: 'QUEUED' });
  });

  it('submits selected template and validated JSON and displays the queued result', async () => {
    renderPage();
    const templateSelect = await screen.findByRole('textbox', { name: 'Template' });
    fireEvent.click(templateSelect);
    fireEvent.keyDown(templateSelect, { key: 'ArrowDown', code: 'ArrowDown' });
    fireEvent.keyDown(templateSelect, { key: 'Enter', code: 'Enter' });
    fireEvent.change(screen.getByRole('textbox', { name: 'Document data' }), { target: { value: '{"number":"INV-82"}' } });
    fireEvent.click(screen.getByRole('button', { name: 'Queue PDF generation' }));

    await waitFor(() => expect(createDocument).toHaveBeenCalledWith(7, { number: 'INV-82' }));
    expect(await screen.findByText(/Document #82 is now in the queue/)).toBeInTheDocument();
  });

  it('does not submit invalid JSON', async () => {
    renderPage();
    const templateSelect = await screen.findByRole('textbox', { name: 'Template' });
    fireEvent.click(templateSelect);
    fireEvent.keyDown(templateSelect, { key: 'ArrowDown', code: 'ArrowDown' });
    fireEvent.keyDown(templateSelect, { key: 'Enter', code: 'Enter' });
    fireEvent.change(await screen.findByRole('textbox', { name: 'Document data' }), { target: { value: '{invalid' } });
    fireEvent.click(screen.getByRole('button', { name: 'Queue PDF generation' }));
    expect(await screen.findByText('The value must be valid JSON.')).toBeInTheDocument();
    expect(createDocument).not.toHaveBeenCalled();
  });
});
