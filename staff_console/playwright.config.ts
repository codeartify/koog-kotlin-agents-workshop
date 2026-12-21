import { defineConfig } from '@playwright/test';

export default defineConfig({
  testDir: './e2e',
  forbidOnly: true,
  workers: 2,
  use: {
    baseURL: 'http://127.0.0.1:' + (process.env.E2E_UI_PORT ?? '14200'),
    hasTouch: true,
    isMobile: true,
    launchOptions: { executablePath: process.env.PLAYWRIGHT_CHROMIUM_EXECUTABLE_PATH },
  },
  projects: [
    { name: 'phone', use: { viewport: { width: 375, height: 812 } } },
    { name: 'tablet', use: { viewport: { width: 768, height: 1024 } } },
  ],
});
