import { describe, expect, it, vi } from 'vitest';
import { login, NETWORK_ERROR_MESSAGE } from '../src/features/auth/infrastructure/login-api';

function jsonResponse(body: unknown, status = 200): Response {
  return new Response(JSON.stringify(body), {
    status,
    headers: { 'Content-Type': 'application/json' },
  });
}

function fetchMock(): ReturnType<typeof vi.fn<typeof fetch>> {
  return vi.fn<typeof fetch>();
}

describe('login API client', () => {
  it('posts the untransformed input once and returns the valid user', async () => {
    const fetchImpl = fetchMock();
    fetchImpl.mockResolvedValue(
      jsonResponse({ userId: 'U0001', userRole: 'EMPLOYEE', userName: '山田 太郎' }),
    );

    const result = await login(' employee001 ', ' secret ', fetchImpl);

    expect(fetchImpl).toHaveBeenCalledOnce();
    const [url, init] = fetchImpl.mock.calls[0];
    expect(url).toBe('/api/auth/login');
    expect(init?.method).toBe('POST');
    expect(init?.credentials).toBe('same-origin');
    expect(init?.headers).toMatchObject({
      Accept: 'application/json',
      'Content-Type': 'application/json',
    });
    const body = init?.body;
    expect(typeof body).toBe('string');
    if (typeof body !== 'string') throw new Error('request body must be a string');
    expect(JSON.parse(body)).toEqual({
      loginId: ' employee001 ',
      password: ' secret ',
    });
    expect(result).toEqual({
      kind: 'success',
      user: { userId: 'U0001', userRole: 'EMPLOYEE', userName: '山田 太郎' },
    });
  });

  it('maps a 400 field error to the corresponding field and message', async () => {
    const fetchImpl = fetchMock();
    fetchImpl.mockResolvedValue(
      jsonResponse(
        {
          code: 'LOGIN_ID_INVALID_CHARACTERS',
          message: 'ログインIDが不正です',
          details: [],
          field: 'loginId',
        },
        400,
      ),
    );

    await expect(login('user@01', 'secret', fetchImpl)).resolves.toEqual({
      kind: 'field',
      field: 'loginId',
      message: 'ログインIDが不正です',
    });
  });

  it('moves an unknown field to the form error', async () => {
    const fetchImpl = fetchMock();
    fetchImpl.mockResolvedValue(
      jsonResponse(
        { code: 'LOGIN_ID_REQUIRED', message: 'ログインIDを入力してください。', field: 'unknown' },
        400,
      ),
    );

    await expect(login('', 'secret', fetchImpl)).resolves.toEqual({
      kind: 'form',
      message: 'ログインIDを入力してください。',
    });
  });

  it('returns the credential failure message for a valid 401 body', async () => {
    const fetchImpl = fetchMock();
    fetchImpl.mockResolvedValue(
      jsonResponse(
        {
          code: 'INVALID_CREDENTIALS',
          message: 'ログインIDまたはパスワードが正しくありません。',
          details: [],
        },
        401,
      ),
    );

    await expect(login('employee001', 'wrong', fetchImpl)).resolves.toEqual({
      kind: 'form',
      message: 'ログインIDまたはパスワードが正しくありません。',
    });
  });

  it.each([
    ['500', () => jsonResponse({ code: 'INTERNAL_ERROR', message: '内部エラー' }, 500)],
    ['204', () => new Response(null, { status: 204 })],
    ['invalid JSON', () => new Response('not json', { status: 400 })],
    [
      'unknown 400 code',
      () => jsonResponse({ code: 'OTHER', message: 'x', field: 'loginId' }, 400),
    ],
    [
      'prototype 400 code',
      () => jsonResponse({ code: 'constructor', message: 'x', field: 'loginId' }, 400),
    ],
    ['unknown 401 code', () => jsonResponse({ code: 'OTHER', message: 'x' }, 401)],
    ['invalid success role', () => jsonResponse({ userId: 'U1', userRole: 'ROOT', userName: 'x' })],
    [
      'empty success userId',
      () => jsonResponse({ userId: '', userRole: 'EMPLOYEE', userName: 'x' }),
    ],
    [
      'empty success userName',
      () => jsonResponse({ userId: 'U1', userRole: 'EMPLOYEE', userName: '' }),
    ],
  ])('uses the safe network/response message for %s', async (_label, responseFactory) => {
    const fetchImpl = fetchMock();
    fetchImpl.mockResolvedValue(responseFactory());

    await expect(login('employee001', 'secret', fetchImpl)).resolves.toEqual({
      kind: 'form',
      message: NETWORK_ERROR_MESSAGE,
    });
  });

  it('uses the API message for an unknown-field validation error', async () => {
    const fetchImpl = fetchMock();
    fetchImpl.mockResolvedValue(
      jsonResponse(
        { code: 'VALIDATION_ERROR', message: '入力内容の形式が不正です。', details: [] },
        400,
      ),
    );

    await expect(login('employee001', 'secret', fetchImpl)).resolves.toEqual({
      kind: 'form',
      message: '入力内容の形式が不正です。',
    });
  });

  it('rejects an incomplete 400 or 401 body', async () => {
    const missingMessage = fetchMock().mockResolvedValue(
      jsonResponse({ code: 'LOGIN_ID_REQUIRED', field: 'loginId' }, 400),
    );
    const invalid401 = fetchMock().mockResolvedValue(new Response('not json', { status: 401 }));
    const missing401Message = fetchMock().mockResolvedValue(
      jsonResponse({ code: 'INVALID_CREDENTIALS' }, 401),
    );

    await expect(login('', 'secret', missingMessage)).resolves.toEqual({
      kind: 'form',
      message: NETWORK_ERROR_MESSAGE,
    });
    await expect(login('', 'secret', invalid401)).resolves.toEqual({
      kind: 'form',
      message: NETWORK_ERROR_MESSAGE,
    });
    await expect(login('', 'secret', missing401Message)).resolves.toEqual({
      kind: 'form',
      message: NETWORK_ERROR_MESSAGE,
    });
  });

  it('uses the safe network message when fetch rejects', async () => {
    const fetchImpl = fetchMock();
    fetchImpl.mockRejectedValue(new TypeError('Failed to fetch'));

    await expect(login('employee001', 'secret', fetchImpl)).resolves.toEqual({
      kind: 'form',
      message: NETWORK_ERROR_MESSAGE,
    });
  });
});
