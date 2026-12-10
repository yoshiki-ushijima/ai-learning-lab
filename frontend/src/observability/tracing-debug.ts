/**
 * 概要: 収集結果を人の目で確認するための開発時専用フック。
 * How: VITE_OTEL_DEBUG=true の確認用ビルドだけが読み込む。スパン終了時に内容を保持し、ページから参照できるようにする。
 * 本番ビルドでは VITE_OTEL_DEBUG が未設定のため、このモジュールはバンドルへ含めない。
 */
import type { ReadableSpan, SpanProcessor } from '@opentelemetry/sdk-trace-base';

export interface DebugSpan {
  traceId: string;
  spanId: string;
  parentSpanId: string;
  name: string;
  kind: number;
  statusCode: number;
  attributes: Record<string, unknown>;
  eventNames: string[];
}

declare global {
  // Playwrightの評価式から参照するため、グローバルな関数として公開する。
  var __otelDebug: (() => DebugSpan[]) | undefined;
}

function toDebugSpan(span: ReadableSpan): DebugSpan {
  const spanContext = span.spanContext();
  return {
    traceId: spanContext.traceId,
    spanId: spanContext.spanId,
    parentSpanId: span.parentSpanContext?.spanId ?? '',
    name: span.name,
    kind: span.kind,
    statusCode: span.status.code,
    attributes: { ...span.attributes },
    eventNames: span.events.map((event) => event.name),
  };
}

/** 終了済みスパンを保持するSpanProcessor。送信処理には関与しない。 */
export class DebugSpanProcessor implements SpanProcessor {
  private readonly finished: ReadableSpan[] = [];

  onStart(): void {
    // 開始時点の情報は確認に使わない。
  }

  onEnd(span: ReadableSpan): void {
    this.finished.push(span);
  }

  forceFlush(): Promise<void> {
    return Promise.resolve();
  }

  shutdown(): Promise<void> {
    return Promise.resolve();
  }

  /** 確認用フックを公開し、保持中のスパンを返す関数を返す。 */
  expose(): () => DebugSpan[] {
    const read = (): DebugSpan[] => this.finished.map(toDebugSpan);
    globalThis.__otelDebug = read;
    return read;
  }
}
