import { describe, expect, it } from 'vitest';
import { DEFAULT_OTLP_ENDPOINT, resolveTracingConfig } from '../src/observability/tracing-config';

describe('resolveTracingConfig', () => {
  it('keeps tracing disabled unless explicitly enabled', () => {
    expect(resolveTracingConfig({}).enabled).toBe(false);
    expect(resolveTracingConfig({ VITE_OTEL_ENABLED: 'false' }).enabled).toBe(false);
    expect(resolveTracingConfig({ VITE_OTEL_ENABLED: '1' }).enabled).toBe(false);
  });

  it('uses the local collector and safe service defaults when enabled', () => {
    expect(resolveTracingConfig({ VITE_OTEL_ENABLED: 'true' })).toEqual({
      enabled: true,
      debug: false,
      endpoint: DEFAULT_OTLP_ENDPOINT,
      serviceName: 'ai-learning-lab-frontend',
      serviceVersion: '0.1.0',
      environment: 'development',
    });
  });

  it('accepts explicit deployment values and rejects an empty endpoint', () => {
    const config = resolveTracingConfig({
      VITE_OTEL_ENABLED: 'true',
      VITE_OTEL_EXPORTER_OTLP_ENDPOINT: '',
      VITE_OTEL_SERVICE_NAME: 'learning-lab-web',
      VITE_APP_VERSION: '1.2.3',
      VITE_APP_ENV: 'production',
    });

    expect(config.endpoint).toBe(DEFAULT_OTLP_ENDPOINT);
    expect(config.serviceName).toBe('learning-lab-web');
    expect(config.serviceVersion).toBe('1.2.3');
    expect(config.environment).toBe('production');
    expect(config.debug).toBe(false);
  });

  it('turns on debug output only with an explicit flag', () => {
    expect(resolveTracingConfig({ VITE_OTEL_ENABLED: 'true', VITE_OTEL_DEBUG: 'true' }).debug).toBe(
      true,
    );
    expect(resolveTracingConfig({ VITE_OTEL_ENABLED: 'true', VITE_OTEL_DEBUG: 'yes' }).debug).toBe(
      false,
    );
  });
});
