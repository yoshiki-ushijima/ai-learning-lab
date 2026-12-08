import { expect, test, type Page } from '@playwright/test';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

const evidenceDir = fileURLToPath(new URL('../../../docs/作業ログ/証跡/ログイン', import.meta.url));

async function mockUnauthenticated(page: Page): Promise<void> {
  await page.route('**/api/auth/me', (route) =>
    route.fulfill({
      status: 401,
      contentType: 'application/json',
      body: JSON.stringify({ code: 'UNAUTHENTICATED', message: '認証が必要です。', details: [] }),
    }),
  );
}

test('shows S-001 with the agreed structure and captures desktop and mobile views', async ({
  page,
}) => {
  await mockUnauthenticated(page);
  await page.goto('/');

  await expect(page.getByRole('heading', { name: 'S-001 ログイン画面' })).toBeVisible();
  await expect(page.getByText('社員、上長、管理者がログインする。')).toBeVisible();
  await expect(page.getByText('ログインしてください。')).toBeVisible();
  await expect(page.getByLabel('ログインID（必須）')).toHaveValue('');
  await expect(page.getByLabel('パスワード（必須）')).toHaveValue('');
  await expect(page.getByRole('button', { name: 'パスワードを表示' })).toHaveAttribute(
    'aria-pressed',
    'false',
  );

  await page.setViewportSize({ width: 1280, height: 800 });
  await page.screenshot({ path: path.join(evidenceDir, 'S-001-initial-1280.png'), fullPage: true });

  await page.setViewportSize({ width: 390, height: 844 });
  await page.screenshot({ path: path.join(evidenceDir, 'S-001-initial-390.png'), fullPage: true });

  await page.setViewportSize({ width: 1280, height: 800 });
  await page.getByRole('button', { name: 'パスワードを表示' }).click();
  await expect(page.getByLabel('パスワード（必須）')).toHaveAttribute('type', 'text');
  await expect(page.getByRole('button', { name: 'パスワードを非表示' })).toHaveAttribute(
    'aria-pressed',
    'true',
  );
});

test('reflows without horizontal scrolling at 360, 640 (200% equivalent), 768, and 1280', async ({
  page,
}) => {
  await mockUnauthenticated(page);
  await page.goto('/');
  await expect(page.getByRole('heading', { name: 'ログイン', exact: true })).toBeVisible();

  for (const width of [360, 640, 768, 1280]) {
    await page.setViewportSize({ width, height: 900 });
    const overflow = await page.evaluate(
      () => document.documentElement.scrollWidth - document.documentElement.clientWidth,
    );
    expect(overflow, `horizontal overflow at ${width}px`).toBeLessThanOrEqual(0);
    await expect(page.getByLabel('ログインID（必須）')).toBeVisible();
    await expect(page.getByLabel('パスワード（必須）')).toBeVisible();
    await expect(page.getByRole('button', { name: 'ログイン' })).toBeVisible();
  }

  await page.setViewportSize({ width: 360, height: 900 });
  await page.screenshot({
    path: path.join(evidenceDir, 'S-001-responsive-360.png'),
    fullPage: true,
  });
  await page.setViewportSize({ width: 768, height: 900 });
  await page.screenshot({
    path: path.join(evidenceDir, 'S-001-responsive-768.png'),
    fullPage: true,
  });
});

test('reaches every control by Tab, shows focus, and submits with Enter', async ({ page }) => {
  await mockUnauthenticated(page);
  await page.route('**/api/auth/login', (route) =>
    route.fulfill({
      status: 401,
      contentType: 'application/json',
      body: JSON.stringify({
        code: 'INVALID_CREDENTIALS',
        message: 'ログインIDまたはパスワードが正しくありません。',
      }),
    }),
  );
  await page.goto('/');

  const loginId = page.getByLabel('ログインID（必須）');
  const password = page.getByLabel('パスワード（必須）');
  const toggle = page.getByRole('button', { name: '表示' });
  const submit = page.getByRole('button', { name: 'ログイン' });

  await loginId.focus();
  await page.keyboard.press('Tab');
  await expect(password).toBeFocused();
  await page.keyboard.press('Tab');
  await expect(toggle).toBeFocused();
  await page.keyboard.press('Tab');
  await expect(submit).toBeFocused();
  const outlineStyle = await submit.evaluate((element) => getComputedStyle(element).outlineStyle);
  expect(outlineStyle).not.toBe('none');
  await page.screenshot({ path: path.join(evidenceDir, 'S-001-keyboard-focus-1280.png') });

  await loginId.focus();
  await page.keyboard.type('employee001');
  await page.keyboard.press('Tab');
  await page.keyboard.type('wrong-password');
  await page.keyboard.press('Enter');
  await expect(page.getByTestId('form-error')).toHaveText(
    'ログインIDまたはパスワードが正しくありません。',
  );
  await expect(loginId).toBeFocused();
});

test('shows a field error and captures the state', async ({ page }) => {
  await mockUnauthenticated(page);
  await page.route('**/api/auth/login', (route) =>
    route.fulfill({
      status: 400,
      contentType: 'application/json',
      body: JSON.stringify({
        code: 'LOGIN_ID_INVALID_CHARACTERS',
        message: 'ログインIDが不正です',
        details: [],
        field: 'loginId',
      }),
    }),
  );
  await page.setViewportSize({ width: 1280, height: 800 });
  await page.goto('/');
  await page.getByLabel('ログインID（必須）').fill('user@01');
  await page.getByLabel('パスワード（必須）').fill('secret');
  await page.getByRole('button', { name: 'ログイン', exact: true }).click();

  await expect(page.locator('#login-id-error')).toHaveText('ログインIDが不正です');
  await expect(page.getByLabel('ログインID（必須）')).toHaveAttribute('aria-invalid', 'true');
  await expect(page.getByLabel('ログインID（必須）')).toHaveValue('user@01');
  await expect(page.getByLabel('パスワード（必須）')).toHaveValue('');
  await expect(page.getByLabel('ログインID（必須）')).toBeFocused();
  await expect(page.getByText('ログインしてください。')).toBeHidden();
  await page.screenshot({
    path: path.join(evidenceDir, 'S-001-field-error-1280.png'),
    fullPage: true,
  });
});

test('shows an authentication error and captures the state', async ({ page }) => {
  await mockUnauthenticated(page);
  await page.route('**/api/auth/login', (route) =>
    route.fulfill({
      status: 401,
      contentType: 'application/json',
      body: JSON.stringify({
        code: 'INVALID_CREDENTIALS',
        message: 'ログインIDまたはパスワードが正しくありません。',
        details: [],
      }),
    }),
  );
  await page.setViewportSize({ width: 1280, height: 800 });
  await page.goto('/');
  await page.getByLabel('ログインID（必須）').fill('employee001');
  await page.getByLabel('パスワード（必須）').fill('wrong');
  await page.getByRole('button', { name: 'ログイン', exact: true }).click();

  await expect(page.getByRole('alert')).toHaveText(
    'ログインIDまたはパスワードが正しくありません。',
  );
  await expect(page.getByLabel('ログインID（必須）')).toHaveValue('employee001');
  await expect(page.getByLabel('パスワード（必須）')).toHaveValue('');
  await expect(page.getByLabel('ログインID（必須）')).toBeFocused();
  await page.screenshot({
    path: path.join(evidenceDir, 'S-001-auth-error-1280.png'),
    fullPage: true,
  });
});

test('moves to the S-002 placeholder after login and returns to S-001 after logout', async ({
  page,
}) => {
  await mockUnauthenticated(page);
  await page.route('**/api/auth/login', (route) =>
    route.fulfill({
      status: 200,
      contentType: 'application/json',
      body: JSON.stringify({ userId: 'U0001', userRole: 'EMPLOYEE', userName: '山田 太郎' }),
    }),
  );
  await page.route('**/api/auth/csrf', (route) =>
    route.fulfill({
      status: 200,
      contentType: 'application/json',
      body: JSON.stringify({ token: 'csrf-value' }),
    }),
  );
  let logoutCsrfHeader: string | undefined;
  await page.route('**/api/auth/logout', async (route) => {
    logoutCsrfHeader = route.request().headers()['x-xsrf-token'];
    await route.fulfill({ status: 204 });
  });

  await page.goto('/');
  await page.getByLabel('ログインID（必須）').fill('employee001');
  await page.getByLabel('パスワード（必須）').fill('dummy-password');
  await page.getByRole('button', { name: 'ログイン', exact: true }).click();

  await expect(page.getByRole('heading', { name: 'S-002 日報カレンダー・一覧' })).toBeVisible();
  await expect(page.getByTestId('current-user-name')).toHaveText('山田 太郎');
  await expect(page.getByTestId('current-user-role')).toHaveText('社員');
  await page.getByRole('button', { name: 'ログアウト' }).click();

  await expect(page.getByRole('heading', { name: 'S-001 ログイン画面' })).toBeVisible();
  expect(logoutCsrfHeader).toBe('csrf-value');

  await page.reload();
  await expect(page.getByRole('heading', { name: 'S-001 ログイン画面' })).toBeVisible();
  await expect(page.getByRole('heading', { name: 'S-002 日報カレンダー・一覧' })).toBeHidden();
});
