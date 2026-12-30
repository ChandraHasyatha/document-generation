import { Badge } from '@mantine/core';
import type { DocumentStatus } from '../types/api';

const colors: Record<DocumentStatus, string> = {
  QUEUED: 'blue',
  RENDERING: 'grape',
  READY: 'green',
  FAILED: 'red',
};

export function StatusBadge({ status }: { status: DocumentStatus }) {
  return <Badge color={colors[status]} variant="light">{status}</Badge>;
}
