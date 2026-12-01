import PageHeader from '../components/PageHeader';
import { EmptyState } from '../components/QueryStates';

export default function VendorsPage() {
  return (
    <>
      <PageHeader title="Vendor lookup" subtitle="Vendor master data and purchase order history (migrated from Z_RFC_VENDOR_LOOKUP)." />
      <EmptyState title="Coming soon">This page is a placeholder.</EmptyState>
    </>
  );
}
