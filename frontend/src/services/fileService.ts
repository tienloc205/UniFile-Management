import type { FileItem, FileTextResponse } from '../types';
import { BASE_URL, authFetch, handleResponse } from './httpClient';

export const fileService = {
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

  async getFileText(fileId: number, maxChars = 50000): Promise<FileTextResponse> {
    const params = new URLSearchParams({ maxChars: maxChars.toString() });
    const res = await authFetch(`${BASE_URL}/files/${fileId}/text?${params.toString()}`);
    return handleResponse<FileTextResponse>(res);
  },

  async getFileBlob(fileId: number): Promise<{ blob: Blob; contentType: string }> {
    const res = await authFetch(`${BASE_URL}/files/${fileId}/content`);
    if (!res.ok) {
      throw new Error(`Không thể tải nội dung tệp (${res.status})`);
    }
    const contentType = res.headers.get('content-type') || 'application/octet-stream';
    const blob = await res.blob();
    return { blob, contentType };
  },
};
