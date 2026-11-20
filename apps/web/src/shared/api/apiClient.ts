export class ApiError extends Error {
  public readonly status: number;
  public readonly code: string;

  constructor(status: number, code: string, message: string) {
    super(message);
    this.name = "ApiError";
    this.status = status;
    this.code = code;
  }
}

export type RequestOptions = Omit<RequestInit, "method" | "body">;

async function request<T>(
  method: string,
  path: string,
  options: RequestOptions = {},
  body?: unknown,
): Promise<T> {
  const headers = new Headers(options.headers);
  if (!headers.has("Accept")) headers.set("Accept", "application/json");

  let requestBody: BodyInit | undefined;
  if (body instanceof FormData) {
    requestBody = body;
    headers.delete("Content-Type");
  } else if (body !== undefined) {
    requestBody = JSON.stringify(body);
    if (!headers.has("Content-Type")) {
      headers.set("Content-Type", "application/json");
    }
  }

  const response = await fetch(path, {
    ...options,
    method,
    headers,
    body: requestBody,
  });

  if (!response.ok) {
    let body: unknown;
    try {
      body = await response.json();
    } catch {
    }

    const code =
      typeof body === "object" && body !== null &&
      "code" in body && typeof body.code === "string" && body.code.trim()
        ? body.code
        : `HTTP_${response.status}`;
    const message =
      typeof body === "object" && body !== null &&
      "message" in body && typeof body.message === "string" && body.message.trim()
        ? body.message
        : `Request failed with status ${response.status}`;

    throw new ApiError(response.status, code, message);
  }

  if (response.status === 204 || response.status === 205) {
    return undefined as T;
  }

  const text = await response.text();
  if (!text.trim()) return undefined as T;

  const data: unknown = JSON.parse(text);

  return data as T;
}

export function get<T>(path: string, options?: RequestOptions): Promise<T> {
  return request<T>("GET", path, options);
}

export function post<T>(path: string, body?: unknown, options?: RequestOptions): Promise<T> {
  return request<T>("POST", path, options, body);
}

export function put<T>(path: string, body?: unknown, options?: RequestOptions): Promise<T> {
  return request<T>("PUT", path, options, body);
}

export function patch<T>(path: string, body?: unknown, options?: RequestOptions): Promise<T> {
  return request<T>("PATCH", path, options, body);
}

// The API's update endpoints use PUT.
export const update = put;

export function del<T = void>(path: string, options?: RequestOptions): Promise<T> {
  return request<T>("DELETE", path, options);
}

export { del as delete };

export const apiClient = { get, post, put, patch, update, delete: del };
