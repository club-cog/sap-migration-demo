import { render, screen } from '@testing-library/react';
import { describe, expect, it } from 'vitest';
import StockStatusCell from './StockStatusCell';

describe('StockStatusCell', () => {
  it.each([
    ['critical', 'Critical', 'rgb(211, 47, 47)'],
    ['warning', 'Warning', 'rgb(237, 156, 0)'],
    ['healthy', 'Healthy', 'rgb(46, 125, 50)'],
  ] as const)('renders %s as a %s traffic light with a text label', (status, label, color) => {
    render(<StockStatusCell status={status} />);

    const cell = screen.getByTestId('stock-status');
    expect(cell).toHaveAttribute('data-status', status);
    expect(cell).toHaveTextContent(label);
    expect(screen.getByText(label)).toBeVisible();

    const light = screen.getByTestId('traffic-light');
    expect(light).toHaveAttribute('aria-hidden', 'true');
    expect(light).toHaveStyle({ backgroundColor: color });
  });
});
