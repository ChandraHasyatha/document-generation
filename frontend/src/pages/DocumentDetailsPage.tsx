import { useMutation, useQuery } from '@tanstack/react-query';
import type { ReactNode } from 'react';
import { Alert, Anchor, Button, Card, Divider, Group, SimpleGrid, Stack, Text, Title } from '@mantine/core';
import { IconArrowLeft, IconDownload } from '@tabler/icons-react';
import { Link, useParams } from 'react-router-dom';
import { notifications } from '@mantine/notifications';
import { documentsApi } from '../features/documents/api';
import { saveBlob } from '../lib/download';
import { getErrorMessage } from '../lib/errors';
import { ErrorPanel, LoadingPanel } from '../components/StatePanel';
import { StatusBadge } from '../components/StatusBadge';

export function DocumentDetailsPage() {
  const { id: rawId } = useParams();
  const id = Number(rawId);
  const validId = Number.isSafeInteger(id) && id > 0;
  const details = useQuery({
    queryKey: ['document', id],
    queryFn: () => documentsApi.details(id),
    enabled: validId,
    retry: false,
    refetchInterval: (query) => query.state.data?.status === 'READY' || query.state.data?.status === 'FAILED' ? false : 3_000,
  });
  const download = useMutation({ mutationFn: () => documentsApi.download(id), onSuccess: (blob) => { saveBlob(blob, `document-${id}.pdf`); notifications.show({ color: 'green', message: 'PDF download started.' }); } });

  if (!validId) return <ErrorPanel message="Document ID must be a positive number." />;
  if (details.isPending) return <LoadingPanel label="Loading document…" />;
  if (details.isError) return <Stack><Anchor component={Link} to="/documents"><IconArrowLeft size={15} /> Back to history</Anchor><ErrorPanel message={getErrorMessage(details.error)} onRetry={() => void details.refetch()} /></Stack>;
  const document = details.data;

  return <Stack gap="lg" maw={900}>
    <Anchor component={Link} to="/documents">← Back to history</Anchor>
    <Group justify="space-between" align="start"><div><Text c="dimmed" size="sm">Document details</Text><Title order={1}>Document #{document.id}</Title></div><Group><StatusBadge status={document.status} />{document.status === 'READY' && <Button leftSection={<IconDownload size={17} />} loading={download.isPending} onClick={() => download.mutate()}>Download PDF</Button>}</Group></Group>
    {download.isError && <Alert color="red" title="Download unavailable">{getErrorMessage(download.error)}</Alert>}
    <Card withBorder radius="md" p="lg"><SimpleGrid cols={{ base: 1, sm: 2 }} spacing="lg">
      <Detail label="Template ID" value={String(document.templateId)} />
      <Detail label="Status" value={<StatusBadge status={document.status} />} />
      <Detail label="Created" value={new Date(document.createdAt).toLocaleString()} />
      <Detail label="Finished" value={document.finishedAt ? new Date(document.finishedAt).toLocaleString() : 'Not finished'} />
      <Detail label="File size" value={document.sizeBytes == null ? 'Not available' : `${(document.sizeBytes / 1024).toFixed(1)} KB`} />
      <Detail label="Pages" value={document.pages == null ? 'Not available' : String(document.pages)} />
    </SimpleGrid>
    {document.lastError && <><Divider my="lg" /><Text size="sm" c="red" fw={600}>Last processing error</Text><Text size="sm" c="dimmed">{document.lastError}</Text></>}
    </Card>
  </Stack>;
}

function Detail({ label, value }: { label: string; value: ReactNode }) {
  return <div><Text size="xs" c="dimmed" tt="uppercase" fw={700}>{label}</Text><Text mt={5}>{value}</Text></div>;
}
