import { afterEach, describe, expect, it, vi } from 'vitest';
import { jsonResponse } from '../test-utils';
import { api, ApiError } from './client';

describe('api client', () => {
  afterEach(() => {
    vi.unstubAllGlobals();
  });

  it('throws ApiError carrying the backend ErrorResponse on 404', async () => {
    vi.stubGlobal(
      'fetch',
      vi.fn().mockResolvedValue(
        jsonResponse({ return_code: 1, return_message: 'Vendor 9999999999 not found', details: [] }, 404),
      ),
    );

    const error = await api
      .lookupVendor({ vendor_number: '9999999999', company_code: '1000', max_po_items: 50, date_from: null })
      .catch((e: unknown) => e);

    expect(error).toBeInstanceOf(ApiError);
    expect(error).toMatchObject({ status: 404, returnCode: 1, message: 'Vendor 9999999999 not found' });
  });

  it('falls back to the HTTP status when the error body is not an ErrorResponse', async () => {
    vi.stubGlobal('fetch', vi.fn().mockResolvedValue(new Response('Bad Gateway', { status: 502 })));

    await expect(api.getHealth()).rejects.toMatchObject({ status: 502, message: 'Request failed (HTTP 502)' });
  });

  it('serialises array query parameters as repeated keys', async () => {
    const fetchMock = vi.fn().mockResolvedValue(jsonResponse({ items: [], summary: {} }));
    vi.stubGlobal('fetch', fetchMock);

    await api.getInventoryReport({ plants: ['1000', '2000'], stale_days: 90, show_healthy: false });

    expect(fetchMock).toHaveBeenCalledWith(
      '/api/inventory-report?plants=1000&plants=2000&stale_days=90&show_healthy=false',
      expect.objectContaining({ method: 'GET' }),
    );
  });

  it('POSTs JSON bodies', async () => {
    const fetchMock = vi.fn().mockResolvedValue(jsonResponse({}));
    vi.stubGlobal('fetch', fetchMock);

    await api.syncOrders([]);

    expect(fetchMock).toHaveBeenCalledWith(
      '/api/orders/sync',
      expect.objectContaining({
        method: 'POST',
        body: '[]',
        headers: expect.objectContaining({ 'Content-Type': 'application/json' }),
      }),
    );
  });
});
