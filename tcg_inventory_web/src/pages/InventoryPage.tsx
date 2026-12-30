import { useEffect, useRef, useState } from 'react';
import { Button, Group, Stack, Tabs, TextInput } from '@mantine/core';
import { notifications } from '@mantine/notifications';
import { useNavigate, useSearchParams } from 'react-router-dom';
import { AppShellLayout } from '../layouts/AppShellLayout';
import {
  CollectionLoadingState,
  CollectionMessage,
  CollectionSurface,
} from '../components/CollectionSurface';
import { PageHeader } from '../components/PageHeader';
import { SkuTable } from '../components/SkuTable';
import { apiClient } from '../api/client';
import type { FindSkusParams, Game, GameId, Sku } from '../api/client';
import { useGames } from '../GamesProvider';

function InventoryGameSection({
  game,
  active,
  search,
  onSearchChange,
}: {
  game: Game;
  active: boolean;
  search: string;
  onSearchChange: (search: string) => void;
}) {
  const navigate = useNavigate();
  const [skus, setSkus] = useState<Sku[]>([]);
  const [nextContinuation, setNextContinuation] = useState<string | null>(null);
  const [debouncedSearch, setDebouncedSearch] = useState(search);
  const [loading, setLoading] = useState(true);
  const [loadingMore, setLoadingMore] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const searchInputRef = useRef<HTMLInputElement>(null);
  const requestIdRef = useRef(0);

  const openSku = (sku: Sku) => {
    navigate(`/inventory/${encodeURIComponent(sku.sku_id)}`);
  };

  useEffect(() => {
    if (!active) {
      return;
    }

    const handleKeyDown = (event: KeyboardEvent) => {
      if (event.key !== '/' || event.metaKey || event.ctrlKey || event.altKey) {
        return;
      }

      const target = event.target;
      if (
        target instanceof HTMLInputElement ||
        target instanceof HTMLTextAreaElement ||
        target instanceof HTMLSelectElement ||
        (target instanceof HTMLElement &&
          (target.isContentEditable ||
            target.closest('button, a, [role="button"], [role="link"]') !=
              null))
      ) {
        return;
      }

      event.preventDefault();
      searchInputRef.current?.focus();
      searchInputRef.current?.select();
    };

    window.addEventListener('keydown', handleKeyDown);
    return () => window.removeEventListener('keydown', handleKeyDown);
  }, [active]);

  useEffect(() => {
    const timer = setTimeout(() => setDebouncedSearch(search), 300);
    return () => clearTimeout(timer);
  }, [search]);

  useEffect(() => {
    if (!active) {
      requestIdRef.current += 1;
      return;
    }

    const requestId = ++requestIdRef.current;
    setLoading(true);
    setNextContinuation(null);
    const fetchSkus = async () => {
      const params: FindSkusParams = {
        game: game.id,
        search: debouncedSearch || undefined,
      };
      try {
        const response = await apiClient.findSkus(params);
        if (requestId !== requestIdRef.current) {
          return;
        }
        setSkus(response.skus);
        setNextContinuation(response.next_continuation);
        setError(null);
      } catch (e) {
        if (requestId !== requestIdRef.current) {
          return;
        }
        const message = e instanceof Error ? e.message : 'Failed to load SKUs';
        setError(message);
        notifications.show({ title: 'Error', message, color: 'red' });
      } finally {
        if (requestId === requestIdRef.current) {
          setLoading(false);
        }
      }
    };

    fetchSkus();
  }, [active, debouncedSearch, game.id]);

  const handleLoadMore = async () => {
    if (!nextContinuation) {
      return;
    }
    setLoadingMore(true);
    try {
      const response = await apiClient.findSkus({
        game: game.id,
        search: debouncedSearch || undefined,
        continuation: nextContinuation,
      });
      setSkus((previous) => [...previous, ...response.skus]);
      setNextContinuation(response.next_continuation);
    } catch (e) {
      const message =
        e instanceof Error ? e.message : 'Failed to load more SKUs';
      notifications.show({ title: 'Error', message, color: 'red' });
    } finally {
      setLoadingMore(false);
    }
  };

  return (
    <CollectionSurface
      ariaLabel={`${game.display_name} inventory`}
      toolbar={
        <TextInput
          ref={searchInputRef}
          value={search}
          onChange={(event) => onSearchChange(event.currentTarget.value)}
          label={`Search ${game.display_name} inventory`}
          placeholder="Card name, / to focus"
          maw={400}
        />
      }
      footer={
        nextContinuation ? (
          <Group justify="flex-start">
            <Button
              variant="default"
              onClick={handleLoadMore}
              loading={loadingMore}
            >
              Load more
            </Button>
          </Group>
        ) : undefined
      }
    >
      {loading && <CollectionLoadingState />}
      {!loading && error && (
        <CollectionMessage
          title="Inventory could not be loaded"
          description={error}
          tone="error"
        />
      )}
      {!loading && !error && skus.length === 0 && (
        <CollectionMessage
          title="No SKUs found."
          description="Try a different card name."
        />
      )}
      {!loading && !error && skus.length > 0 && (
        <SkuTable skus={skus} onOpen={openSku} />
      )}
    </CollectionSurface>
  );
}

export function InventoryPage() {
  const { games } = useGames();
  const [searchParams, setSearchParams] = useSearchParams();
  const selectedGame = searchParams.get('game');
  const activeGame =
    games.find((game) => game.id === selectedGame)?.id ?? games[0].id;
  const search = searchParams.get('search') ?? '';

  const updateParams = (game: GameId, query: string) => {
    const params = new URLSearchParams(searchParams);
    params.set('game', game);
    if (query) {
      params.set('search', query);
    } else {
      params.delete('search');
    }
    setSearchParams(params, { replace: true });
  };

  return (
    <AppShellLayout>
      <Stack gap="lg">
        <PageHeader
          title="Inventory"
          description="Find stock by card name and open a printing to view its units and locations."
        />
        <Tabs
          value={activeGame}
          onChange={(value) => {
            if (value) {
              updateParams(value as GameId, '');
            }
          }}
        >
          <Tabs.List aria-label="Inventory game">
            {games.map((game) => (
              <Tabs.Tab key={game.id} value={game.id}>
                {game.display_name}
              </Tabs.Tab>
            ))}
          </Tabs.List>
          {games.map((game) => (
            <Tabs.Panel key={game.id} value={game.id} pt="sm">
              {activeGame === game.id && (
                <InventoryGameSection
                  game={game}
                  active
                  search={search}
                  onSearchChange={(query) => updateParams(game.id, query)}
                />
              )}
            </Tabs.Panel>
          ))}
        </Tabs>
      </Stack>
    </AppShellLayout>
  );
}
