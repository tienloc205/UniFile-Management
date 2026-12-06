import type { ApiError } from '../types';

export const BASE_URL = '/api/v1';
const TOKEN_KEY = 'unifile_access_token';

let unauthorizedHandler: (() => void) | null = null;

export const authStorage = {
  getToken(): string | null {
    return localStorage.getItem(TOKEN_KEY);
  },
  setToken(token: string) {
    localStorage.setItem(TOKEN_KEY, token);
  },
  clearToken() {
    localStorage.removeItem(TOKEN_KEY);
  },
  onUnauthorized(cb: () => void) {
    unauthorizedHandler = cb;
  },
};

export async function authFetch(input: RequestInfo | URL, init: RequestInit = {}): Promise<Response> {
  const token = authStorage.getToken();
  const headers = new Headers(init.headers);
  if (token && !headers.has('Authorization')) {
    headers.set('Authorization', `Bearer ${token}`);
  }
  const res = await fetch(input, { ...init, headers });
  if (res.status === 401 && unauthorizedHandler) {
    authStorage.clearToken();
    unauthorizedHandler();
  }
  return res;
}

export async function handleResponse<T>(res: Response): Promise<T> {
  if (!res.ok) {
    let errDetail: ApiError = {
      status: res.status,
      message: `Yêu cầu thất bại với mã lỗi HTTP ${res.status}`,
    };
    try {
      const data = await res.json();
      if (data && data.message) {
        errDetail = {
          errorCode: data.errorCode,
          message: data.message,
          status: data.status || res.status,
        };
      }
    } catch {
      // ignore json parse error
    }
    throw new Error(errDetail.message || `Lỗi ${res.status}`);
  }

  if (res.status === 204) {
    return {} as T;
  }

  return res.json();
}
