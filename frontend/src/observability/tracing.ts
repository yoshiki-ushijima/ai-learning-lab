import { resolveTracingConfig } from './tracing-config';

let initialized = false;

/**
 * 有効時だけブラウザ用SDKを遅延読み込みする。
 * 監視基盤の不具合で画面を止めないため、初期化失敗は握りつぶして起動を継続する。
 */
export async function initTracing(
  env: Record<string, string | undefined> = import.meta.env,
): Promise<boolean> {
  const config = resolveTracingConfig(env);
  if (!config.enabled || initialized) return false;

  initialized = true;
  try {
    const { startTracing } = await import('./tracing-sdk');
    await startTracing(config);
    return true;
  } catch {
    initialized = false;
    return false;
  }
}
