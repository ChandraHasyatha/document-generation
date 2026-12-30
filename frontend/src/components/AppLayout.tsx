import { useEffect, useState } from 'react';
import type { ChangeEvent, FormEvent } from 'react';
import { Alert, AppShell, Button, Group, Modal, NavLink, Paper, PasswordInput, Stack, Text, TextInput, Title } from '@mantine/core';
import { IconChartBar, IconFilePlus, IconFiles, IconLayoutDashboard, IconLockAccess } from '@tabler/icons-react';
import { useQueryClient } from '@tanstack/react-query';
import { Link, Outlet, useLocation } from 'react-router-dom';
import { authApi } from '../features/auth/api';
import { AUTH_REQUIRED_EVENT, clearAccessToken, getAccessToken, setAccessToken } from '../lib/apiClient';
import { getErrorMessage } from '../lib/errors';

const links = [
  { to: '/', label: 'Dashboard', icon: IconLayoutDashboard },
  { to: '/templates', label: 'Templates', icon: IconFiles },
  { to: '/generate', label: 'Generate document', icon: IconFilePlus },
  { to: '/documents', label: 'Document history', icon: IconChartBar },
];

export function AppLayout() {
  const location = useLocation();
  const queryClient = useQueryClient();
  const [opened, setOpened] = useState(() => !getAccessToken());
  const [username, setUsername] = useState('');
  const [password, setPassword] = useState('');
  const [connected, setConnected] = useState(() => Boolean(getAccessToken()));
  const [loginError, setLoginError] = useState('');
  const [submitting, setSubmitting] = useState(false);

  useEffect(() => {
    const requireAuthentication = () => {
      setConnected(false);
      setOpened(true);
    };
    window.addEventListener(AUTH_REQUIRED_EVENT, requireAuthentication);
    return () => window.removeEventListener(AUTH_REQUIRED_EVENT, requireAuthentication);
  }, []);

  async function saveAccess(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setLoginError('');
    setSubmitting(true);
    try {
      const result = await authApi.login(username, password);
      setAccessToken(result.accessToken, result.expiresInSeconds);
      setPassword('');
      setConnected(true);
      setOpened(false);
      await queryClient.invalidateQueries();
    } catch (error) {
      setLoginError(getErrorMessage(error, 'Sign-in failed. Check the configured application credentials.'));
    } finally {
      setSubmitting(false);
    }
  }

  function signOut() {
    clearAccessToken();
    setPassword('');
    setConnected(false);
    setLoginError('');
    setOpened(true);
  }

  return (
    <AppShell
      header={{ height: 70 }}
      navbar={{ width: 250, breakpoint: 'sm' }}
      padding="lg"
    >
      <AppShell.Header>
        <Group h="100%" px="lg" justify="space-between">
          <Group gap="sm"><div className="brand-mark">D</div><div><Title order={4}>Document Studio</Title><Text size="xs" c="dimmed">Document Generation Platform</Text></div></Group>
          <Button variant={connected ? 'light' : 'filled'} leftSection={<IconLockAccess size={16} />} onClick={() => setOpened(true)}>
            {connected ? 'Sign out' : 'Sign in'}
          </Button>
        </Group>
      </AppShell.Header>
      <AppShell.Navbar p="sm">
        <Stack gap={4}>
          {links.map((item) => (
            <NavLink
              key={item.to}
              component={Link}
              to={item.to}
              label={item.label}
              leftSection={<item.icon size={18} stroke={1.7} />}
              active={location.pathname === item.to || (item.to === '/documents' && location.pathname.startsWith('/documents/'))}
              variant="light"
            />
          ))}
        </Stack>
        <Paper mt="auto" p="md" radius="md" className="sidebar-note">
          <Text size="sm" fw={600}>Async generation</Text>
          <Text size="xs" c="dimmed" mt={4}>Jobs move through the worker and are stored when ready.</Text>
        </Paper>
      </AppShell.Navbar>
      <AppShell.Main><div className="page-wrap"><Outlet /></div></AppShell.Main>
      <Modal opened={opened} onClose={() => { if (connected) setOpened(false); }} title="Sign in" centered withCloseButton={connected}>
        <form onSubmit={saveAccess}>
          <Stack>
            <Text size="sm" c="dimmed">Sign in to access the document generation APIs. Your access token is kept in memory for this tab only.</Text>
            <TextInput label="Username" value={username} onChange={(event: ChangeEvent<HTMLInputElement>) => setUsername(event.currentTarget.value)} required />
            <PasswordInput label="Password" value={password} onChange={(event: ChangeEvent<HTMLInputElement>) => setPassword(event.currentTarget.value)} required />
            {loginError && <Alert color="red" title="Sign-in failed">{loginError}</Alert>}
            <Group justify="space-between" mt="xs">
              {connected && <Button type="button" variant="subtle" color="red" onClick={signOut}>Sign out</Button>}
              <Button type="submit" ml="auto" loading={submitting}>Sign in to Document Studio</Button>
            </Group>
          </Stack>
        </form>
      </Modal>
    </AppShell>
  );
}
