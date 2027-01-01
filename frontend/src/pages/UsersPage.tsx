import { useState } from 'react';
import type { FormEvent } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { Alert, Button, Card, Group, PasswordInput, Select, Stack, Table, Text, TextInput, Title } from '@mantine/core';
import { usersApi, type UserRole } from '../features/users/api';
import { getErrorMessage } from '../lib/errors';
import { EmptyPanel, ErrorPanel, LoadingPanel } from '../components/StatePanel';

export function UsersPage() {
  const client = useQueryClient();
  const users = useQuery({ queryKey: ['admin-users'], queryFn: usersApi.list });
  const [username, setUsername] = useState('');
  const [password, setPassword] = useState('');
  const [role, setRole] = useState<UserRole | null>('VIEWER');
  const create = useMutation({
    mutationFn: usersApi.create,
    onSuccess: () => {
      setUsername('');
      setPassword('');
      setRole('VIEWER');
      void client.invalidateQueries({ queryKey: ['admin-users'] });
    },
  });
  const remove = useMutation({
    mutationFn: usersApi.remove,
    onSuccess: () => void client.invalidateQueries({ queryKey: ['admin-users'] }),
  });

  function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (role) create.mutate({ username, password, role });
  }

  return <Stack gap="lg">
    <div><Text c="dimmed" size="sm">Access control</Text><Title order={1}>Users</Title></div>
    <Card withBorder radius="md" p="lg">
      <form onSubmit={submit}>
        <Stack>
          <Text fw={600}>Create account</Text>
          <TextInput label="Username" value={username} onChange={(event) => setUsername(event.currentTarget.value)} required maxLength={100} />
          <PasswordInput label="Password" description="Use 12 to 72 characters." value={password} onChange={(event) => setPassword(event.currentTarget.value)} required minLength={12} maxLength={72} />
          <Select label="Role" data={['ADMIN', 'VIEWER']} value={role} onChange={(value) => setRole(value as UserRole | null)} required />
          {create.isError && <Alert color="red" role="alert">{getErrorMessage(create.error)}</Alert>}
          {create.isSuccess && <Alert color="green">Account created.</Alert>}
          <Group justify="flex-end"><Button type="submit" loading={create.isPending} disabled={!role}>Create user</Button></Group>
        </Stack>
      </form>
    </Card>
    <Card withBorder radius="md" p={0}>
      {users.isPending ? <LoadingPanel label="Loading users…" /> : users.isError ? <ErrorPanel message={getErrorMessage(users.error)} onRetry={() => void users.refetch()} /> : users.data.length === 0 ? <EmptyPanel title="No users" detail="There are no registered accounts." /> :
        <Table.ScrollContainer minWidth={580}><Table verticalSpacing="md" highlightOnHover>
          <Table.Thead><Table.Tr><Table.Th>Username</Table.Th><Table.Th>Role</Table.Th><Table.Th>Created</Table.Th><Table.Th ta="right">Actions</Table.Th></Table.Tr></Table.Thead>
          <Table.Tbody>{users.data.map((user) => <Table.Tr key={user.id}>
            <Table.Td>{user.username}</Table.Td><Table.Td>{user.role}</Table.Td><Table.Td>{new Date(user.createdAt).toLocaleDateString()}</Table.Td>
            <Table.Td ta="right"><Button size="xs" variant="subtle" color="red" loading={remove.isPending && remove.variables === user.id} onClick={() => { if (window.confirm(`Delete account “${user.username}”?`)) remove.mutate(user.id); }}>Delete</Button></Table.Td>
          </Table.Tr>)}</Table.Tbody>
        </Table></Table.ScrollContainer>}
      {remove.isError && <Alert color="red" m="md" role="alert">{getErrorMessage(remove.error)}</Alert>}
    </Card>
  </Stack>;
}
