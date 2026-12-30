import { Button, Center, Loader, Paper, Stack, Text, Title } from '@mantine/core';
import type { ReactNode } from 'react';

export function LoadingPanel({ label = 'Loading…' }: { label?: string }) {
  return <Center py="xl"><Stack align="center" gap="sm"><Loader /><Text c="dimmed">{label}</Text></Stack></Center>;
}

export function ErrorPanel({ message, onRetry }: { message: string; onRetry?: () => void }) {
  return <Paper withBorder p="lg" radius="md"><Stack><Title order={3}>Could not load this view</Title><Text c="dimmed">{message}</Text>{onRetry && <Button variant="light" onClick={onRetry}>Try again</Button>}</Stack></Paper>;
}

export function EmptyPanel({ title, detail, action }: { title: string; detail: string; action?: ReactNode }) {
  return <Paper withBorder p="xl" radius="md"><Stack align="center" ta="center"><Title order={3}>{title}</Title><Text c="dimmed">{detail}</Text>{action}</Stack></Paper>;
}
