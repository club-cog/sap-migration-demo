import { useState, type FormEvent } from 'react';
import { Button, Paper, Stack, TextField } from '@mui/material';
import SearchIcon from '@mui/icons-material/Search';
import type { Schemas } from '../../api/client';

type Props = {
  onSubmit: (request: Schemas['VendorLookupRequest']) => void;
  submitting?: boolean;
};

export default function VendorLookupForm({ onSubmit, submitting = false }: Props) {
  const [vendorNumber, setVendorNumber] = useState('');
  const [companyCode, setCompanyCode] = useState('1000');
  const [dateFrom, setDateFrom] = useState('');
  const [maxPoItems, setMaxPoItems] = useState('50');

  function handleSubmit(event: FormEvent) {
    event.preventDefault();
    onSubmit({
      vendor_number: vendorNumber.trim(),
      company_code: companyCode.trim(),
      date_from: dateFrom || null,
      max_po_items: Number(maxPoItems),
    });
  }

  return (
    <Paper component="form" aria-label="Vendor lookup" onSubmit={handleSubmit} sx={{ p: 2, mb: 3 }}>
      <Stack direction={{ xs: 'column', md: 'row' }} spacing={2} alignItems={{ md: 'center' }}>
        <TextField
          label="Vendor number"
          value={vendorNumber}
          onChange={(e) => setVendorNumber(e.target.value)}
          required
          size="small"
          slotProps={{ htmlInput: { maxLength: 10 } }}
        />
        <TextField
          label="Company code"
          value={companyCode}
          onChange={(e) => setCompanyCode(e.target.value)}
          required
          size="small"
          slotProps={{ htmlInput: { maxLength: 4 } }}
        />
        <TextField
          label="Date from"
          type="date"
          value={dateFrom}
          onChange={(e) => setDateFrom(e.target.value)}
          size="small"
          helperText="Defaults to 12 months ago"
          slotProps={{ inputLabel: { shrink: true } }}
        />
        <TextField
          label="Max PO items"
          type="number"
          value={maxPoItems}
          onChange={(e) => setMaxPoItems(e.target.value)}
          required
          size="small"
          sx={{ minWidth: 140 }}
          slotProps={{ htmlInput: { min: 1, max: 500 } }}
        />
        <Button type="submit" variant="contained" startIcon={<SearchIcon />} disabled={submitting}>
          Look up
        </Button>
      </Stack>
    </Paper>
  );
}
