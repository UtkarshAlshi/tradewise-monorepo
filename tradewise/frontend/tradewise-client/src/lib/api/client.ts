import { useAuthStore } from "@/store/auth-store";

export const API_BASE_URL = process.env.NEXT_PUBLIC_API_BASE_URL ?? "http://localhost:8000";

export class ApiError extends Error {
  readonly status: number;
  readonly fieldErrors?: Record<string, string>;

  constructor(message: string, status: number, fieldErrors?: Record<string, string>) {
    super(message);
    this.name = "ApiError";
    this.status = status;
    this.fieldErrors = fieldErrors;
  }
}

function describeStatus(status: number) {
  if (status === 0) return "Cannot reach the TradeWise API. Is the gateway running?";
  if (status === 401) return "Your session has expired. Please log in again.";
  if (status === 403) return "You do not have access to this resource.";
  if (status === 404) return "The requested resource was not found.";
  if (status >= 500) return "The server ran into a problem. Please try again.";
  return `Request failed with status ${status}`;
}

async function readError(response: Response): Promise<ApiError> {
  let message = describeStatus(response.status);
  let fieldErrors: Record<string, string> | undefined;
  try {
    const data = await response.json();
    if (typeof data?.message === "string" && data.message.trim()) message = data.message;
    else if (typeof data?.error === "string" && data.error.trim()) message = data.error;
    if (data?.fieldErrors && typeof data.fieldErrors === "object") fieldErrors = data.fieldErrors;
  } catch {
    // Non-JSON body: keep the status-based message.
  }
  return new ApiError(message, response.status, fieldErrors);
}

/**
 * Fetch wrapper for the gateway. When an authenticated request comes back 401 the
 * stored session is cleared; the (app) layout then redirects to /login.
 */
export async function apiFetch<T>(path: string, options: RequestInit = {}, token?: string | null): Promise<T> {
  const headers = new Headers(options.headers ?? {});
  if (options.body !== undefined && !(options.body instanceof FormData)) {
    headers.set("Content-Type", "application/json");
  }
  if (token) {
    headers.set("Authorization", `Bearer ${token}`);
  }

  let response: Response;
  try {
    response = await fetch(`${API_BASE_URL}${path}`, { ...options, headers, cache: "no-store" });
  } catch {
    throw new ApiError(describeStatus(0), 0);
  }

  if (!response.ok) {
    const error = await readError(response);
    if (response.status === 401 && token && useAuthStore.getState().token === token) {
      useAuthStore.getState().clearSession();
    }
    throw error;
  }

  if (response.status === 204 || response.headers.get("content-length") === "0") {
    return null as T;
  }
  const text = await response.text();
  return (text ? JSON.parse(text) : null) as T;
}
