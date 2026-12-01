import type { Schemas } from '../../api/client';

export type StockStatus = Schemas['StockStatus'];
type InventoryItem = Schemas['InventoryItem'];

// ALV traffic light: 1 = red, 2 = yellow, 3 = green.
export const STOCK_STATUS: Record<StockStatus, { rank: number; label: string; color: string }> = {
  critical: { rank: 1, label: 'Critical', color: '#d32f2f' },
  warning: { rank: 2, label: 'Warning', color: '#ed9c00' },
  healthy: { rank: 3, label: 'Healthy', color: '#2e7d32' },
};

/** ALV default sort: STOCK_STATUS ascending (red, yellow, green), then WERKS ascending. */
export function alvDefaultSort(items: InventoryItem[]): InventoryItem[] {
  return [...items].sort(
    (a, b) =>
      STOCK_STATUS[a.stock_status].rank - STOCK_STATUS[b.stock_status].rank || a.plant.localeCompare(b.plant),
  );
}
