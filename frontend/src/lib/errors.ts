import axios from 'axios';
import type { ApiErrorBody } from '../types/api';

export function getErrorMessage(error: unknown, fallback = 'Something went wrong. Please try again.'): string {
  if (!axios.isAxiosError<ApiErrorBody>(error)) {
    return error instanceof Error ? error.message : fallback;
  }
  const status = error.response?.status;
  if (status === 401) return 'Sign-in failed or your access token expired. Sign in again.';
  if (status === 403) return 'You do not have permission to access this resource.';
  if (status === 409) return error.response?.data?.message || 'This action conflicts with the document state.';
  if (status === 404) return error.response?.data?.message || 'The requested item could not be found.';
  return error.response?.data?.message || error.message || fallback;
}
