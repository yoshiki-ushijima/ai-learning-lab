import { describe, expect, it, vi } from 'vitest';
import fc from 'fast-check';
import { login, NETWORK_ERROR_MESSAGE } from '../src/features/auth/infrastructure/login-api';

function response(body: unknown, status: number): Response {
  return new Response(JSON.stringify(body), {
    status,
    headers: { 'Content-Type': 'application/json' },
  });
}

describe('login API client properties', () => {
  it('preserves any valid server message for a known field error', async () => {
    await fc.assert(
      fc.asyncProperty(fc.string({ minLength: 1 }), async (message) => {
        const fetchImpl = vi.fn<typeof fetch>().mockResolvedValue(
          response(
            {
              code: 'PASSWORD_INVALID_CHARACTERS',
              message,
              details: [],
              field: 'password',
            },
            400,
          ),
        );

        const result = await login('employee001', 'secret', fetchImpl);

        expect(result).toEqual({ kind: 'field', field: 'password', message });
      }),
      { seed: 20261122, numRuns: 200 },
    );
  });

  it('never displays an arbitrary message as a field error when the field is unknown', async () => {
    await fc.assert(
      fc.asyncProperty(
        fc.string({ minLength: 1 }),
        fc.string({ minLength: 1 }).filter((field) => field !== 'loginId' && field !== 'password'),
        async (message, field) => {
          const fetchImpl = vi
            .fn<typeof fetch>()
            .mockResolvedValue(response({ code: 'LOGIN_ID_REQUIRED', message, field }, 400));

          const result = await login('employee001', 'secret', fetchImpl);

          expect(result).toEqual({ kind: 'form', message });
        },
      ),
      { seed: 20261122, numRuns: 200 },
    );
  });

  it('never treats a non-contract success body as success', async () => {
    await fc.assert(
      fc.asyncProperty(fc.string(), async (userRole) => {
        fc.pre(userRole !== 'EMPLOYEE' && userRole !== 'MANAGER' && userRole !== 'ADMIN');
        const fetchImpl = vi
          .fn<typeof fetch>()
          .mockResolvedValue(response({ userId: 'U0001', userRole, userName: 'name' }, 200));

        const result = await login('employee001', 'secret', fetchImpl);

        expect(result).toEqual({ kind: 'form', message: NETWORK_ERROR_MESSAGE });
      }),
      { seed: 20261122, numRuns: 200 },
    );
  });
});
