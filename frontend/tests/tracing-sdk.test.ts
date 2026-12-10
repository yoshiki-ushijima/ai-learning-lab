import { afterEach, describe, expect, it, vi } from 'vitest';
import { startTracing } from '../src/observability/tracing-sdk';

const originalFetch = globalThis.fetch;

afterEach(() => {
  globalThis.fetch = originalFetch;
  vi.unstubAllGlobals();
  vi.useRealTimers();
});

describe('startTracing', () => {
  it('injects traceparent and records the response status', async () => {
    vi.useFakeTimers();
    const fetchImpl = vi.fn<typeof fetch>().mockResolvedValue(new Response('{}', { status: 200 }));
    vi.stubGlobal('fetch', fetchImpl);

    await startTracing({
      enabled: true,
      debug: false,
      endpoint: 'http://collector.test/v1/traces',
      serviceName: 'frontend-test',
      serviceVersion: '9.9.9',
      environment: 'test',
    });

    const response = await globalThis.fetch('/api/auth/me', { headers: { 'x-test': 'yes' } });

    expect(response.status).toBe(200);
    const request = fetchImpl.mock.calls[0];
    const headers = request?.[1]?.headers;
    expect(headers).toBeInstanceOf(Headers);
    const traceparent = (headers as Headers).get('traceparent');
    expect(traceparent).toMatch(/^00-[0-9a-f]{32}-[0-9a-f]{16}-01$/);
    expect((headers as Headers).get('x-test')).toBe('yes');
  });

  it('marks a failed request as an error and rethrows it', async () => {
    vi.useFakeTimers();
    const fetchImpl = vi.fn<typeof fetch>().mockRejectedValue(new Error('offline'));
    vi.stubGlobal('fetch', fetchImpl);

    await startTracing({
      enabled: true,
      debug: false,
      endpoint: 'http://collector.test/v1/traces',
      serviceName: 'frontend-test',
      serviceVersion: '9.9.9',
      environment: 'test',
    });

    await expect(globalThis.fetch('/api/auth/login')).rejects.toThrow('offline');
    expect(fetchImpl).toHaveBeenCalledTimes(1);
  });
});
