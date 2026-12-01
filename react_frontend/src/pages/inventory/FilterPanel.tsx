import { useState, type FormEvent } from 'react';
import { Button, Checkbox, FormControl, FormControlLabel, FormLabel, Paper, Stack, TextField } from '@mui/material';
import { DEFAULT_FILTERS, parseCodes, type InventoryFilters } from './inventoryFilters';

type Draft = Record<'plants' | 'storage_locations' | 'material_groups' | 'material_types' | 'stale_days', string> &
  Pick<InventoryFilters, 'show_critical' | 'show_warning' | 'show_healthy'>;

const CODE_FIELDS = [
  { key: 'plants', label: 'Plant', helper: 'e.g. 1000, 2000' },
  { key: 'storage_locations', label: 'Storage location', helper: 'e.g. 0001' },
  { key: 'material_groups', label: 'Material group', helper: 'e.g. 001' },
  { key: 'material_types', label: 'Material type', helper: 'e.g. FERT, ROH' },
] as const;

const STATUS_FIELDS = [
  { key: 'show_critical', label: 'Critical (red)' },
  { key: 'show_warning', label: 'Warning (yellow)' },
  { key: 'show_healthy', label: 'Healthy (green)' },
] as const;

function toDraft(filters: InventoryFilters): Draft {
  return {
    plants: filters.plants.join(', '),
    storage_locations: filters.storage_locations.join(', '),
    material_groups: filters.material_groups.join(', '),
    material_types: filters.material_types.join(', '),
    stale_days: String(filters.stale_days),
    show_critical: filters.show_critical,
    show_warning: filters.show_warning,
    show_healthy: filters.show_healthy,
  };
}

function fromDraft(draft: Draft): InventoryFilters {
  const staleDays = Number.parseInt(draft.stale_days, 10);
  return {
    plants: parseCodes(draft.plants),
    storage_locations: parseCodes(draft.storage_locations),
    material_groups: parseCodes(draft.material_groups),
    material_types: parseCodes(draft.material_types),
    stale_days: Number.isInteger(staleDays) ? staleDays : DEFAULT_FILTERS.stale_days,
    show_critical: draft.show_critical,
    show_warning: draft.show_warning,
    show_healthy: draft.show_healthy,
  };
}

/** Replaces the Z_INVENTORY_REPORT selection screen (blocks b01 and b02). */
export default function FilterPanel({
  filters,
  onApply,
}: {
  filters: InventoryFilters;
  onApply: (filters: InventoryFilters) => void;
}) {
  const [draft, setDraft] = useState(() => toDraft(filters));

  const staleDays = Number(draft.stale_days);
  const staleDaysInvalid = !Number.isInteger(staleDays) || staleDays < 1;

  function handleSubmit(event: FormEvent) {
    event.preventDefault();
    if (!staleDaysInvalid) onApply(fromDraft(draft));
  }

  return (
    <Paper component="form" aria-label="Selection criteria" onSubmit={handleSubmit} sx={{ p: 2, mb: 3 }}>
      <Stack direction={{ xs: 'column', md: 'row' }} spacing={2} useFlexGap flexWrap="wrap" alignItems="flex-start">
        {CODE_FIELDS.map(({ key, label, helper }) => (
          <TextField
            key={key}
            label={label}
            size="small"
            value={draft[key]}
            helperText={helper}
            onChange={(e) => setDraft({ ...draft, [key]: e.target.value })}
          />
        ))}
        <TextField
          label="Stale after (days)"
          type="number"
          size="small"
          value={draft.stale_days}
          error={staleDaysInvalid}
          helperText={staleDaysInvalid ? 'Must be at least 1' : 'Days since last receipt'}
          slotProps={{ htmlInput: { min: 1 } }}
          onChange={(e) => setDraft({ ...draft, stale_days: e.target.value })}
          sx={{ width: 160 }}
        />
        <FormControl component="fieldset">
          <FormLabel component="legend" sx={{ typography: 'caption' }}>
            Show status
          </FormLabel>
          <Stack direction="row">
            {STATUS_FIELDS.map(({ key, label }) => (
              <FormControlLabel
                key={key}
                label={label}
                control={
                  <Checkbox
                    size="small"
                    checked={draft[key]}
                    onChange={(e) => setDraft({ ...draft, [key]: e.target.checked })}
                  />
                }
              />
            ))}
          </Stack>
        </FormControl>
        <Stack direction="row" spacing={1} sx={{ pt: 0.5 }}>
          <Button type="submit" variant="contained" disabled={staleDaysInvalid}>
            Execute
          </Button>
          <Button onClick={() => onApply(DEFAULT_FILTERS)}>Reset</Button>
        </Stack>
      </Stack>
    </Paper>
  );
}
