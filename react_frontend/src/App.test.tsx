import { screen, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { inventoryReport } from './pages/inventory/testData';
import { jsonResponse, renderRoute } from './test-utils';

describe('App shell', () => {
  beforeEach(() => {
    vi.stubGlobal(
      'fetch',
      vi.fn(async (url: string) =>
        url.startsWith('/api/inventory-report') ? jsonResponse(inventoryReport()) : jsonResponse({ status: 'UP' }),
      ),
    );
  });

  afterEach(() => {
    vi.unstubAllGlobals();
  });

  it.each([
    ['/inventory', 'Inventory report', 'Inventory'],
    ['/vendors', 'Vendor lookup', 'Vendors'],
    ['/orders', 'Order sync', 'Orders'],
  ])('renders the page for %s', async (path, heading, tab) => {
    renderRoute(path);

    expect(await screen.findByRole('heading', { level: 2, name: heading })).toBeInTheDocument();
    expect(screen.getByRole('tab', { name: tab, selected: true })).toBeInTheDocument();
  });

  it('redirects / to /inventory', async () => {
    renderRoute('/');

    expect(await screen.findByRole('heading', { level: 2, name: 'Inventory report' })).toBeInTheDocument();
    expect(screen.getByTestId('location')).toHaveTextContent('/inventory');
  });

  it('navigates between routes from the shared navigation', async () => {
    renderRoute('/inventory');
    const nav = screen.getByRole('navigation', { name: 'Main' });

    await userEvent.click(within(nav).getByRole('tab', { name: 'Vendors' }));
    expect(await screen.findByRole('heading', { level: 2, name: 'Vendor lookup' })).toBeInTheDocument();

    await userEvent.click(within(nav).getByRole('tab', { name: 'Orders' }));
    expect(await screen.findByRole('heading', { level: 2, name: 'Order sync' })).toBeInTheDocument();
    expect(screen.getByTestId('location')).toHaveTextContent('/orders');
  });

  it('shows the backend health from /api/health', async () => {
    renderRoute('/inventory');

    expect(await screen.findByText('Backend: UP')).toBeInTheDocument();
    expect(fetch).toHaveBeenCalledWith('/api/health', expect.objectContaining({ method: 'GET' }));
  });
});
