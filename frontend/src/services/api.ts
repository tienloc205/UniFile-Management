import type {
  ProviderConnection,
  RegisterLocalRequest,
  FileItem,
  ApiError,
  AuthUser,
  AuthResponse,
  ApiTokenItem,
  ConnectionRole,
  ConnectionMember,
} from '../types';

const BASE_URL = '/api/v1';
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

async function authFetch(input: RequestInfo | URL, init: RequestInit = {}): Promise<Response> {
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

async function handleResponse<T>(res: Response): Promise<T> {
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

export const api = {
  // Auth APIs
  async register(email: string, password: string, displayName?: string): Promise<AuthResponse> {
    const res = await fetch(`${BASE_URL}/auth/register`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ email, password, displayName }),
    });
    const data = await handleResponse<AuthResponse>(res);
    authStorage.setToken(data.accessToken);
    return data;
  },

  async login(email: string, password: string): Promise<AuthResponse> {
    const res = await fetch(`${BASE_URL}/auth/login`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ email, password }),
    });
    const data = await handleResponse<AuthResponse>(res);
    authStorage.setToken(data.accessToken);
    return data;
  },

  async getGoogleLoginUrl(): Promise<{ configured: boolean; authUrl?: string; message?: string }> {
    const res = await fetch(`${BASE_URL}/auth/google/start`);
    return res.json();
  },

  async getMe(): Promise<AuthUser> {
    const res = await authFetch(`${BASE_URL}/auth/me`);
    return handleResponse<AuthUser>(res);
  },

  async listApiTokens(): Promise<ApiTokenItem[]> {
    const res = await authFetch(`${BASE_URL}/auth/tokens`);
    return handleResponse<ApiTokenItem[]>(res);
  },

  async createApiToken(name: string, expiresInDays?: number): Promise<ApiTokenItem> {
    const res = await authFetch(`${BASE_URL}/auth/tokens`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ name, expiresInDays }),
    });
    return handleResponse<ApiTokenItem>(res);
  },

  async revokeApiToken(tokenId: number): Promise<void> {
    const res = await authFetch(`${BASE_URL}/auth/tokens/${tokenId}`, {
      method: 'DELETE',
    });
    return handleResponse<void>(res);
  },

  // Provider APIs
  async listProviders(): Promise<ProviderConnection[]> {
    const res = await authFetch(`${BASE_URL}/providers`);
    return handleResponse<ProviderConnection[]>(res);
  },

  async getProvider(id: number): Promise<ProviderConnection> {
    const res = await authFetch(`${BASE_URL}/providers/${id}`);
    return handleResponse<ProviderConnection>(res);
  },

  async registerLocalProvider(data: RegisterLocalRequest): Promise<ProviderConnection> {
    const res = await authFetch(`${BASE_URL}/providers/local`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify(data),
    });
    return handleResponse<ProviderConnection>(res);
  },

  async disconnectProvider(id: number): Promise<void> {
    const res = await authFetch(`${BASE_URL}/providers/${id}`, {
      method: 'DELETE',
    });
    return handleResponse<void>(res);
  },

  async getGoogleAuthUrl(): Promise<{ configured: boolean; authUrl?: string; message?: string }> {
    const res = await authFetch(`${BASE_URL}/providers/google/oauth/start`);
    return res.json();
  },

  async createGoogleDemoProvider(): Promise<ProviderConnection> {
    const res = await authFetch(`${BASE_URL}/providers/google/demo`, {
      method: 'POST',
    });
    return handleResponse<ProviderConnection>(res);
  },

  async listProviderMembers(connectionId: number): Promise<ConnectionMember[]> {
    const res = await authFetch(`${BASE_URL}/providers/${connectionId}/members`);
    return handleResponse<ConnectionMember[]>(res);
  },

  async addProviderMember(connectionId: number, email: string, role: ConnectionRole): Promise<ConnectionMember> {
    const res = await authFetch(`${BASE_URL}/providers/${connectionId}/members`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ email, role }),
    });
    return handleResponse<ConnectionMember>(res);
  },

  async updateProviderMemberRole(
    connectionId: number,
    memberId: number,
    role: ConnectionRole
  ): Promise<ConnectionMember> {
    const res = await authFetch(`${BASE_URL}/providers/${connectionId}/members/${memberId}`, {
      method: 'PATCH',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ role }),
    });
    return handleResponse<ConnectionMember>(res);
  },

  async removeProviderMember(connectionId: number, memberId: number): Promise<void> {
    const res = await authFetch(`${BASE_URL}/providers/${connectionId}/members/${memberId}`, {
      method: 'DELETE',
    });
    return handleResponse<void>(res);
  },

  // File APIs
  async listFiles(connectionId: number, parentId?: string): Promise<FileItem[]> {
    const params = new URLSearchParams({ connectionId: connectionId.toString() });
    if (parentId) {
      params.append('parentId', parentId);
    }
    const res = await authFetch(`${BASE_URL}/files?${params.toString()}`);
    return handleResponse<FileItem[]>(res);
  },

  async getFileMetadata(fileId: number): Promise<FileItem> {
    const res = await authFetch(`${BASE_URL}/files/${fileId}`);
    return handleResponse<FileItem>(res);
  },

  async uploadFile(connectionId: number, file: File, parentId?: string): Promise<FileItem> {
    const formData = new FormData();
    formData.append('file', file);

    const url = new URL(`${window.location.origin}${BASE_URL}/files`);
    url.searchParams.append('connectionId', connectionId.toString());
    if (parentId) {
      url.searchParams.append('parentId', parentId);
    }

    const res = await authFetch(url.toString(), {
      method: 'POST',
      body: formData,
    });
    return handleResponse<FileItem>(res);
  },

  async renameFile(fileId: number, newName: string): Promise<FileItem> {
    const res = await authFetch(`${BASE_URL}/files/${fileId}`, {
      method: 'PATCH',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ newName }),
    });
    return handleResponse<FileItem>(res);
  },

  async deleteFile(fileId: number, confirm: boolean): Promise<void> {
    const res = await authFetch(`${BASE_URL}/files/${fileId}`, {
      method: 'DELETE',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ confirm }),
    });
    return handleResponse<void>(res);
  },

  async downloadFile(fileId: number, fileName: string): Promise<void> {
    const res = await authFetch(`${BASE_URL}/files/${fileId}/content`);
    if (!res.ok) {
      throw new Error(`Không thể tải tệp (${res.status})`);
    }
    const blob = await res.blob();
    const url = URL.createObjectURL(blob);
    const a = document.createElement('a');
    a.href = url;
    a.download = fileName;
    document.body.appendChild(a);
    a.click();
    a.remove();
    URL.revokeObjectURL(url);
  },

  getDownloadUrl(fileId: number): string {
    return `${BASE_URL}/files/${fileId}/content`;
  },
};
