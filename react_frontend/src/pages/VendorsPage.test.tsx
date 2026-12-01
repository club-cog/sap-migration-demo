import { screen, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import type { Schemas } from '../api/client';
import { jsonResponse, renderRoute } from '../test-utils';

const vendorResponse: Schemas['VendorLookupResponse'] = {
  vendor: {
    vendor_number: '0000001000',
    name1: 'Acme Supplies',
    name2: 'GmbH',
    street: '1 Industrial Way',
    city: 'Springfield',
    region: 'IL',
    postal_code: '62701',
    country: 'US',
    phone: '+1 217 555 0100',
    fax: null,
    email: 'orders@acme.example',
    account_group: 'KRED',
    payment_terms: 'NT30',
    recon_account: '160000',
    currency: 'USD',
    is_blocked: true,
    is_deleted: false,
    total_po_value: 12345.5,
    open_po_count: 1,
  },
  po_history: [
    {
      po_number: '4500000001',
      po_item: '00010',
      po_date: '2025-02-01',
      material_number: 'MAT-OLD',
      short_text: 'Older item',
      quantity: 5,
      unit_of_measure: 'EA',
      net_price: 10,
      currency: 'USD',
      delivery_completed: true,
      purchase_requisition: null,
    },
    {
      po_number: '4500000002',
      po_item: '00010',
      po_date: '2025-06-15',
      material_number: 'MAT-NEW',
      short_text: 'Newer item',
      quantity: 2,
      unit_of_measure: 'KG',
      net_price: 99.5,
      currency: 'USD',
      delivery_completed: false,
      purchase_requisition: null,
    },
  ],
  return_code: 0,
  return_message: 'OK',
};

function mockLookup(body: unknown, status = 200) {
  const fetchMock = vi.fn((input: RequestInfo | URL) =>
    Promise.resolve(String(input) === '/api/health' ? jsonResponse({ status: 'UP' }) : jsonResponse(body, status)),
  );
  vi.stubGlobal('fetch', fetchMock);
  return fetchMock;
}

async function submitLookup(vendorNumber: string, companyCode?: string) {
  renderRoute('/vendors');
  const form = screen.getByRole('form', { name: 'Vendor lookup' });
  await userEvent.type(within(form).getByLabelText(/Vendor number/), vendorNumber);
  if (companyCode) {
    const field = within(form).getByLabelText(/Company code/);
    await userEvent.clear(field);
    await userEvent.type(field, companyCode);
  }
  await userEvent.type(within(form).getByLabelText(/Date from/), '2025-01-01');
  await userEvent.click(within(form).getByRole('button', { name: 'Look up' }));
}

describe('VendorsPage', () => {
  beforeEach(() => {
    vi.spyOn(console, 'error');
  });

  afterEach(() => {
    vi.unstubAllGlobals();
    vi.restoreAllMocks();
  });

  it('POSTs the VendorLookupRequest and renders the vendor card and PO history newest first', async () => {
    const fetchMock = mockLookup(vendorResponse);

    await submitLookup('0000001000');

    const card = await screen.findByRole('region', { name: 'Vendor details' });
    expect(fetchMock).toHaveBeenCalledWith(
      '/api/vendors/lookup',
      expect.objectContaining({
        method: 'POST',
        body: JSON.stringify({ vendor_number: '0000001000', company_code: '1000', date_from: '2025-01-01', max_po_items: 50 }),
      }),
    );
    expect(within(card).getByText('Acme Supplies GmbH')).toBeInTheDocument();
    expect(within(card).getByText('1 Industrial Way, 62701 Springfield IL, US')).toBeInTheDocument();
    expect(within(card).getByText('+1 217 555 0100')).toBeInTheDocument();
    expect(within(card).getByText('orders@acme.example')).toBeInTheDocument();
    expect(within(card).getByText('NT30')).toBeInTheDocument();
    expect(within(card).getByText('Blocked')).toBeInTheDocument();
    expect(within(card).queryByText('Marked for deletion')).not.toBeInTheDocument();
    expect(within(card).getByText('$12,345.50')).toBeInTheDocument();
    expect(within(card).getByText('Open PO items').nextSibling).toHaveTextContent('1');

    const table = screen.getByRole('table', { name: 'Purchase order history' });
    const rows = within(table).getAllByRole('row').slice(1);
    expect(rows).toHaveLength(2);
    expect(rows[0]).toHaveTextContent('2025-06-15');
    expect(rows[0]).toHaveTextContent('Open');
    expect(rows[1]).toHaveTextContent('2025-02-01');
    expect(rows[1]).toHaveTextContent('Delivered');
  });

  it('shows the backend message inline when the vendor is not found (404)', async () => {
    mockLookup({ return_code: 1, return_message: 'Vendor 9999999999 not found', details: [] }, 404);

    await submitLookup('9999999999');

    const alert = await screen.findByRole('alert');
    expect(alert).toHaveTextContent('Not found');
    expect(alert).toHaveTextContent('Vendor 9999999999 not found');
    expect(screen.getByRole('form', { name: 'Vendor lookup' })).toBeInTheDocument();
    expect(screen.queryByRole('region', { name: 'Vendor details' })).not.toBeInTheDocument();
    expect(console.error).not.toHaveBeenCalled();
  });

  it('shows the backend message inline when not authorised for the company code (403)', async () => {
    mockLookup({ return_code: 2, return_message: 'Authorization failed for company code 9999', details: [] }, 403);

    await submitLookup('0000001000', '9999');

    const alert = await screen.findByRole('alert');
    expect(alert).toHaveTextContent('Not authorized');
    expect(alert).toHaveTextContent('Authorization failed for company code 9999');
    expect(screen.getByRole('form', { name: 'Vendor lookup' })).toBeInTheDocument();
    expect(screen.queryByRole('region', { name: 'Vendor details' })).not.toBeInTheDocument();
    expect(console.error).not.toHaveBeenCalled();
  });
});
