import type {
  ProviderConnection,
  RegisterLocalRequest,
  ConnectionRole,
  ConnectionMember,
} from '../types';
import { BASE_URL, authFetch, handleResponse } from './httpClient';

export const providerService = {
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

  async addProviderMember(
    connectionId: number,
    email: string,
    role: ConnectionRole
  ): Promise<ConnectionMember> {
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
};
