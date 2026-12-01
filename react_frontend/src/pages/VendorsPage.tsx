import { useMutation } from '@tanstack/react-query';
import { api, type Schemas } from '../api/client';
import PageHeader from '../components/PageHeader';
import { EmptyState, ErrorState, LoadingState } from '../components/QueryStates';
import PoHistoryTable from './vendors/PoHistoryTable';
import VendorDetailCard from './vendors/VendorDetailCard';
import VendorLookupForm from './vendors/VendorLookupForm';

export default function VendorsPage() {
  const lookup = useMutation({
    mutationFn: (request: Schemas['VendorLookupRequest']) => api.lookupVendor(request),
  });

  return (
    <>
      <PageHeader title="Vendor lookup" subtitle="Vendor master data and purchase order history (migrated from Z_RFC_VENDOR_LOOKUP)." />
      <VendorLookupForm onSubmit={(request) => lookup.mutate(request)} submitting={lookup.isPending} />
      {lookup.isPending && <LoadingState label="Looking up vendor…" />}
      {lookup.isError && <ErrorState error={lookup.error} />}
      {lookup.isSuccess && (
        <>
          <VendorDetailCard vendor={lookup.data.vendor} />
          <PoHistoryTable items={lookup.data.po_history} />
        </>
      )}
      {lookup.isIdle && <EmptyState title="No vendor selected">Enter a vendor number to look up its master data.</EmptyState>}
    </>
  );
}
