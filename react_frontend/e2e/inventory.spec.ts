import { expect, test } from '@playwright/test';

const RED = 'rgb(211, 47, 47)';

test('critical-only report shows only red rows and matching summary counts', async ({ page }) => {
  await page.goto('/inventory');
  const form = page.getByRole('form', { name: 'Selection criteria' });
  await form.getByLabel('Critical (red)').check();
  await form.getByLabel('Warning (yellow)').uncheck();
  await form.getByLabel('Healthy (green)').uncheck();
  await form.getByRole('button', { name: 'Execute' }).click();

  await expect(page).toHaveURL(/show_warning=false/);
  const grid = page.getByRole('grid', { name: 'Warehouse Inventory Status Report' });
  const statuses = grid.getByTestId('stock-status');
  await expect(statuses.first()).toBeVisible();

  const rowCount = await statuses.count();
  expect(rowCount).toBeGreaterThan(0);
  for (const status of await statuses.all()) {
    await expect(status).toHaveAttribute('data-status', 'critical');
    await expect(status.getByTestId('traffic-light')).toHaveCSS('background-color', RED);
  }
  await expect(grid.getByRole('row')).toHaveCount(rowCount + 1);

  const summary = page.getByRole('region', { name: 'Summary' });
  await expect(summary.getByTestId('summary-Critical')).toHaveText(String(rowCount));
  await expect(summary.getByTestId('summary-Warning')).toHaveText('0');
  await expect(summary.getByTestId('summary-Healthy')).toHaveText('0');
});

test('invalid stale-days selection is rejected by the backend', async ({ page }) => {
  await page.goto('/inventory?stale_days=0');
  const alert = page.getByRole('alert');
  await expect(alert).toContainText('Invalid request');
  await expect(alert).toContainText('stale_days');
  await expect(page.getByRole('grid')).toHaveCount(0);
});
