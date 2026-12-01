import { describe, expect, it } from 'vitest';
import { DEFAULT_FILTERS, filtersFromSearchParams, filtersToSearchParams } from './inventoryFilters';

describe('inventory filters <-> URL query', () => {
  it('uses the ABAP selection-screen defaults for an empty query', () => {
    expect(filtersFromSearchParams(new URLSearchParams())).toEqual(DEFAULT_FILTERS);
    expect(filtersToSearchParams(DEFAULT_FILTERS).toString()).toBe('');
  });

  it('writes repeated list params and only non-default scalars', () => {
    const params = filtersToSearchParams({
      ...DEFAULT_FILTERS,
      plants: ['1000', '2000'],
      material_types: ['FERT'],
      stale_days: 30,
      show_critical: false,
      show_healthy: true,
    });

    expect(params.toString()).toBe(
      'plants=1000&plants=2000&material_types=FERT&stale_days=30&show_critical=false&show_healthy=true',
    );
  });

  it('parses repeated and comma-separated codes, booleans and stale_days', () => {
    const filters = filtersFromSearchParams(
      new URLSearchParams('plants=1000,2000&plants=3000&storage_locations=0001&stale_days=45&show_warning=false'),
    );

    expect(filters).toEqual({
      ...DEFAULT_FILTERS,
      plants: ['1000', '2000', '3000'],
      storage_locations: ['0001'],
      stale_days: 45,
      show_warning: false,
    });
  });

  it('falls back to defaults for malformed values', () => {
    const filters = filtersFromSearchParams(new URLSearchParams('stale_days=abc&show_critical=maybe'));

    expect(filters.stale_days).toBe(90);
    expect(filters.show_critical).toBe(true);
  });
});
