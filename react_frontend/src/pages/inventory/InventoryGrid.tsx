import { useMemo } from 'react';
import { DataGrid, type GridColDef } from '@mui/x-data-grid';
import type { Schemas } from '../../api/client';
import StockStatusCell from './StockStatusCell';
import { STOCK_STATUS, alvDefaultSort, type StockStatus } from './stockStatus';
import { formatCurrency, formatNumber, formatPercent } from './format';

type InventoryItem = Schemas['InventoryItem'];

const numeric = (field: keyof InventoryItem, headerName: string, width = 120): GridColDef<InventoryItem> => ({
  field,
  headerName,
  type: 'number',
  width,
  valueFormatter: (value: number) => formatNumber(value),
});

// Field catalog of ty_inventory in Z_INVENTORY_REPORT, in structure order, with the ALV long texts.
// Columns without a long text in DISPLAY_ALV start hidden; the column picker and CSV export still include them.
const COLUMNS: GridColDef<InventoryItem>[] = [
  { field: 'material_number', headerName: 'Material', width: 130 },
  { field: 'description', headerName: 'Description', minWidth: 200, flex: 1 },
  { field: 'material_type', headerName: 'Material Type', width: 110 },
  { field: 'material_group', headerName: 'Material Group', width: 115 },
  { field: 'plant', headerName: 'Plant', width: 90 },
  { field: 'storage_location', headerName: 'Stor.Loc', width: 105 },
  numeric('available_stock', 'Available Stock', 145),
  numeric('inspection_stock', 'Quality Insp.', 110),
  numeric('blocked_stock', 'Blocked', 90),
  numeric('total_stock', 'Total Stock', 120),
  numeric('reorder_point', 'Reorder Point', 135),
  numeric('max_stock_level', 'Max. Stock', 100),
  {
    field: 'stock_status',
    headerName: 'Status',
    width: 120,
    sortComparator: (a: StockStatus, b: StockStatus) => STOCK_STATUS[a].rank - STOCK_STATUS[b].rank,
    valueFormatter: (value: StockStatus) => STOCK_STATUS[value].label,
    renderCell: ({ row }) => <StockStatusCell status={row.stock_status} />,
  },
  {
    field: 'stock_percentage',
    headerName: 'Stock %',
    type: 'number',
    width: 110,
    valueFormatter: (value: number) => formatPercent(value),
  },
  { field: 'last_receipt_date', headerName: 'Last Receipt', width: 130 },
  {
    field: 'stock_value',
    headerName: 'Stock Value',
    type: 'number',
    width: 140,
    valueFormatter: (value: number, row) => formatCurrency(value, row.currency),
  },
  { field: 'currency', headerName: 'Currency', width: 85 },
];

const HIDDEN_COLUMNS: Partial<Record<keyof InventoryItem, false>> = {
  material_type: false,
  material_group: false,
  inspection_stock: false,
  blocked_stock: false,
  max_stock_level: false,
  currency: false,
};

const rowId = (row: InventoryItem) => `${row.material_number}|${row.plant}|${row.storage_location}`;

export default function InventoryGrid({ items }: { items: InventoryItem[] }) {
  const rows = useMemo(() => alvDefaultSort(items), [items]);
  return (
    <DataGrid
      label="Warehouse Inventory Status Report"
      rows={rows}
      columns={COLUMNS}
      getRowId={rowId}
      autoHeight
      density="compact"
      disableRowSelectionOnClick
      showToolbar
      initialState={{
        columns: { columnVisibilityModel: HIDDEN_COLUMNS },
        pagination: { paginationModel: { pageSize: 50 } },
      }}
      pageSizeOptions={[25, 50, 100]}
      getRowClassName={({ indexRelativeToCurrentPage }) => (indexRelativeToCurrentPage % 2 ? 'odd' : 'even')}
      slotProps={{
        toolbar: {
          csvOptions: { fileName: 'inventory-report', utf8WithBom: true, allColumns: true },
          printOptions: { disableToolbarButton: true },
        },
      }}
      sx={{ bgcolor: 'background.paper', '& .odd': { bgcolor: 'action.hover' } }}
    />
  );
}
