import { useState } from 'react';
import { Box, Tab, Tabs } from '@mui/material';
import PageHeader from '../components/PageHeader';
import IdocParsePanel from './orders/IdocParsePanel';
import OrderSyncPanel from './orders/OrderSyncPanel';

const TABS = [
  { id: 'sync', label: 'Order batch sync', Panel: OrderSyncPanel },
  { id: 'idoc', label: 'IDoc segment parser', Panel: IdocParsePanel },
] as const;

export default function OrdersPage() {
  const [tab, setTab] = useState<(typeof TABS)[number]['id']>('sync');

  return (
    <>
      <PageHeader title="Order sync" subtitle="Inbound order batches and IDoc parsing (migrated from Z_IDOC_ORDER_SYNC)." />
      <Tabs value={tab} onChange={(_, value) => setTab(value)} aria-label="Order sync tools" sx={{ mb: 3 }}>
        {TABS.map(({ id, label }) => (
          <Tab key={id} value={id} label={label} id={`orders-tab-${id}`} aria-controls={`orders-panel-${id}`} />
        ))}
      </Tabs>
      {TABS.map(({ id, Panel }) => (
        <Box key={id} role="tabpanel" id={`orders-panel-${id}`} aria-labelledby={`orders-tab-${id}`} hidden={tab !== id}>
          {tab === id && <Panel />}
        </Box>
      ))}
    </>
  );
}
