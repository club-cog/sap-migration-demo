import { useQuery } from '@tanstack/react-query';
import { useSearchParams } from 'react-router';
import { api } from '../api/client';
import PageHeader from '../components/PageHeader';
import { EmptyState, ErrorState, LoadingState } from '../components/QueryStates';
import FilterPanel from './inventory/FilterPanel';
import InventoryGrid from './inventory/InventoryGrid';
import SummaryCards from './inventory/SummaryCards';
import { filtersFromSearchParams, filtersToSearchParams, type InventoryFilters } from './inventory/inventoryFilters';

export default function InventoryPage() {
  const [searchParams, setSearchParams] = useSearchParams();
  const queryString = searchParams.toString();
  const filters = filtersFromSearchParams(new URLSearchParams(queryString));

  const { data, error, isPending, refetch } = useQuery({
    queryKey: ['inventory-report', queryString],
    queryFn: ({ signal }) => api.getInventoryReport(filters, signal),
  });

  const applyFilters = (next: InventoryFilters) => setSearchParams(filtersToSearchParams(next));

  return (
    <>
      <PageHeader title="Inventory report" subtitle="Stock levels with traffic-light status (migrated from Z_INVENTORY_REPORT)." />
      <FilterPanel key={queryString} filters={filters} onApply={applyFilters} />
      {isPending ? (
        <LoadingState label="Loading inventory report…" />
      ) : error ? (
        <ErrorState error={error} onRetry={() => void refetch()} />
      ) : (
        <>
          <SummaryCards summary={data.summary} currency={data.items[0]?.currency ?? 'USD'} />
          {data.items.length === 0 ? (
            <EmptyState>No materials match the selection criteria.</EmptyState>
          ) : (
            <InventoryGrid items={data.items} />
          )}
        </>
      )}
    </>
  );
}
