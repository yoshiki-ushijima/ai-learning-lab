import { afterEach, describe, expect, it, vi } from 'vitest';

afterEach(() => {
  vi.resetModules();
  vi.doUnmock('../src/observability/tracing-sdk');
  vi.doUnmock('../src/observability/tracing');
});

describe('initTracing', () => {
  it('does not load the browser SDK when disabled', async () => {
    const startTracing = vi.fn();
    vi.doMock('../src/observability/tracing-sdk', () => ({ startTracing }));
    const { initTracing } = await import('../src/observability/tracing');

    expect(await initTracing({})).toBe(false);
    expect(startTracing).not.toHaveBeenCalled();
  });

  it('starts once with the resolved configuration', async () => {
    const startTracing = vi.fn();
    vi.doMock('../src/observability/tracing-sdk', () => ({ startTracing }));
    const { initTracing } = await import('../src/observability/tracing');

    expect(await initTracing({ VITE_OTEL_ENABLED: 'true' })).toBe(true);
    expect(startTracing).toHaveBeenCalledWith({
      enabled: true,
      debug: false,
      endpoint: 'http://127.0.0.1:4318/v1/traces',
      serviceName: 'ai-learning-lab-frontend',
      serviceVersion: '0.1.0',
      environment: 'development',
    });
    expect(await initTracing({ VITE_OTEL_ENABLED: 'true' })).toBe(false);
    expect(startTracing).toHaveBeenCalledTimes(1);
  });

  it('allows a retry after the browser SDK fails to initialize', async () => {
    const startTracing = vi.fn(() => {
      throw new Error('blocked');
    });
    vi.doMock('../src/observability/tracing-sdk', () => ({ startTracing }));
    const { initTracing } = await import('../src/observability/tracing');

    expect(await initTracing({ VITE_OTEL_ENABLED: 'true' })).toBe(false);
    expect(await initTracing({ VITE_OTEL_ENABLED: 'true' })).toBe(false);
    expect(startTracing).toHaveBeenCalledTimes(2);
  });
});
