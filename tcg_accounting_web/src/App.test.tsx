import { render, screen, cleanup, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MantineProvider } from '@mantine/core';
import { beforeEach, afterEach, describe, it, expect, vi } from 'vitest';
import { App } from './App';
import { apiClient } from './api/client';
import { createFakeClient } from './api/fake-client';
import { ApiError } from './api/error';
import { getSession, setSession } from './auth/session';
function renderApp() {
  return render(
    <MantineProvider>
      <App />
    </MantineProvider>,
  );
}
async function submitLogin() {
  const user = userEvent.setup();
  await user.type(screen.getByLabelText('Username'), 'jordan');
  await user.type(screen.getByLabelText('Password'), 'password');
  await user.click(screen.getByRole('button', { name: 'Log in' }));
}
describe('accounting workspace', () => {
  beforeEach(() => {
    localStorage.clear();
    window.history.replaceState({}, '', '/');
    const fake = createFakeClient(new Date('2026-12-09T00:00:00Z'));
    vi.spyOn(apiClient, 'findFinancialYears').mockImplementation(
      fake.findFinancialYears,
    );
    vi.spyOn(apiClient, 'getFinancialYear').mockImplementation(
      fake.getFinancialYear,
    );
  });
  afterEach(() => {
    cleanup();
    vi.restoreAllMocks();
  });
  it('signs in, shows the empty year, survives refresh and logs out', async () => {
    // arrange
    const view = renderApp();
    // act
    await submitLogin();
    // assert
    expect(
      await screen.findByRole('heading', { name: 'FY2027' }),
    ).toBeDefined();
    expect(screen.getByText('Trading started 3 August 2026')).toBeDefined();
    expect(
      screen
        .getByRole('button', { name: 'Import bank CSV' })
        .hasAttribute('disabled'),
    ).toBe(true);
    expect(screen.getByText('Coming next: bank CSV imports.')).toBeDefined();
    expect(screen.queryByText('Finalise year')).toBeNull();
    expect(screen.queryByText('$0.00')).toBeNull();
    view.unmount();
    // act
    renderApp();
    expect(
      await screen.findByRole('heading', { name: 'FY2027' }),
    ).toBeDefined();
    await userEvent.click(screen.getByRole('button', { name: 'Log out' }));
    expect(await screen.findByRole('button', { name: 'Log in' })).toBeDefined();
    expect(getSession()).toBeNull();
  });
  it('redirects an unauthenticated deep link to login', async () => {
    // arrange
    window.history.replaceState({}, '', '/accounts');
    // act
    renderApp();
    // assert
    expect(await screen.findByRole('button', { name: 'Log in' })).toBeDefined();
    expect(apiClient.findFinancialYears).not.toHaveBeenCalled();
  });
  it('clears rejected credentials and explains authentication failure', async () => {
    // arrange
    vi.mocked(apiClient.findFinancialYears).mockRejectedValue(
      new ApiError(403, 'Forbidden'),
    );
    // act
    renderApp();
    await submitLogin();
    // assert
    expect(await screen.findByRole('alert')).toHaveProperty(
      'textContent',
      'Invalid username or password.',
    );
    expect(getSession()).toBeNull();
  });
  it('explains service failure without blaming credentials', async () => {
    // arrange
    vi.mocked(apiClient.findFinancialYears).mockRejectedValue(
      new ApiError(500, 'Failed'),
    );
    // act
    renderApp();
    await submitLogin();
    // assert
    expect((await screen.findByRole('alert')).textContent).toContain(
      'Unable to reach your accounts',
    );
  });
  it('returns an expired session to login', async () => {
    // arrange
    setSession('jordan', 'password');
    vi.mocked(apiClient.findFinancialYears).mockRejectedValue(
      new ApiError(401, 'Unauthorized'),
    );
    // act
    renderApp();
    // assert
    expect(await screen.findByRole('button', { name: 'Log in' })).toBeDefined();
    expect(getSession()).toBeNull();
  });
  it('shows a loading state and can recover from a failed accounts read', async () => {
    // arrange
    setSession('jordan', 'password');
    vi.mocked(apiClient.getFinancialYear).mockRejectedValueOnce(
      new ApiError(500, 'Failed'),
    );
    // act
    renderApp();
    // assert
    expect(screen.getByRole('status')).toBeDefined();
    expect(await screen.findByRole('alert')).toBeDefined();
    await userEvent.click(screen.getByRole('button', { name: 'Try again' }));
    expect(
      await screen.findByRole('heading', { name: 'FY2027' }),
    ).toBeDefined();
  });
  it('can recover when the year directory fails to load', async () => {
    // arrange
    setSession('jordan', 'password');
    vi.mocked(apiClient.findFinancialYears).mockRejectedValueOnce(
      new ApiError(500, 'Failed'),
    );
    // act
    renderApp();
    // assert
    expect(await screen.findByRole('alert')).toBeDefined();
    await userEvent.click(screen.getByRole('button', { name: 'Try again' }));
    expect(
      await screen.findByRole('heading', { name: 'FY2027' }),
    ).toBeDefined();
  });

  it('loads the year selected with the keyboard', async () => {
    // arrange
    setSession('jordan', 'password');
    const current = await createFakeClient(
      new Date('2026-12-09T00:00:00Z'),
    ).getFinancialYear(2027);
    const next = {
      ...current,
      financial_year: 2028,
      start_date: '2027-04-01',
      end_date: '2028-03-31',
      reporting_start_date: '2027-04-01',
    };
    vi.mocked(apiClient.findFinancialYears).mockResolvedValue({
      current_financial_year: 2027,
      financial_years: [next, current],
    });
    vi.mocked(apiClient.getFinancialYear).mockImplementation(async (year) =>
      year === 2028 ? next : current,
    );
    // act
    renderApp();
    await screen.findByRole('heading', { name: 'FY2027' });
    const user = userEvent.setup();
    await user.click(screen.getByRole('textbox', { name: 'Financial year' }));
    await user.keyboard('{ArrowUp}{Enter}');
    // assert
    await waitFor(() =>
      expect(apiClient.getFinancialYear).toHaveBeenCalledWith(2028),
    );
    expect(
      await screen.findByRole('heading', { name: 'FY2028' }),
    ).toBeDefined();
  });
});
