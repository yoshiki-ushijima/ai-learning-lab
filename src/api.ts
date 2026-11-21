import type {
  ApiErrorBody,
  CreateManagedUserInput,
  ManagedUser,
  MasterData,
  ReportDetail,
  ReportInput,
  ReportSearchCriteria,
  ReportSummary,
  User,
} from "./types";

function asRecord(value: unknown): Record<string, unknown> {
  if (!value || typeof value !== "object" || Array.isArray(value)) {
    throw new ApiError(502, {
      code: "INVALID_RESPONSE",
      message: "サーバーから不正な応答を受信しました。再度お試しください。",
    });
  }
  return value as Record<string, unknown>;
}

function requireString(record: Record<string, unknown>, key: string): string {
  const value = record[key];
  if (typeof value !== "string") {
    throw new ApiError(502, {
      code: "INVALID_RESPONSE",
      message: "サーバーから不正な応答を受信しました。再度お試しください。",
    });
  }
  return value;
}

function optionalString(
  record: Record<string, unknown>,
  key: string,
): string | null {
  const value = record[key];
  return value == null ? null : requireString(record, key);
}

function requireUserRole(value: unknown): User["role"] {
  if (value !== "EMPLOYEE" && value !== "MANAGER" && value !== "ADMIN") {
    throw new ApiError(502, {
      code: "INVALID_RESPONSE",
      message: "サーバーから不正な応答を受信しました。再度お試しください。",
    });
  }
  return value;
}

function decodeUser(value: unknown): User {
  const record = asRecord(value);
  return {
    userId: requireString(record, "userId"),
    employeeId: requireString(record, "employeeId"),
    userName: requireString(record, "userName"),
    role: requireUserRole(record.role),
    groupId: optionalString(record, "groupId"),
    groupName: optionalString(record, "groupName"),
    breakTypeId: optionalString(record, "breakTypeId"),
    breakTypeName: optionalString(record, "breakTypeName"),
    workTimeTypeId: optionalString(record, "workTimeTypeId"),
    workTimeTypeName: optionalString(record, "workTimeTypeName"),
  };
}

function decodeManagedUser(value: unknown): ManagedUser {
  const record = asRecord(value);
  if (
    !Array.isArray(record.managerGroupIds) ||
    record.managerGroupIds.some((groupId) => typeof groupId !== "string")
  ) {
    throw new ApiError(502, {
      code: "INVALID_RESPONSE",
      message: "サーバーから不正な応答を受信しました。再度お試しください。",
    });
  }
  return {
    userId: requireString(record, "userId"),
    employeeId: requireString(record, "employeeId"),
    loginId: requireString(record, "loginId"),
    userName: requireString(record, "userName"),
    role: requireUserRole(record.role),
    groupId: optionalString(record, "groupId"),
    groupName: optionalString(record, "groupName"),
    breakTypeId: optionalString(record, "breakTypeId"),
    breakTypeName: optionalString(record, "breakTypeName"),
    workTimeTypeId: optionalString(record, "workTimeTypeId"),
    workTimeTypeName: optionalString(record, "workTimeTypeName"),
    managerGroupIds: record.managerGroupIds as string[],
    createdAt: requireString(record, "createdAt"),
    updatedAt: requireString(record, "updatedAt"),
  };
}

export class ApiError extends Error {
  readonly status: number;
  readonly code: string;
  readonly fieldErrors: Record<string, string>;

  constructor(status: number, body: ApiErrorBody) {
    super(body.message);
    this.name = "ApiError";
    this.status = status;
    this.code = body.code;
    this.fieldErrors = body.fieldErrors ?? {};
  }
}

let csrfToken: { token: string; headerName: string } | null = null;
let unauthorizedHandler: ((message?: string) => void) | null = null;

export function setUnauthorizedHandler(
  handler: (message?: string) => void,
): void {
  unauthorizedHandler = handler;
}

async function parseResponse<T>(
  response: Response,
  notifyUnauthorized: boolean,
): Promise<T> {
  if (response.ok) {
    if (response.status === 204) {
      return undefined as T;
    }
    return (await response.json()) as T;
  }

  const body = (await response.json().catch(() => ({
    code: "UNKNOWN_ERROR",
    message: "サーバーとの通信に失敗しました。時間をおいて再度お試しください。",
  }))) as ApiErrorBody;

  if (response.status === 401 && notifyUnauthorized) {
    unauthorizedHandler?.(body.message);
  }

  throw new ApiError(response.status, body);
}

async function request<T>(
  path: string,
  init: RequestInit = {},
  notifyUnauthorized = true,
): Promise<T> {
  const headers = new Headers(init.headers);
  headers.set("Accept", "application/json");
  if (init.body) {
    headers.set("Content-Type", "application/json");
  }

  const response = await fetch(path, {
    ...init,
    headers,
    credentials: "same-origin",
    cache: "no-store",
  });
  return parseResponse<T>(response, notifyUnauthorized);
}

async function getCsrfToken(): Promise<string> {
  if (csrfToken) {
    return csrfToken.token;
  }

  const response = await request<{
    token: string;
    headerName: string;
    parameterName: string;
  }>("/api/auth/csrf");
  csrfToken = {
    token: response.token,
    headerName: response.headerName || "X-CSRF-TOKEN",
  };
  return csrfToken.token;
}

async function mutate<T>(
  path: string,
  method: "POST" | "PUT",
  body: unknown,
  handleUnauthorized = true,
): Promise<T> {
  await getCsrfToken();
  if (!csrfToken) {
    throw new ApiError(502, {
      code: "INVALID_RESPONSE",
      message: "CSRFトークンを取得できませんでした。",
    });
  }
  try {
    return await request<T>(path, {
      method,
      headers: { [csrfToken.headerName]: csrfToken.token },
      body: JSON.stringify(body),
    }, handleUnauthorized);
  } catch (error) {
    if (error instanceof ApiError && error.status === 403) {
      csrfToken = null;
    }
    throw error;
  }
}

export async function currentUser(): Promise<User> {
  return decodeUser(await request<unknown>("/api/auth/me"));
}

export async function login(loginId: string, password: string): Promise<User> {
  const user = decodeUser(await mutate<unknown>("/api/auth/login", "POST", {
    loginId,
    password,
  }, false));
  csrfToken = null;
  return user;
}

export async function logout(): Promise<void> {
  try {
    await mutate<void>("/api/auth/logout", "POST", {});
  } finally {
    csrfToken = null;
  }
}

export async function loadMasterData(): Promise<MasterData> {
  const value = asRecord(await request<unknown>("/api/master-data"));
  const keys: Array<keyof MasterData> = [
    "projects",
    "workCategories",
    "holidayTypes",
    "breakTypes",
    "workTimeTypes",
    "employees",
    "groups",
  ];
  if (keys.some((key) => !Array.isArray(value[key]))) {
    throw new ApiError(502, {
      code: "INVALID_RESPONSE",
      message: "サーバーから不正な応答を受信しました。再度お試しください。",
    });
  }
  return value as unknown as MasterData;
}

export async function loadManagedUsers(): Promise<ManagedUser[]> {
  const values = await request<unknown>("/api/admin/users");
  if (!Array.isArray(values)) {
    throw new ApiError(502, {
      code: "INVALID_RESPONSE",
      message: "サーバーから不正な応答を受信しました。再度お試しください。",
    });
  }
  return values.map(decodeManagedUser);
}

export async function createManagedUser(
  input: CreateManagedUserInput,
): Promise<ManagedUser> {
  return decodeManagedUser(
    await mutate<unknown>("/api/admin/users", "POST", input),
  );
}

export async function searchReports(
  criteria: ReportSearchCriteria,
): Promise<ReportSummary[]> {
  const params = new URLSearchParams();
  if (criteria.from && criteria.to) {
    params.set("from", criteria.from);
    params.set("to", criteria.to);
  } else if (criteria.month) {
    params.set("month", criteria.month);
  }
  if (criteria.employeeId) params.set("employeeId", criteria.employeeId);
  if (criteria.groupId) params.set("groupId", criteria.groupId);
  if (criteria.approvalStatus) {
    params.set("approvalStatus", criteria.approvalStatus);
  }
  if (criteria.holidayType) params.set("holidayType", criteria.holidayType);
  const value = await request<unknown>(`/api/reports?${params.toString()}`);
  if (!Array.isArray(value)) {
    throw new ApiError(502, {
      code: "INVALID_RESPONSE",
      message: "サーバーから不正な応答を受信しました。再度お試しください。",
    });
  }
  return value as ReportSummary[];
}

export async function loadReport(reportId: string): Promise<ReportDetail> {
  const value = asRecord(await request<unknown>(
    `/api/reports/${encodeURIComponent(reportId)}`,
  ));
  if (!Array.isArray(value.workItems)) {
    throw new ApiError(502, {
      code: "INVALID_RESPONSE",
      message: "サーバーから不正な応答を受信しました。再度お試しください。",
    });
  }
  return value as unknown as ReportDetail;
}

export async function createReport(input: ReportInput): Promise<ReportDetail> {
  return loadReportDetailFromResponse(
    await mutate<unknown>("/api/reports", "POST", input),
  );
}

export async function updateReport(
  reportId: string,
  input: ReportInput,
): Promise<ReportDetail> {
  return loadReportDetailFromResponse(await mutate<unknown>(
    `/api/reports/${encodeURIComponent(reportId)}`,
    "PUT",
    input,
  ));
}

function loadReportDetailFromResponse(value: unknown): ReportDetail {
  const record = asRecord(value);
  if (!Array.isArray(record.workItems)) {
    throw new ApiError(502, {
      code: "INVALID_RESPONSE",
      message: "サーバーから不正な応答を受信しました。再度お試しください。",
    });
  }
  return record as unknown as ReportDetail;
}
