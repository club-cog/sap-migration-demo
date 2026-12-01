import type { ReactNode } from 'react';
import { Alert, AlertTitle, Box, Button, CircularProgress, Stack, Typography } from '@mui/material';
import InboxOutlinedIcon from '@mui/icons-material/InboxOutlined';
import { ApiError } from '../api/client';

export function LoadingState({ label = 'Loading…' }: { label?: string }) {
  return (
    <Stack role="status" alignItems="center" spacing={2} sx={{ py: 6 }}>
      <CircularProgress aria-hidden />
      <Typography color="text.secondary">{label}</Typography>
    </Stack>
  );
}

export function EmptyState({ title = 'No results', children }: { title?: string; children?: ReactNode }) {
  return (
    <Stack alignItems="center" spacing={1} sx={{ py: 6 }} data-testid="empty-state">
      <InboxOutlinedIcon color="disabled" fontSize="large" />
      <Typography variant="h6">{title}</Typography>
      {children && <Typography color="text.secondary">{children}</Typography>}
    </Stack>
  );
}

function errorTitle(error: unknown): string {
  if (error instanceof ApiError) {
    if (error.status === 404) return 'Not found';
    if (error.status === 403) return 'Not authorized';
    if (error.status === 400) return 'Invalid request';
    return `Request failed (HTTP ${error.status})`;
  }
  return 'Something went wrong';
}

export function ErrorState({ error, onRetry }: { error: unknown; onRetry?: () => void }) {
  const message = error instanceof Error ? error.message : String(error);
  const details = error instanceof ApiError ? error.details : [];
  return (
    <Alert
      severity="error"
      action={
        onRetry && (
          <Button color="inherit" size="small" onClick={onRetry}>
            Retry
          </Button>
        )
      }
    >
      <AlertTitle>{errorTitle(error)}</AlertTitle>
      {message}
      {details.length > 0 && (
        <Box component="ul" sx={{ m: 0, mt: 1, pl: 2 }}>
          {details.map((detail) => (
            <li key={detail}>{detail}</li>
          ))}
        </Box>
      )}
    </Alert>
  );
}
