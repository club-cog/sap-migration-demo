import { render, screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { describe, expect, it, vi } from 'vitest';
import { ApiError } from '../api/client';
import { EmptyState, ErrorState, LoadingState } from './QueryStates';

describe('ErrorState', () => {
  it("shows the backend's vendor-not-found message for a 404", () => {
    const error = new ApiError(404, 'Vendor 9999999999 not found', {
      return_code: 1,
      return_message: 'Vendor 9999999999 not found',
    });

    render(<ErrorState error={error} />);

    const alert = screen.getByRole('alert');
    expect(alert).toHaveTextContent('Not found');
    expect(alert).toHaveTextContent('Vendor 9999999999 not found');
  });

  it('lists validation details from the ErrorResponse', () => {
    const error = new ApiError(400, 'Validation failed', {
      return_code: 4,
      return_message: 'Validation failed',
      details: ['max_po_items: must be between 1 and 500'],
    });

    render(<ErrorState error={error} />);

    expect(screen.getByRole('alert')).toHaveTextContent('Invalid request');
    expect(screen.getByRole('listitem')).toHaveTextContent('max_po_items: must be between 1 and 500');
  });

  it('falls back to a generic title for non-API errors', () => {
    render(<ErrorState error={new TypeError('Failed to fetch')} />);

    expect(screen.getByRole('alert')).toHaveTextContent('Something went wrong');
    expect(screen.getByRole('alert')).toHaveTextContent('Failed to fetch');
  });

  it('calls onRetry when Retry is clicked', async () => {
    const onRetry = vi.fn();
    render(<ErrorState error={new ApiError(503, 'Service unavailable')} onRetry={onRetry} />);

    await userEvent.click(screen.getByRole('button', { name: 'Retry' }));

    expect(onRetry).toHaveBeenCalledOnce();
  });

  it('has no Retry button without onRetry', () => {
    render(<ErrorState error={new ApiError(500, 'Boom')} />);

    expect(screen.queryByRole('button', { name: 'Retry' })).not.toBeInTheDocument();
  });
});

describe('LoadingState and EmptyState', () => {
  it('renders a status region while loading', () => {
    render(<LoadingState label="Loading vendors…" />);
    expect(screen.getByRole('status')).toHaveTextContent('Loading vendors…');
  });

  it('renders the empty message', () => {
    render(<EmptyState title="No vendors">Try another vendor number.</EmptyState>);
    expect(screen.getByTestId('empty-state')).toHaveTextContent('No vendorsTry another vendor number.');
  });
});
