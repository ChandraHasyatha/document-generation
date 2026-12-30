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
    login.mockResolvedValue({ accessToken: 'signed.jwt.value', tokenType: 'Bearer', expiresInSeconds: 900 });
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
    fireEvent.click(screen.getByRole('button', { name: 'Sign in to Document Studio' }));

    await waitFor(() => expect(login).toHaveBeenCalledWith('capstone-user', 'private-password'));
    await waitFor(() => expect(getAccessToken()).toBe('signed.jwt.value'));
    expect(await screen.findByText('Protected screen')).toBeInTheDocument();
    expect(sessionStorage.length).toBe(0);
  });
});
