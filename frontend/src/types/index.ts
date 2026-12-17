export type ProviderType = 'LOCAL' | 'GOOGLE_DRIVE' | 'ONEDRIVE';

export type ProviderStatus = 'CONNECTED' | 'DISCONNECTED' | 'ERROR';

export type ConnectionRole = 'OWNER' | 'EDITOR' | 'VIEWER';

export interface ConnectionMember {
  id: number;
  userId: number;
  email: string;
  displayName?: string;
  role: ConnectionRole;
  createdAt: string;
}

export interface ProviderCapabilities {
  canRead?: boolean;
  canWrite?: boolean;
  canDelete?: boolean;
  canUpload?: boolean;
  canDownload?: boolean;
  canRename?: boolean;
  canStream?: boolean;
  [key: string]: unknown;
}

export interface ProviderConnection {
  id: number;
  providerType: ProviderType;
  displayName?: string;
  rootPath?: string;
  status: ProviderStatus;
  capabilities: ProviderCapabilities;
  myRole?: ConnectionRole;
  ownerEmail?: string;
  createdAt: string;
  updatedAt: string;
}

export interface RegisterLocalRequest {
  rootPath: string;
  displayName: string;
}

export interface FileItem {
  id: number;
  connectionId: number;
  providerType: ProviderType;
  sourceFileId: string;
  sourceParentId?: string | null;
  name: string;
  mimeType?: string | null;
  sizeBytes?: number | null;
  pathOrUrl?: string | null;
  modifiedAt?: string | null;
  isDirectory: boolean;
  deleted: boolean;
}

export interface AuthUser {
  id: number;
  email: string;
  displayName?: string;
  avatarUrl?: string;
  role: string;
}

export interface AuthResponse {
  accessToken: string;
  tokenType: string;
  expiresInSeconds: number;
  user: AuthUser;
}

export interface ApiTokenItem {
  id: number;
  name: string;
  rawToken?: string;
  expiresAt?: string;
  lastUsedAt?: string;
  createdAt: string;
}

export interface ApiError {
  errorCode?: string;
  message?: string;
  status?: number;
}

export type SearchMode = 'keyword' | 'semantic';

export interface SearchParams {
  q: string;
  mode?: SearchMode;
  provider?: ProviderType;
  connectionId?: number;
  types?: string;
  limit?: number;
}

export interface SearchResultItem {
  fileId: number;
  connectionId: number;
  providerType: ProviderType;
  providerName?: string;
  name: string;
  mimeType?: string | null;
  sizeBytes?: number | null;
  pathOrUrl?: string | null;
  modifiedAt?: string | null;
  isDirectory: boolean;
  score?: number | null;
  snippet?: string | null;
}

export interface SearchResponse {
  query: string;
  mode: string;
  total: number;
  results: SearchResultItem[];
}

export interface FileTextResponse {
  file_id: number;
  name: string;
  source: string;
  content: string;
  truncated: boolean;
}
