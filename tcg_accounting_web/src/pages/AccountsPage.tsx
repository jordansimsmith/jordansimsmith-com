import { useCallback, useEffect, useState } from 'react';
import {
  Alert,
  Badge,
  Button,
  Container,
  Group,
  Loader,
  Paper,
  Select,
  Stack,
  Text,
  Title,
} from '@mantine/core';
import { IconFileImport } from '@tabler/icons-react';
import { useNavigate } from 'react-router-dom';
import { apiClient } from '../api/client';
import type { FinancialYear } from '../api/client';
import { ApiError } from '../api/error';
import { clearSession } from '../auth/session';
function formatDate(date: string) {
  return new Intl.DateTimeFormat('en-NZ', {
    day: 'numeric',
    month: 'long',
    year: 'numeric',
    timeZone: 'UTC',
  }).format(new Date(`${date}T00:00:00Z`));
}
export function AccountsPage() {
  const navigate = useNavigate();
  const [years, setYears] = useState<FinancialYear[]>([]);
  const [selected, setSelected] = useState<string | null>(null);
  const [detail, setDetail] = useState<FinancialYear | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [loading, setLoading] = useState(true);
  const [directoryAttempt, setDirectoryAttempt] = useState(0);
  const [detailAttempt, setDetailAttempt] = useState(0);
  const handleError = useCallback(
    (error: unknown) => {
      if (error instanceof ApiError && [401, 403].includes(error.status)) {
        clearSession();
        navigate('/', { replace: true });
      } else {
        setError('Unable to load your accounts. Please try again.');
      }
    },
    [navigate],
  );
  useEffect(() => {
    let active = true;
    async function loadYears() {
      setLoading(true);
      setError(null);
      try {
        const response = await apiClient.findFinancialYears();
        if (active) {
          setYears(response.financial_years);
          setSelected(
            (selected) => selected ?? String(response.current_financial_year),
          );
        }
      } catch (error) {
        if (active) {
          handleError(error);
          setLoading(false);
        }
      }
    }
    void loadYears();
    return () => {
      active = false;
    };
  }, [directoryAttempt, handleError]);
  useEffect(() => {
    if (selected === null) {
      return;
    }
    let active = true;
    async function loadYear() {
      setLoading(true);
      setDetail(null);
      setError(null);
      try {
        const response = await apiClient.getFinancialYear(Number(selected));
        if (active) {
          setDetail(response);
        }
      } catch (error) {
        if (active) {
          handleError(error);
        }
      } finally {
        if (active) {
          setLoading(false);
        }
      }
    }
    void loadYear();
    return () => {
      active = false;
    };
  }, [selected, detailAttempt, handleError]);
  function retry() {
    if (selected === null) {
      setDirectoryAttempt((attempt) => attempt + 1);
    } else {
      setDetailAttempt((attempt) => attempt + 1);
    }
  }
  return (
    <Container size="lg" py="lg">
      <Stack gap="xl">
        <div>
          <Title order={1}>Accounts</Title>
          <Text c="dimmed">
            Your financial year, from bank statements to reviewed accounts.
          </Text>
        </div>
        {years.length > 0 && (
          <Select
            label="Financial year"
            value={selected}
            onChange={setSelected}
            allowDeselect={false}
            data={years.map((year) => ({
              value: String(year.financial_year),
              label: `FY${year.financial_year}`,
            }))}
            maw={280}
          />
        )}
        {error && (
          <Alert color="red" role="alert">
            <Stack gap="sm">
              <Text>{error}</Text>
              <Button variant="light" onClick={retry}>
                Try again
              </Button>
            </Stack>
          </Alert>
        )}
        {loading && (
          <Group role="status">
            <Loader size="sm" />
            <Text>Loading accounts…</Text>
          </Group>
        )}
        {!loading && !error && detail && (
          <>
            <Group justify="space-between" align="start">
              <div>
                <Title order={2}>FY{detail.financial_year}</Title>
                <Text c="dimmed">
                  {formatDate(detail.start_date)}–{formatDate(detail.end_date)}
                </Text>
                {detail.reporting_start_date !== detail.start_date && (
                  <Text size="sm" c="dimmed">
                    Trading started {formatDate(detail.reporting_start_date)}
                  </Text>
                )}
              </div>
              <Badge color="gray" variant="light">
                No transactions
              </Badge>
            </Group>
            <Paper withBorder radius="md" p={{ base: 'lg', sm: 48 }}>
              <Stack align="center" ta="center" gap="md">
                <IconFileImport size={36} stroke={1.4} aria-hidden="true" />
                <Title order={2}>Your accounts start with a bank CSV</Title>
                <Text c="dimmed" maw={450}>
                  Import a statement and review its transactions to start
                  building your accounts.
                </Text>
                <Button disabled aria-describedby="import-availability">
                  Import bank CSV
                </Button>
                <Text id="import-availability" size="sm" c="dimmed">
                  Coming next: bank CSV imports.
                </Text>
              </Stack>
            </Paper>
          </>
        )}
      </Stack>
    </Container>
  );
}
