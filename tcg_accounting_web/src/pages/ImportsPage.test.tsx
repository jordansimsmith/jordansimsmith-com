import {
  render,
  screen,
  cleanup,
  waitFor,
  fireEvent,
} from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MantineProvider } from '@mantine/core';
import { beforeEach, afterEach, describe, it, expect, vi } from 'vitest';
import { App } from '../App';
import { apiClient } from '../api/client';
import type { AccountingImport, ImportRow } from '../api/client';
import { ApiError } from '../api/error';
import { getSession, setSession } from '../auth/session';
const detail: AccountingImport = {
  import_id: 'import',
  filename: 'bank.csv',
  status: 'review',
  source_byte_count: 100,
  bank_account: '12-0001-0000123-00',
  source_row_count: 3,
  duplicate_row_count: 1,
  excluded_row_count: 1,
  new_row_count: 1,
  written_row_count: 1,
  created_at: 1,
  updated_at: 2,
};
const row: ImportRow = {
  row_id: 'row',
  bank_transaction_id: '2026120101',
  source_row_number: 9,
  date: '2026-12-01',
  financial_year: 2027,
  transaction_type: 'Credit',
  cheque_number: '001',
  payee: 'Cards',
  memo: 'Sale',
  amount: '24.50',
  category: 'unclassified',
  version: 1,
};
function renderApp() {
  return render(
    <MantineProvider>
      <App />
    </MantineProvider>,
  );
}
describe('bank imports', () => {
  beforeEach(() => {
    localStorage.clear();
    setSession('jordan', 'password');
    window.history.replaceState({}, '', '/imports');
    vi.spyOn(apiClient, 'findImports').mockResolvedValue({
      imports: [],
      active_import_id: null,
      next_continuation: null,
    });
    vi.spyOn(apiClient, 'getImport').mockResolvedValue(detail);
    vi.spyOn(apiClient, 'findImportRows').mockResolvedValue({
      rows: [row],
      next_continuation: null,
    });
    vi.spyOn(apiClient, 'createImport').mockResolvedValue({
      import_id: 'import',
    });
  });
  afterEach(() => {
    cleanup();
    vi.restoreAllMocks();
  });
  it('uploads raw CSV and can retry a failed upload', async () => {
    // arrange
    vi.mocked(apiClient.createImport).mockRejectedValueOnce(
      new ApiError(500, 'Upload interrupted'),
    );
    const view = renderApp();
    const user = userEvent.setup();
    await screen.findByText('No imports yet.');
    const file = new File(['raw csv'], 'bank.csv', { type: 'text/csv' });
    Object.defineProperty(file, 'text', { value: async () => 'raw csv' });
    // act
    await user.upload(
      view.container.querySelector('input[type="file"]') as HTMLInputElement,
      file,
    );
    await user.click(screen.getByRole('button', { name: 'Upload for review' }));
    // assert
    expect((await screen.findByRole('alert')).textContent).toContain(
      'Upload interrupted',
    );
    // act
    await user.click(screen.getByRole('button', { name: 'Upload for review' }));
    // assert
    await screen.findByRole('heading', { name: 'Transactions for review' });
    expect(apiClient.createImport).toHaveBeenCalledTimes(2);
    const first = vi.mocked(apiClient.createImport).mock.calls[0][0];
    expect(first).toMatchObject({ filename: 'bank.csv', csv: 'raw csv' });
    expect(vi.mocked(apiClient.createImport).mock.calls[1][0]).toEqual(first);
    expect(window.location.pathname).toBe('/imports/import');
    expect(screen.getByText('Unclassified')).toBeDefined();
    expect(
      screen.queryByRole('button', { name: /confirm|delete|cancel/i }),
    ).toBeNull();
  });
  it('opens the active import when retrying after a lost response conflicts', async () => {
    // arrange
    vi.mocked(apiClient.createImport)
      .mockRejectedValueOnce(new ApiError(500, 'Upload interrupted'))
      .mockRejectedValueOnce(new ApiError(409, 'An import is already active'));
    const view = renderApp();
    const user = userEvent.setup();
    await screen.findByText('No imports yet.');
    const file = new File(['raw csv'], 'bank.csv', { type: 'text/csv' });
    Object.defineProperty(file, 'text', { value: async () => 'raw csv' });
    await user.upload(
      view.container.querySelector('input[type="file"]') as HTMLInputElement,
      file,
    );

    // act
    await user.click(screen.getByRole('button', { name: 'Upload for review' }));
    await screen.findByText('Upload interrupted');
    vi.mocked(apiClient.findImports).mockResolvedValue({
      imports: [detail],
      active_import_id: 'import',
      next_continuation: null,
    });
    await user.click(screen.getByRole('button', { name: 'Upload for review' }));

    // assert
    expect((await screen.findByRole('alert')).textContent).toContain(
      'An import is already active',
    );
    expect(
      screen.queryByRole('button', { name: 'Upload for review' }),
    ).toBeNull();
    expect(apiClient.createImport).toHaveBeenCalledTimes(2);

    // act
    await user.click(
      await screen.findByRole('link', { name: 'Open active import' }),
    );

    // assert
    await screen.findByRole('heading', { name: 'Transactions for review' });
    expect(window.location.pathname).toBe('/imports/import');
  });
  it('accepts drag and drop and links to the active import', async () => {
    // arrange
    const view = renderApp();
    await screen.findByText('No imports yet.');
    const file = new File(['csv'], 'drop.csv', { type: 'text/csv' });
    Object.defineProperty(file, 'text', { value: async () => 'csv' });
    // act
    fireEvent.drop(screen.getByText(/Choose or drop/).parentElement!, {
      dataTransfer: { files: [file] },
    });
    // assert
    expect(screen.getByText('drop.csv')).toBeDefined();
    view.unmount();
    vi.mocked(apiClient.findImports).mockResolvedValue({
      imports: [detail],
      active_import_id: 'import',
      next_continuation: null,
    });
    renderApp();
    await userEvent.click(
      await screen.findByRole('link', { name: 'Open active import' }),
    );
    await screen.findByRole('heading', { name: 'Transactions for review' });
    expect(screen.queryByRole('button', { name: 'Choose CSV' })).toBeNull();
  });
  it('polls until review, stops polling and supports a refreshed deep link', async () => {
    // arrange
    window.history.replaceState({}, '', '/imports/import');
    vi.mocked(apiClient.getImport).mockResolvedValueOnce({
      ...detail,
      status: 'processing',
      bank_account: null,
      source_row_count: null,
      duplicate_row_count: null,
      excluded_row_count: null,
      new_row_count: null,
      written_row_count: 0,
    });
    const view = renderApp();
    // assert
    await screen.findByText('Processing your statement…');
    expect(apiClient.findImportRows).not.toHaveBeenCalled();
    expect(screen.queryByText(/Source rows:/)).toBeNull();
    await screen.findByText('Unclassified', {}, { timeout: 4000 });
    expect(apiClient.getImport).toHaveBeenCalledTimes(2);
    expect(screen.getByText('Source rows: 3')).toBeDefined();
    view.unmount();
    // act
    renderApp();
    // assert
    await screen.findByText('Unclassified');
    expect(apiClient.getImport).toHaveBeenCalledTimes(3);
  });
  it('paginates rows and renders zero new rows without invented totals', async () => {
    // arrange
    window.history.replaceState({}, '', '/imports/import');
    vi.mocked(apiClient.findImportRows)
      .mockResolvedValueOnce({ rows: [row], next_continuation: 'next' })
      .mockResolvedValueOnce({
        rows: [{ ...row, row_id: 'older', payee: 'Earlier sale' }],
        next_continuation: null,
      });
    const view = renderApp();
    // act
    await userEvent.click(
      await screen.findByRole('button', { name: 'Load more transactions' }),
    );
    // assert
    await screen.findByText('Earlier sale');
    expect(apiClient.findImportRows).toHaveBeenLastCalledWith('import', 'next');
    expect(
      screen.queryByRole('button', { name: 'Load more transactions' }),
    ).toBeNull();
    view.unmount();
    vi.mocked(apiClient.getImport).mockResolvedValue({
      ...detail,
      new_row_count: 0,
      written_row_count: 0,
    });
    vi.mocked(apiClient.findImportRows).mockResolvedValue({
      rows: [],
      next_continuation: null,
    });
    // act
    renderApp();
    // assert
    await screen.findByText(/No new transactions to review/);
    expect(screen.queryByText('$0.00')).toBeNull();
  });
  it('clears rejected credentials and shows useful HTTP errors', async () => {
    // arrange
    vi.mocked(apiClient.findImports).mockRejectedValueOnce(
      new ApiError(503, 'Imports unavailable'),
    );
    const view = renderApp();
    // assert
    expect((await screen.findByRole('alert')).textContent).toContain(
      'Imports unavailable',
    );
    expect(screen.queryByText('No imports yet.')).toBeNull();
    view.unmount();
    vi.mocked(apiClient.findImports).mockRejectedValueOnce(
      new ApiError(403, 'Forbidden'),
    );
    // act
    renderApp();
    // assert
    await screen.findByRole('button', { name: 'Log in' });
    expect(getSession()).toBeNull();
  });
  it('loads more import summaries with the server continuation', async () => {
    // arrange
    vi.mocked(apiClient.findImports)
      .mockResolvedValueOnce({
        imports: [detail],
        active_import_id: 'import',
        next_continuation: 'more',
      })
      .mockResolvedValueOnce({
        imports: [{ ...detail, import_id: 'older', filename: 'older.csv' }],
        active_import_id: 'import',
        next_continuation: null,
      });
    renderApp();
    // act
    await userEvent.click(
      await screen.findByRole('button', { name: 'Load more imports' }),
    );
    // assert
    await waitFor(() =>
      expect(screen.getByRole('link', { name: 'older.csv' })).toBeDefined(),
    );
    expect(apiClient.findImports).toHaveBeenLastCalledWith('more');
  });
});
