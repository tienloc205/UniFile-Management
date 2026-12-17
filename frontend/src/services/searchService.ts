import type { SearchParams, SearchResponse } from '../types';
import { BASE_URL, authFetch, handleResponse } from './httpClient';

export const searchService = {
  async searchFiles(params: SearchParams): Promise<SearchResponse> {
    const query = new URLSearchParams();
    query.append('q', params.q);
    if (params.mode) {
      query.append('mode', params.mode);
    }
    if (params.provider) {
      query.append('provider', params.provider);
    }
    if (params.connectionId !== undefined) {
      query.append('connectionId', params.connectionId.toString());
    }
    if (params.types) {
      query.append('types', params.types);
    }
    if (params.limit !== undefined) {
      query.append('limit', params.limit.toString());
    }

    const res = await authFetch(`${BASE_URL}/search?${query.toString()}`);
    return handleResponse<SearchResponse>(res);
  },
};
