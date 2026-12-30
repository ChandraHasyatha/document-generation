import { AxiosError, AxiosHeaders } from 'axios';
import type { AxiosAdapter, AxiosResponse } from 'axios';
import { afterEach, describe, expect, it, vi } from 'vitest';
import { apiClient, AUTH_REQUIRED_EVENT, clearAccessToken, getAccessToken, setAccessToken } from './apiClient';

function okAdapter(onRequest: (authorization: string | undefined) => void): AxiosAdapter {
  return async (config) => {
    const authorization = config.headers.get('Authorization');
    onRequest(typeof authorization === 'string' ? authorization : undefined);
    return { data: {}, status: 200, statusText: 'OK', headers: new AxiosHeaders(), config };
  };
}

describe('apiClient JWT handling', () => {
  afterEach(() => {
    clearAccessToken();
    vi.restoreAllMocks();
  });

  it('sends the in-memory JWT as a bearer token to protected API requests', async () => {
    setAccessToken('signed.jwt.value', 900);
    const received = vi.fn();

    await apiClient.get('/documents', { adapter: okAdapter(received) });

    expect(received).toHaveBeenCalledWith('Bearer signed.jwt.value');
  });

  it('does not send an expired token and asks the app to sign in again', async () => {
    setAccessToken('expired.jwt.value', -1);
    const onAuthRequired = vi.fn();
    const received = vi.fn();
    window.addEventListener(AUTH_REQUIRED_EVENT, onAuthRequired);

    await apiClient.get('/documents', { adapter: okAdapter(received) });

    expect(received).toHaveBeenCalledWith(undefined);
    expect(getAccessToken()).toBeNull();
    expect(onAuthRequired).toHaveBeenCalledOnce();
    window.removeEventListener(AUTH_REQUIRED_EVENT, onAuthRequired);
  });

  it('clears the token and prompts sign-in when a protected request returns 401', async () => {
    setAccessToken('rejected.jwt.value', 900);
    const onAuthRequired = vi.fn();
    window.addEventListener(AUTH_REQUIRED_EVENT, onAuthRequired);
    const unauthorizedAdapter: AxiosAdapter = async (config) => {
      const response: AxiosResponse = {
        data: { status: 401 }, status: 401, statusText: 'Unauthorized', headers: new AxiosHeaders(), config,
      };
      throw new AxiosError('Unauthorized', 'ERR_BAD_REQUEST', config, undefined, response);
    };

    await expect(apiClient.get('/documents', { adapter: unauthorizedAdapter })).rejects.toBeInstanceOf(AxiosError);

    expect(getAccessToken()).toBeNull();
    expect(onAuthRequired).toHaveBeenCalledOnce();
    window.removeEventListener(AUTH_REQUIRED_EVENT, onAuthRequired);
  });
});
