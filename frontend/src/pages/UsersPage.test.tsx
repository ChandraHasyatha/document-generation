import { MantineProvider } from '@mantine/core';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { cleanup, fireEvent, render, screen, waitFor } from '@testing-library/react';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { UsersPage } from './UsersPage';

const { list, create, remove } = vi.hoisted(() => ({ list: vi.fn(), create: vi.fn(), remove: vi.fn() }));
vi.mock('../features/users/api', () => ({ usersApi: { list, create, remove } }));

function renderPage() {
  const queryClient = new QueryClient({ defaultOptions: { queries: { retry: false } } });
  return render(<MantineProvider><QueryClientProvider client={queryClient}><UsersPage /></QueryClientProvider></MantineProvider>);
}

describe('UsersPage', () => {
  beforeEach(() => {
    vi.restoreAllMocks();
    vi.clearAllMocks();
    list.mockResolvedValue([{ id: 1, username: 'admin-one', role: 'ADMIN', createdAt: '2026-01-01T00:00:00' }]);
    create.mockResolvedValue({ id: 2, username: 'viewer-one', role: 'VIEWER', createdAt: '2026-01-02T00:00:00' });
    remove.mockResolvedValue(undefined);
  });

  afterEach(cleanup);

  it('lists user accounts without exposing password hashes', async () => {
    renderPage();
    expect(await screen.findByText('admin-one')).toBeInTheDocument();
    expect(screen.getAllByText('ADMIN').length).toBeGreaterThan(0);
    expect(screen.queryByText(/passwordHash/i)).not.toBeInTheDocument();
  });

  it('creates an account with the selected role and password', async () => {
    renderPage();
    await screen.findByText('admin-one');
    fireEvent.change(screen.getByRole('textbox', { name: 'Username' }), { target: { value: 'viewer-one' } });
    fireEvent.change(screen.getByLabelText(/Password/), { target: { value: 'secure-viewer-pass-1' } });
    fireEvent.click(screen.getByRole('button', { name: 'Create user' }));
    await waitFor(() => expect(create).toHaveBeenCalledOnce());
    expect(create.mock.calls[0]?.[0]).toEqual({ username: 'viewer-one', password: 'secure-viewer-pass-1', role: 'VIEWER' });
  });

  it('sends a confirmed deletion for the selected account', async () => {
    vi.spyOn(window, 'confirm').mockReturnValue(true);
    renderPage();
    await screen.findByText('admin-one');
    fireEvent.click(screen.getByRole('button', { name: 'Delete' }));
    await waitFor(() => expect(remove).toHaveBeenCalledOnce());
    expect(remove.mock.calls[0]?.[0]).toBe(1);
  });
});
