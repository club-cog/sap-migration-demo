import type { ReactNode } from 'react';
import { Box, Card, CardContent, CardHeader, Chip, Stack, Typography } from '@mui/material';
import type { Schemas } from '../../api/client';
import { formatMoney } from './format';

function Field({ label, children }: { label: string; children: ReactNode }) {
  return (
    <Box>
      <Typography variant="caption" color="text.secondary" component="dt">
        {label}
      </Typography>
      <Typography component="dd" sx={{ m: 0 }}>
        {children ?? '—'}
      </Typography>
    </Box>
  );
}

function joinPresent(parts: (string | null)[], separator: string): string | null {
  const present = parts.filter(Boolean);
  return present.length ? present.join(separator) : null;
}

export default function VendorDetailCard({ vendor }: { vendor: Schemas['VendorDetail'] }) {
  const cityLine = joinPresent([vendor.postal_code, vendor.city, vendor.region], ' ');
  const address = joinPresent([vendor.street, cityLine, vendor.country], ', ');

  return (
    <Card component="section" aria-label="Vendor details" sx={{ mb: 3 }}>
      <CardHeader
        title={joinPresent([vendor.name1, vendor.name2], ' ')}
        subheader={`Vendor ${vendor.vendor_number}`}
        action={
          <Stack direction="row" spacing={1}>
            {vendor.is_blocked && <Chip label="Blocked" color="error" size="small" />}
            {vendor.is_deleted && <Chip label="Marked for deletion" color="warning" size="small" />}
          </Stack>
        }
      />
      <CardContent>
        <Box
          component="dl"
          sx={{ m: 0, display: 'grid', gap: 2, gridTemplateColumns: { xs: '1fr', sm: 'repeat(2, 1fr)', md: 'repeat(4, 1fr)' } }}
        >
          <Field label="Address">{address}</Field>
          <Field label="Phone">{vendor.phone}</Field>
          <Field label="Fax">{vendor.fax}</Field>
          <Field label="Email">{vendor.email}</Field>
          <Field label="Payment terms">{vendor.payment_terms}</Field>
          <Field label="Account group">{vendor.account_group}</Field>
          <Field label="Total PO value">{formatMoney(vendor.total_po_value, vendor.currency)}</Field>
          <Field label="Open PO items">{vendor.open_po_count}</Field>
        </Box>
      </CardContent>
    </Card>
  );
}
