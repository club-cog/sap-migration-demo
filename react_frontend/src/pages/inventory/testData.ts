import type { Schemas } from '../../api/client';

type InventoryItem = Schemas['InventoryItem'];

export function inventoryItem(overrides: Partial<InventoryItem> = {}): InventoryItem {
  return {
    material_number: 'MAT-001',
    description: 'Widget A',
    material_type: 'FERT',
    material_group: '001',
    plant: '1000',
    storage_location: '0001',
    available_stock: 200,
    inspection_stock: 10,
    blocked_stock: 5,
    total_stock: 215,
    reorder_point: 100,
    max_stock_level: 500,
    stock_status: 'healthy',
    stock_percentage: 200,
    last_receipt_date: '2026-11-25',
    currency: 'USD',
    stock_value: 5375,
    ...overrides,
  };
}

export function inventoryReport(items: InventoryItem[] = []): Schemas['InventoryReportResponse'] {
  return {
    generated_at: '2026-12-01T05:00:00Z',
    filters_applied: {
      plants: [],
      storage_locations: [],
      material_groups: [],
      material_types: [],
      stale_days: 90,
      show_critical: true,
      show_warning: true,
      show_healthy: false,
    },
    total_items: items.length,
    summary: {
      critical_count: items.filter((i) => i.stock_status === 'critical').length,
      warning_count: items.filter((i) => i.stock_status === 'warning').length,
      healthy_count: items.filter((i) => i.stock_status === 'healthy').length,
      total_stock_value: items.reduce((sum, i) => sum + i.stock_value, 0),
      materials_below_reorder: items.filter((i) => i.available_stock < i.reorder_point).length,
      stale_materials: 0,
    },
    items,
  };
}
