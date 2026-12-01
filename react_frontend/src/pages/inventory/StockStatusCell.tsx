import { Box, Stack, Typography } from '@mui/material';
import { STOCK_STATUS, type StockStatus } from './stockStatus';

export default function StockStatusCell({ status }: { status: StockStatus }) {
  const { label, color } = STOCK_STATUS[status];
  return (
    <Stack direction="row" alignItems="center" spacing={1} sx={{ height: '100%' }} data-testid="stock-status" data-status={status}>
      <Box
        aria-hidden
        data-testid="traffic-light"
        sx={{ width: 12, height: 12, borderRadius: '50%', bgcolor: color, flexShrink: 0 }}
      />
      <Typography variant="body2" component="span">
        {label}
      </Typography>
    </Stack>
  );
}
