import { readFileSync } from 'node:fs';
import { expect, test } from '@playwright/test';

const demoBatch: { message_id: string }[] = JSON.parse(
  readFileSync(new URL('../../java_target/src/main/resources/demo-data/order-sync-messages.json', import.meta.url), 'utf8'),
);

test('valid order batch creates every order', async ({ page }) => {
  const valid = demoBatch.filter((m) => m.message_id === 'MSG-001');
  await page.goto('/orders');
  await page.getByLabel('Inbound order messages (JSON array)').fill(JSON.stringify(valid));
  await page.getByRole('button', { name: 'Sync orders' }).click();

  await expect(page.getByTestId('total-processed')).toContainText('1');
  await expect(page.getByTestId('total-successful')).toContainText('1');
  await expect(page.getByTestId('total-failed')).toContainText('0');
  const row = page.getByRole('table', { name: 'Per-message results' }).getByRole('row', { name: /MSG-001/ });
  await expect(row).toContainText('created');
});

test('batch with one invalid message shows 1 failed with its validation errors', async ({ page }) => {
  await page.goto('/orders');
  // The default input is the demo batch: MSG-001 valid, MSG-002 invalid.
  await page.getByRole('button', { name: 'Sync orders' }).click();

  await expect(page.getByTestId('total-processed')).toContainText('2');
  await expect(page.getByTestId('total-successful')).toContainText('1');
  await expect(page.getByTestId('total-failed')).toContainText('1');

  const results = page.getByRole('table', { name: 'Per-message results' });
  await expect(results.getByRole('row', { name: /MSG-001/ })).toContainText('created');
  const failed = results.getByRole('row', { name: /MSG-002/ });
  await expect(failed).toContainText('failed');
  await expect(failed).toContainText('Missing sold-to party (AG partner)');
  await expect(failed).toContainText('No order items found');
});
