import { isAuthenticatedUser, isRecordValue, type AuthenticatedUser } from './auth-contract';

export const NETWORK_ERROR_MESSAGE = '通信に失敗しました。時間をおいて再度お試しください。';

export type LoginResult =
  | { kind: 'success'; user: AuthenticatedUser }
  | { kind: 'field'; field: 'loginId' | 'password'; message: string }
  | { kind: 'form'; message: string };

const FIELD_BY_CODE: Record<string, 'loginId' | 'password'> = {
  LOGIN_ID_REQUIRED: 'loginId',
  LOGIN_ID_TOO_LONG: 'loginId',
  LOGIN_ID_INVALID_CHARACTERS: 'loginId',
  PASSWORD_REQUIRED: 'password',
  PASSWORD_TOO_LONG: 'password',
  PASSWORD_INVALID_CHARACTERS: 'password',
};

function formError(message: string): LoginResult {
  return { kind: 'form', message };
}

function safeMessage(body: Record<string, unknown>): string | null {
  return typeof body.message === 'string' && body.message.length > 0 ? body.message : null;
}

async function readJson(response: Response): Promise<unknown> {
  const text = await response.text();
  if (text.length === 0) return null;
  try {
    return JSON.parse(text) as unknown;
  } catch {
    return null;
  }
}

function successResult(body: unknown): LoginResult {
  return isAuthenticatedUser(body)
    ? { kind: 'success', user: body }
    : formError(NETWORK_ERROR_MESSAGE);
}

function validationResult(body: unknown): LoginResult {
  if (!isRecordValue(body)) return formError(NETWORK_ERROR_MESSAGE);
  const message = safeMessage(body);
  if (message === null) return formError(NETWORK_ERROR_MESSAGE);

  const field = typeof body.field === 'string' ? body.field : null;
  const code = typeof body.code === 'string' ? body.code : null;
  const expectedField =
    code !== null && Object.prototype.hasOwnProperty.call(FIELD_BY_CODE, code)
      ? FIELD_BY_CODE[code]
      : undefined;

  if (expectedField !== undefined && field === expectedField) {
    return { kind: 'field', field: expectedField, message };
  }
  if (code === 'VALIDATION_ERROR') return formError(message);
  if (expectedField !== undefined) return formError(message);
  return formError(NETWORK_ERROR_MESSAGE);
}

function unauthorizedResult(body: unknown): LoginResult {
  if (!isRecordValue(body) || body.code !== 'INVALID_CREDENTIALS') {
    return formError(NETWORK_ERROR_MESSAGE);
  }
  const message = safeMessage(body);
  return message === null ? formError(NETWORK_ERROR_MESSAGE) : formError(message);
}

/** S-001の入力を変換せず1回だけ送信し、HTTP状態と本文を画面向けの結果へ分類する。 */
export async function login(
  loginId: string,
  password: string,
  fetchImpl: typeof fetch = fetch,
): Promise<LoginResult> {
  let response: Response;
  try {
    response = await fetchImpl('/api/auth/login', {
      method: 'POST',
      credentials: 'same-origin',
      headers: {
        Accept: 'application/json',
        'Content-Type': 'application/json',
      },
      body: JSON.stringify({ loginId, password }),
    });
  } catch {
    return formError(NETWORK_ERROR_MESSAGE);
  }

  if (response.status === 200) {
    return successResult(await readJson(response));
  }
  if (response.status === 400) {
    return validationResult(await readJson(response));
  }
  if (response.status === 401) {
    return unauthorizedResult(await readJson(response));
  }
  return formError(NETWORK_ERROR_MESSAGE);
}
