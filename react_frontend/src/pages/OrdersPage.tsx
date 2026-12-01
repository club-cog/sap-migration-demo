import PageHeader from '../components/PageHeader';
import { EmptyState } from '../components/QueryStates';

export default function OrdersPage() {
  return (
    <>
      <PageHeader title="Order sync" subtitle="Inbound order batches and IDoc parsing (migrated from Z_IDOC_ORDER_SYNC)." />
      <EmptyState title="Coming soon">This page is a placeholder.</EmptyState>
    </>
  );
}
