export const USER_ROLES = ['EMPLOYEE', 'MANAGER', 'ADMIN'] as const;
export type UserRole = (typeof USER_ROLES)[number];

export interface AuthenticatedUser {
  userId: string;
  userRole: UserRole;
  userName: string;
}

function isRecord(value: unknown): value is Record<string, unknown> {
  return typeof value === 'object' && value !== null && !Array.isArray(value);
}

function isNonEmptyString(value: unknown): value is string {
  return typeof value === 'string' && value.length > 0;
}

export function isAuthenticatedUser(value: unknown): value is AuthenticatedUser {
  return (
    isRecord(value) &&
    isNonEmptyString(value.userId) &&
    USER_ROLES.includes(value.userRole as UserRole) &&
    isNonEmptyString(value.userName)
  );
}

export function isRecordValue(value: unknown): value is Record<string, unknown> {
  return isRecord(value);
}
