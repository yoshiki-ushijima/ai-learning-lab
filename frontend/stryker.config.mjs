export default {
  $schema: './node_modules/@stryker-mutator/core/schema/stryker-schema.json',
  testRunner: 'vitest',
  vitest: {
    configFile: 'vite.config.ts',
  },
  mutate: [
    'src/features/auth/infrastructure/auth-contract.ts',
    'src/features/auth/infrastructure/login-api.ts',
    'src/features/auth/infrastructure/session-api.ts',
    'src/features/auth/presentation/login-page.ts',
    'src/features/reports/presentation/report-placeholder.ts',
    'src/features/date/utc-date.ts',
    'src/app.ts',
  ],
  reporters: ['clear-text', 'progress', 'html', 'json'],
  htmlReporter: {
    fileName: 'reports/mutation/index.html',
  },
  jsonReporter: {
    fileName: 'reports/mutation/mutation.json',
  },
  coverageAnalysis: 'perTest',
  concurrency: 4,
  incremental: false,
  allowEmpty: false,
  thresholds: {
    high: 90,
    low: 80,
    break: 80,
  },
};
