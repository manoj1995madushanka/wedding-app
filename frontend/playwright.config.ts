import { defineConfig, devices } from '@playwright/test'

const address = 'http://localhost:4173'

/** Browser tests run against the built site, not the development server, so sizes and files are the real ones. */
export default defineConfig({
  testDir: 'e2e',
  fullyParallel: true,
  forbidOnly: !!process.env.CI,
  reporter: 'list',
  use: { ...devices['Desktop Chrome'], baseURL: address },
  projects: [
    { name: '360 px', use: { viewport: { width: 360, height: 740 } } },
    { name: '1280 px', use: { viewport: { width: 1280, height: 800 } } },
  ],
  webServer: {
    command: 'npm run build && npm run preview -- --port 4173 --strictPort',
    url: address,
  },
})
