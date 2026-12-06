import { Anchor, Table } from '@mantine/core';
import { Link } from 'react-router-dom';
import type { SiftSummary } from '../api/client';
import { useGames } from '../GamesProvider';
import classes from './CollectionTable.module.css';

interface SiftTableProps {
  sifts: SiftSummary[];
  onOpen: (sift: SiftSummary) => void;
}

export function SiftTable({ sifts, onOpen }: SiftTableProps) {
  const { getGame } = useGames();

  return (
    <Table
      highlightOnHover
      verticalSpacing={4}
      horizontalSpacing="sm"
      fz="sm"
      className={`${classes.table} ${classes.sifts}`}
    >
      <Table.Thead>
        <Table.Tr>
          <Table.Th>Sift</Table.Th>
          <Table.Th>Game</Table.Th>
          <Table.Th ta="right">Cards</Table.Th>
          <Table.Th ta="right">Minimum price</Table.Th>
          <Table.Th>Created</Table.Th>
        </Table.Tr>
      </Table.Thead>
      <Table.Tbody>
        {sifts.map((sift) => (
          <Table.Tr
            key={sift.sift_id}
            onClick={() => onOpen(sift)}
            style={{ cursor: 'pointer' }}
          >
            <Table.Td data-field="filename" fw={500}>
              <Anchor
                component={Link}
                to={`/sifts/${encodeURIComponent(sift.sift_id)}`}
                size="sm"
                c="inherit"
                underline="never"
                onClick={(event) => event.stopPropagation()}
              >
                {sift.filename ?? sift.sift_id}
              </Anchor>
            </Table.Td>
            <Table.Td data-field="game" data-label="Game">
              {getGame(sift.game).display_name}
            </Table.Td>
            <Table.Td data-field="cards" data-label="Cards" ta="right">
              {sift.row_count}
            </Table.Td>
            <Table.Td data-field="price" data-label="Minimum price" ta="right">
              {sift.price_currency} {Number(sift.price_threshold).toFixed(2)}
            </Table.Td>
            <Table.Td data-field="created" data-label="Created">
              {new Date(sift.created_at * 1000).toLocaleString(undefined, {
                dateStyle: 'short',
                timeStyle: 'short',
                hour12: true,
              })}
            </Table.Td>
          </Table.Tr>
        ))}
      </Table.Tbody>
    </Table>
  );
}
