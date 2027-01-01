import axios from 'axios';

const authRequiredEvent = 'document-studio:auth-required';
let accessToken: string | null = null;
let accessTokenExpiresAt = 0;

export interface LoginResponse {
  accessToken: string;
  tokenType: 'Bearer';
  expiresInSeconds: number;
  role: 'ADMIN' | 'VIEWER';
}

export function getAccessToken(): string | null {
  if (accessToken && Date.now() >= accessTokenExpiresAt) {
    clearAccessToken();
    if (typeof window !== 'undefined') window.dispatchEvent(new Event(authRequiredEvent));
  }
  return accessToken;
}

export function setAccessToken(token: string, expiresInSeconds: number): void {
  accessToken = token;
  accessTokenExpiresAt = Date.now() + expiresInSeconds * 1000;
}

export function clearAccessToken(): void {
  accessToken = null;
  accessTokenExpiresAt = 0;
}

export const AUTH_REQUIRED_EVENT = authRequiredEvent;

export const apiClient = axios.create({
  baseURL: import.meta.env.VITE_API_BASE_URL || '/api',
  timeout: 20_000,
});

apiClient.interceptors.request.use((config) => {
  const token = getAccessToken();
  if (token) config.headers.set('Authorization', `Bearer ${token}`);
  else config.headers.delete('Authorization');
  return config;
});

apiClient.interceptors.response.use(undefined, (error: unknown) => {
  if (axios.isAxiosError(error) && error.response?.status === 401 && !error.config?.url?.endsWith('/auth/login')) {
    clearAccessToken();
    if (typeof window !== 'undefined') window.dispatchEvent(new Event(authRequiredEvent));
  }
  return Promise.reject(error);
});
