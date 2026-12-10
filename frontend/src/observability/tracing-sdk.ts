import {
  context,
  SpanStatusCode,
  trace,
  type TextMapSetter,
  type Tracer,
} from '@opentelemetry/api';
import { W3CTraceContextPropagator } from '@opentelemetry/core';
import { ZoneContextManager } from '@opentelemetry/context-zone';
import { resourceFromAttributes } from '@opentelemetry/resources';
import { BatchSpanProcessor } from '@opentelemetry/sdk-trace-base';
import { WebTracerProvider } from '@opentelemetry/sdk-trace-web';
import { ATTR_SERVICE_NAME, ATTR_SERVICE_VERSION } from '@opentelemetry/semantic-conventions';
import { OtlpHttpSpanExporter } from './otlp-exporter';
import type { TracingConfig } from './tracing-config';

const propagator = new W3CTraceContextPropagator();
const headerSetter: TextMapSetter<Headers> = {
  set(carrier, key, value) {
    carrier.set(key, value);
  },
};
let fetchInstalled = false;

function requestPath(rawUrl: string): string {
  try {
    const url = new URL(rawUrl, globalThis.location?.href ?? 'http://localhost');
    return url.pathname.slice(0, 200);
  } catch {
    return 'unknown';
  }
}

function installFetchTracing(tracer: Tracer): void {
  if (fetchInstalled) return;
  fetchInstalled = true;

  const originalFetch = globalThis.fetch.bind(globalThis);
  globalThis.fetch = async (input: RequestInfo | URL, init?: RequestInit) => {
    const method = init?.method ?? (input instanceof Request ? input.method : 'GET');
    const url = input instanceof Request ? input.url : String(input);
    const span = tracer.startSpan(`HTTP ${method}`, {
      attributes: {
        'http.request.method': method,
        'url.path': requestPath(url),
      },
    });
    const spanContext = trace.setSpan(context.active(), span);
    const headers = new Headers(input instanceof Request ? input.headers : undefined);
    if (init?.headers !== undefined) {
      new Headers(init.headers).forEach((value, key) => headers.set(key, value));
    }
    propagator.inject(spanContext, headers, headerSetter);

    try {
      const response = await originalFetch(input, { ...init, headers });
      span.setAttribute('http.response.status_code', response.status);
      if (!response.ok) span.setStatus({ code: SpanStatusCode.ERROR });
      return response;
    } catch (error) {
      span.recordException(error instanceof Error ? error : String(error));
      span.setStatus({ code: SpanStatusCode.ERROR });
      throw error;
    } finally {
      span.end();
    }
  };
}

/** ブラウザ用TracerProviderを登録し、fetchへtraceparentを伝播させる。 */
export async function startTracing(config: TracingConfig): Promise<void> {
  const exporter = new OtlpHttpSpanExporter({
    url: config.endpoint,
    fetchImpl: globalThis.fetch.bind(globalThis),
  });
  const debugProcessor = config.debug
    ? await import('./tracing-debug').then(({ DebugSpanProcessor }) => new DebugSpanProcessor())
    : undefined;
  const provider = new WebTracerProvider({
    resource: resourceFromAttributes({
      [ATTR_SERVICE_NAME]: config.serviceName,
      [ATTR_SERVICE_VERSION]: config.serviceVersion,
      'deployment.environment.name': config.environment,
    }),
    spanProcessors: [
      new BatchSpanProcessor(exporter, {
        scheduledDelayMillis: 5_000,
        maxExportBatchSize: 64,
      }),
      ...(debugProcessor ? [debugProcessor] : []),
    ],
  });
  provider.register({ contextManager: new ZoneContextManager() });
  debugProcessor?.expose();

  installFetchTracing(provider.getTracer(config.serviceName, config.serviceVersion));
  globalThis.addEventListener?.('pagehide', () => {
    provider.forceFlush().catch(() => undefined);
  });
}
