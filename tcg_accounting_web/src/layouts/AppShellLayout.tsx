import { useState } from 'react';
import { NavLink, Stack, Text } from '@mantine/core';
import { IconCalendarStats } from '@tabler/icons-react';
import { Layout } from '@jordansimsmith_com/ui';
import { Link, Outlet, useNavigate } from 'react-router-dom';
import { getSession, clearSession } from '../auth/session';
export function AppShellLayout() {
  const navigate = useNavigate();
  const [opened, setOpened] = useState(false);
  function logout() {
    clearSession();
    navigate('/', { replace: true });
  }
  return (
    <Layout
      appTitle="TCG accounting"
      username={getSession()!.username}
      onLogout={logout}
      navbarOpened={opened}
      onToggleNavbar={() => setOpened(!opened)}
      navbar={
        <Stack gap="md">
          <NavLink
            component={Link}
            to="/accounts"
            label="Accounts"
            active
            aria-current="page"
            leftSection={<IconCalendarStats size={18} />}
            onClick={() => setOpened(false)}
          />
          <Text size="xs" c="dimmed" px="sm">
            One bank account
            <br />
            All amounts in NZD
          </Text>
        </Stack>
      }
    >
      <Outlet />
    </Layout>
  );
}
