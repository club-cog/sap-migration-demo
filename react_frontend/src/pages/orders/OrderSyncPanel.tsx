import { useState } from 'react';
import { useMutation } from '@tanstack/react-query';
import {
  Box,
  Button,
  Chip,
  Paper,
  Stack,
  Table,
  TableBody,
  TableCell,
  TableContainer,
  TableHead,
  TableRow,
  Typography,
} from '@mui/material';
import { api, type Schemas } from '../../api/client';
import { ErrorState, LoadingState } from '../../components/QueryStates';
import JsonInput from './JsonInput';
import { parseJsonArray } from './parseJsonArray';
import { SAMPLE_ORDER_BATCH } from './sampleData';

type OrderStatus = Schemas['OrderStatus'];

const STATUS_COLOR: Record<OrderStatus, 'success' | 'error' | 'info'> = {
  created: 'success',
  failed: 'error',
  validated: 'info',
};

function Totals({ result }: { result: Schemas['OrderSyncBatchResult'] }) {
  const totals = [
    { label: 'Processed', value: result.total_processed, color: 'text.primary' },
    { label: 'Successful', value: result.successful, color: 'success.main' },
    { label: 'Failed', value: result.failed, color: 'error.main' },
  ];
  return (
    <Stack direction="row" spacing={2} aria-label="Batch totals" role="group">
      {totals.map((t) => (
        <Paper key={t.label} variant="outlined" sx={{ px: 3, py: 2, minWidth: 140 }} data-testid={`total-${t.label.toLowerCase()}`}>
          <Typography variant="overline" color="text.secondary">
            {t.label}
          </Typography>
          <Typography variant="h4" color={t.color}>
            {t.value}
          </Typography>
        </Paper>
      ))}
    </Stack>
  );
}

function ResultsTable({ results }: { results: Schemas['OrderSyncResult'][] }) {
  return (
    <TableContainer component={Paper} variant="outlined">
      <Table size="small" aria-label="Per-message results">
        <TableHead>
          <TableRow>
            <TableCell>Message ID</TableCell>
            <TableCell>Status</TableCell>
            <TableCell>Order number / validation errors</TableCell>
          </TableRow>
        </TableHead>
        <TableBody>
          {results.map((r) => (
            <TableRow key={r.message_id}>
              <TableCell sx={{ fontFamily: 'monospace' }}>{r.message_id}</TableCell>
              <TableCell>
                <Chip size="small" label={r.status} color={STATUS_COLOR[r.status]} />
              </TableCell>
              <TableCell>
                {r.order_number && <Typography sx={{ fontFamily: 'monospace' }}>{r.order_number}</Typography>}
                {r.error_messages.length > 0 && (
                  <Box component="ul" sx={{ m: 0, pl: 2, color: 'error.main' }}>
                    {r.error_messages.map((msg) => (
                      <li key={msg}>{msg}</li>
                    ))}
                  </Box>
                )}
              </TableCell>
            </TableRow>
          ))}
        </TableBody>
      </Table>
    </TableContainer>
  );
}

export default function OrderSyncPanel() {
  const [text, setText] = useState(SAMPLE_ORDER_BATCH);
  const [inputError, setInputError] = useState<string>();
  const sync = useMutation({ mutationFn: (messages: Schemas['InboundOrderMessage'][]) => api.syncOrders(messages) });

  const handleChange = (value: string) => {
    setText(value);
    setInputError(undefined);
  };

  const handleSubmit = () => {
    const parsed = parseJsonArray<Schemas['InboundOrderMessage']>(text, 'inbound order messages');
    if (!parsed.ok) {
      setInputError(parsed.error);
      sync.reset();
      return;
    }
    sync.mutate(parsed.value);
  };

  return (
    <Stack spacing={3}>
      <JsonInput
        label="Inbound order messages (JSON array)"
        value={text}
        onChange={handleChange}
        sample={SAMPLE_ORDER_BATCH}
        error={inputError}
      />
      <Box>
        <Button variant="contained" onClick={handleSubmit} disabled={sync.isPending}>
          Sync orders
        </Button>
      </Box>
      {sync.isPending && <LoadingState label="Syncing orders…" />}
      {sync.isError && <ErrorState error={sync.error} />}
      {sync.data && (
        <Stack spacing={2}>
          <Totals result={sync.data} />
          <ResultsTable results={sync.data.results} />
        </Stack>
      )}
    </Stack>
  );
}
