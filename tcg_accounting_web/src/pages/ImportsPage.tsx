import { useCallback, useEffect, useState } from 'react';
import {
  Alert,
  Badge,
  Button,
  Container,
  FileButton,
  Group,
  Loader,
  Paper,
  Stack,
  Table,
  Text,
  Title,
} from '@mantine/core';
import { Link, useNavigate, useParams } from 'react-router-dom';
import { apiClient } from '../api/client';
import type {
  AccountingImport,
  FindImportsResponse,
  ImportRow,
} from '../api/client';
import { ApiError } from '../api/error';
import { clearSession } from '../auth/session';

function useImportError() {
  const navigate = useNavigate();
  const [error, setError] = useState<string | null>(null);
  const handleError = useCallback(
    (error: unknown) => {
      if (error instanceof ApiError && [401, 403].includes(error.status)) {
        clearSession();
        navigate('/', { replace: true });
      } else {
        setError(
          error instanceof Error ? error.message : 'Unable to load imports.',
        );
      }
    },
    [navigate],
  );
  return { error, setError, handleError };
}

export function ImportsPage() {
  const navigate = useNavigate();
  const { error, setError, handleError } = useImportError();
  const [directory, setDirectory] = useState<FindImportsResponse | null>(null);
  const [selection, setSelection] = useState<File | null>(null);
  const [uploading, setUploading] = useState(false);
  const [loadingMore, setLoadingMore] = useState(false);
  useEffect(() => {
    let active = true;
    async function load() {
      try {
        const response = await apiClient.findImports();
        if (active) setDirectory(response);
      } catch (error) {
        if (active) handleError(error);
      }
    }
    void load();
    return () => {
      active = false;
    };
  }, [handleError]);
  function select(file: File | null) {
    if (file) {
      setSelection(file);
      setError(null);
    }
  }
  async function refreshDirectory() {
    try {
      setDirectory(await apiClient.findImports());
    } catch (error) {
      handleError(error);
    }
  }
  async function upload() {
    if (!selection) return;
    setUploading(true);
    setError(null);
    try {
      const csv = await selection.text();
      const response = await apiClient.createImport({
        filename: selection.name,
        csv,
      });
      navigate(`/imports/${encodeURIComponent(response.import_id)}`);
    } catch (error) {
      handleError(error);
      if (error instanceof ApiError && error.status === 409) {
        await refreshDirectory();
      }
    } finally {
      setUploading(false);
    }
  }
  async function loadMore() {
    if (!directory?.next_continuation) return;
    setLoadingMore(true);
    try {
      const response = await apiClient.findImports(directory.next_continuation);
      setDirectory({
        ...response,
        imports: [...directory.imports, ...response.imports],
      });
    } catch (error) {
      handleError(error);
    } finally {
      setLoadingMore(false);
    }
  }
  return (
    <Container size="lg" py="lg">
      <Stack gap="lg">
        <div>
          <Title order={1}>Imports</Title>
          <Text c="dimmed">
            Upload a bank CSV to prepare transactions for review.
          </Text>
        </div>
        {error && (
          <Alert color="red" role="alert">
            {error}
          </Alert>
        )}
        {!directory && !error && (
          <Group role="status">
            <Loader size="sm" />
            <Text>Loading imports…</Text>
          </Group>
        )}
        {directory?.active_import_id ? (
          <Paper withBorder p="lg">
            <Stack>
              <Text>An import is already active.</Text>
              <Button
                component={Link}
                to={`/imports/${encodeURIComponent(directory.active_import_id)}`}
              >
                Open active import
              </Button>
            </Stack>
          </Paper>
        ) : (
          directory && (
            <Paper
              withBorder
              p="xl"
              onDragOver={(event) => event.preventDefault()}
              onDrop={(event) => {
                event.preventDefault();
                if (!uploading) select(event.dataTransfer.files[0] ?? null);
              }}
            >
              <Stack align="start">
                <Title order={2}>Import bank CSV</Title>
                <Text>
                  Choose or drop a bank export here. Up to 1 MiB and 5,000
                  transaction rows.
                </Text>
                <FileButton onChange={select} accept=".csv,text/csv">
                  {(props) => (
                    <Button {...props} variant="light" disabled={uploading}>
                      Choose CSV
                    </Button>
                  )}
                </FileButton>
                {selection && <Text>{selection.name}</Text>}
                <Button
                  disabled={!selection}
                  loading={uploading}
                  onClick={upload}
                >
                  Upload for review
                </Button>
              </Stack>
            </Paper>
          )
        )}
        {directory && (
          <Stack>
            <Title order={2}>Previous imports</Title>
            {directory.imports.length === 0 ? (
              <Text c="dimmed">No imports yet.</Text>
            ) : (
              directory.imports.map((value) => (
                <Paper key={value.import_id} withBorder p="md">
                  <Group justify="space-between">
                    <Stack gap={4}>
                      <Link
                        to={`/imports/${encodeURIComponent(value.import_id)}`}
                      >
                        {value.filename}
                      </Link>
                      <Text size="sm" c="dimmed">
                        {new Date(value.created_at * 1000).toLocaleString(
                          'en-NZ',
                        )}
                      </Text>
                    </Stack>
                    <Badge>{value.status}</Badge>
                  </Group>
                </Paper>
              ))
            )}
            {directory.next_continuation && (
              <Button variant="light" loading={loadingMore} onClick={loadMore}>
                Load more imports
              </Button>
            )}
          </Stack>
        )}
      </Stack>
    </Container>
  );
}

export function ImportPage() {
  const { importId } = useParams<{ importId: string }>();
  const { error, setError, handleError } = useImportError();
  const [detail, setDetail] = useState<AccountingImport | null>(null);
  const [rows, setRows] = useState<ImportRow[]>([]);
  const [continuation, setContinuation] = useState<string | null>(null);
  const [rowsLoaded, setRowsLoaded] = useState(false);
  const [loadingMore, setLoadingMore] = useState(false);
  useEffect(() => {
    let active = true;
    let timer: ReturnType<typeof setTimeout>;
    setDetail(null);
    setRows([]);
    setRowsLoaded(false);
    setContinuation(null);
    setError(null);
    async function load() {
      try {
        const response = await apiClient.getImport(importId!);
        if (!active) return;
        setDetail(response);
        if (response.status === 'review') {
          const page = await apiClient.findImportRows(importId!);
          if (active) {
            setRows(page.rows);
            setContinuation(page.next_continuation);
            setRowsLoaded(true);
          }
        } else timer = setTimeout(load, 2000);
      } catch (error) {
        if (active) handleError(error);
      }
    }
    void load();
    return () => {
      active = false;
      clearTimeout(timer);
    };
  }, [importId, handleError, setError]);
  async function loadMore() {
    if (!continuation) return;
    setLoadingMore(true);
    try {
      const page = await apiClient.findImportRows(importId!, continuation);
      setRows((current) => [...current, ...page.rows]);
      setContinuation(page.next_continuation);
    } catch (error) {
      handleError(error);
    } finally {
      setLoadingMore(false);
    }
  }
  return (
    <Container size="xl" py="lg">
      <Stack gap="lg">
        <Link to="/imports">All imports</Link>
        <Title order={1}>{detail?.filename ?? 'Bank import'}</Title>
        {error && (
          <Alert color="red" role="alert">
            {error}
          </Alert>
        )}
        {!detail && !error && <Loader aria-label="Loading import" />}
        {detail && (
          <>
            <Group>
              <Badge>{detail.status}</Badge>
              <Text size="sm">
                {detail.source_byte_count.toLocaleString()} bytes
              </Text>
            </Group>
            {detail.bank_account && (
              <Text>Bank account: {detail.bank_account}</Text>
            )}
            {detail.status !== 'review' && (
              <Group role="status">
                <Loader size="sm" />
                <Text>
                  {detail.status === 'uploading'
                    ? 'Saving your statement…'
                    : detail.status === 'queued'
                      ? 'Waiting to process your statement…'
                      : 'Processing your statement…'}
                </Text>
              </Group>
            )}
            {detail.source_row_count !== null && (
              <Paper withBorder p="md">
                <Group gap="xl">
                  <Text>Source rows: {detail.source_row_count}</Text>
                  <Text>Duplicates: {detail.duplicate_row_count}</Text>
                  <Text>Excluded: {detail.excluded_row_count}</Text>
                  <Text>New rows: {detail.new_row_count}</Text>
                  <Text>Rows prepared: {detail.written_row_count}</Text>
                </Group>
              </Paper>
            )}
            {detail.status === 'review' && (
              <>
                <Title order={2}>Transactions for review</Title>
                <Text c="dimmed">
                  These draft transactions have not been added to your accounts.
                  Classification and confirmation will be available in a later
                  update.
                </Text>
                {!rowsLoaded && !error && (
                  <Loader aria-label="Loading transactions" />
                )}
                {rowsLoaded && rows.length === 0 && (
                  <Text>
                    No new transactions to review. All source rows were
                    duplicates or outside the trading period.
                  </Text>
                )}
                {rows.length > 0 && (
                  <Table.ScrollContainer minWidth={1100}>
                    <Table striped withTableBorder>
                      <Table.Thead>
                        <Table.Tr>
                          {[
                            'Date',
                            'FY',
                            'Bank ID',
                            'Type',
                            'Cheque',
                            'Payee',
                            'Memo',
                            'Amount (NZD)',
                            'Category',
                            'Source row',
                          ].map((label) => (
                            <Table.Th key={label}>{label}</Table.Th>
                          ))}
                        </Table.Tr>
                      </Table.Thead>
                      <Table.Tbody>
                        {rows.map((row) => (
                          <Table.Tr key={row.row_id}>
                            <Table.Td>{row.date}</Table.Td>
                            <Table.Td>{row.financial_year}</Table.Td>
                            <Table.Td>{row.bank_transaction_id}</Table.Td>
                            <Table.Td>{row.transaction_type}</Table.Td>
                            <Table.Td>{row.cheque_number}</Table.Td>
                            <Table.Td>{row.payee}</Table.Td>
                            <Table.Td>{row.memo}</Table.Td>
                            <Table.Td
                              style={{
                                textAlign: 'right',
                                whiteSpace: 'nowrap',
                              }}
                            >
                              {row.amount}
                            </Table.Td>
                            <Table.Td>Unclassified</Table.Td>
                            <Table.Td>{row.source_row_number}</Table.Td>
                          </Table.Tr>
                        ))}
                      </Table.Tbody>
                    </Table>
                  </Table.ScrollContainer>
                )}
                {continuation && (
                  <Button
                    variant="light"
                    loading={loadingMore}
                    onClick={loadMore}
                  >
                    Load more transactions
                  </Button>
                )}
              </>
            )}
          </>
        )}
      </Stack>
    </Container>
  );
}
