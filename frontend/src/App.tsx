import { useState, useEffect } from 'react';
import type { ProviderConnection, AuthUser } from './types';
import { authService } from './services/authService';
import { providerService } from './services/providerService';
import { authStorage } from './services/httpClient';
import { ProviderManager } from './components/ProviderManager';
import { FileExplorer } from './components/FileExplorer';
import { SearchPanel } from './components/SearchPanel';
import { AuthView } from './components/AuthView';
import { ApiTokenModal } from './components/ApiTokenModal';
import {
  FolderSync,
  HardDrive,
  FolderTree,
  Search,
  Activity,
  Layers,
  Sparkles,
  KeyRound,
  LogOut,
  User as UserIcon,
} from 'lucide-react';

export default function App() {
  const [currentUser, setCurrentUser] = useState<AuthUser | null>(null);
  const [authChecking, setAuthChecking] = useState(true);
  const [tokenModalOpen, setTokenModalOpen] = useState(false);

  const [activeTab, setActiveTab] = useState<'providers' | 'explorer' | 'search'>('providers');
  const [providers, setProviders] = useState<ProviderConnection[]>([]);
  const [selectedProviderId, setSelectedProviderId] = useState<number | null>(null);
  const [loading, setLoading] = useState(false);
  const [backendOnline, setBackendOnline] = useState<boolean | null>(null);
  const [oauthBanner, setOauthBanner] = useState<string | null>(null);

  const fetchProviders = async () => {
    try {
      setLoading(true);
      const data = await providerService.listProviders();
      setProviders(data);
      setBackendOnline(true);
      if (data.length > 0 && !selectedProviderId) {
        setSelectedProviderId(data[0].id);
      }
    } catch {
      setBackendOnline(false);
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    authStorage.onUnauthorized(() => {
      setCurrentUser(null);
      setProviders([]);
      setSelectedProviderId(null);
    });

    const params = new URLSearchParams(window.location.search);
    const authToken = params.get('auth_token');
    if (authToken) {
      authStorage.setToken(authToken);
      window.history.replaceState({}, '', window.location.pathname);
    }
    if (params.get('connected') === 'google_drive') {
      setOauthBanner('Đã kết nối thành công tài khoản Google Drive!');
      window.history.replaceState({}, '', window.location.pathname);
    }

    const token = authStorage.getToken();
    if (!token) {
      setAuthChecking(false);
      return;
    }

    authService
      .getMe()
      .then((user) => {
        setCurrentUser(user);
        setBackendOnline(true);
        return fetchProviders();
      })
      .catch(() => {
        authStorage.clearToken();
        setCurrentUser(null);
      })
      .finally(() => setAuthChecking(false));
  }, []);

  const handleAuthSuccess = (user: AuthUser) => {
    setCurrentUser(user);
    setBackendOnline(true);
    fetchProviders();
  };

  const handleLogout = () => {
    authStorage.clearToken();
    setCurrentUser(null);
    setProviders([]);
    setSelectedProviderId(null);
  };

  const handleSelectProviderAndOpenExplorer = (providerId: number) => {
    setSelectedProviderId(providerId);
    setActiveTab('explorer');
  };

  if (authChecking) {
    return (
      <div className="min-h-screen bg-slate-50 flex items-center justify-center text-xs text-slate-500">
        Đang kiểm tra phiên đăng nhập...
      </div>
    );
  }

  if (!currentUser) {
    return <AuthView onSuccess={handleAuthSuccess} />;
  }

  return (
    <div className="min-h-screen bg-slate-50 text-slate-800 flex flex-col">
      {/* Top Navigation Bar */}
      <header className="bg-white border-b border-slate-200 sticky top-0 z-40 shadow-sm">
        <div className="max-w-7xl mx-auto px-4 sm:px-6 lg:px-8 h-16 flex items-center justify-between gap-4">
          {/* Logo & Platform Info */}
          <div className="flex items-center gap-3">
            <div className="w-10 h-10 rounded-xl bg-indigo-600 text-white flex items-center justify-center shadow-md shadow-indigo-100">
              <FolderSync className="w-5 h-5" />
            </div>
            <div>
              <div className="flex items-center gap-2">
                <span className="text-base font-black tracking-tight text-slate-900">UniFile AI</span>
                <span className="text-[10px] uppercase font-bold tracking-wider px-2 py-0.5 rounded-full bg-indigo-50 text-indigo-700 border border-indigo-100 flex items-center gap-1">
                  <Sparkles className="w-2.5 h-2.5" />
                  Multi-user
                </span>
              </div>
              <p className="text-[11px] text-slate-500 font-medium">
                Unified File Management & Intelligent Search Platform
              </p>
            </div>
          </div>

          {/* Tab Switcher Buttons */}
          <nav className="flex items-center gap-1 bg-slate-100 p-1 rounded-xl">
            <button
              onClick={() => setActiveTab('providers')}
              className={`flex items-center gap-2 px-3.5 py-1.5 rounded-lg text-xs font-semibold transition ${
                activeTab === 'providers'
                  ? 'bg-white text-indigo-700 shadow-sm'
                  : 'text-slate-600 hover:text-slate-900'
              }`}
            >
              <HardDrive className="w-3.5 h-3.5" />
              Nguồn lưu trữ
              {providers.length > 0 && (
                <span className="ml-0.5 px-1.5 py-0.2 rounded-full text-[10px] bg-slate-200 text-slate-700 font-bold">
                  {providers.length}
                </span>
              )}
            </button>

            <button
              onClick={() => setActiveTab('explorer')}
              className={`flex items-center gap-2 px-3.5 py-1.5 rounded-lg text-xs font-semibold transition ${
                activeTab === 'explorer'
                  ? 'bg-white text-indigo-700 shadow-sm'
                  : 'text-slate-600 hover:text-slate-900'
              }`}
            >
              <FolderTree className="w-3.5 h-3.5" />
              Duyệt tệp (File Explorer)
            </button>

            <button
              onClick={() => setActiveTab('search')}
              className={`flex items-center gap-2 px-3.5 py-1.5 rounded-lg text-xs font-semibold transition ${
                activeTab === 'search'
                  ? 'bg-white text-indigo-700 shadow-sm'
                  : 'text-slate-600 hover:text-slate-900'
              }`}
            >
              <Search className="w-3.5 h-3.5" />
              Tìm kiếm (Search)
            </button>
          </nav>

          {/* User & Backend Status */}
          <div className="flex items-center gap-2.5 text-xs">
            <div className="hidden md:flex items-center gap-1.5 text-slate-600 bg-slate-100 px-2.5 py-1.5 rounded-lg">
              <UserIcon className="w-3.5 h-3.5 text-indigo-600" />
              <span className="font-semibold max-w-[140px] truncate">{currentUser.displayName || currentUser.email}</span>
            </div>

            <button
              type="button"
              onClick={() => setTokenModalOpen(true)}
              className="p-2 text-slate-600 hover:text-indigo-700 hover:bg-indigo-50 rounded-lg transition"
              title="Quản lý API Token (MCP)"
            >
              <KeyRound className="w-4 h-4" />
            </button>

            <button
              type="button"
              onClick={handleLogout}
              className="p-2 text-slate-600 hover:text-red-600 hover:bg-red-50 rounded-lg transition"
              title="Đăng xuất"
            >
              <LogOut className="w-4 h-4" />
            </button>

            <div className="hidden lg:flex items-center gap-1.5 pl-1 border-l border-slate-200">
              <div
                className={`w-2 h-2 rounded-full ${
                  backendOnline === true ? 'bg-emerald-500 animate-pulse' : backendOnline === false ? 'bg-red-500' : 'bg-amber-500'
                }`}
              />
              <span className="text-slate-500 text-[11px] font-medium">
                {backendOnline === true ? 'Online' : backendOnline === false ? 'Offline' : '...'}
              </span>
            </div>
          </div>
        </div>
      </header>

      {/* Main Container */}
      <main className="flex-1 max-w-7xl w-full mx-auto px-4 sm:px-6 lg:px-8 py-6">
        {oauthBanner && (
          <div className="mb-6 p-4 rounded-2xl bg-emerald-50 border border-emerald-200 text-emerald-800 flex items-center justify-between gap-3 shadow-sm text-xs">
            <span className="font-semibold">{oauthBanner}</span>
            <button onClick={() => setOauthBanner(null)} className="font-bold text-emerald-600 hover:text-emerald-800">
              ✕
            </button>
          </div>
        )}

        {backendOnline === false && (
          <div className="mb-6 p-4 rounded-2xl bg-amber-50 border border-amber-200 text-amber-800 flex items-start gap-3 shadow-sm text-xs">
            <Activity className="w-5 h-5 flex-shrink-0 text-amber-600 mt-0.5" />
            <div>
              <p className="font-bold">Không kết nối được Core Backend (Port 8080)</p>
              <p className="mt-0.5 text-amber-700">
                Hãy đảm bảo service Spring Boot đã được khởi chạy với lệnh:{' '}
                <code className="bg-amber-100 px-1.5 py-0.5 rounded font-mono text-[11px]">mvn spring-boot:run</code> hoặc qua{' '}
                <code className="bg-amber-100 px-1.5 py-0.5 rounded font-mono text-[11px]">docker compose up</code>.
              </p>
            </div>
          </div>
        )}

        {activeTab === 'providers' && (
          <ProviderManager
            providers={providers}
            loading={loading}
            onRefresh={fetchProviders}
            onSelectProvider={handleSelectProviderAndOpenExplorer}
          />
        )}

        {activeTab === 'explorer' && (
          <FileExplorer
            providers={providers}
            selectedProviderId={selectedProviderId}
            onSelectProvider={setSelectedProviderId}
          />
        )}

        {activeTab === 'search' && (
          <SearchPanel
            onOpenProvider={handleSelectProviderAndOpenExplorer}
          />
        )}
      </main>

      <ApiTokenModal open={tokenModalOpen} onClose={() => setTokenModalOpen(false)} />

      {/* Footer */}
      <footer className="border-t border-slate-200 bg-white py-3 mt-auto">
        <div className="max-w-7xl mx-auto px-4 sm:px-6 lg:px-8 flex items-center justify-between text-[11px] text-slate-400">
          <div className="flex items-center gap-1.5">
            <Layers className="w-3.5 h-3.5 text-indigo-500" />
            <span>UniFile AI Platform • SRS v1.1 Architecture (Spring Boot + FastMCP + CLIP)</span>
          </div>
          <div>Multi-user Auth & Storage Connectors</div>
        </div>
      </footer>
    </div>
  );
}
