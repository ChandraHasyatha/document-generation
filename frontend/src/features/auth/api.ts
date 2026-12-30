import { apiClient } from '../../lib/apiClient';
import type { LoginResponse } from '../../lib/apiClient';

export const authApi = {
  async login(username: string, password: string): Promise<LoginResponse> {
    return (await apiClient.post<LoginResponse>('/auth/login', { username, password })).data;
  },
};
