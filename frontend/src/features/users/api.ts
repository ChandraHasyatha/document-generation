import { apiClient } from '../../lib/apiClient';

export type UserRole = 'ADMIN' | 'VIEWER';

export interface ManagedUser {
  id: number;
  username: string;
  role: UserRole;
  createdAt: string;
}

export interface CreateUserInput {
  username: string;
  password: string;
  role: UserRole;
}

export const usersApi = {
  async list(): Promise<ManagedUser[]> {
    return (await apiClient.get<ManagedUser[]>('/admin/users')).data;
  },
  async create(input: CreateUserInput): Promise<ManagedUser> {
    return (await apiClient.post<ManagedUser>('/admin/users', input)).data;
  },
  async remove(id: number): Promise<void> {
    await apiClient.delete(`/admin/users/${id}`);
  },
};
