import { describe, expect, it, vi } from 'vitest';
import { getCurrentUser, logout } from '../src/features/auth/infrastructure/session-api';

function json(body: unknown, status = 200): Response {
  return new Response(JSON.stringify(body), {
    status,
    headers: { 'Content-Type': 'application/json' },
  });
}

describe('session API client', () => {
  it('returns the latest user for a valid 200', async () => {
    const fetchImpl = vi
      .fn<typeof fetch>()
      .mockResolvedValue(json({ userId: 'U0002', userRole: 'MANAGER', userName: '佐藤 花子' }));

    await expect(getCurrentUser(fetchImpl)).resolves.toEqual({
      kind: 'authenticated',
      user: { userId: 'U0002', userRole: 'MANAGER', userName: '佐藤 花子' },
    });
    expect(fetchImpl).toHaveBeenCalledWith('/api/auth/me', {
      method: 'GET',
      credentials: 'same-origin',
      headers: { Accept: 'application/json' },
    });
  });

  it('distinguishes 401 from a transport failure', async () => {
    const unauthorized = vi
      .fn<typeof fetch>()
      .mockResolvedValue(json({ code: 'UNAUTHENTICATED' }, 401));
    const failed = vi.fn<typeof fetch>().mockRejectedValue(new TypeError('offline'));

    await expect(getCurrentUser(unauthorized)).resolves.toEqual({ kind: 'unauthenticated' });
    await expect(getCurrentUser(failed)).resolves.toEqual({ kind: 'unavailable' });
  });

  it.each([
    ['500', () => json({}, 500)],
    ['invalid shape', () => json({ userId: 'U1', userRole: 'ROOT', userName: 'x' })],
    ['204', () => new Response(null, { status: 204 })],
  ])('treats %s as unavailable rather than authenticated', async (_label, factory) => {
    const fetchImpl = vi.fn<typeof fetch>().mockResolvedValue(factory());

    await expect(getCurrentUser(fetchImpl)).resolves.toEqual({ kind: 'unavailable' });
  });

  it('gets a CSRF token then posts logout with the header and no body', async () => {
    const fetchImpl = vi
      .fn<typeof fetch>()
      .mockResolvedValueOnce(json({ token: 'csrf-value' }))
      .mockResolvedValueOnce(new Response(null, { status: 204 }));

    await expect(logout(fetchImpl)).resolves.toBe(true);

    expect(fetchImpl).toHaveBeenNthCalledWith(1, '/api/auth/csrf', {
      method: 'GET',
      credentials: 'same-origin',
      headers: { Accept: 'application/json' },
    });
    expect(fetchImpl).toHaveBeenNthCalledWith(2, '/api/auth/logout', {
      method: 'POST',
      credentials: 'same-origin',
      headers: { Accept: 'application/json', 'X-XSRF-TOKEN': 'csrf-value' },
    });
  });

  it('treats malformed 200, CSRF transport failure, and logout transport failure as unavailable', async () => {
    const malformed = vi
      .fn<typeof fetch>()
      .mockResolvedValue(new Response('not json', { status: 200 }));
    const csrfNetwork = vi.fn<typeof fetch>().mockRejectedValue(new TypeError('offline'));
    const logoutNetwork = vi
      .fn<typeof fetch>()
      .mockResolvedValueOnce(json({ token: 'csrf-value' }))
      .mockRejectedValueOnce(new TypeError('offline'));

    await expect(getCurrentUser(malformed)).resolves.toEqual({ kind: 'unavailable' });
    await expect(logout(csrfNetwork)).resolves.toBe(false);
    await expect(logout(logoutNetwork)).resolves.toBe(false);
  });

  it('rejects malformed CSRF responses and non-200 CSRF status', async () => {
    const malformed = vi.fn<typeof fetch>().mockResolvedValue(json({ token: 123 }));
    const missing = vi.fn<typeof fetch>().mockResolvedValue(json({}));
    const serverError = vi.fn<typeof fetch>().mockResolvedValue(json({}, 500));

    await expect(logout(malformed)).resolves.toBe(false);
    await expect(logout(missing)).resolves.toBe(false);
    await expect(logout(serverError)).resolves.toBe(false);
  });

  it('returns false when CSRF retrieval fails or logout is not 204', async () => {
    const csrfFailure = vi.fn<typeof fetch>().mockResolvedValue(json({ token: '' }));
    const logoutFailure = vi
      .fn<typeof fetch>()
      .mockResolvedValueOnce(json({ token: 'csrf-value' }))
      .mockResolvedValueOnce(json({ code: 'FORBIDDEN' }, 403));

    await expect(logout(csrfFailure)).resolves.toBe(false);
    await expect(logout(logoutFailure)).resolves.toBe(false);
  });
});
