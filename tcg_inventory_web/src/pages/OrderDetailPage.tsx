import { useEffect, useState } from 'react';
import {
  Alert,
  Box,
  Button,
  Group,
  Image,
  Modal,
  Paper,
  Skeleton,
  Stack,
  Text,
  TextInput,
  Title,
} from '@mantine/core';
import { IconExternalLink } from '@tabler/icons-react';
import { notifications } from '@mantine/notifications';
import { useNavigate, useParams } from 'react-router-dom';
import { AppShellLayout } from '../layouts/AppShellLayout';
import { OrderStateBadge } from '../components/OrderStateBadge';
import { ConfirmPullModal } from '../components/ConfirmPullModal';
import { CardName } from '../components/CardName';
import { apiClient } from '../api/client';
import type {
  Finish,
  GameId,
  OrderDetail,
  OrderNeighborCard,
  OrderUnit,
} from '../api/client';
import { ListPriceBadge } from '../components/ListPriceBadge';
import { PageHeader } from '../components/PageHeader';
import { formatDeliveryMode } from '../domain/deliveryMode';
import { useGames } from '../GamesProvider';
import classes from './OrderDetailPage.module.css';

const CARD_IMAGE_FALLBACK =
  "data:image/svg+xml,%3Csvg xmlns='http://www.w3.org/2000/svg' width='146' height='204' viewBox='0 0 146 204'%3E%3Crect width='146' height='204' rx='8' fill='%23e9ecef' stroke='%23ced4da'/%3E%3C/svg%3E";
const TRADEME_COURIER_URL =
  'https://www.trademe.co.nz/a/marketplace/book-courier/select';

function unitDescription(
  unit: OrderUnit,
  getFinish: (gameId: GameId, finish: Finish) => string,
): string {
  const parts = [
    `${unit.set_code ? unit.set_code.toUpperCase() : unit.set_name} #${unit.collector_number}`,
    unit.condition,
    getFinish(unit.game, unit.finish),
  ];
  return parts.join(' · ');
}

function neighborDescription(
  card: OrderNeighborCard,
  gameId: GameId,
  getFinish: (gameId: GameId, finish: Finish) => string,
): string {
  const parts = [
    card.name,
    `${card.set_code ? card.set_code.toUpperCase() : card.set_name} #${card.collector_number}`,
    card.condition,
    getFinish(gameId, card.finish),
  ];
  return parts.join(' · ');
}

export function OrderDetailPage() {
  const { orderId } = useParams<{ orderId: string }>();
  return <OrderDetailContent key={orderId} orderId={orderId} />;
}

function OrderDetailContent({ orderId }: { orderId: string | undefined }) {
  const { getFinish, getGame } = useGames();
  const navigate = useNavigate();
  const [order, setOrder] = useState<OrderDetail | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [pollError, setPollError] = useState<string | null>(null);
  const [confirmOpen, setConfirmOpen] = useState(false);
  const [confirming, setConfirming] = useState(false);
  const [trackingOpen, setTrackingOpen] = useState(false);
  const [trackingNumber, setTrackingNumber] = useState('');
  const [submittingFulfillment, setSubmittingFulfillment] = useState(false);
  useEffect(() => {
    if (!orderId) {
      return;
    }
    let cancelled = false;
    const fetchOrder = async () => {
      try {
        const response = await apiClient.getOrder(orderId);
        if (!cancelled) {
          setOrder(response);
        }
      } catch (e) {
        if (!cancelled) {
          setError(e instanceof Error ? e.message : 'Failed to load order');
        }
      } finally {
        if (!cancelled) {
          setLoading(false);
        }
      }
    };

    fetchOrder();
    return () => {
      cancelled = true;
    };
  }, [orderId]);

  const isConfirmingPull = order?.state === 'confirming_pull';
  const isProcessing = isConfirmingPull || order?.state === 'fulfilling';

  useEffect(() => {
    if (!orderId || !isProcessing) {
      return;
    }
    let cancelled = false;
    let timeout: number;
    const pollOrder = async () => {
      try {
        const latest = await apiClient.getOrder(orderId);
        if (!cancelled) {
          setOrder(latest);
          setPollError(null);
        }
      } catch (e) {
        if (!cancelled) {
          setPollError(e instanceof Error ? e.message : 'Failed to load order');
        }
      }
      if (!cancelled) {
        timeout = window.setTimeout(pollOrder, 2000);
      }
    };
    timeout = window.setTimeout(pollOrder, 2000);
    return () => {
      cancelled = true;
      window.clearTimeout(timeout);
    };
  }, [orderId, isProcessing]);

  const showPullLocations = order?.state === 'to_pick';
  const unitsByGame = new Map<string, OrderUnit[]>();
  for (const unit of order?.units ?? []) {
    const gameUnits = unitsByGame.get(unit.game) ?? [];
    gameUnits.push(unit);
    unitsByGame.set(unit.game, gameUnits);
  }

  const handleConfirm = async () => {
    if (!orderId) {
      return;
    }
    setConfirming(true);
    try {
      await apiClient.confirmOrder(orderId);
      const latestOrder = await apiClient.getOrder(orderId);
      setOrder(latestOrder);
      setConfirmOpen(false);
      const pullCompleted =
        latestOrder.state === 'picked' || latestOrder.state === 'fulfilled';
      notifications.show({
        title: pullCompleted ? 'Pull confirmed' : 'Pull confirmation started',
        message: pullCompleted
          ? 'All cards are marked sold.'
          : 'This order will show as picked after its cards are marked sold.',
        color: pullCompleted ? 'green' : 'blue',
      });
    } catch (e) {
      const message = e instanceof Error ? e.message : 'Failed to confirm pull';
      notifications.show({ title: 'Error', message, color: 'red' });
    } finally {
      setConfirming(false);
    }
  };

  const handleFulfill = async (reference?: string) => {
    if (!orderId || order?.state !== 'picked' || submittingFulfillment) {
      return;
    }
    setSubmittingFulfillment(true);
    setPollError(null);
    try {
      await apiClient.fulfillOrder(orderId, reference);
      setTrackingOpen(false);
      setOrder({ ...order, state: 'fulfilling' });
    } catch (e) {
      notifications.show({
        title: 'Error',
        message:
          e instanceof Error ? e.message : 'Failed to submit fulfillment',
        color: 'red',
      });
      try {
        const latestOrder = await apiClient.getOrder(orderId);
        setOrder(latestOrder);
        if (latestOrder.state !== 'picked') {
          setTrackingOpen(false);
        }
      } catch (refreshError) {
        setPollError(
          refreshError instanceof Error
            ? refreshError.message
            : 'Failed to load order',
        );
      }
    } finally {
      setSubmittingFulfillment(false);
    }
  };

  const reference = trackingNumber.trim();
  const trackingTooLong = reference.length > 255;

  return (
    <AppShellLayout>
      <Stack gap="md">
        {loading && (
          <Stack gap="sm">
            <Skeleton height={32} width={280} />
            <Skeleton height={20} width={200} />
            <Skeleton height={20} width={240} />
          </Stack>
        )}
        {!loading && error && (
          <Stack align="flex-start" gap="md">
            <Text c="red">{error}</Text>
            <Button variant="default" onClick={() => navigate('/orders')}>
              Back to orders
            </Button>
          </Stack>
        )}
        {!loading && !error && order && (
          <>
            <PageHeader
              title={`Order ${order.order_id}`}
              description={`Accepted ${new Date(order.accepted_at * 1000).toLocaleString(undefined, { dateStyle: 'short', timeStyle: 'short', hour12: true })}`}
              actions={
                <Button variant="subtle" onClick={() => navigate('/orders')}>
                  Back to orders
                </Button>
              }
            />
            {pollError != null && (
              <Alert color="red" title="Order status could not refresh">
                {pollError}
              </Alert>
            )}
            <Box className={classes.detailGrid}>
              <Stack gap="md" className={classes.detailSupport}>
                <Paper
                  component="section"
                  aria-label="Order summary"
                  withBorder
                  p="md"
                  radius="md"
                >
                  <Stack gap="sm">
                    <Group justify="space-between" gap="sm">
                      <Title order={3} fz="md">
                        Order summary
                      </Title>
                      <OrderStateBadge state={order.state} />
                    </Group>
                    <Stack gap={4} className={classes.numeric}>
                      <Text size="sm" fw={600}>
                        Total ${order.total_price}
                      </Text>
                      {order.items_total_price != null && (
                        <Group gap="xs" align="center">
                          <Text size="sm" c="dimmed">
                            Offered ${order.items_total_price}
                            {order.listed_total_price != null &&
                              ` · Listed $${order.listed_total_price}`}
                          </Text>
                          {order.listed_total_price != null && (
                            <ListPriceBadge
                              offered={order.items_total_price}
                              listed={order.listed_total_price}
                            />
                          )}
                        </Group>
                      )}
                    </Stack>
                  </Stack>
                </Paper>
                <Paper
                  component="section"
                  aria-label="Delivery"
                  withBorder
                  p="md"
                  radius="md"
                >
                  <Stack gap="sm">
                    <Title order={3} fz="md">
                      Delivery
                    </Title>
                    <Stack gap={4}>
                      {order.buyer_name != null && (
                        <Text fw={500}>{order.buyer_name}</Text>
                      )}
                      {order.buyer_address != null && (
                        <Text size="sm" style={{ whiteSpace: 'pre-wrap' }}>
                          {order.buyer_address}
                        </Text>
                      )}
                      <Text size="sm" c="dimmed">
                        {order.postage_option ??
                          formatDeliveryMode(order.delivery_mode)}
                      </Text>
                      {order.tracking_number != null && (
                        <Text size="sm" style={{ overflowWrap: 'anywhere' }}>
                          Tracking number: {order.tracking_number}
                        </Text>
                      )}
                    </Stack>
                  </Stack>
                </Paper>
                <Paper
                  component="section"
                  aria-label="Order actions"
                  withBorder
                  p="md"
                  radius="md"
                >
                  <Stack gap="sm">
                    <Title order={3} fz="md">
                      Order actions
                    </Title>
                    <Stack gap="xs">
                      <Button
                        component="a"
                        href={`https://www.fetchtcg.com/profile/sales/${encodeURIComponent(order.order_id)}`}
                        target="_blank"
                        rel="noopener noreferrer"
                        variant="default"
                        fullWidth
                        justify="space-between"
                        rightSection={<IconExternalLink size={16} />}
                      >
                        View in FetchTCG
                      </Button>
                      {order.delivery_mode === 'DELIVERY' &&
                        (order.state === 'picked' ||
                          (order.state === 'fulfilled' &&
                            order.tracking_number == null)) && (
                          <Button
                            component="a"
                            href={TRADEME_COURIER_URL}
                            target="_blank"
                            rel="noopener noreferrer"
                            variant="default"
                            fullWidth
                            justify="space-between"
                            rightSection={<IconExternalLink size={16} />}
                          >
                            Book a courier
                          </Button>
                        )}
                      {order.state === 'picked' &&
                        order.delivery_mode === 'DELIVERY' && (
                          <Button
                            fullWidth
                            onClick={() => {
                              setTrackingNumber('');
                              setTrackingOpen(true);
                            }}
                          >
                            Add tracking
                          </Button>
                        )}
                      {order.state === 'picked' &&
                        order.delivery_mode === 'PICKUP' && (
                          <Button
                            fullWidth
                            loading={submittingFulfillment}
                            onClick={() => void handleFulfill()}
                          >
                            Mark collected
                          </Button>
                        )}
                    </Stack>
                  </Stack>
                </Paper>
              </Stack>
              <Paper
                component="section"
                aria-label={
                  order.state === 'to_pick' || isConfirmingPull
                    ? 'Pull sheet'
                    : 'Cards'
                }
                className={classes.pullSurface}
                withBorder
                radius="md"
              >
                <Box p="md" className={classes.pullHeader}>
                  <Group justify="space-between" align="baseline" gap="sm">
                    <Title order={3} fz="md">
                      {order.state === 'to_pick' ? 'Pull sheet' : 'Cards'}
                    </Title>
                    <Text size="xs" c="dimmed" className={classes.numeric}>
                      {order.unit_count}{' '}
                      {order.unit_count === 1 ? 'card' : 'cards'}
                      {showPullLocations && ' · location order'}
                    </Text>
                  </Group>
                  {isConfirmingPull && (
                    <Text size="sm" c="dimmed">
                      Pull confirmation is processing. This page will update
                      when all cards are marked sold.
                    </Text>
                  )}
                </Box>
                {[...unitsByGame].map(([game, units]) => (
                  <Box
                    key={game}
                    component="section"
                    aria-label={getGame(game).display_name}
                  >
                    <Box px="md" py="xs" className={classes.gameHeader}>
                      <Text size="sm" fw={600}>
                        {getGame(game).display_name}
                      </Text>
                    </Box>
                    {units.map((unit) => (
                      <Box
                        key={`${unit.game}:${unit.sequence_number}`}
                        className={classes.pullRow}
                      >
                        <Box className={classes.pullImage}>
                          <Image
                            src={unit.image_urls.small ?? CARD_IMAGE_FALLBACK}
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
                        <Group
                          className={classes.pullPosition}
                          align="baseline"
                          wrap="nowrap"
                          gap="xs"
                        >
                          <Text fz={26} fw={700} className={classes.location}>
                            {showPullLocations
                              ? unit.current_location
                              : unit.location}
                          </Text>
                          {showPullLocations &&
                            unit.current_location !== unit.location && (
                              <Text
                                size="sm"
                                c="dimmed"
                                td="line-through"
                                className={classes.location}
                              >
                                {unit.location}
                              </Text>
                            )}
                        </Group>
                        <Stack gap={2} className={classes.pullCard}>
                          <Text>
                            <CardName
                              name={unit.name}
                              gameId={unit.game}
                              finishId={unit.finish}
                            />
                          </Text>
                          <Text size="sm" c="dimmed">
                            {unitDescription(unit, getFinish)}
                          </Text>
                        </Stack>
                        {unit.price != null && (
                          <Text
                            fw={600}
                            className={`${classes.pullPrice} ${classes.location}`}
                          >
                            ${unit.price}
                          </Text>
                        )}
                        {showPullLocations &&
                          (unit.previous_card != null ||
                            unit.next_card != null) && (
                            <Stack gap={2} className={classes.neighbors}>
                              {unit.previous_card != null && (
                                <Text size="xs" c="dimmed">
                                  Prev ·{' '}
                                  {neighborDescription(
                                    unit.previous_card,
                                    unit.game,
                                    getFinish,
                                  )}
                                </Text>
                              )}
                              {unit.next_card != null && (
                                <Text size="xs" c="dimmed">
                                  Next ·{' '}
                                  {neighborDescription(
                                    unit.next_card,
                                    unit.game,
                                    getFinish,
                                  )}
                                </Text>
                              )}
                            </Stack>
                          )}
                      </Box>
                    ))}
                  </Box>
                ))}
                {order.state === 'to_pick' && (
                  <Box p="md" className={classes.pullFooter}>
                    <Button onClick={() => setConfirmOpen(true)}>
                      Confirm pull
                    </Button>
                  </Box>
                )}
              </Paper>
            </Box>
            <Modal
              opened={trackingOpen}
              onClose={() => {
                if (!submittingFulfillment) {
                  setTrackingOpen(false);
                }
              }}
              closeButtonProps={{ disabled: submittingFulfillment }}
              title="Send tracking"
              centered
            >
              <form
                onSubmit={(event) => {
                  event.preventDefault();
                  if (reference && !trackingTooLong) {
                    void handleFulfill(reference);
                  }
                }}
              >
                <TextInput
                  label="Tracking number"
                  value={trackingNumber}
                  onChange={(event) =>
                    setTrackingNumber(event.currentTarget.value)
                  }
                  disabled={submittingFulfillment}
                  error={trackingTooLong && 'Use at most 255 characters'}
                  mb="lg"
                  data-autofocus
                />
                <Group justify="flex-end">
                  <Button
                    variant="default"
                    onClick={() => setTrackingOpen(false)}
                    disabled={submittingFulfillment}
                  >
                    Cancel
                  </Button>
                  <Button
                    type="submit"
                    loading={submittingFulfillment}
                    disabled={!reference || trackingTooLong}
                  >
                    Send tracking
                  </Button>
                </Group>
              </form>
            </Modal>
            <ConfirmPullModal
              opened={confirmOpen}
              unitCount={order.unit_count}
              loading={confirming}
              onCancel={() => setConfirmOpen(false)}
              onConfirm={handleConfirm}
            />
          </>
        )}
      </Stack>
    </AppShellLayout>
  );
}
