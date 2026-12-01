import type { components, operations, paths } from './schema';

export type Schemas = components['schemas'];
export type ErrorResponse = Schemas['ErrorResponse'];

type JsonBody<T> = T extends { content: { 'application/json': infer B } } ? B : never;
type SuccessBody<Op extends keyof operations> = JsonBody<operations[Op]['responses'][200]>;
type RequestBody<Op extends keyof operations> = JsonBody<operations[Op]['requestBody']>;
type Query<Op extends keyof operations> = NonNullable<operations[Op]['parameters']['query']>;

export class ApiError extends Error {
  readonly status: number;
  readonly returnCode?: number;
  readonly details: string[];

  constructor(status: number, message: string, body?: Partial<ErrorResponse>) {
    super(message);
    this.name = 'ApiError';
    this.status = status;
    this.returnCode = body?.return_code;
    this.details = body?.details ?? [];
  }
}

function isErrorResponse(value: unknown): value is ErrorResponse {
  return (
    typeof value === 'object' &&
    value !== null &&
    typeof (value as ErrorResponse).return_message === 'string'
  );
}

async function toApiError(res: Response): Promise<ApiError> {
  const body: unknown = await res.json().catch(() => undefined);
  if (isErrorResponse(body)) return new ApiError(res.status, body.return_message, body);
  return new ApiError(res.status, `Request failed (HTTP ${res.status})`);
}

function toSearchParams(query: Record<string, unknown>): string {
  const params = new URLSearchParams();
  for (const [key, value] of Object.entries(query)) {
    if (value === undefined || value === null) continue;
    for (const item of Array.isArray(value) ? value : [value]) params.append(key, String(item));
  }
  const qs = params.toString();
  return qs ? `?${qs}` : '';
}

async function request<T>(
  path: keyof paths,
  init: { method?: 'GET' | 'POST'; query?: Record<string, unknown>; body?: unknown; signal?: AbortSignal } = {},
): Promise<T> {
  const res = await fetch(`${path}${toSearchParams(init.query ?? {})}`, {
    method: init.method ?? 'GET',
    headers: {
      Accept: 'application/json',
      ...(init.body !== undefined && { 'Content-Type': 'application/json' }),
    },
    body: init.body !== undefined ? JSON.stringify(init.body) : undefined,
    signal: init.signal,
  });
  if (!res.ok) throw await toApiError(res);
  return (await res.json()) as T;
}

export const api = {
  getHealth: (signal?: AbortSignal) => request<SuccessBody<'getHealth'>>('/api/health', { signal }),

  getInventoryReport: (query: Query<'getInventoryReport'> = {}, signal?: AbortSignal) =>
    request<SuccessBody<'getInventoryReport'>>('/api/inventory-report', { query, signal }),

  lookupVendor: (body: RequestBody<'lookupVendor'>, signal?: AbortSignal) =>
    request<SuccessBody<'lookupVendor'>>('/api/vendors/lookup', { method: 'POST', body, signal }),

  syncOrders: (body: RequestBody<'syncOrders'>, signal?: AbortSignal) =>
    request<SuccessBody<'syncOrders'>>('/api/orders/sync', { method: 'POST', body, signal }),

  parseIdocSegments: (body: RequestBody<'parseIdocSegments'>, signal?: AbortSignal) =>
    request<SuccessBody<'parseIdocSegments'>>('/api/idocs/parse', { method: 'POST', body, signal }),
};
