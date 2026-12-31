import { MantineProvider } from '@mantine/core';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { fireEvent, render, screen, waitFor } from '@testing-library/react';
import { MemoryRouter } from 'react-router-dom';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { DocumentHistoryPage } from './DocumentHistoryPage';

const { listDocuments, listTemplates } = vi.hoisted(() => ({ listDocuments: vi.fn(), listTemplates: vi.fn() }));

vi.mock('../features/documents/api', () => ({ documentsApi: { list: listDocuments } }));
vi.mock('../features/templates/api', () => ({ templatesApi: { list: listTemplates } }));

const emptyPage = { content: [], currentPage: 0, pageSize: 10, totalElements: 0, totalPages: 0 };

describe('DocumentHistoryPage date filters', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    listDocuments.mockResolvedValue(emptyPage);
    listTemplates.mockResolvedValue([{ id: 5, name: 'Invoice', type: 'INVOICE', html: '', css: '', sampleData: '', createdAt: '', updatedAt: '' }]);
  });

  it('passes both date filters to the paginated document request', async () => {
    const { container } = render(<MantineProvider><QueryClientProvider client={new QueryClient({ defaultOptions: { queries: { retry: false, gcTime: 0 } } })}><MemoryRouter><DocumentHistoryPage /></MemoryRouter></QueryClientProvider></MantineProvider>);
    await waitFor(() => expect(listDocuments).toHaveBeenCalled());

    const dateInputs = container.querySelectorAll<HTMLInputElement>('input[type="date"]');
    fireEvent.change(dateInputs[0], { target: { value: '2026-01-01' } });
    fireEvent.change(dateInputs[1], { target: { value: '2026-01-31' } });

    await waitFor(() => expect(listDocuments).toHaveBeenLastCalledWith({
      page: 0,
      size: 10,
      startDate: '2026-01-01',
      endDate: '2026-01-31',
    }));
    expect(await screen.findByText('No documents found')).toBeInTheDocument();
  });

  it('shows an inline error and does not request an inverted date range', async () => {
    const { container } = render(<MantineProvider><QueryClientProvider client={new QueryClient({ defaultOptions: { queries: { retry: false, gcTime: 0 } } })}><MemoryRouter><DocumentHistoryPage /></MemoryRouter></QueryClientProvider></MantineProvider>);
    await waitFor(() => expect(listDocuments).toHaveBeenCalled());
    listDocuments.mockClear();

    const dateInputs = container.querySelectorAll<HTMLInputElement>('input[type="date"]');
    fireEvent.change(dateInputs[0], { target: { value: '2026-02-02' } });
    fireEvent.change(dateInputs[1], { target: { value: '2026-02-01' } });

    expect(await screen.findByRole('alert')).toHaveTextContent('From Date cannot be after To Date.');
    expect(listDocuments).not.toHaveBeenCalledWith(expect.objectContaining({
      startDate: '2026-02-02',
      endDate: '2026-02-01',
    }));
  });
});
