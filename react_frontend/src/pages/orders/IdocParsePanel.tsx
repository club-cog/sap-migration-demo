import { useState, type ReactNode } from 'react';
import { useMutation } from '@tanstack/react-query';
import {
  Box,
  Button,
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
import { SAMPLE_IDOC_SEGMENTS } from './sampleData';

type OrderHeader = Schemas['OrderHeader'];

const HEADER_FIELDS: { field: keyof OrderHeader; label: string; source: string }[] = [
  { field: 'document_type', label: 'Document type', source: 'E1EDK01-BSART' },
  { field: 'currency', label: 'Currency', source: 'E1EDK01-CURCY' },
  { field: 'sales_org', label: 'Sales org', source: 'E1EDK01-SALES_ORG' },
  { field: 'distribution_channel', label: 'Distribution channel', source: 'E1EDK01-DISTR_CHAN' },
  { field: 'division', label: 'Division', source: 'E1EDK01-DIVISION' },
  { field: 'sold_to_party', label: 'Sold-to party', source: 'E1EDKA1 PARVW=AG' },
  { field: 'ship_to_party', label: 'Ship-to party', source: 'E1EDKA1 PARVW=WE' },
  { field: 'requested_delivery_date', label: 'Requested delivery date', source: 'E1EDK03 IDDAT=012' },
  { field: 'customer_po_date', label: 'Customer PO date', source: 'E1EDK03 IDDAT=022' },
  { field: 'pricing_date', label: 'Pricing date', source: 'E1EDK03 IDDAT=026' },
];

const PARTNER_ROLE_LABEL: Record<Schemas['PartnerRole'], string> = {
  AG: 'Sold-to',
  WE: 'Ship-to',
  RE: 'Bill-to',
  RG: 'Payer',
};

const display = (value: unknown) => (value === null || value === undefined || value === '' ? '—' : String(value));

function Section({ title, children }: { title: string; children: ReactNode }) {
  return (
    <Stack spacing={1}>
      <Typography variant="h6" component="h3">
        {title}
      </Typography>
      {children}
    </Stack>
  );
}

function OrderHeaderView({ order }: { order: OrderHeader }) {
  return (
    <Stack spacing={3}>
      <Section title="Header">
        <TableContainer component={Paper} variant="outlined">
          <Table size="small" aria-label="Order header">
            <TableHead>
              <TableRow>
                <TableCell>Field</TableCell>
                <TableCell>Value</TableCell>
                <TableCell>Source segment</TableCell>
              </TableRow>
            </TableHead>
            <TableBody>
              {HEADER_FIELDS.map(({ field, label, source }) => (
                <TableRow key={field}>
                  <TableCell>
                    {label} <Typography component="span" variant="caption" color="text.secondary">({field})</Typography>
                  </TableCell>
                  <TableCell sx={{ fontFamily: 'monospace' }}>{display(order[field])}</TableCell>
                  <TableCell sx={{ fontFamily: 'monospace', color: 'text.secondary' }}>{source}</TableCell>
                </TableRow>
              ))}
            </TableBody>
          </Table>
        </TableContainer>
      </Section>

      <Section title={`Partners (${order.partners.length}) — E1EDKA1`}>
        <TableContainer component={Paper} variant="outlined">
          <Table size="small" aria-label="Partners">
            <TableHead>
              <TableRow>
                <TableCell>Role (PARVW)</TableCell>
                <TableCell>Partner number (PARTN)</TableCell>
              </TableRow>
            </TableHead>
            <TableBody>
              {order.partners.map((p) => (
                <TableRow key={`${p.role}-${p.number}`}>
                  <TableCell>
                    {p.role} — {PARTNER_ROLE_LABEL[p.role]}
                  </TableCell>
                  <TableCell sx={{ fontFamily: 'monospace' }}>{p.number}</TableCell>
                </TableRow>
              ))}
            </TableBody>
          </Table>
        </TableContainer>
      </Section>

      <Section title={`Items (${order.items.length}) — E1EDP01 + E1EDP19`}>
        <TableContainer component={Paper} variant="outlined">
          <Table size="small" aria-label="Items">
            <TableHead>
              <TableRow>
                <TableCell>Item (POSEX)</TableCell>
                <TableCell>Material (E1EDP19 QUALF=002)</TableCell>
                <TableCell>Customer material (QUALF=003)</TableCell>
                <TableCell align="right">Quantity (MENGE)</TableCell>
                <TableCell>UoM (MENEE)</TableCell>
                <TableCell align="right">Net price (VPREI)</TableCell>
                <TableCell>Plant</TableCell>
                <TableCell>Category (PSTYV)</TableCell>
              </TableRow>
            </TableHead>
            <TableBody>
              {order.items.map((item) => (
                <TableRow key={item.item_number}>
                  <TableCell sx={{ fontFamily: 'monospace' }}>{item.item_number}</TableCell>
                  <TableCell sx={{ fontFamily: 'monospace' }}>{display(item.material_number)}</TableCell>
                  <TableCell sx={{ fontFamily: 'monospace' }}>{display(item.customer_material)}</TableCell>
                  <TableCell align="right">{item.quantity}</TableCell>
                  <TableCell>{item.unit_of_measure}</TableCell>
                  <TableCell align="right">
                    {item.net_price} {order.currency}
                  </TableCell>
                  <TableCell>{display(item.plant)}</TableCell>
                  <TableCell>{display(item.item_category)}</TableCell>
                </TableRow>
              ))}
            </TableBody>
          </Table>
        </TableContainer>
      </Section>
    </Stack>
  );
}

export default function IdocParsePanel() {
  const [text, setText] = useState(SAMPLE_IDOC_SEGMENTS);
  const [inputError, setInputError] = useState<string>();
  const parse = useMutation({ mutationFn: (segments: Schemas['IdocSegment'][]) => api.parseIdocSegments(segments) });

  const handleChange = (value: string) => {
    setText(value);
    setInputError(undefined);
  };

  const handleSubmit = () => {
    const parsed = parseJsonArray<Schemas['IdocSegment']>(text, 'IDoc segments');
    if (!parsed.ok) {
      setInputError(parsed.error);
      parse.reset();
      return;
    }
    parse.mutate(parsed.value);
  };

  return (
    <Stack spacing={3}>
      <JsonInput
        label="Raw ORDERS05 IDoc segments (JSON array)"
        value={text}
        onChange={handleChange}
        sample={SAMPLE_IDOC_SEGMENTS}
        error={inputError}
      />
      <Box>
        <Button variant="contained" onClick={handleSubmit} disabled={parse.isPending}>
          Parse segments
        </Button>
      </Box>
      {parse.isPending && <LoadingState label="Parsing segments…" />}
      {parse.isError && <ErrorState error={parse.error} />}
      {parse.data && <OrderHeaderView order={parse.data} />}
    </Stack>
  );
}
