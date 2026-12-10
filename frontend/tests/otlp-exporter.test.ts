import { SpanStatusCode, context, trace } from '@opentelemetry/api';
import { ExportResultCode } from '@opentelemetry/core';
import {
  BasicTracerProvider,
  InMemorySpanExporter,
  SimpleSpanProcessor,
  type ReadableSpan,
} from '@opentelemetry/sdk-trace-base';
import { afterEach, describe, expect, it, vi } from 'vitest';
import { OtlpHttpSpanExporter, toOtlpJson } from '../src/observability/otlp-exporter';

const providers: BasicTracerProvider[] = [];

function spansForTest(): ReadableSpan[] {
  const memory = new InMemorySpanExporter();
  const provider = new BasicTracerProvider({
    spanProcessors: [new SimpleSpanProcessor(memory)],
  });
  providers.push(provider);
  const tracer = provider.getTracer('test-tracer', '1.0.0');
  const parent = tracer.startSpan('parent');
  const child = tracer.startSpan(
    'child',
    { attributes: { text: 'value', count: 2, ratio: 1.5, ok: true, tags: ['a', 'b'] } },
    trace.setSpan(context.active(), parent),
  );
  child.addEvent('retry', { attempt: 1 });
  child.setStatus({ code: SpanStatusCode.ERROR, message: 'failed' });
  child.end();
  parent.end();
  return memory.getFinishedSpans();
}

afterEach(async () => {
  for (const provider of providers.splice(0)) await provider.shutdown();
  vi.useRealTimers();
});

describe('toOtlpJson', () => {
  it('maps span, parent, attributes, events, and status to OTLP JSON', () => {
    const spans = spansForTest();
    const child = spans.find((span) => span.name === 'child');
    expect(child).toBeDefined();

    const json = JSON.stringify(toOtlpJson(spans));
    expect(json).toContain('"name":"test-tracer"');
    expect(json).toContain('"version":"1.0.0"');
    expect(json).toContain('"name":"child"');
    expect(json).toContain(`"traceId":"${child?.spanContext().traceId ?? ''}"`);
    expect(json).toContain(`"parentSpanId":"${child?.parentSpanContext?.spanId ?? ''}"`);
    expect(json).toContain('"key":"text","value":{"stringValue":"value"}');
    expect(json).toContain('"key":"count","value":{"intValue":"2"}');
    expect(json).toContain('"key":"ratio","value":{"doubleValue":1.5}');
    expect(json).toContain('"key":"ok","value":{"boolValue":true}');
    expect(json).toContain(
      '"key":"tags","value":{"arrayValue":{"values":[{"stringValue":"a"},{"stringValue":"b"}]}}',
    );
    expect(json).toContain('"status":{"code":2,"message":"failed"}');
    expect(json).toContain('"name":"retry"');
    expect(json).toContain('"key":"attempt","value":{"intValue":"1"}');
  });

  it('returns an empty resource list when there are no spans', () => {
    expect(toOtlpJson([])).toEqual({ resourceSpans: [] });
  });
});

describe('OtlpHttpSpanExporter', () => {
  it('posts one JSON request and reports success', async () => {
    const fetchImpl = vi.fn<typeof fetch>().mockResolvedValue(new Response('{}', { status: 200 }));
    const exporter = new OtlpHttpSpanExporter({
      url: 'http://collector.test/v1/traces',
      fetchImpl,
    });
    const spans = spansForTest();

    const result = await new Promise<number>((resolve) => {
      exporter.export(spans, (value) => resolve(value.code));
    });

    expect(result).toBe(ExportResultCode.SUCCESS);
    expect(fetchImpl).toHaveBeenCalledTimes(1);
    const request = fetchImpl.mock.calls[0];
    expect(request?.[0]).toBe('http://collector.test/v1/traces');
    expect(request?.[1]?.method).toBe('POST');
    expect(request?.[1]?.headers).toEqual({ 'Content-Type': 'application/json' });
    expect(typeof request?.[1]?.body).toBe('string');
    const body: unknown = JSON.parse(request?.[1]?.body as string);
    expect(body).toMatchObject({ resourceSpans: [expect.any(Object)] });
  });

  it('reports failure for an HTTP error and for a network error', async () => {
    const spans = spansForTest();
    for (const fetchImpl of [
      vi.fn<typeof fetch>().mockResolvedValue(new Response('', { status: 503 })),
      vi.fn<typeof fetch>().mockRejectedValue(new Error('offline')),
    ]) {
      const exporter = new OtlpHttpSpanExporter({
        url: 'http://collector.test/v1/traces',
        fetchImpl,
      });
      const result = await new Promise<number>((resolve) => {
        exporter.export(spans, (value) => resolve(value.code));
      });
      expect(result).toBe(ExportResultCode.FAILED);
    }
  });

  it('does not send after shutdown or when the batch is empty', async () => {
    const fetchImpl = vi.fn<typeof fetch>().mockResolvedValue(new Response('{}'));
    const exporter = new OtlpHttpSpanExporter({
      url: 'http://collector.test/v1/traces',
      fetchImpl,
    });

    expect(
      await new Promise<number>((resolve) => exporter.export([], (value) => resolve(value.code))),
    ).toBe(ExportResultCode.SUCCESS);
    await exporter.shutdown();
    await exporter.forceFlush();
    expect(
      await new Promise<number>((resolve) =>
        exporter.export(spansForTest(), (value) => resolve(value.code)),
      ),
    ).toBe(ExportResultCode.SUCCESS);
    expect(fetchImpl).not.toHaveBeenCalled();
  });
});
