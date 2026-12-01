import { expect, test, type Page } from '@playwright/test';

async function lookUp(page: Page, vendorNumber: string) {
  await page.goto('/vendors');
  const form = page.getByRole('form', { name: 'Vendor lookup' });
  await form.getByLabel('Vendor number').fill(vendorNumber);
  await form.getByLabel('Company code').fill('1000');
  // Fixed start date so the demo PO history is in range regardless of today's date.
  await form.getByLabel('Date from').fill('2000-01-01');
  await form.getByRole('button', { name: 'Look up' }).click();
}

test('known vendor shows details and PO history', async ({ page }) => {
  await lookUp(page, '0000001000');

  const details = page.getByRole('region', { name: 'Vendor details' });
  await expect(details).toContainText('Acme Supplies Inc.');
  await expect(details).toContainText('Vendor 0000001000');

  const history = page.getByRole('table', { name: 'Purchase order history' });
  await expect(history.getByRole('row', { name: /4500001234 \/ 00010/ })).toContainText('Widget A - Standard');
  expect(await history.getByRole('row').count()).toBeGreaterThan(1);
});

test('unknown vendor shows the not-found message', async ({ page }) => {
  await lookUp(page, '0000009999');

  const alert = page.getByRole('alert');
  await expect(alert).toContainText('Not found');
  await expect(alert).toContainText('Vendor 0000009999 not found');
  await expect(page.getByRole('region', { name: 'Vendor details' })).toHaveCount(0);
});
