import { describe, expect, it } from 'vitest';
import { BasicTracerProvider } from '@opentelemetry/sdk-trace-base';
import { DebugSpanProcessor } from '../src/observability/tracing-debug';

describe('DebugSpanProcessor', () => {
  it('keeps finished spans and exposes them for verification', async () => {
    const processor = new DebugSpanProcessor();
    const provider = new BasicTracerProvider({ spanProcessors: [processor] });
    const tracer = provider.getTracer('ai-learning-lab-frontend');

    const span = tracer.startSpan('HTTP GET', {
      attributes: { 'http.request.method': 'GET', 'url.path': '/api/auth/me' },
    });
    span.end();

    const read = processor.expose();
    const [captured] = read();
    expect(captured?.name).toBe('HTTP GET');
    expect(captured?.attributes).toMatchObject({ 'url.path': '/api/auth/me' });
    expect(captured?.spanId).toBe(span.spanContext().spanId);
    expect(captured?.parentSpanId).toBe('');
    expect(globalThis.__otelDebug).toBe(read);
    await expect(processor.forceFlush()).resolves.toBeUndefined();
    await expect(processor.shutdown()).resolves.toBeUndefined();
    await provider.shutdown();
  });
});
