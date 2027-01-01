import { MantineProvider } from '@mantine/core';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { cleanup, fireEvent, render, screen, waitFor } from '@testing-library/react';
import { MemoryRouter, Route, Routes } from 'react-router-dom';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { AppLayout } from './AppLayout';
import { clearAccessToken, getAccessToken } from '../lib/apiClient';

const { login } = vi.hoisted(() => ({ login: vi.fn() }));
vi.mock('../features/auth/api', () => ({ authApi: { login } }));

describe('AppLayout JWT sign-in', () => {
  afterEach(() => {
    cleanup();
    clearAccessToken();
    sessionStorage.clear();
  });

  beforeEach(() => {
    vi.clearAllMocks();
    login.mockResolvedValue({ accessToken: 'signed.jwt.value', tokenType: 'Bearer', expiresInSeconds: 900, role: 'ADMIN' });
  });

  it('logs in through the real auth API client contract and keeps the token in memory', async () => {
    const queryClient = new QueryClient({ defaultOptions: { queries: { retry: false } } });
    render(
      <MemoryRouter initialEntries={['/']}>
        <MantineProvider>
          <QueryClientProvider client={queryClient}>
            <Routes><Route element={<AppLayout />}><Route path="/" element={<div>Protected screen</div>} /></Route></Routes>
          </QueryClientProvider>
        </MantineProvider>
      </MemoryRouter>,
    );

    fireEvent.change(screen.getByRole('textbox', { name: 'Username' }), { target: { value: 'capstone-user' } });
    fireEvent.change(screen.getByLabelText(/Password/), { target: { value: 'private-password' } });
    expect(screen.queryByText(/Sign in to access the document generation APIs/)).not.toBeInTheDocument();
    fireEvent.click(screen.getByRole('button', { name: 'Sign in' }));

    await waitFor(() => expect(login).toHaveBeenCalledWith('capstone-user', 'private-password'));
    await waitFor(() => expect(getAccessToken()).toBe('signed.jwt.value'));
    expect(await screen.findByText('Protected screen')).toBeInTheDocument();
    expect(screen.getByText('capstone-user')).toBeInTheDocument();
    expect(screen.getByLabelText('ADMIN role')).toHaveTextContent('ADMIN');
    expect(screen.getByRole('link', { name: 'Dashboard' })).toBeInTheDocument();
    expect(screen.getByRole('link', { name: 'Templates' })).toBeInTheDocument();
    expect(screen.getByRole('link', { name: 'Generate Document' })).toBeInTheDocument();
    expect(screen.getByRole('link', { name: 'Document History' })).toBeInTheDocument();
    expect(screen.getByRole('link', { name: 'Users' })).toBeInTheDocument();
    expect(screen.queryByText('Async generation')).not.toBeInTheDocument();
    expect(sessionStorage.length).toBe(0);

    fireEvent.click(screen.getByRole('button', { name: 'Sign out' }));
    expect(await screen.findByRole('button', { name: 'Sign in' })).toBeInTheDocument();
  });

  it('hides Users and redirects a viewer away from the admin page', async () => {
    login.mockResolvedValue({ accessToken: 'viewer.jwt.value', tokenType: 'Bearer', expiresInSeconds: 900, role: 'VIEWER' });
    const queryClient = new QueryClient({ defaultOptions: { queries: { retry: false } } });
    render(
      <MemoryRouter initialEntries={['/users']}>
        <MantineProvider>
          <QueryClientProvider client={queryClient}>
            <Routes><Route element={<AppLayout />}><Route path="/" element={<div>Viewer home</div>} /><Route path="/users" element={<div>Admin users screen</div>} /></Route></Routes>
          </QueryClientProvider>
        </MantineProvider>
      </MemoryRouter>,
    );

    fireEvent.change(screen.getByRole('textbox', { name: 'Username' }), { target: { value: 'viewer-account' } });
    fireEvent.change(screen.getByLabelText(/Password/), { target: { value: 'viewer-password-123' } });
    fireEvent.click(screen.getByRole('button', { name: 'Sign in' }));

    expect(await screen.findByText('Viewer home')).toBeInTheDocument();
    expect(screen.getByText('viewer-account')).toBeInTheDocument();
    expect(screen.getByLabelText('VIEWER role')).toHaveTextContent('VIEWER');
    expect(screen.queryByRole('link', { name: 'Users' })).not.toBeInTheDocument();
    expect(screen.queryByText('Admin users screen')).not.toBeInTheDocument();
  });
});
