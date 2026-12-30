import { render, screen, waitFor, cleanup } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MantineProvider } from '@mantine/core';
import { describe, it, expect, beforeEach, afterEach, vi } from 'vitest';
import { App } from './App';
import { apiClient } from './api/client';

function renderActualApp(initialPath: string) {
  window.history.pushState({}, '', initialPath);
  return render(
    <MantineProvider>
      <App />
    </MantineProvider>,
  );
}

function setAuth() {
  localStorage.setItem(
    'tcg_inventory_auth',
    JSON.stringify({
      username: 'testuser',
      token: btoa('testuser:testpass'),
    }),
  );
}

describe('App', () => {
  beforeEach(() => {
    localStorage.clear();
  });

  afterEach(() => {
    cleanup();
    vi.restoreAllMocks();
    window.history.pushState({}, '', '/');
  });

  it('renders login page when not authenticated', () => {
    renderActualApp('/');

    expect(
      screen.getByRole('heading', { name: /tcg inventory/i }),
    ).toBeDefined();
    expect(screen.getByLabelText(/username/i)).toBeDefined();
  });

  it('redirects authenticated users from / to /inventory', async () => {
    setAuth();
    renderActualApp('/');

    expect(
      await screen.findByRole('heading', { level: 1, name: /inventory/i }),
    ).toBeDefined();
  });

  it.each([
    '/inventory',
    '/scans',
    '/scans/fake-scan-identifying',
    '/publish',
    '/pricing',
  ])('redirects unauthenticated users from %s to login', (path) => {
    renderActualApp(path);

    expect(
      screen.getByRole('heading', { name: /tcg inventory/i }),
    ).toBeDefined();
    expect(screen.getByLabelText(/username/i)).toBeDefined();
  });

  it('clears session and redirects to login on logout', async () => {
    const user = userEvent.setup();
    setAuth();
    renderActualApp('/inventory');

    expect(
      await screen.findByRole('heading', { level: 1, name: /inventory/i }),
    ).toBeDefined();

    await user.click(screen.getByRole('button', { name: /log out/i }));

    await waitFor(() => {
      expect(screen.getByLabelText(/username/i)).toBeDefined();
    });
    expect(localStorage.getItem('tcg_inventory_auth')).toBeNull();
  });

  it('loads game metadata once across authenticated routes and after reload', async () => {
    const user = userEvent.setup();
    const getGames = vi.spyOn(apiClient, 'getGames');
    setAuth();
    const workspace = renderActualApp('/inventory');

    expect(
      await screen.findByRole('heading', { level: 1, name: 'Inventory' }),
    ).toBeDefined();
    expect(getGames).toHaveBeenCalledTimes(1);

    await user.click(screen.getByRole('link', { name: 'Scans' }));
    expect(
      await screen.findByRole('heading', { level: 1, name: 'Scans' }),
    ).toBeDefined();
    expect(getGames).toHaveBeenCalledTimes(1);

    workspace.unmount();
    renderActualApp('/inventory');
    expect(
      await screen.findByRole('heading', { level: 1, name: 'Inventory' }),
    ).toBeDefined();
    expect(getGames).toHaveBeenCalledTimes(2);
  });

  it('opens the authenticated publish page from its sidebar route', async () => {
    setAuth();
    renderActualApp('/publish');

    expect(
      await screen.findByRole('heading', { level: 1, name: 'Publish' }),
    ).toBeDefined();
    expect(
      screen
        .getByRole('link', { name: 'Publish' })
        .getAttribute('aria-current'),
    ).toBe('page');
  });

  it('opens the authenticated pricing page from its sidebar route', async () => {
    setAuth();
    renderActualApp('/pricing');

    expect(
      await screen.findByRole('heading', { level: 1, name: 'Pricing' }),
    ).toBeDefined();
    expect(
      screen
        .getByRole('link', { name: 'Pricing' })
        .getAttribute('aria-current'),
    ).toBe('page');
    expect(await screen.findByLabelText('Price floor (NZD)')).toHaveProperty(
      'value',
      '0.25',
    );
  });

  it.each(['/sifts', '/sifts/fake-sift-1'])(
    'protects the sift route %s',
    (path) => {
      renderActualApp(path);

      expect(screen.getByLabelText(/username/i)).toBeDefined();
    },
  );

  it('opens sift history from the sidebar and follows a detail link', async () => {
    const user = userEvent.setup();
    setAuth();
    renderActualApp('/inventory');
    await screen.findByRole('heading', { level: 1, name: 'Inventory' });

    await user.click(screen.getByRole('link', { name: 'Sift' }));
    expect(
      await screen.findByRole('heading', { level: 1, name: 'Sift' }),
    ).toBeDefined();
    expect(
      screen.getByRole('link', { name: 'Sift' }).getAttribute('aria-current'),
    ).toBe('page');
    await user.click(
      await screen.findByRole('link', { name: 'manabox-mixed-prices.csv' }),
    );
    expect(
      await screen.findByRole('heading', { name: 'manabox-mixed-prices.csv' }),
    ).toBeDefined();
    expect(
      screen.getByRole('link', { name: 'Sift' }).getAttribute('aria-current'),
    ).toBe('page');
    await user.click(screen.getByRole('link', { name: 'Back to sifts' }));
    expect(
      await screen.findByRole('heading', { level: 1, name: 'Sift' }),
    ).toBeDefined();
  });
});
