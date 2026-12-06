import React, { useState } from 'react';
import type { ProviderConnection } from '../types';
import { providerService } from '../services/providerService';
import { formatDate } from '../utils/formatters';
import { ShareConnectionModal } from './ShareConnectionModal';
import { 
  HardDrive, 
  Cloud, 
  FolderPlus, 
  Trash2, 
  RefreshCw, 
  CheckCircle2, 
  AlertCircle,
  ExternalLink,
  ShieldCheck,
  Info,
  Users
} from 'lucide-react';

interface Props {
  providers: ProviderConnection[];
  loading: boolean;
  onRefresh: () => void;
  onSelectProvider: (providerId: number) => void;
}

export const ProviderManager: React.FC<Props> = ({
  providers,
  loading,
  onRefresh,
  onSelectProvider,
}) => {
  const [rootPath, setRootPath] = useState('');
  const [displayName, setDisplayName] = useState('');
  const [submitting, setSubmitting] = useState(false);
  const [connectingGoogle, setConnectingGoogle] = useState(false);
  const [disconnectingId, setDisconnectingId] = useState<number | null>(null);
  const [errorMsg, setErrorMsg] = useState<string | null>(null);
  const [successMsg, setSuccessMsg] = useState<string | null>(null);
  const [shareTarget, setShareTarget] = useState<ProviderConnection | null>(null);

  const handleConnectGoogle = async () => {
    try {
      setConnectingGoogle(true);
      setErrorMsg(null);
      const res = await providerService.getGoogleAuthUrl();
      if (res.configured && res.authUrl) {
        window.location.href = res.authUrl;
      } else {
        setErrorMsg(res.message || 'Chưa cấu hình GOOGLE_CLIENT_ID / GOOGLE_CLIENT_SECRET trong .env. Bạn có thể bấm nút "Tạo kết nối Demo" bên dưới để thử nghiệm duyệt file ngay lập tức!');
      }
    } catch (err: unknown) {
      setErrorMsg(err instanceof Error ? err.message : 'Lỗi khi bắt đầu Google OAuth2');
    } finally {
      setConnectingGoogle(false);
    }
  };

  const handleCreateGoogleDemo = async () => {
    try {
      setConnectingGoogle(true);
      setErrorMsg(null);
      await providerService.createGoogleDemoProvider();
      setSuccessMsg('Đã tạo kết nối Google Drive (Tài khoản thử nghiệm) thành công! Hãy vào File Explorer để duyệt tệp.');
      onRefresh();
    } catch (err: unknown) {
      setErrorMsg(err instanceof Error ? err.message : 'Lỗi khi tạo kết nối Google Drive thử nghiệm');
    } finally {
      setConnectingGoogle(false);
    }
  };

  const handleRegisterLocal = async (e: React.FormEvent) => {
    e.preventDefault();
    const cleanPath = rootPath.trim();
    if (!cleanPath) {
      setErrorMsg('Vui lòng nhập đường dẫn thư mục cục bộ');
      return;
    }

    // Cảnh báo nếu người dùng nhập nhầm đường dẫn file (có phần mở rộng .jpg, .png, .pdf, v.v.)
    if (/\.[a-zA-Z0-9]{2,5}$/i.test(cleanPath)) {
      setErrorMsg('Đường dẫn vừa nhập là một tệp (file cụ thể). Nguồn lưu trữ yêu cầu đường dẫn Thư mục (Folder cha, ví dụ: D:/Ly). Sau khi kết nối, hệ thống sẽ tự động quét các file bên trong.');
      return;
    }

    // Tự động trích xuất tên thư mục làm displayName nếu người dùng để trống
    const folderParts = cleanPath.split(/[/\\]/).filter(Boolean);
    const autoName = folderParts.length > 0 ? folderParts[folderParts.length - 1] : 'Thư mục cục bộ';
    const finalDisplayName = displayName.trim() || autoName;

    try {
      setSubmitting(true);
      setErrorMsg(null);
      setSuccessMsg(null);
      await providerService.registerLocalProvider({
        rootPath: cleanPath,
        displayName: finalDisplayName,
      });
      setSuccessMsg(`Đã kết nối thành công thư mục: "${finalDisplayName}" (${cleanPath})`);
      setRootPath('');
      setDisplayName('');
      onRefresh();
    } catch (err: unknown) {
      setErrorMsg(err instanceof Error ? err.message : 'Lỗi khi kết nối thư mục');
    } finally {
      setSubmitting(false);
    }
  };

  const handleDisconnect = async (id: number) => {
    if (!window.confirm('Bạn có chắc chắn muốn ngắt kết nối nguồn lưu trữ này?')) {
      return;
    }

    try {
      setDisconnectingId(id);
      setErrorMsg(null);
      await providerService.disconnectProvider(id);
      setSuccessMsg(`Đã ngắt kết nối thành công`);
      onRefresh();
    } catch (err: unknown) {
      setErrorMsg(err instanceof Error ? err.message : 'Lỗi khi ngắt kết nối');
    } finally {
      setDisconnectingId(null);
    }
  };

  return (
    <div className="space-y-6">
      {/* Thông báo Alert */}
      {errorMsg && (
        <div className="p-4 rounded-xl bg-red-50 border border-red-200 text-red-700 flex items-start gap-3 shadow-sm">
          <AlertCircle className="w-5 h-5 flex-shrink-0 mt-0.5 text-red-500" />
          <div className="flex-1 text-sm font-medium">{errorMsg}</div>
          <button 
            onClick={() => setErrorMsg(null)}
            className="text-red-400 hover:text-red-600 text-sm font-bold ml-2"
          >
            ✕
          </button>
        </div>
      )}

      {successMsg && (
        <div className="p-4 rounded-xl bg-emerald-50 border border-emerald-200 text-emerald-800 flex items-start gap-3 shadow-sm">
          <CheckCircle2 className="w-5 h-5 flex-shrink-0 mt-0.5 text-emerald-600" />
          <div className="flex-1 text-sm font-medium">{successMsg}</div>
          <button 
            onClick={() => setSuccessMsg(null)}
            className="text-emerald-500 hover:text-emerald-700 text-sm font-bold ml-2"
          >
            ✕
          </button>
        </div>
      )}

      {/* Grid: 2 cột - Danh sách kết nối & Form thêm nguồn mới */}
      <div className="grid grid-cols-1 lg:grid-cols-3 gap-6">
        
        {/* Cột trái (2/3): Danh sách nguồn đã kết nối */}
        <div className="lg:col-span-2 space-y-4">
          <div className="flex items-center justify-between">
            <div>
              <h2 className="text-lg font-bold text-slate-800 flex items-center gap-2">
                <HardDrive className="w-5 h-5 text-indigo-600" />
                Các nguồn lưu trữ đang kết nối
              </h2>
              <p className="text-xs text-slate-500 mt-0.5">
                Quản lý các thư mục Local và tài khoản đám mây đã tích hợp
              </p>
            </div>
            <button
              onClick={onRefresh}
              disabled={loading}
              className="inline-flex items-center gap-1.5 px-3 py-1.5 text-xs font-medium text-slate-600 bg-white hover:bg-slate-50 border border-slate-200 rounded-lg shadow-sm transition disabled:opacity-50"
            >
              <RefreshCw className={`w-3.5 h-3.5 ${loading ? 'animate-spin' : ''}`} />
              Làm mới
            </button>
          </div>

          {providers.length === 0 ? (
            <div className="bg-white border border-dashed border-slate-300 rounded-2xl p-8 text-center">
              <FolderPlus className="w-12 h-12 text-slate-300 mx-auto mb-3" />
              <h3 className="text-sm font-semibold text-slate-700">Chưa có nguồn lưu trữ nào</h3>
              <p className="text-xs text-slate-500 mt-1 max-w-sm mx-auto">
                Hãy thêm một thư mục máy tính cục bộ ở biểu mẫu bên cạnh để bắt đầu quản lý và tìm kiếm tệp.
              </p>
            </div>
          ) : (
            <div className="grid grid-cols-1 gap-4">
              {providers.map((p) => {
                const isLocal = p.providerType === 'LOCAL';
                const isConnected = p.status === 'CONNECTED';

                return (
                  <div
                    key={p.id}
                    className="bg-white border border-slate-200 rounded-2xl p-5 shadow-sm hover:border-indigo-300 transition-all flex flex-col justify-between"
                  >
                    <div className="flex items-start justify-between gap-4">
                      <div className="flex items-start gap-3.5">
                        <div className={`p-2.5 rounded-xl ${
                          isLocal ? 'bg-indigo-50 text-indigo-600' : 'bg-sky-50 text-sky-600'
                        }`}>
                          {isLocal ? <HardDrive className="w-6 h-6" /> : <Cloud className="w-6 h-6" />}
                        </div>
                        <div>
                          <div className="flex items-center gap-2">
                            <span className="font-semibold text-slate-900 text-sm">
                              {p.displayName || (isLocal ? 'Thư mục cục bộ (Local Storage)' : p.providerType)}
                            </span>
                            <span className={`text-[11px] font-semibold px-2 py-0.5 rounded-full ${
                              isConnected 
                                ? 'bg-emerald-100 text-emerald-700' 
                                : 'bg-amber-100 text-amber-700'
                            }`}>
                              {p.status}
                            </span>
                            {p.myRole && (
                              <span className={`text-[10px] font-bold px-2 py-0.5 rounded-full ${
                                p.myRole === 'OWNER'
                                  ? 'bg-indigo-100 text-indigo-700'
                                  : p.myRole === 'EDITOR'
                                  ? 'bg-sky-100 text-sky-700'
                                  : 'bg-slate-100 text-slate-600'
                              }`}>
                                {p.myRole}
                              </span>
                            )}
                          </div>
                          <p className="text-xs text-slate-500 mt-1">
                            {p.rootPath && <span className="font-mono text-indigo-600 bg-indigo-50 px-1.5 py-0.5 rounded mr-2 font-medium">{p.rootPath}</span>}
                            Mã kết nối (ID): <span className="font-mono text-slate-700 font-semibold">{p.id}</span>
                            {p.ownerEmail && p.myRole !== 'OWNER' && <> • Chủ sở hữu: <span className="font-medium text-slate-700">{p.ownerEmail}</span></>}
                            {' '}• Tạo lúc: {formatDate(p.createdAt)}
                          </p>
                        </div>
                      </div>

                      {/* Nút thao tác */}
                      <div className="flex items-center gap-2">
                        <button
                          onClick={() => onSelectProvider(p.id)}
                          className="inline-flex items-center gap-1.5 px-3 py-1.5 text-xs font-medium text-white bg-indigo-600 hover:bg-indigo-700 rounded-lg shadow-sm transition"
                        >
                          <ExternalLink className="w-3.5 h-3.5" />
                          Duyệt tệp
                        </button>
                        {(!p.myRole || p.myRole === 'OWNER') && (
                          <>
                            <button
                              onClick={() => setShareTarget(p)}
                              className="inline-flex items-center p-1.5 text-slate-400 hover:text-indigo-600 hover:bg-indigo-50 rounded-lg transition"
                              title="Chia sẻ cho thành viên khác"
                            >
                              <Users className="w-4 h-4" />
                            </button>
                            <button
                              onClick={() => handleDisconnect(p.id)}
                              disabled={disconnectingId === p.id}
                              className="inline-flex items-center p-1.5 text-slate-400 hover:text-red-600 hover:bg-red-50 rounded-lg transition"
                              title="Ngắt kết nối"
                            >
                              <Trash2 className="w-4 h-4" />
                            </button>
                          </>
                        )}
                      </div>
                    </div>

                    {/* Capabilities Tags */}
                    <div className="mt-4 pt-3 border-t border-slate-100 flex flex-wrap items-center gap-1.5 text-[11px] text-slate-600">
                      <span className="font-medium text-slate-400 mr-1">Quyền hạn:</span>
                      {p.capabilities?.canUpload && (
                        <span className="bg-slate-100 px-2 py-0.5 rounded-md font-medium text-slate-700">Tải lên</span>
                      )}
                      {p.capabilities?.canDownload && (
                        <span className="bg-slate-100 px-2 py-0.5 rounded-md font-medium text-slate-700">Tải xuống</span>
                      )}
                      {p.capabilities?.canRename && (
                        <span className="bg-slate-100 px-2 py-0.5 rounded-md font-medium text-slate-700">Đổi tên</span>
                      )}
                      {p.capabilities?.canDelete && (
                        <span className="bg-slate-100 px-2 py-0.5 rounded-md font-medium text-slate-700">Xóa</span>
                      )}
                      {p.capabilities?.canStream && (
                        <span className="bg-slate-100 px-2 py-0.5 rounded-md font-medium text-slate-700">Stream</span>
                      )}
                    </div>
                  </div>
                );
              })}
            </div>
          )}
        </div>

        {/* Cột phải (1/3): Thêm nguồn lưu trữ mới */}
        <div className="space-y-4">
          <div className="bg-white border border-slate-200 rounded-2xl p-5 shadow-sm">
            <h2 className="text-sm font-bold text-slate-800 flex items-center gap-2 mb-3">
              <FolderPlus className="w-4 h-4 text-indigo-600" />
              Kết nối thư mục máy tính
            </h2>
            <form onSubmit={handleRegisterLocal} className="space-y-3.5">
              <div>
                <label className="block text-xs font-semibold text-slate-700 mb-1">
                  Đường dẫn thư mục (Root Path) <span className="text-red-500">*</span>
                </label>
                <input
                  type="text"
                  placeholder="Ví dụ: D:/Ly hoặc D:/DACN/allowed_folders"
                  value={rootPath}
                  onChange={(e) => setRootPath(e.target.value)}
                  className="w-full text-xs px-3 py-2 rounded-lg border border-slate-200 focus:outline-none focus:ring-2 focus:ring-indigo-500 focus:border-transparent transition"
                  required
                />
                <p className="text-[11px] text-slate-400 mt-1 flex items-center gap-1">
                  <ShieldCheck className="w-3 h-3 text-emerald-600 inline" />
                  Nhập đường dẫn Thư mục (Folder), không nhập tên tệp.
                </p>
              </div>

              <div>
                <label className="block text-xs font-semibold text-slate-700 mb-1">
                  Tên hiển thị (Tự động lấy tên thư mục nếu để trống)
                </label>
                <input
                  type="text"
                  placeholder="Ví dụ: Tài liệu đồ án"
                  value={displayName}
                  onChange={(e) => setDisplayName(e.target.value)}
                  className="w-full text-xs px-3 py-2 rounded-lg border border-slate-200 focus:outline-none focus:ring-2 focus:ring-indigo-500 focus:border-transparent transition"
                />
              </div>

              <button
                type="submit"
                disabled={submitting}
                className="w-full py-2.5 px-4 text-xs font-semibold text-white bg-indigo-600 hover:bg-indigo-700 rounded-xl shadow-sm transition disabled:opacity-50 flex items-center justify-center gap-2"
              >
                {submitting ? (
                  <>
                    <RefreshCw className="w-3.5 h-3.5 animate-spin" />
                    Đang kết nối...
                  </>
                ) : (
                  'Xác nhận kết nối'
                )}
              </button>
            </form>
          </div>

          {/* Card Google Drive - Đã triển khai tích hợp OAuth2 & Demo */}
          <div className="bg-white border border-slate-200 rounded-2xl p-5 shadow-sm space-y-3.5">
            <div className="flex items-center justify-between">
              <div className="flex items-center gap-2">
                <div className="p-1.5 rounded-lg bg-sky-50 text-sky-600">
                  <Cloud className="w-5 h-5" />
                </div>
                <div>
                  <span className="text-xs font-bold text-slate-800">Google Drive</span>
                  <p className="text-[11px] text-slate-400">Đồng bộ tệp đám mây qua OAuth2</p>
                </div>
              </div>
              <span className="text-[10px] font-semibold bg-emerald-100 text-emerald-800 px-2 py-0.5 rounded-full">
                Sẵn sàng
              </span>
            </div>
            
            <p className="text-xs text-slate-500 leading-relaxed">
              Duyệt cây thư mục, xem metadata, tải xuống, tải lên, đổi tên và xóa tệp Google Drive trực tiếp.
            </p>

            <div className="space-y-2 pt-1">
              <button
                type="button"
                onClick={handleConnectGoogle}
                disabled={connectingGoogle}
                className="w-full py-2 px-3 text-xs font-semibold text-white bg-sky-600 hover:bg-sky-700 rounded-xl shadow-sm transition disabled:opacity-50 flex items-center justify-center gap-2"
              >
                <Cloud className="w-3.5 h-3.5" />
                {connectingGoogle ? 'Đang chuẩn bị...' : 'Đăng nhập Google OAuth2'}
              </button>

              <button
                type="button"
                onClick={handleCreateGoogleDemo}
                disabled={connectingGoogle}
                className="w-full py-2 px-3 text-xs font-semibold text-slate-700 bg-slate-100 hover:bg-slate-200 rounded-xl transition disabled:opacity-50 flex items-center justify-center gap-1.5"
                title="Tạo kết nối với dữ liệu đám mây mẫu để thử nghiệm mà không cần GCP Client ID"
              >
                <ExternalLink className="w-3.5 h-3.5 text-slate-500" />
                Thử nghiệm ngay (Tài khoản Demo)
              </button>
            </div>

            <div className="pt-2 border-t border-slate-100 text-[11px] text-slate-400 flex items-center gap-1.5">
              <Info className="w-3.5 h-3.5 text-slate-400 flex-shrink-0" />
              <span>Nếu chưa có GCP Client ID, dùng nút Thử nghiệm để kiểm tra ngay.</span>
            </div>
          </div>
        </div>

      </div>

      <ShareConnectionModal provider={shareTarget} onClose={() => setShareTarget(null)} />
    </div>
  );
};
