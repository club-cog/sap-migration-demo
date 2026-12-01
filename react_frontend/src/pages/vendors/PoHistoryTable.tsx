import { useMemo } from 'react';
import { Chip, Paper, Table, TableBody, TableCell, TableContainer, TableHead, TableRow, Typography } from '@mui/material';
import type { Schemas } from '../../api/client';
import { EmptyState } from '../../components/QueryStates';
import { formatMoney } from './format';

export default function PoHistoryTable({ items }: { items: Schemas['PurchaseOrderItem'][] }) {
  const sorted = useMemo(() => [...items].sort((a, b) => b.po_date.localeCompare(a.po_date)), [items]);

  return (
    <Paper component="section" aria-label="Purchase order history">
      <Typography variant="h6" component="h3" sx={{ px: 2, pt: 2 }}>
        Purchase order history
      </Typography>
      {sorted.length === 0 ? (
        <EmptyState title="No purchase orders">No PO items in the selected date range.</EmptyState>
      ) : (
        <TableContainer>
          <Table size="small" aria-label="Purchase order history">
            <TableHead>
              <TableRow>
                <TableCell>PO date</TableCell>
                <TableCell>PO / item</TableCell>
                <TableCell>Material</TableCell>
                <TableCell>Description</TableCell>
                <TableCell align="right">Quantity</TableCell>
                <TableCell align="right">Net price</TableCell>
                <TableCell>Delivery</TableCell>
              </TableRow>
            </TableHead>
            <TableBody>
              {sorted.map((item) => (
                <TableRow key={`${item.po_number}-${item.po_item}`}>
                  <TableCell>{item.po_date}</TableCell>
                  <TableCell>
                    {item.po_number} / {item.po_item}
                  </TableCell>
                  <TableCell>{item.material_number ?? '—'}</TableCell>
                  <TableCell>{item.short_text ?? '—'}</TableCell>
                  <TableCell align="right">
                    {item.quantity} {item.unit_of_measure}
                  </TableCell>
                  <TableCell align="right">{formatMoney(item.net_price, item.currency)}</TableCell>
                  <TableCell>
                    {item.delivery_completed ? (
                      <Chip label="Delivered" color="success" size="small" />
                    ) : (
                      <Chip label="Open" color="warning" size="small" variant="outlined" />
                    )}
                  </TableCell>
                </TableRow>
              ))}
            </TableBody>
          </Table>
        </TableContainer>
      )}
    </Paper>
  );
}
