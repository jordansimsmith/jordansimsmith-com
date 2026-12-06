import { useEffect, useState } from 'react';
import { Button, Group, Paper, Stack, Text } from '@mantine/core';
import { Link, useParams } from 'react-router-dom';
import { apiClient } from '../api/client';
import type { SiftDetail } from '../api/client';
import { useGames } from '../GamesProvider';
import { AppShellLayout } from '../layouts/AppShellLayout';
import {
  CollectionLoadingState,
  CollectionMessage,
} from '../components/CollectionSurface';
import { PageHeader } from '../components/PageHeader';
import { SiftProcessingList } from '../components/SiftProcessingList';

export function SiftDetailPage() {
  const { siftId } = useParams<{ siftId: string }>();
  const { getGame } = useGames();
  const [sift, setSift] = useState<SiftDetail | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    let cancelled = false;
    async function loadSift() {
      setLoading(true);
      setSift(null);
      setError(null);
      try {
        const response = await apiClient.getSift(siftId!);
        if (!cancelled) setSift(response);
      } catch (e) {
        if (!cancelled)
          setError(e instanceof Error ? e.message : 'Failed to load sift');
      } finally {
        if (!cancelled) setLoading(false);
      }
    }
    void loadSift();
    return () => {
      cancelled = true;
    };
  }, [siftId]);

  return (
    <AppShellLayout>
      <Stack gap="lg">
        <PageHeader
          title={sift ? (sift.filename ?? sift.sift_id) : 'Sift'}
          description={
            sift
              ? `${getGame(sift.game).display_name} · Created ${new Date(sift.created_at * 1000).toLocaleString(undefined, { dateStyle: 'short', timeStyle: 'short', hour12: true })}`
              : undefined
          }
          actions={
            <Button component={Link} to="/sifts" variant="subtle">
              Back to sifts
            </Button>
          }
        />
        <Paper
          component="section"
          aria-label="Sift summary"
          withBorder
          radius="md"
          p="md"
        >
          {loading && <CollectionLoadingState rows={2} />}
          {!loading && error && (
            <CollectionMessage
              title="Sift could not be loaded"
              description={error}
              tone="error"
            />
          )}
          {!loading && sift && (
            <Group gap="xl" wrap="wrap">
              <Stack gap={4}>
                <Text size="sm" c="dimmed">
                  Cards
                </Text>
                <Text fw={500}>{sift.row_count}</Text>
              </Stack>
              <Stack gap={4}>
                <Text size="sm" c="dimmed">
                  Minimum price
                </Text>
                <Text fw={500}>
                  {sift.price_currency}{' '}
                  {Number(sift.price_threshold).toFixed(2)} or above
                </Text>
              </Stack>
            </Group>
          )}
        </Paper>
        {!loading && sift && (
          <SiftProcessingList key={sift.sift_id} sift={sift} />
        )}
      </Stack>
    </AppShellLayout>
  );
}
