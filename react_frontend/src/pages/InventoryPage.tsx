import PageHeader from '../components/PageHeader';
import { EmptyState } from '../components/QueryStates';

export default function InventoryPage() {
  return (
    <>
      <PageHeader title="Inventory report" subtitle="Stock levels with traffic-light status (migrated from Z_INVENTORY_REPORT)." />
      <EmptyState title="Coming soon">This page is a placeholder.</EmptyState>
    </>
  );
}
