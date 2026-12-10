export const DEFAULT_OTLP_ENDPOINT = 'http://127.0.0.1:4318/v1/traces';

export interface TracingConfig {
  enabled: boolean;
  debug: boolean;
  endpoint: string;
  serviceName: string;
  serviceVersion: string;
  environment: string;
}

/** ビルド時環境変数を、未設定でも安全な既定値へ変換する。 */
export function resolveTracingConfig(env: Record<string, string | undefined>): TracingConfig {
  return {
    enabled: env.VITE_OTEL_ENABLED === 'true',
    debug: env.VITE_OTEL_DEBUG === 'true',
    endpoint:
      env.VITE_OTEL_EXPORTER_OTLP_ENDPOINT === undefined ||
      env.VITE_OTEL_EXPORTER_OTLP_ENDPOINT.length === 0
        ? DEFAULT_OTLP_ENDPOINT
        : env.VITE_OTEL_EXPORTER_OTLP_ENDPOINT,
    serviceName: env.VITE_OTEL_SERVICE_NAME ?? 'ai-learning-lab-frontend',
    serviceVersion: env.VITE_APP_VERSION ?? '0.1.0',
    environment: env.VITE_APP_ENV ?? 'development',
  };
}
