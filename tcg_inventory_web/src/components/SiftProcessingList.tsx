import { useState } from 'react';
import {
  Badge,
  Box,
  Group,
  Image,
  Paper,
  Stack,
  Switch,
  Text,
} from '@mantine/core';
import type { SiftDetail } from '../api/client';
import { getSiftView } from '../domain/sift';
import { formatSetNumber } from '../domain/card-label';
import { useGames } from '../GamesProvider';
import { CardName } from './CardName';
import { CollectionMessage } from './CollectionSurface';
import classes from './SiftProcessingList.module.css';

const CARD_IMAGE_FALLBACK =
  "data:image/svg+xml,%3Csvg xmlns='http://www.w3.org/2000/svg' width='146' height='204' viewBox='0 0 146 204'%3E%3Crect width='146' height='204' rx='8' fill='%23e9ecef' stroke='%23ced4da'/%3E%3C/svg%3E";

export function SiftProcessingList({ sift }: { sift: SiftDetail }) {
  const { getFinish } = useGames();
  const [showAll, setShowAll] = useState(false);
  const { counts, entries } = getSiftView(sift, showAll);

  return (
    <Paper
      component="section"
      aria-label="Sift processing"
      withBorder
      radius="md"
      className={classes.surface}
    >
      <Box className={classes.toolbar}>
        <Group justify="space-between" gap="sm" wrap="wrap">
          <Group gap="md" wrap="wrap" aria-label="Sift counts">
            <Text size="sm" fw={500}>
              {counts.matching} to pull
            </Text>
            <Text size="sm" c="dimmed">
              {counts.excluded} excluded
            </Text>
            <Text size="sm" c={counts.unpriced > 0 ? 'yellow.9' : 'dimmed'}>
              {counts.unpriced} unpriced
            </Text>
          </Group>
          <Switch
            label="Show all"
            checked={showAll}
            onChange={(event) => setShowAll(event.currentTarget.checked)}
          />
        </Group>
      </Box>
      {counts.matching === 0 && (
        <CollectionMessage
          title="No cards meet the threshold"
          description={
            counts.unpriced > 0
              ? 'Check the unpriced cards manually.'
              : 'All cards in this stack are below the minimum price.'
          }
        />
      )}
      <Box component="ol" aria-label="Sift cards" className={classes.list}>
        {entries.map((entry) => {
          if (entry.type === 'skip') {
            const count = entry.throughPosition - entry.fromPosition + 1;
            return (
              <Box
                component="li"
                key={`skip-${entry.fromPosition}`}
                className={classes.skip}
              >
                <Text size="sm" fw={500}>
                  Skip {count} {count === 1 ? 'card' : 'cards'}
                </Text>
                <Text size="sm" c="dimmed">
                  {count === 1
                    ? `Position ${entry.fromPosition}`
                    : `Positions ${entry.fromPosition}–${entry.throughPosition}`}
                </Text>
              </Box>
            );
          }
          const { row, state } = entry;
          return (
            <Box
              component="li"
              key={row.position}
              aria-label={`Card ${row.position}: ${row.name}`}
              data-sift-state={state}
              className={classes.row}
            >
              <Box className={classes.image}>
                <Image
                  src={row.image_urls.small ?? CARD_IMAGE_FALLBACK}
                  fallbackSrc={CARD_IMAGE_FALLBACK}
                  alt=""
                  fit="contain"
                  w="100%"
                  h="100%"
                  loading="lazy"
                  decoding="async"
                  fetchPriority="low"
                  radius="sm"
                />
              </Box>
              <Stack gap={2} className={classes.card}>
                <Group gap="xs">
                  <CardName
                    name={row.name}
                    gameId={sift.game}
                    finishId={row.finish}
                    highlight={state === 'pull'}
                  />
                  <Badge
                    variant="light"
                    color={
                      state === 'review'
                        ? 'yellow'
                        : state === 'pull'
                          ? 'green'
                          : 'gray'
                    }
                  >
                    {state === 'review'
                      ? 'Review'
                      : state === 'pull'
                        ? 'Pull'
                        : 'Excluded'}
                  </Badge>
                </Group>
                <Text size="sm" c="dimmed">
                  {row.set_name}
                </Text>
                <Text size="sm" c="dimmed">
                  {formatSetNumber(row.set_code, row.collector_number)} ·{' '}
                  {getFinish(sift.game, row.finish)}
                </Text>
                <Text size="sm" c="dimmed" className={classes.numeric}>
                  Position {row.position}
                </Text>
              </Stack>
              <Text
                className={classes.price}
                c={state === 'review' ? 'yellow.9' : undefined}
              >
                {row.purchase_price === null
                  ? 'Price unavailable'
                  : `${sift.price_currency} ${Number(row.purchase_price).toFixed(2)}`}
              </Text>
            </Box>
          );
        })}
      </Box>
    </Paper>
  );
}
