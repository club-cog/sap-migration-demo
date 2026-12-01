import { screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { jsonResponse, renderRoute } from '../test-utils';
import { inventoryItem, inventoryReport } from './inventory/testData';

const ITEMS = [
  inventoryItem({ material_number: 'MAT-H', plant: '1000', stock_status: 'healthy' }),
  inventoryItem({ material_number: 'MAT-W2', plant: '2000', stock_status: 'warning', stock_value: 100 }),
  inventoryItem({ material_number: 'MAT-C', plant: '2000', stock_status: 'critical', available_stock: 0 }),
  inventoryItem({ material_number: 'MAT-W1', plant: '1000', stock_status: 'warning' }),
];

function inventoryCalls(): string[] {
  return vi
    .mocked(fetch)
    .mock.calls.map(([url]) => String(url))
    .filter((url) => url.startsWith('/api/inventory-report'));
}

function materialColumn(): string[] {
  return screen
    .getAllByRole('row')
    .slice(1)
    .map((row) => row.querySelector('[data-field="material_number"]')?.textContent ?? '');
}

describe('InventoryPage', () => {
  beforeEach(() => {
    vi.stubGlobal(
      'fetch',
      vi.fn(async (url: string) =>
        url.startsWith('/api/inventory-report') ? jsonResponse(inventoryReport(ITEMS)) : jsonResponse({ status: 'UP' }),
      ),
    );
  });

  afterEach(() => {
    vi.unstubAllGlobals();
  });

  it('requests the report with the selection-screen defaults', async () => {
    renderRoute('/inventory');

    await screen.findByRole('grid');
    expect(inventoryCalls()).toEqual([
      '/api/inventory-report?stale_days=90&show_critical=true&show_warning=true&show_healthy=false',
    ]);
  });

  it('turns the filter panel into URL and API query params', async () => {
    const user = userEvent.setup();
    renderRoute('/inventory');
    const form = await screen.findByRole('form', { name: 'Selection criteria' });

    await user.type(within(form).getByLabelText('Plant'), '1000, 2000');
    await user.type(within(form).getByLabelText('Storage location'), '0001');
    await user.type(within(form).getByLabelText('Material group'), '001');
    await user.type(within(form).getByLabelText('Material type'), 'FERT');
    await user.clear(within(form).getByLabelText('Stale after (days)'));
    await user.type(within(form).getByLabelText('Stale after (days)'), '30');
    await user.click(within(form).getByLabelText('Critical (red)'));
    await user.click(within(form).getByLabelText('Healthy (green)'));
    await user.click(within(form).getByRole('button', { name: 'Execute' }));

    await waitFor(() =>
      expect(screen.getByTestId('location-search')).toHaveTextContent(
        '?plants=1000&plants=2000&storage_locations=0001&material_groups=001&material_types=FERT' +
          '&stale_days=30&show_critical=false&show_healthy=true',
      ),
    );
    await waitFor(() =>
      expect(inventoryCalls().slice(-1)[0]).toBe(
        '/api/inventory-report?plants=1000&plants=2000&storage_locations=0001&material_groups=001' +
          '&material_types=FERT&stale_days=30&show_critical=false&show_warning=true&show_healthy=true',
      ),
    );
  });

  it('restores the filter panel from the URL query', async () => {
    renderRoute('/inventory?plants=2000&stale_days=60&show_healthy=true');
    const form = await screen.findByRole('form', { name: 'Selection criteria' });

    expect(within(form).getByLabelText('Plant')).toHaveValue('2000');
    expect(within(form).getByLabelText('Stale after (days)')).toHaveValue(60);
    expect(within(form).getByLabelText('Healthy (green)')).toBeChecked();
    expect(inventoryCalls()[0]).toBe(
      '/api/inventory-report?plants=2000&stale_days=60&show_critical=true&show_warning=true&show_healthy=true',
    );
  });

  it('resets to the defaults', async () => {
    const user = userEvent.setup();
    renderRoute('/inventory?plants=2000&show_healthy=true');

    await user.click(await screen.findByRole('button', { name: 'Reset' }));

    await waitFor(() => expect(screen.getByTestId('location-search')).toBeEmptyDOMElement());
    expect(screen.getByLabelText('Plant')).toHaveValue('');
  });

  it('blocks Execute for stale days below 1', async () => {
    const user = userEvent.setup();
    renderRoute('/inventory');
    const staleDays = await screen.findByLabelText('Stale after (days)');

    await user.clear(staleDays);
    await user.type(staleDays, '0');

    expect(screen.getByText('Must be at least 1')).toBeInTheDocument();
    expect(screen.getByRole('button', { name: 'Execute' })).toBeDisabled();
  });

  it('shows summary cards and the grid in ALV order (status, then plant)', async () => {
    renderRoute('/inventory');
    await screen.findByRole('grid');

    const summary = screen.getByRole('region', { name: 'Summary' });
    expect(within(summary).getByTestId('summary-Critical')).toHaveTextContent('1');
    expect(within(summary).getByTestId('summary-Warning')).toHaveTextContent('2');
    expect(within(summary).getByTestId('summary-Healthy')).toHaveTextContent('1');
    expect(within(summary).getByTestId('summary-Below reorder point')).toHaveTextContent('1');
    expect(within(summary).getByTestId('summary-Total stock value')).toHaveTextContent('$16,225.00');

    expect(materialColumn()).toEqual(['MAT-C', 'MAT-W1', 'MAT-W2', 'MAT-H']);
    expect(screen.getAllByTestId('stock-status').map((cell) => cell.textContent)).toEqual([
      'Critical',
      'Warning',
      'Warning',
      'Healthy',
    ]);
  });

  it('sorts by a column header and offers CSV export', async () => {
    const user = userEvent.setup();
    renderRoute('/inventory');
    await screen.findByRole('grid');

    await user.click(screen.getByRole('columnheader', { name: 'Material' }));
    expect(materialColumn()).toEqual(['MAT-C', 'MAT-H', 'MAT-W1', 'MAT-W2']);

    await user.click(screen.getByRole('button', { name: 'Export' }));
    expect(await screen.findByRole('menuitem', { name: 'Download as CSV' })).toBeInTheDocument();
  });

  it('shows the backend error message', async () => {
    vi.mocked(fetch).mockImplementation(async (url) =>
      String(url).startsWith('/api/inventory-report')
        ? jsonResponse(
            {
              return_code: 4,
              return_message: 'Invalid filter parameters',
              details: ['stale_days: must be greater than or equal to 1'],
            },
            400,
          )
        : jsonResponse({ status: 'UP' }),
    );
    renderRoute('/inventory?stale_days=0');

    const alert = await screen.findByRole('alert');
    expect(alert).toHaveTextContent('Invalid filter parameters');
    expect(alert).toHaveTextContent('stale_days: must be greater than or equal to 1');
  });
});
