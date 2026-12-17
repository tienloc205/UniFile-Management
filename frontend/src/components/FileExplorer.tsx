import React, { useState, useEffect, useRef } from 'react';
import type { ProviderConnection, FileItem } from '../types';
import { fileService } from '../services/fileService';
import { formatBytes, formatDate } from '../utils/formatters';
import { isGoogleWorkspaceFile, getGoogleWorkspaceUrl } from '../utils/filePreview';
import { FilePreviewModal, type PreviewTarget } from './FilePreviewModal';
import {
  Folder,
  File,
  FileText,
  Image,
  Upload,
  Download,
  Eye,
  Edit2,
  Trash2,
  RefreshCw,
  ChevronRight,
  Home,
  AlertCircle,
  CheckCircle2,
  HardDrive
} from 'lucide-react';

interface Props {
  providers: ProviderConnection[];
  selectedProviderId: number | null;
  onSelectProvider: (id: number) => void;
}

interface BreadcrumbItem {
  name: string;
  id: string | null; // null represents root
}

export const FileExplorer: React.FC<Props> = ({
  providers,
  selectedProviderId,
  onSelectProvider,
}) => {
  const [files, setFiles] = useState<FileItem[]>([]);
  const [loading, setLoading] = useState(false);
  const [errorMsg, setErrorMsg] = useState<string | null>(null);
  const [successMsg, setSuccessMsg] = useState<string | null>(null);

  // Thư mục hiện tại (breadcrumb stack)
  const [breadcrumbs, setBreadcrumbs] = useState<BreadcrumbItem[]>([
    { name: 'Thư mục gốc', id: null }
  ]);

  // Modal Đổi tên
  const [renameTarget, setRenameTarget] = useState<FileItem | null>(null);
  const [newName, setNewName] = useState('');
  const [renaming, setRenaming] = useState(false);

  // Modal Xóa an toàn
  const [deleteTarget, setDeleteTarget] = useState<FileItem | null>(null);
  const [deleting, setDeleting] = useState(false);

  // Modal Xem trước (Preview)
  const [previewTarget, setPreviewTarget] = useState<PreviewTarget | null>(null);

  const handleViewFile = (file: FileItem) => {
    if (isGoogleWorkspaceFile(file.mimeType)) {
      const externalUrl = getGoogleWorkspaceUrl(file);
      if (externalUrl) {
        window.open(externalUrl, '_blank', 'noopener,noreferrer');
        return;
      }
    }

    setPreviewTarget({
      id: file.id,
      name: file.name,
      mimeType: file.mimeType,
      sizeBytes: file.sizeBytes,
      modifiedAt: file.modifiedAt,
      pathOrUrl: file.pathOrUrl,
      providerType: file.providerType,
      providerName: selectedProvider?.displayName || selectedProvider?.providerType,
    });
  };

  // Upload file
  const [uploading, setUploading] = useState(false);
  const fileInputRef = useRef<HTMLInputElement>(null);

  const currentFolderId = breadcrumbs[breadcrumbs.length - 1].id;
  const selectedProvider = providers.find((p) => p.id === selectedProviderId);
  const canEdit = !selectedProvider?.myRole || selectedProvider.myRole !== 'VIEWER';

  // Tải danh sách file khi đổi provider hoặc đổi thư mục
  const loadFiles = async () => {
    if (!selectedProviderId) {
      setFiles([]);
      return;
    }

    try {
      setLoading(true);
      setErrorMsg(null);
      const data = await fileService.listFiles(selectedProviderId, currentFolderId || undefined);
      // Sắp xếp: Thư mục lên trước, sau đó sắp xếp theo tên A-Z
      const sorted = [...data].sort((a, b) => {
        if (a.isDirectory && !b.isDirectory) return -1;
        if (!a.isDirectory && b.isDirectory) return 1;
        return a.name.localeCompare(b.name);
      });
      setFiles(sorted);
    } catch (err: unknown) {
      setErrorMsg(err instanceof Error ? err.message : 'Lỗi khi tải danh sách file');
      setFiles([]);
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    // Reset breadcrumbs về root khi đổi provider
    setBreadcrumbs([{ name: 'Thư mục gốc', id: null }]);
  }, [selectedProviderId]);

  useEffect(() => {
    loadFiles();
  }, [selectedProviderId, breadcrumbs]);

  // Điều hướng vào thư mục con
  const handleOpenFolder = (folder: FileItem) => {
    setBreadcrumbs((prev) => [
      ...prev,
      { name: folder.name, id: folder.sourceFileId }
    ]);
  };

  // Click vào breadcrumb
  const handleNavigateBreadcrumb = (index: number) => {
    setBreadcrumbs((prev) => prev.slice(0, index + 1));
  };

  // Xử lý upload file
  const handleFileChange = async (e: React.ChangeEvent<HTMLInputElement>) => {
    const selectedFile = e.target.files?.[0];
    if (!selectedFile || !selectedProviderId) return;

    try {
      setUploading(true);
      setErrorMsg(null);
      setSuccessMsg(null);
      await fileService.uploadFile(selectedProviderId, selectedFile, currentFolderId || undefined);
      setSuccessMsg(`Đã tải lên thành công: ${selectedFile.name}`);
      loadFiles();
    } catch (err: unknown) {
      setErrorMsg(err instanceof Error ? err.message : 'Tải lên thất bại');
    } finally {
      setUploading(false);
      if (fileInputRef.current) {
        fileInputRef.current.value = '';
      }
    }
  };

  // Mở modal đổi tên
  const openRenameModal = (file: FileItem) => {
    setRenameTarget(file);
    setNewName(file.name);
  };

  // Xác nhận đổi tên
  const handleConfirmRename = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!renameTarget || !newName.trim()) return;

    try {
      setRenaming(true);
      setErrorMsg(null);
      await fileService.renameFile(renameTarget.id, newName.trim());
      setSuccessMsg(`Đã đổi tên thành công: ${newName.trim()}`);
      setRenameTarget(null);
      loadFiles();
    } catch (err: unknown) {
      setErrorMsg(err instanceof Error ? err.message : 'Lỗi đổi tên');
    } finally {
      setRenaming(false);
    }
  };

  // Mở modal xóa an toàn
  const openDeleteModal = (file: FileItem) => {
    setDeleteTarget(file);
  };

  // Xác nhận xóa (confirm=true)
  const handleConfirmDelete = async () => {
    if (!deleteTarget) return;

    try {
      setDeleting(true);
      setErrorMsg(null);
      await fileService.deleteFile(deleteTarget.id, true);
      setSuccessMsg(`Đã xóa tệp: ${deleteTarget.name}`);
      setDeleteTarget(null);
      loadFiles();
    } catch (err: unknown) {
      setErrorMsg(err instanceof Error ? err.message : 'Lỗi khi xóa tệp');
    } finally {
      setDeleting(false);
    }
  };

  // Trả về icon phù hợp với loại file
  const renderFileIcon = (file: FileItem) => {
    if (file.isDirectory) {
      return <Folder className="w-5 h-5 text-amber-500 fill-amber-100 flex-shrink-0" />;
    }
    const mime = file.mimeType?.toLowerCase() || '';
    if (mime.startsWith('image/')) {
      return <Image className="w-5 h-5 text-emerald-500 flex-shrink-0" />;
    }
    if (mime.includes('pdf') || mime.includes('text') || mime.includes('document')) {
      return <FileText className="w-5 h-5 text-blue-500 flex-shrink-0" />;
    }
    return <File className="w-5 h-5 text-slate-400 flex-shrink-0" />;
  };

  return (
    <div className="space-y-4">
      {/* Thông báo Alert */}
      {errorMsg && (
        <div className="p-3.5 rounded-xl bg-red-50 border border-red-200 text-red-700 flex items-start gap-2.5 text-xs shadow-sm">
          <AlertCircle className="w-4 h-4 flex-shrink-0 mt-0.5 text-red-500" />
          <div className="flex-1 font-medium">{errorMsg}</div>
          <button onClick={() => setErrorMsg(null)} className="text-red-400 hover:text-red-600 font-bold ml-2">✕</button>
        </div>
      )}

      {successMsg && (
        <div className="p-3.5 rounded-xl bg-emerald-50 border border-emerald-200 text-emerald-800 flex items-start gap-2.5 text-xs shadow-sm">
          <CheckCircle2 className="w-4 h-4 flex-shrink-0 mt-0.5 text-emerald-600" />
          <div className="flex-1 font-medium">{successMsg}</div>
          <button onClick={() => setSuccessMsg(null)} className="text-emerald-500 hover:text-emerald-700 font-bold ml-2">✕</button>
        </div>
      )}

      {/* Control Bar: Chọn Provider + Nút Upload & Refresh */}
      <div className="bg-white border border-slate-200 rounded-2xl p-4 shadow-sm flex flex-col md:flex-row md:items-center justify-between gap-3">
        <div className="flex items-center gap-3">
          <label className="text-xs font-bold text-slate-700 whitespace-nowrap flex items-center gap-1.5">
            <HardDrive className="w-4 h-4 text-indigo-600" />
            Nguồn lưu trữ:
          </label>
          <select
            value={selectedProviderId || ''}
            onChange={(e) => onSelectProvider(Number(e.target.value))}
            className="text-xs font-medium px-3 py-2 rounded-xl border border-slate-200 focus:outline-none focus:ring-2 focus:ring-indigo-500 text-slate-800 bg-slate-50"
          >
            {providers.length === 0 ? (
              <option value="">Chưa có nguồn lưu trữ</option>
            ) : (
              providers.map((p) => (
                <option key={p.id} value={p.id}>
                  #{p.id} - {p.displayName || p.providerType} ({p.status})
                </option>
              ))
            )}
          </select>
        </div>

        {/* Action Buttons */}
        <div className="flex items-center gap-2">
          <input
            type="file"
            ref={fileInputRef}
            onChange={handleFileChange}
            className="hidden"
          />
          {canEdit && (
            <button
              onClick={() => fileInputRef.current?.click()}
              disabled={!selectedProviderId || uploading}
              className="inline-flex items-center gap-1.5 px-3.5 py-2 text-xs font-semibold text-white bg-indigo-600 hover:bg-indigo-700 rounded-xl shadow-sm transition disabled:opacity-50"
            >
              <Upload className={`w-3.5 h-3.5 ${uploading ? 'animate-bounce' : ''}`} />
              {uploading ? 'Đang tải lên...' : 'Tải tệp lên'}
            </button>
          )}

          <button
            onClick={loadFiles}
            disabled={!selectedProviderId || loading}
            className="inline-flex items-center gap-1.5 px-3 py-2 text-xs font-medium text-slate-700 bg-slate-100 hover:bg-slate-200 rounded-xl transition disabled:opacity-50"
            title="Làm mới thư mục"
          >
            <RefreshCw className={`w-3.5 h-3.5 ${loading ? 'animate-spin' : ''}`} />
            Làm mới
          </button>
        </div>
      </div>

      {/* Breadcrumbs Navigation */}
      <div className="bg-white border border-slate-200 rounded-xl px-4 py-2.5 shadow-sm flex items-center gap-2 text-xs text-slate-600 overflow-x-auto">
        <Home className="w-3.5 h-3.5 text-slate-400 flex-shrink-0" />
        {breadcrumbs.map((crumb, idx) => {
          const isLast = idx === breadcrumbs.length - 1;
          return (
            <React.Fragment key={idx}>
              {idx > 0 && <ChevronRight className="w-3 h-3 text-slate-300 flex-shrink-0" />}
              <button
                onClick={() => handleNavigateBreadcrumb(idx)}
                className={`font-medium hover:text-indigo-600 transition whitespace-nowrap ${
                  isLast ? 'text-indigo-600 font-bold' : 'text-slate-600'
                }`}
              >
                {crumb.name}
              </button>
            </React.Fragment>
          );
        })}
      </div>

      {/* Main File Table */}
      <div className="bg-white border border-slate-200 rounded-2xl shadow-sm overflow-hidden">
        {loading ? (
          <div className="py-16 text-center text-slate-400 text-xs flex flex-col items-center gap-2">
            <RefreshCw className="w-6 h-6 animate-spin text-indigo-500" />
            Đang quét danh sách tệp...
          </div>
        ) : !selectedProviderId ? (
          <div className="py-16 text-center text-slate-400 text-xs">
            Vui lòng chọn hoặc kết nối một nguồn lưu trữ để duyệt tệp.
          </div>
        ) : files.length === 0 ? (
          <div className="py-16 text-center text-slate-400 text-xs">
            Thư mục này hiện đang trống.
          </div>
        ) : (
          <div className="overflow-x-auto">
            <table className="w-full text-left text-xs">
              <thead className="bg-slate-50 border-b border-slate-200 text-slate-500 font-semibold uppercase tracking-wider text-[11px]">
                <tr>
                  <th className="py-3 px-4">Tên tệp / thư mục</th>
                  <th className="py-3 px-4 w-28">Kích thước</th>
                  <th className="py-3 px-4 w-36">Định dạng</th>
                  <th className="py-3 px-4 w-40">Sửa đổi lúc</th>
                  <th className="py-3 px-4 w-32 text-right">Thao tác</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-slate-100">
                {files.map((file) => (
                  <tr 
                    key={file.id} 
                    className="hover:bg-slate-50 transition group"
                  >
                    {/* Tên file */}
                    <td className="py-3 px-4">
                      <div className="flex items-center gap-2.5">
                        {renderFileIcon(file)}
                        {file.isDirectory ? (
                          <button
                            onClick={() => handleOpenFolder(file)}
                            className="font-semibold text-slate-800 hover:text-indigo-600 hover:underline text-left"
                          >
                            {file.name}
                          </button>
                        ) : (
                          <button
                            type="button"
                            onClick={() => handleViewFile(file)}
                            className="font-medium text-slate-800 hover:text-indigo-600 hover:underline text-left"
                            title={
                              isGoogleWorkspaceFile(file.mimeType)
                                ? 'Mở trên Google Docs / Drive'
                                : 'Nhấn để xem trước'
                            }
                          >
                            {file.name}
                          </button>
                        )}
                      </div>
                    </td>

                    {/* Kích thước */}
                    <td className="py-3 px-4 text-slate-500 font-mono">
                      {file.isDirectory ? '—' : formatBytes(file.sizeBytes)}
                    </td>

                    {/* MIME Type */}
                    <td className="py-3 px-4 text-slate-500 truncate max-w-[150px]" title={file.mimeType || ''}>
                      {file.isDirectory ? 'Thư mục' : file.mimeType || 'Không xác định'}
                    </td>

                    {/* Ngày sửa đổi */}
                    <td className="py-3 px-4 text-slate-500">
                      {formatDate(file.modifiedAt)}
                    </td>

                    {/* Thao tác */}
                    <td className="py-3 px-4 text-right">
                      <div className="flex items-center justify-end gap-1">
                        {!file.isDirectory && (
                          <>
                            <button
                              onClick={() => handleViewFile(file)}
                              className="p-1.5 text-slate-400 hover:text-indigo-600 hover:bg-indigo-50 rounded-lg transition"
                              title={
                                isGoogleWorkspaceFile(file.mimeType)
                                  ? 'Mở trên Google Docs / Drive'
                                  : 'Xem trước nội dung'
                              }
                            >
                              <Eye className="w-4 h-4" />
                            </button>
                            <button
                              onClick={() => fileService.downloadFile(file.id, file.name)}
                              className="p-1.5 text-slate-400 hover:text-indigo-600 hover:bg-indigo-50 rounded-lg transition"
                              title="Tải xuống tệp"
                            >
                              <Download className="w-4 h-4" />
                            </button>
                          </>
                        )}
                        {canEdit && (
                          <>
                            <button
                              onClick={() => openRenameModal(file)}
                              className="p-1.5 text-slate-400 hover:text-amber-600 hover:bg-amber-50 rounded-lg transition"
                              title="Đổi tên"
                            >
                              <Edit2 className="w-4 h-4" />
                            </button>
                            <button
                              onClick={() => openDeleteModal(file)}
                              className="p-1.5 text-slate-400 hover:text-red-600 hover:bg-red-50 rounded-lg transition"
                              title="Xóa tệp"
                            >
                              <Trash2 className="w-4 h-4" />
                            </button>
                          </>
                        )}
                      </div>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </div>

      {/* MODAL 1: Đổi tên file */}
      {renameTarget && (
        <div className="fixed inset-0 bg-slate-900/40 backdrop-blur-sm z-50 flex items-center justify-center p-4">
          <div className="bg-white rounded-2xl p-6 shadow-xl max-w-sm w-full space-y-4 animate-in fade-in zoom-in-95">
            <h3 className="text-sm font-bold text-slate-800 flex items-center gap-2">
              <Edit2 className="w-4 h-4 text-amber-500" />
              Đổi tên tệp
            </h3>
            <form onSubmit={handleConfirmRename} className="space-y-3">
              <div>
                <label className="block text-xs font-medium text-slate-600 mb-1">Tên mới</label>
                <input
                  type="text"
                  value={newName}
                  onChange={(e) => setNewName(e.target.value)}
                  className="w-full text-xs px-3 py-2 border border-slate-300 rounded-xl focus:outline-none focus:ring-2 focus:ring-indigo-500"
                  autoFocus
                  required
                />
              </div>
              <div className="flex items-center justify-end gap-2 pt-2">
                <button
                  type="button"
                  onClick={() => setRenameTarget(null)}
                  disabled={renaming}
                  className="px-3 py-1.5 text-xs font-medium text-slate-600 hover:bg-slate-100 rounded-lg transition"
                >
                  Hủy
                </button>
                <button
                  type="submit"
                  disabled={renaming || !newName.trim()}
                  className="px-4 py-1.5 text-xs font-semibold text-white bg-indigo-600 hover:bg-indigo-700 rounded-lg transition disabled:opacity-50"
                >
                  {renaming ? 'Đang lưu...' : 'Lưu thay đổi'}
                </button>
              </div>
            </form>
          </div>
        </div>
      )}

      {/* MODAL 2: Xóa an toàn có xác nhận (FR-11, FR-35) */}
      {deleteTarget && (
        <div className="fixed inset-0 bg-slate-900/40 backdrop-blur-sm z-50 flex items-center justify-center p-4">
          <div className="bg-white rounded-2xl p-6 shadow-xl max-w-md w-full space-y-4 animate-in fade-in zoom-in-95">
            <div className="flex items-center gap-3 text-red-600">
              <div className="p-2.5 bg-red-100 rounded-xl">
                <AlertCircle className="w-5 h-5" />
              </div>
              <div>
                <h3 className="text-sm font-bold text-slate-900">Xác nhận xóa tệp an toàn</h3>
                <p className="text-xs text-slate-500">Hành động này cần sự đồng ý rõ ràng của người dùng.</p>
              </div>
            </div>

            <div className="bg-slate-50 border border-slate-200 rounded-xl p-3.5 text-xs text-slate-700 space-y-1">
              <div><span className="font-semibold text-slate-500">Tên tệp:</span> <span className="font-bold">{deleteTarget.name}</span></div>
              <div><span className="font-semibold text-slate-500">Kích thước:</span> {formatBytes(deleteTarget.sizeBytes)}</div>
              <div><span className="font-semibold text-slate-500">Mã tệp (ID):</span> {deleteTarget.id}</div>
            </div>

            <p className="text-xs text-red-600 font-medium">
              Lưu ý: Tệp sẽ bị xóa khỏi hệ thống lưu trữ nguồn. Thao tác không thể hoàn tác!
            </p>

            <div className="flex items-center justify-end gap-2 pt-2">
              <button
                type="button"
                onClick={() => setDeleteTarget(null)}
                disabled={deleting}
                className="px-3 py-1.5 text-xs font-medium text-slate-600 hover:bg-slate-100 rounded-lg transition"
              >
                Hủy bỏ
              </button>
              <button
                type="button"
                onClick={handleConfirmDelete}
                disabled={deleting}
                className="px-4 py-1.5 text-xs font-semibold text-white bg-red-600 hover:bg-red-700 rounded-lg transition disabled:opacity-50 flex items-center gap-1.5"
              >
                <Trash2 className="w-3.5 h-3.5" />
                {deleting ? 'Đang xóa...' : 'Tôi xác nhận xóa'}
              </button>
            </div>
          </div>
        </div>
      )}
      {/* MODAL 3: Xem trước nội dung tệp */}
      <FilePreviewModal file={previewTarget} onClose={() => setPreviewTarget(null)} />
    </div>
  );
};
