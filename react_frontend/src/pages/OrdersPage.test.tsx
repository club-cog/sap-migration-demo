import { fireEvent, screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import type { Schemas } from '../api/client';
import { jsonResponse, renderRoute } from '../test-utils';

const MIXED_BATCH: Schemas['OrderSyncBatchResult'] = {
  total_processed: 2,
  successful: 1,
  failed: 1,
  results: [
    { message_id: 'MSG-001', status: 'created', order_number: '0000012345', error_messages: [] },
    {
      message_id: 'MSG-002',
      status: 'failed',
      order_number: null,
      error_messages: ['Missing sold-to party (AG partner)', 'No order items found'],
    },
  ],
};

const PARSED_ORDER: Schemas['OrderHeader'] = {
  document_type: 'ZOR',
  sales_org: '1000',
  distribution_channel: '10',
  division: '00',
  sold_to_party: 'CUST-001',
  ship_to_party: 'CUST-002',
  customer_po_number: null,
  customer_po_date: '2024-06-15',
  requested_delivery_date: '2024-07-01',
  pricing_date: null,
  currency: 'USD',
  incoterms1: null,
  incoterms2: null,
  partners: [
    { role: 'AG', number: 'CUST-001' },
    { role: 'WE', number: 'CUST-002' },
  ],
  items: [
    {
      item_number: '000010',
      material_number: 'MAT-001',
      customer_material: 'CUST-MAT-A',
      plant: null,
      quantity: 100,
      unit_of_measure: 'EA',
      net_price: 25.5,
      item_category: null,
    },
  ],
};

type Handler = (body: unknown) => Response;

function stubApi(handlers: Record<string, Handler>) {
  const fetchMock = vi.fn(async (input: RequestInfo | URL, init?: RequestInit) => {
    const url = String(input);
    const handler = handlers[url];
    if (handler) return handler(init?.body ? JSON.parse(String(init.body)) : undefined);
    if (url === '/api/health') return jsonResponse({ status: 'UP' });
    return jsonResponse({ return_code: 8, return_message: `Unexpected ${url}` }, 500);
  });
  vi.stubGlobal('fetch', fetchMock);
  return fetchMock;
}

function callsTo(fetchMock: ReturnType<typeof stubApi>, url: string) {
  return fetchMock.mock.calls.filter(([input]) => String(input) === url);
}

function setEditorValue(label: RegExp, value: string) {
  fireEvent.change(screen.getByRole('textbox', { name: label }), { target: { value } });
}

describe('Orders page', () => {
  afterEach(() => {
    vi.unstubAllGlobals();
  });

  describe('order batch sync', () => {
    let fetchMock: ReturnType<typeof stubApi>;

    beforeEach(() => {
      fetchMock = stubApi({ '/api/orders/sync': () => jsonResponse(MIXED_BATCH) });
    });

    it('prefills the demo batch and shows totals and per-message results for a mixed batch', async () => {
      renderRoute('/orders');

      const editor = screen.getByRole('textbox', { name: /Inbound order messages/ });
      expect((editor as HTMLTextAreaElement).value).toContain('"message_id": "MSG-001"');

      await userEvent.click(screen.getByRole('button', { name: 'Sync orders' }));

      const totals = await screen.findByRole('group', { name: 'Batch totals' });
      expect(within(totals).getByTestId('total-processed')).toHaveTextContent('Processed2');
      expect(within(totals).getByTestId('total-successful')).toHaveTextContent('Successful1');
      expect(within(totals).getByTestId('total-failed')).toHaveTextContent('Failed1');

      const rows = within(screen.getByRole('table', { name: 'Per-message results' })).getAllByRole('row');
      expect(rows).toHaveLength(3);
      expect(rows[1]).toHaveTextContent('MSG-001');
      expect(rows[1]).toHaveTextContent('created');
      expect(rows[1]).toHaveTextContent('0000012345');
      expect(rows[2]).toHaveTextContent('MSG-002');
      expect(rows[2]).toHaveTextContent('failed');
      const errors = within(rows[2]!).getAllByRole('listitem').map((li) => li.textContent);
      expect(errors).toEqual(['Missing sold-to party (AG partner)', 'No order items found']);

      const [, init] = callsTo(fetchMock, '/api/orders/sync')[0]!;
      expect(init).toMatchObject({ method: 'POST' });
      const sent = JSON.parse(String(init!.body)) as Schemas['InboundOrderMessage'][];
      expect(sent.map((m) => m.message_id)).toEqual(['MSG-001', 'MSG-002']);
    });

    it('rejects invalid JSON without calling the API', async () => {
      renderRoute('/orders');

      setEditorValue(/Inbound order messages/, '[{"message_id": "MSG-001",');
      await userEvent.click(screen.getByRole('button', { name: 'Sync orders' }));

      expect(await screen.findByText(/^Invalid JSON:/)).toBeInTheDocument();
      expect(screen.getByRole('textbox', { name: /Inbound order messages/ })).toHaveAttribute('aria-invalid', 'true');
      expect(screen.queryByRole('group', { name: 'Batch totals' })).not.toBeInTheDocument();
      expect(callsTo(fetchMock, '/api/orders/sync')).toHaveLength(0);
    });

    it('rejects JSON that is not an array of messages', async () => {
      renderRoute('/orders');

      setEditorValue(/Inbound order messages/, '{"message_id": "MSG-001"}');
      await userEvent.click(screen.getByRole('button', { name: 'Sync orders' }));

      expect(await screen.findByText('Expected a JSON array of inbound order messages.')).toBeInTheDocument();
      expect(callsTo(fetchMock, '/api/orders/sync')).toHaveLength(0);
    });

    it('loads a batch from an uploaded file', async () => {
      renderRoute('/orders');
      const file = new File(['[{"message_id":"FROM-FILE"}]'], 'batch.json', { type: 'application/json' });

      await userEvent.upload(screen.getAllByLabelText('Upload JSON file')[0]!, file);

      await waitFor(() =>
        expect(screen.getByRole('textbox', { name: /Inbound order messages/ })).toHaveValue('[{"message_id":"FROM-FILE"}]'),
      );
    });

    it('shows the backend validation error for a malformed batch', async () => {
      stubApi({
        '/api/orders/sync': () =>
          jsonResponse(
            { return_code: 4, return_message: 'Request validation failed', details: ['[0].order: must not be null'] },
            400,
          ),
      });
      renderRoute('/orders');

      await userEvent.click(screen.getByRole('button', { name: 'Sync orders' }));

      const alert = await screen.findByRole('alert');
      expect(alert).toHaveTextContent('Invalid request');
      expect(alert).toHaveTextContent('[0].order: must not be null');
    });
  });

  describe('IDoc segment parser', () => {
    it('parses the sample segments and shows the resulting OrderHeader', async () => {
      const fetchMock = stubApi({ '/api/idocs/parse': () => jsonResponse(PARSED_ORDER) });
      renderRoute('/orders');

      await userEvent.click(screen.getByRole('tab', { name: 'IDoc segment parser' }));
      expect((screen.getByRole('textbox', { name: /IDoc segments/ }) as HTMLTextAreaElement).value).toContain('E1EDK01');
      await userEvent.click(screen.getByRole('button', { name: 'Parse segments' }));

      const header = await screen.findByRole('table', { name: 'Order header' });
      const soldTo = within(header).getByRole('row', { name: /Sold-to party/ });
      expect(soldTo).toHaveTextContent('CUST-001');
      expect(soldTo).toHaveTextContent('E1EDKA1 PARVW=AG');

      const partners = within(screen.getByRole('table', { name: 'Partners' })).getAllByRole('row');
      expect(partners.slice(1).map((r) => r.textContent)).toEqual(['AG — Sold-toCUST-001', 'WE — Ship-toCUST-002']);

      const items = within(screen.getByRole('table', { name: 'Items' })).getAllByRole('row');
      expect(items).toHaveLength(2);
      expect(items[1]).toHaveTextContent('MAT-001');
      expect(items[1]).toHaveTextContent('CUST-MAT-A');

      const [, init] = callsTo(fetchMock, '/api/idocs/parse')[0]!;
      const sent = JSON.parse(String(init!.body)) as Schemas['IdocSegment'][];
      expect(sent[0]).toMatchObject({ segment_type: 'E1EDK01', BSART: 'ZOR' });
    });

    it('rejects invalid segment JSON without calling the API', async () => {
      const fetchMock = stubApi({ '/api/idocs/parse': () => jsonResponse(PARSED_ORDER) });
      renderRoute('/orders');

      await userEvent.click(screen.getByRole('tab', { name: 'IDoc segment parser' }));
      setEditorValue(/IDoc segments/, 'not json');
      await userEvent.click(screen.getByRole('button', { name: 'Parse segments' }));

      expect(await screen.findByText(/^Invalid JSON:/)).toBeInTheDocument();
      expect(callsTo(fetchMock, '/api/idocs/parse')).toHaveLength(0);
    });
  });
});
