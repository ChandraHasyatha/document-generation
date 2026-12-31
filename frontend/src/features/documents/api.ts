import { apiClient } from '../../lib/apiClient';
import type { DocumentCreated, DocumentDetails, DocumentHistoryItem, DocumentStatus, PageResponse } from '../../types/api';

export interface DocumentFilters {
  page: number;
  size: number;
  status?: DocumentStatus;
  templateId?: number;
  startDate?: string;
  endDate?: string;
}

export const documentsApi = {
  async list(filters: DocumentFilters): Promise<PageResponse<DocumentHistoryItem>> {
    return (await apiClient.get<PageResponse<DocumentHistoryItem>>('/documents', { params: filters })).data;
  },
  async details(id: number): Promise<DocumentDetails> {
    return (await apiClient.get<DocumentDetails>(`/documents/${id}`)).data;
  },
  async create(templateId: number, data: Record<string, unknown>): Promise<DocumentCreated> {
    return (await apiClient.post<DocumentCreated>('/documents', { templateId, data })).data;
  },
  async download(id: number): Promise<Blob> {
    return (await apiClient.get<Blob>(`/documents/${id}/download`, { responseType: 'blob' })).data;
  },
};
