import type { Schemas } from '../../api/client';

export type InventoryFilters = Schemas['InventoryFilters'];

type ListKey = 'plants' | 'storage_locations' | 'material_groups' | 'material_types';
type FlagKey = 'show_critical' | 'show_warning' | 'show_healthy';

export const LIST_KEYS: ListKey[] = ['plants', 'storage_locations', 'material_groups', 'material_types'];
export const FLAG_KEYS: FlagKey[] = ['show_critical', 'show_warning', 'show_healthy'];

// ABAP selection screen defaults: p_stale = 90, p_red = 'X', p_yellow = 'X', p_green = ' '.
export const DEFAULT_FILTERS: InventoryFilters = {
  plants: [],
  storage_locations: [],
  material_groups: [],
  material_types: [],
  stale_days: 90,
  show_critical: true,
  show_warning: true,
  show_healthy: false,
};

export function parseCodes(value: string): string[] {
  return value
    .split(/[\s,]+/)
    .map((code) => code.trim())
    .filter(Boolean);
}

function parseFlag(value: string | null, fallback: boolean): boolean {
  if (value === 'true') return true;
  if (value === 'false') return false;
  return fallback;
}

export function filtersFromSearchParams(params: URLSearchParams): InventoryFilters {
  const staleDays = Number.parseInt(params.get('stale_days') ?? '', 10);
  const filters: InventoryFilters = {
    ...DEFAULT_FILTERS,
    stale_days: Number.isInteger(staleDays) ? staleDays : DEFAULT_FILTERS.stale_days,
  };
  for (const key of LIST_KEYS) filters[key] = params.getAll(key).flatMap(parseCodes);
  for (const key of FLAG_KEYS) filters[key] = parseFlag(params.get(key), DEFAULT_FILTERS[key]);
  return filters;
}

/** URL query for the page: list values repeated, scalars only when they differ from the defaults. */
export function filtersToSearchParams(filters: InventoryFilters): URLSearchParams {
  const params = new URLSearchParams();
  for (const key of LIST_KEYS) for (const code of filters[key]) params.append(key, code);
  if (filters.stale_days !== DEFAULT_FILTERS.stale_days) params.set('stale_days', String(filters.stale_days));
  for (const key of FLAG_KEYS) {
    if (filters[key] !== DEFAULT_FILTERS[key]) params.set(key, String(filters[key]));
  }
  return params;
}
