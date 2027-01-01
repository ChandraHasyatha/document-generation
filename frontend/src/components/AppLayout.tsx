import { useEffect, useState } from 'react';
import type { ChangeEvent, FormEvent } from 'react';
import {
  Alert,
  AppShell,
  Avatar,
  Badge,
  Burger,
  Button,
  Group,
  NavLink,
  Paper,
  PasswordInput,
  Stack,
  Text,
  TextInput,
  Title,
} from '@mantine/core';
import {
  IconArrowRight,
  IconChartBar,
  IconFilePlus,
  IconFiles,
  IconLayoutDashboard,
  IconLogout,
  IconUsers,
} from '@tabler/icons-react';
import { useQueryClient } from '@tanstack/react-query';
import { Link, Navigate, Outlet, useLocation } from 'react-router-dom';
import { authApi } from '../features/auth/api';
import { AUTH_REQUIRED_EVENT, clearAccessToken, getAccessToken, setAccessToken } from '../lib/apiClient';
import { getErrorMessage } from '../lib/errors';

const links = [
  { to: '/', label: 'Dashboard', icon: IconLayoutDashboard },
  { to: '/templates', label: 'Templates', icon: IconFiles },
  { to: '/generate', label: 'Generate Document', icon: IconFilePlus },
  { to: '/documents', label: 'Document History', icon: IconChartBar },
];

function pageTitle(pathname: string): string {
  const link = links.find((item) => item.to === pathname);
  if (link) return link.label;
  if (pathname.startsWith('/documents/')) return 'Document details';
  return 'Document Studio';
}

function BrandMark({ className = '' }: { className?: string }) {
  return <div className={`brand-mark ${className}`}>D</div>;
}

export function AppLayout() {
  const location = useLocation();
  const queryClient = useQueryClient();
  const [username, setUsername] = useState('');
  const [role, setRole] = useState<'ADMIN' | 'VIEWER' | null>(null);
  const [password, setPassword] = useState('');
  const [connected, setConnected] = useState(() => Boolean(getAccessToken()));
  const [loginError, setLoginError] = useState('');
  const [submitting, setSubmitting] = useState(false);
  const [mobileNavOpened, setMobileNavOpened] = useState(false);

  useEffect(() => {
    const requireAuthentication = () => {
      setConnected(false);
      setRole(null);
      setUsername('');
      setMobileNavOpened(false);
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
      setRole(result.role);
      setUsername(username);
      setPassword('');
      setConnected(true);
      setMobileNavOpened(false);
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
    setRole(null);
    setUsername('');
    setLoginError('');
    setMobileNavOpened(false);
  }

  if (!connected) {
    return (
      <main className="login-screen">
        <Paper className="login-card" radius="xl" p="xl" shadow="xl">
          <Group gap="md" mb="xl" className="login-brand">
            <BrandMark className="login-brand-mark" />
            <Title order={1}>Document Studio</Title>
          </Group>
          <form onSubmit={saveAccess}>
            <Stack gap="md">
              <TextInput
                label="Username"
                autoComplete="username"
                value={username}
                onChange={(event: ChangeEvent<HTMLInputElement>) => setUsername(event.currentTarget.value)}
                required
                autoFocus
              />
              <PasswordInput
                label="Password"
                autoComplete="current-password"
                value={password}
                onChange={(event: ChangeEvent<HTMLInputElement>) => setPassword(event.currentTarget.value)}
                required
              />
              {loginError && <Alert color="red" title="Sign-in failed" role="alert">{loginError}</Alert>}
              <Button type="submit" fullWidth rightSection={<IconArrowRight size={17} />} loading={submitting}>
                Sign in
              </Button>
            </Stack>
          </form>
        </Paper>
      </main>
    );
  }

  if (location.pathname === '/users' && role !== 'ADMIN') {
    return <Navigate to="/" replace />;
  }

  const visibleLinks = role === 'ADMIN'
    ? [...links, { to: '/users', label: 'Users', icon: IconUsers }]
    : links;

  return (
    <AppShell
      header={{ height: 68 }}
      navbar={{ width: 272, breakpoint: 'sm', collapsed: { mobile: !mobileNavOpened } }}
      padding={{ base: 'sm', sm: 'xl' }}
    >
      <AppShell.Header className="studio-header">
        <Group h="100%" px={{ base: 'sm', sm: 'xl' }} justify="space-between" wrap="nowrap">
          <Group gap="sm" wrap="nowrap">
            <Burger
              opened={mobileNavOpened}
              onClick={() => setMobileNavOpened((opened) => !opened)}
              hiddenFrom="sm"
              size="sm"
              aria-label={mobileNavOpened ? 'Close navigation' : 'Open navigation'}
            />
            <div className="header-brand-mark"><BrandMark /></div>
            <Title order={4} className="header-page-title">{pageTitle(location.pathname)}</Title>
          </Group>
          <Text className="header-product-name" fw={650}>Document Studio</Text>
        </Group>
      </AppShell.Header>

      <AppShell.Navbar className="studio-sidebar" p="md">
        <Stack h="100%" gap="md" justify="space-between">
          <Stack gap="lg">
            <Group gap="sm" px="xs" className="sidebar-brand">
              <BrandMark />
              <Title order={4}>Document Studio</Title>
            </Group>
            <Stack gap={5}>
              {visibleLinks.map((item) => (
                <NavLink
                  key={item.to}
                  component={Link}
                  to={item.to}
                  label={item.label}
                  leftSection={<item.icon size={19} stroke={1.8} />}
                  active={location.pathname === item.to || (item.to === '/documents' && location.pathname.startsWith('/documents/'))}
                  className="studio-nav-link"
                  onClick={() => setMobileNavOpened(false)}
                />
              ))}
            </Stack>
          </Stack>

          <div className="sidebar-account">
            <Group gap="sm" wrap="nowrap" className="sidebar-account-user">
              <Avatar color="cyan" radius="xl" size={38}>{(username.trim()[0] || 'U').toUpperCase()}</Avatar>
              <Stack gap={3} className="sidebar-account-identity">
                <Text className="sidebar-account-name" fw={600} title={username}>{username || 'Signed in'}</Text>
                {role && <Badge
                  size="xs"
                  variant="light"
                  color={role === 'ADMIN' ? 'cyan' : 'indigo'}
                  className={`sidebar-role-badge sidebar-role-badge-${role.toLowerCase()}`}
                  aria-label={`${role} role`}
                >
                  {role}
                </Badge>}
              </Stack>
            </Group>
            <Button
              variant="subtle"
              color="gray"
              fullWidth
              leftSection={<IconLogout size={17} />}
              onClick={signOut}
              className="sign-out-button"
            >
              Sign out
            </Button>
          </div>
        </Stack>
      </AppShell.Navbar>

      <AppShell.Main className="studio-main">
        <div className="page-wrap"><Outlet /></div>
      </AppShell.Main>
    </AppShell>
  );
}
