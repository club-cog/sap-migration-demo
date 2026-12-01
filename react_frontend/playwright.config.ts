import { defineConfig, devices } from '@playwright/test';

const CI = Boolean(process.env.CI);
const PREVIEW_PORT = 4173;

export default defineConfig({
  testDir: './e2e',
  fullyParallel: true,
  forbidOnly: CI,
  retries: CI ? 1 : 0,
  reporter: CI ? [['list'], ['html', { open: 'never' }]] : 'list',
  use: {
    baseURL: `http://localhost:${PREVIEW_PORT}`,
    trace: 'retain-on-failure',
  },
  projects: [
    {
      name: 'chromium',
      use: {
        ...devices['Desktop Chrome'],
        // Optional local override when Playwright's bundled Chromium is not installed.
        launchOptions: { executablePath: process.env.PLAYWRIGHT_CHROMIUM_EXECUTABLE || undefined },
      },
    },
  ],
  webServer: [
    {
      // Real Spring Boot backend on :8080.
      command: 'make -C .. backend',
      url: 'http://localhost:8080/api/health',
      timeout: 300_000,
      reuseExistingServer: !CI,
      stdout: 'pipe',
    },
    {
      // Built frontend served by `vite preview`, which proxies /api to :8080.
      command: `npm run build && npm run preview -- --port ${PREVIEW_PORT} --strictPort`,
      url: `http://localhost:${PREVIEW_PORT}`,
      timeout: 180_000,
      reuseExistingServer: !CI,
    },
  ],
});
