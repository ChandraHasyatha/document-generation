export type TemplateType = 'INVOICE' | 'CERTIFICATE';
export type DocumentStatus = 'QUEUED' | 'RENDERING' | 'READY' | 'FAILED';

export interface Template {
  id: number;
  name: string;
  type: TemplateType;
  html: string;
  css: string;
  sampleData: string;
  createdAt: string;
  updatedAt: string;
}

export interface TemplateInput {
  name: string;
  type: TemplateType;
  html: string;
  css: string;
  sampleData: string;
}

export interface DocumentHistoryItem {
  id: number;
  templateId: number;
  status: DocumentStatus;
  fileKey: string | null;
  sizeBytes: number | null;
  pages: number | null;
  lastError: string | null;
  createdAt: string;
  finishedAt: string | null;
}

export interface DocumentDetails {
  id: number;
  templateId: number;
  status: DocumentStatus;
  createdAt: string;
  finishedAt: string | null;
  sizeBytes: number | null;
  pages: number | null;
  lastError?: string;
}

export interface PageResponse<T> {
  content: T[];
  currentPage: number;
  pageSize: number;
  totalElements: number;
  totalPages: number;
}

export interface DocumentCreated {
  id: number;
  status: DocumentStatus;
}

export interface ApiErrorBody {
  status?: number;
  message?: string;
  fieldErrors?: Record<string, string>;
}
