import type { Attributes, HrTime } from '@opentelemetry/api';
import { ExportResultCode, type ExportResult } from '@opentelemetry/core';
import type { ReadableSpan, SpanExporter } from '@opentelemetry/sdk-trace-base';

interface OtlpExporterOptions {
  url: string;
  fetchImpl?: typeof fetch;
  timeoutMillis?: number;
}

function toNanos(time: HrTime): string {
  return (BigInt(time[0]) * 1_000_000_000n + BigInt(time[1])).toString();
}

function toAnyValue(value: unknown): Record<string, unknown> {
  if (typeof value === 'string') return { stringValue: value };
  if (typeof value === 'boolean') return { boolValue: value };
  if (typeof value === 'number') {
    return Number.isInteger(value) ? { intValue: String(value) } : { doubleValue: value };
  }
  if (Array.isArray(value)) {
    return { arrayValue: { values: value.map((item: unknown) => toAnyValue(item)) } };
  }
  return { stringValue: String(value) };
}

function toAttributes(attributes: Attributes): Array<{ key: string; value: unknown }> {
  return Object.entries(attributes)
    .filter(([, value]) => value !== undefined && value !== null)
    .map(([key, value]) => ({
      key,
      value: toAnyValue(value),
    }));
}

/** SDKのスパンをOTLP/HTTP JSONへ変換する。属性は文字列・数値・真偽値・配列だけを扱う。 */
export function toOtlpJson(spans: ReadableSpan[]): Record<string, unknown> {
  const first = spans[0];
  if (first === undefined) return { resourceSpans: [] };

  return {
    resourceSpans: [
      {
        resource: { attributes: toAttributes(first.resource.attributes) },
        scopeSpans: [
          {
            scope: {
              name: first.instrumentationScope.name,
              version: first.instrumentationScope.version ?? '',
            },
            spans: spans.map((span) => {
              const context = span.spanContext();
              return {
                traceId: context.traceId,
                spanId: context.spanId,
                parentSpanId: span.parentSpanContext?.spanId ?? '',
                name: span.name,
                kind: span.kind,
                startTimeUnixNano: toNanos(span.startTime),
                endTimeUnixNano: toNanos(span.endTime),
                attributes: toAttributes(span.attributes),
                status: {
                  code: span.status.code,
                  ...(span.status.message === undefined || span.status.message.length === 0
                    ? {}
                    : { message: span.status.message }),
                },
                events: span.events.map((event) => ({
                  timeUnixNano: toNanos(event.time),
                  name: event.name,
                  attributes: toAttributes(event.attributes ?? {}),
                })),
              };
            }),
          },
        ],
      },
    ],
  };
}

/** ブラウザからCollectorへOTLP/HTTP JSONを送る最小のExporter。 */
export class OtlpHttpSpanExporter implements SpanExporter {
  private readonly url: string;
  private readonly fetchImpl: typeof fetch;
  private readonly timeoutMillis: number;
  private stopped = false;

  constructor(options: OtlpExporterOptions) {
    this.url = options.url;
    this.fetchImpl = options.fetchImpl ?? globalThis.fetch.bind(globalThis);
    this.timeoutMillis = options.timeoutMillis ?? 3_000;
  }

  export(spans: ReadableSpan[], resultCallback: (result: ExportResult) => void): void {
    if (this.stopped || spans.length === 0) {
      resultCallback({ code: ExportResultCode.SUCCESS });
      return;
    }

    const controller = new AbortController();
    const timer = setTimeout(() => controller.abort(), this.timeoutMillis);
    void this.fetchImpl(this.url, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify(toOtlpJson(spans)),
      signal: controller.signal,
      keepalive: true,
    })
      .then((response) => {
        clearTimeout(timer);
        resultCallback({
          code: response.ok ? ExportResultCode.SUCCESS : ExportResultCode.FAILED,
        });
      })
      .catch(() => {
        clearTimeout(timer);
        resultCallback({ code: ExportResultCode.FAILED });
      });
  }

  shutdown(): Promise<void> {
    this.stopped = true;
    return Promise.resolve();
  }

  forceFlush(): Promise<void> {
    // 送信はexportごとに完結しているため追加の待機は不要。
    return Promise.resolve();
  }
}
