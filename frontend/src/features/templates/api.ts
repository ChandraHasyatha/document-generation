import { apiClient } from '../../lib/apiClient';
import type { Template, TemplateInput } from '../../types/api';

export const templatesApi = {
  async list(): Promise<Template[]> {
    return (await apiClient.get<Template[]>('/templates')).data;
  },
  async get(id: number): Promise<Template> {
    return (await apiClient.get<Template>(`/templates/${id}`)).data;
  },
  async create(input: TemplateInput): Promise<Template> {
    return (await apiClient.post<Template>('/templates', input)).data;
  },
  async update(id: number, input: TemplateInput): Promise<Template> {
    return (await apiClient.put<Template>(`/templates/${id}`, input)).data;
  },
  async remove(id: number): Promise<void> {
    await apiClient.delete(`/templates/${id}`);
  },
  async preview(id: number, data: unknown): Promise<Blob> {
    return (await apiClient.post<Blob>(`/templates/${id}/pdf`, data, { responseType: 'blob' })).data;
  },
};
