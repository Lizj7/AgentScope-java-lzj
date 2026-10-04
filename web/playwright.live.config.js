import { defineConfig } from '@playwright/test'
export default defineConfig({
  testDir: './e2e/live',
  workers: 1,
  reporter: [['list'], ['json', { outputFile: '../target/human-review-live-playwright.json' }]],
  use: { baseURL: 'http://127.0.0.1:5174', channel: 'chrome' },
  webServer: {
    command: 'pnpm dev --port 5174 --strictPort',
    url: 'http://127.0.0.1:5174',
    reuseExistingServer: false,
  },
})
