import { useEffect, useState } from 'react';

type HealthState =
  | { kind: 'loading' }
  | { kind: 'ok'; status: string }
  | { kind: 'error'; message: string };

export default function App() {
  const [health, setHealth] = useState<HealthState>({ kind: 'loading' });

  useEffect(() => {
    const controller = new AbortController();
    fetch('/api/health', { signal: controller.signal })
      .then(async (res) => {
        if (!res.ok) throw new Error(`HTTP ${res.status}`);
        const body = (await res.json()) as { status?: string };
        setHealth({ kind: 'ok', status: body.status ?? 'UNKNOWN' });
      })
      .catch((err: unknown) => {
        if (controller.signal.aborted) return;
        setHealth({ kind: 'error', message: err instanceof Error ? err.message : String(err) });
      });
    return () => controller.abort();
  }, []);

  return (
    <main>
      <h1>SAP Migration</h1>
      <p>
        Backend status:{' '}
        <strong data-testid="backend-status">
          {health.kind === 'loading' && 'checking…'}
          {health.kind === 'ok' && health.status}
          {health.kind === 'error' && `unreachable (${health.message})`}
        </strong>
      </p>
    </main>
  );
}
