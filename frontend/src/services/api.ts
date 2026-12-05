import type { ProviderConnection, RegisterLocalRequest, FileItem, ApiError, SystemCapabilities } from '../types';

const BASE_URL = '/api/v1';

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
  // Provider APIs
  async getProviderCapabilities(): Promise<SystemCapabilities> {
    const res = await fetch(`${BASE_URL}/providers/capabilities`);
    return handleResponse<SystemCapabilities>(res);
  },

  async listProviders(): Promise<ProviderConnection[]> {
    const res = await fetch(`${BASE_URL}/providers`);
    return handleResponse<ProviderConnection[]>(res);
  },

  async getProvider(id: number): Promise<ProviderConnection> {
    const res = await fetch(`${BASE_URL}/providers/${id}`);
    return handleResponse<ProviderConnection>(res);
  },

  async registerLocalProvider(data: RegisterLocalRequest): Promise<ProviderConnection> {
    const res = await fetch(`${BASE_URL}/providers/local`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify(data),
    });
    return handleResponse<ProviderConnection>(res);
  },

  async disconnectProvider(id: number): Promise<void> {
    const res = await fetch(`${BASE_URL}/providers/${id}`, {
      method: 'DELETE',
    });
    return handleResponse<void>(res);
  },

  async getGoogleAuthUrl(): Promise<{ configured: boolean; authUrl?: string; message?: string }> {
    const res = await fetch(`${BASE_URL}/providers/google/oauth/start`);
    return res.json();
  },

  async createGoogleDemoProvider(): Promise<ProviderConnection> {
    const res = await fetch(`${BASE_URL}/providers/google/demo`, {
      method: 'POST',
    });
    return handleResponse<ProviderConnection>(res);
  },

  // File APIs
  async listFiles(connectionId: number, parentId?: string): Promise<FileItem[]> {
    const params = new URLSearchParams({ connectionId: connectionId.toString() });
    if (parentId) {
      params.append('parentId', parentId);
    }
    const res = await fetch(`${BASE_URL}/files?${params.toString()}`);
    return handleResponse<FileItem[]>(res);
  },

  async getFileMetadata(fileId: number): Promise<FileItem> {
    const res = await fetch(`${BASE_URL}/files/${fileId}`);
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

    const res = await fetch(url.toString(), {
      method: 'POST',
      body: formData,
    });
    return handleResponse<FileItem>(res);
  },

  async renameFile(fileId: number, newName: string): Promise<FileItem> {
    const res = await fetch(`${BASE_URL}/files/${fileId}`, {
      method: 'PATCH',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ newName }),
    });
    return handleResponse<FileItem>(res);
  },

  async deleteFile(fileId: number, confirm: boolean): Promise<void> {
    const res = await fetch(`${BASE_URL}/files/${fileId}`, {
      method: 'DELETE',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ confirm }),
    });
    return handleResponse<void>(res);
  },

  getDownloadUrl(fileId: number): string {
    return `${BASE_URL}/files/${fileId}/content`;
  },
};
