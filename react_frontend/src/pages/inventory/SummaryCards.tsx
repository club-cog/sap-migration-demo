import { Card, CardContent, Grid, Typography } from '@mui/material';
import type { Schemas } from '../../api/client';
import { formatCurrency, formatNumber } from './format';

export default function SummaryCards({
  summary,
  currency,
}: {
  summary: Schemas['InventoryReportSummary'];
  currency: string;
}) {
  const cards = [
    { label: 'Critical', value: formatNumber(summary.critical_count), color: 'error.main' },
    { label: 'Warning', value: formatNumber(summary.warning_count), color: 'warning.main' },
    { label: 'Healthy', value: formatNumber(summary.healthy_count), color: 'success.main' },
    { label: 'Below reorder point', value: formatNumber(summary.materials_below_reorder) },
    { label: 'Stale materials', value: formatNumber(summary.stale_materials) },
    { label: 'Total stock value', value: formatCurrency(summary.total_stock_value, currency) },
  ];
  return (
    <Grid container spacing={2} sx={{ mb: 3 }} component="section" aria-label="Summary">
      {cards.map(({ label, value, color }) => (
        <Grid key={label} size={{ xs: 6, sm: 4, lg: 2 }}>
          <Card variant="outlined" sx={{ height: '100%', borderTop: 4, borderTopColor: color ?? 'divider' }}>
            <CardContent>
              <Typography variant="body2" color="text.secondary">
                {label}
              </Typography>
              <Typography variant="h5" component="p" data-testid={`summary-${label}`}>
                {value}
              </Typography>
            </CardContent>
          </Card>
        </Grid>
      ))}
    </Grid>
  );
}
