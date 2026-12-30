import { Button, Stack, Text, Title } from '@mantine/core';
import { Link } from 'react-router-dom';

export function NotFoundPage() {
  return <Stack align="center" py="xl"><Title order={1}>Page not found</Title><Text c="dimmed">That view is not available.</Text><Button component={Link} to="/">Back to dashboard</Button></Stack>;
}
