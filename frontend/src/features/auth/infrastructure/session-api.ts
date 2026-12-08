import { isAuthenticatedUser, isRecordValue, type AuthenticatedUser } from './auth-contract';

export type CurrentUserResult =
  | { kind: 'authenticated'; user: AuthenticatedUser }
  | { kind: 'unauthenticated' }
  | { kind: 'unavailable' };

async function readJson(response: Response): Promise<unknown> {
  const text = await response.text();
  if (text.length === 0) return null;
  try {
    return JSON.parse(text) as unknown;
  } catch {
    return null;
  }
}

/** 起動時・画面表示時の認証状態確認。401と通信・応答異常を区別する。 */
export async function getCurrentUser(fetchImpl: typeof fetch = fetch): Promise<CurrentUserResult> {
  let response: Response;
  try {
    response = await fetchImpl('/api/auth/me', {
      method: 'GET',
      credentials: 'same-origin',
      headers: { Accept: 'application/json' },
    });
  } catch {
    return { kind: 'unavailable' };
  }

  if (response.status === 401) return { kind: 'unauthenticated' };
  if (response.status !== 200) return { kind: 'unavailable' };

  try {
    const body = await readJson(response);
    return isAuthenticatedUser(body)
      ? { kind: 'authenticated', user: body }
      : { kind: 'unavailable' };
  } catch {
    return { kind: 'unavailable' };
  }
}

async function fetchCsrfToken(fetchImpl: typeof fetch): Promise<string | null> {
  try {
    const response = await fetchImpl('/api/auth/csrf', {
      method: 'GET',
      credentials: 'same-origin',
      headers: { Accept: 'application/json' },
    });
    if (response.status !== 200) return null;
    const body = await readJson(response);
    return isRecordValue(body) && typeof body.token === 'string' && body.token.length > 0
      ? body.token
      : null;
  } catch {
    return null;
  }
}

/** CSRFを取得してログアウトし、204だけを成功として扱う。 */
export async function logout(fetchImpl: typeof fetch = fetch): Promise<boolean> {
  const token = await fetchCsrfToken(fetchImpl);
  if (token === null) return false;

  try {
    const response = await fetchImpl('/api/auth/logout', {
      method: 'POST',
      credentials: 'same-origin',
      headers: { Accept: 'application/json', 'X-XSRF-TOKEN': token },
    });
    return response.status === 204;
  } catch {
    return false;
  }
}
