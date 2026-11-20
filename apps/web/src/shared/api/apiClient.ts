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

export async function get<T>(path: string): Promise<T> {
  const response = await fetch(path, {
    headers: { Accept: "application/json" },
  });

  if (!response.ok) {
    let body: unknown;
    try {
      body = await response.json();
    } catch {
      // Proxies and servers may return an empty or non-JSON error body.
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

// const API_BASE_URL = (import.meta.env.VITE_API_BASE_URL ?? '').replace(/\/$/, '')
//
// export class ApiError extends Error {
//   public readonly status: number
//   public readonly body: unknown
//
//   constructor(
//     message: string,
//     status: number,
//     body: unknown,
//   ) {
//     super(message)
//     this.name = 'ApiError'
//     this.status = status
//     this.body = body
//   }
// }
//
// type RequestOptions = Omit<RequestInit, 'body'> & {
//   body?: unknown
// }
//
// function buildUrl(path: string): string {
//   if (/^https?:\/\//i.test(path)) return path
//   return `${API_BASE_URL}${path.startsWith('/') ? path : `/${path}`}`
// }
//
// async function request<T>(path: string, options: RequestOptions = {}): Promise<T> {
//   const { body, headers: suppliedHeaders, ...init } = options
//   const headers = new Headers(suppliedHeaders)
//   headers.set('Accept', 'application/json')
//
//   const hasBody = body !== undefined && body !== null
//   const isFormData = typeof FormData !== 'undefined' && body instanceof FormData
//
//   let requestBody: BodyInit | undefined
//   if (hasBody && isFormData) {
//     requestBody = body as FormData
//   } else if (hasBody && typeof body === 'string') {
//     requestBody = body
//   } else if (hasBody) {
//     headers.set('Content-Type', 'application/json')
//     requestBody = JSON.stringify(body)
//   }
//
//   const response = await fetch(buildUrl(path), {
//     ...init,
//     headers,
//     body: requestBody,
//   })
//
//   if (response.status === 204) return undefined as T
//
//   const contentType = response.headers.get('content-type') ?? ''
//   const responseBody: unknown = contentType.includes('application/json')
//     ? await response.json()
//     : await response.text()
//
//   if (!response.ok) {
//     const message =
//       typeof responseBody === 'object' && responseBody !== null && 'message' in responseBody
//         ? String(responseBody.message)
//         : `Request failed with status ${response.status}`
//     throw new ApiError(message, response.status, responseBody)
//   }
//
//   return responseBody as T
// }
//
// export const apiClient = {
//   get<T>(path: string, options?: Omit<RequestOptions, 'body' | 'method'>): Promise<T> {
//     return request<T>(path, { ...options, method: 'GET' })
//   },
//
//   post<T>(path: string, body?: unknown, options?: Omit<RequestOptions, 'body' | 'method'>): Promise<T> {
//     return request<T>(path, { ...options, method: 'POST', body })
//   },
//
//   put<T>(path: string, body?: unknown, options?: Omit<RequestOptions, 'body' | 'method'>): Promise<T> {
//     return request<T>(path, { ...options, method: 'PUT', body })
//   },
//
//   patch<T>(path: string, body?: unknown, options?: Omit<RequestOptions, 'body' | 'method'>): Promise<T> {
//     return request<T>(path, { ...options, method: 'PATCH', body })
//   },
//
//   delete<T>(path: string, options?: Omit<RequestOptions, 'body' | 'method'>): Promise<T> {
//     return request<T>(path, { ...options, method: 'DELETE' })
//   },
// }
