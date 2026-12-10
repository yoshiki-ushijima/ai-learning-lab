// VITE_OTEL_ENABLED/VITE_OTEL_DEBUG を立てた状態でビルドするための一時スクリプト（証跡用）。
process.env.VITE_OTEL_ENABLED = 'true';
process.env.VITE_OTEL_DEBUG = process.env.VITE_OTEL_DEBUG ?? 'true';

const { spawnSync } = await import('node:child_process');

const result = spawnSync(process.execPath, ['scripts/build-frontend.mjs'], { stdio: 'inherit' });
process.exitCode = result.status ?? 1;
