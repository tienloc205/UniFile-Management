import type { AuthResponse, AuthUser, ApiTokenItem } from '../types';
import { BASE_URL, authFetch, authStorage, handleResponse } from './httpClient';

export const authService = {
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
};
