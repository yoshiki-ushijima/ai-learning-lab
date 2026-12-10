import { writeFileSync } from 'node:fs';
import { expect, test, type Page } from '@playwright/test';

interface DebugBatch {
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
  var __otelDebug: (() => DebugBatch[]) | undefined;
}

const corsHeaders = {
  'Access-Control-Allow-Origin': '*',
  'Access-Control-Allow-Headers': 'Content-Type, traceparent',
  'Access-Control-Allow-Methods': 'GET, POST, OPTIONS',
};

function readSpans(page: Page): Promise<DebugBatch[] | undefined> {
  return page.evaluate(() => globalThis.__otelDebug?.());
}

test('browser spans reach the collector and send traceparent to the API', async ({ page }) => {
  const exports: string[] = [];
  const apiCalls: Array<{ path: string; traceparent: string }> = [];

  page.on('request', (request) => {
    const url = new URL(request.url());
    if (url.port === '4318') exports.push(request.postData() ?? '');
    if (url.pathname === '/api/auth/me') {
      apiCalls.push({ path: url.pathname, traceparent: request.headers()['traceparent'] ?? '' });
    }
  });
  await page.route('http://127.0.0.1:4318/**', (route) =>
    route.fulfill({ status: 200, headers: corsHeaders, body: '{}' }),
  );
  await page.route('**/api/auth/me', (route) =>
    route.fulfill({
      status: 401,
      headers: { ...corsHeaders, 'Content-Type': 'application/json' },
      body: JSON.stringify({ code: 'UNAUTHENTICATED', message: '認証が必要です。', details: [] }),
    }),
  );

  await page.goto('/');
  await expect(page.getByRole('heading', { name: 'ログイン', exact: true })).toBeVisible();
  await expect
    .poll(async () => (await readSpans(page))?.length ?? 0, { timeout: 20_000 })
    .toBeGreaterThan(0);

  const spans = await readSpans(page);
  const span = spans?.[0];
  expect(span?.name).toBe('HTTP GET');
  expect(span?.traceId).toMatch(/^[0-9a-f]{32}$/);
  expect(span?.parentSpanId).toBe('');
  expect(span?.attributes['http.request.method']).toBe('GET');
  expect(span?.attributes['url.path']).toBe('/api/auth/me');
  expect(span?.attributes['http.response.status_code']).toBe(401);
  expect(span?.statusCode).toBe(2);

  expect(apiCalls[0]?.traceparent).toBe(`00-${span?.traceId ?? ''}-${span?.spanId ?? ''}-01`);

  await expect.poll(() => exports.length, { timeout: 20_000 }).toBeGreaterThan(0);
  const payload = JSON.parse(exports[0] ?? '{}') as {
    resourceSpans: Array<{
      resource: { attributes: Array<{ key: string; value: unknown }> };
      scopeSpans: Array<{
        scope: { name: string; version: string };
        spans: Array<{ traceId: string; spanId: string; name: string }>;
      }>;
    }>;
  };
  const resource = payload.resourceSpans[0];
  const serviceName = resource?.resource.attributes.find((entry) => entry.key === 'service.name');
  expect(serviceName?.value).toEqual({ stringValue: 'ai-learning-lab-frontend' });
  expect(resource?.scopeSpans[0]?.scope.name).toBe('ai-learning-lab-frontend');
  expect(resource?.scopeSpans[0]?.spans[0]).toMatchObject({ traceId: span?.traceId, name: 'HTTP GET' });

  // 証跡: 実際に送信されたOTLP/JSONと、捕捉したスパンを保存する。
  writeFileSync('exported-otlp-request.json', `${JSON.stringify(payload, null, 2)}\n`);
  writeFileSync('exported-span-summary.json', `${JSON.stringify(spans ?? [], null, 2)}\n`);
  await page.screenshot({ path: 'browser-trace.png' });
});