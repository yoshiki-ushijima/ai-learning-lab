import { defineConfig, devices } from '@playwright/test';
import { fileURLToPath } from 'node:url';

/**
 * トレーシングの実送信確認用の一時設定。
 * VITE_OTEL_ENABLED=true でビルドした成果物を配信し、Collectorの受信はネットワーク層で代替する。
 */
export default defineConfig({
  testDir: '.',
  timeout: 90_000,
  fullyParallel: false,
  workers: 1,
  retries: 0,
  reporter: [['list']],
  outputDir: './.playwright-results',
  use: {
    baseURL: 'http://localhost:4173',
    ...devices['Desktop Chrome'],
  },
  webServer: {
    command:
      'node docs/作業ログ/証跡/オブザーバビリティ/build-with-debug-env.mjs && npx vite preview --config frontend/vite.config.ts --port 4173 --strictPort',
    cwd: fileURLToPath(new URL('../../../../', import.meta.url)),
    url: 'http://localhost:4173/',
    reuseExistingServer: false,
    timeout: 120_000,
  },
});
