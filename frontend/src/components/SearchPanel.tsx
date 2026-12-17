import React, { useState } from 'react';
import type { SearchResponse, SearchResultItem } from '../types';
import { searchService } from '../services/searchService';
import { fileService } from '../services/fileService';
import { formatBytes, formatDate } from '../utils/formatters';
import { isGoogleWorkspaceFile, getGoogleWorkspaceUrl } from '../utils/filePreview';
import { FilePreviewModal, type PreviewTarget } from './FilePreviewModal';
import {
  Search,
  FileText,
  Image as ImageIcon,
  Folder,
  File as FileIcon,
  Eye,
  Download,
  ExternalLink,
  AlertCircle,
  Loader2,
} from 'lucide-react';

interface Props {
  onOpenProvider: (connectionId: number) => void;
}

export const SearchPanel: React.FC<Props> = ({ onOpenProvider }) => {
  const [query, setQuery] = useState('');
  const [loading, setLoading] = useState(false);
  const [errorMsg, setErrorMsg] = useState<string | null>(null);
  const [response, setResponse] = useState<SearchResponse | null>(null);
  const [previewTarget, setPreviewTarget] = useState<PreviewTarget | null>(null);

  const handleSearch = async (e?: React.FormEvent) => {
    if (e) e.preventDefault();
    const trimmed = query.trim();
    if (!trimmed) {
      setErrorMsg('Vui lòng nhập tên tệp cần tìm kiếm.');
      return;
    }

    try {
      setLoading(true);
      setErrorMsg(null);
      const data = await searchService.searchFiles({
        q: trimmed,
        mode: 'keyword',
        limit: 30,
      });
      setResponse(data);
    } catch (err: unknown) {
      setErrorMsg(err instanceof Error ? err.message : 'Lỗi khi tìm kiếm tệp');
    } finally {
      setLoading(false);
    }
  };

  const renderIcon = (item: SearchResultItem) => {
    if (item.isDirectory) return <Folder className="w-4 h-4 text-amber-500 flex-shrink-0" />;
    const mime = (item.mimeType || '').toLowerCase();
    if (mime.startsWith('image/')) return <ImageIcon className="w-4 h-4 text-emerald-500 flex-shrink-0" />;
    if (mime.includes('pdf') || mime.includes('text')) return <FileText className="w-4 h-4 text-indigo-500 flex-shrink-0" />;
    return <FileIcon className="w-4 h-4 text-slate-400 flex-shrink-0" />;
  };

  const openPreview = (item: SearchResultItem) => {
    if (item.isDirectory) return;
    if (isGoogleWorkspaceFile(item.mimeType)) {
      const externalUrl = getGoogleWorkspaceUrl(item);
      if (externalUrl) {
        window.open(externalUrl, '_blank', 'noopener,noreferrer');
        return;
      }
    }
    setPreviewTarget({
      id: item.fileId,
      name: item.name,
      mimeType: item.mimeType,
      sizeBytes: item.sizeBytes,
      modifiedAt: item.modifiedAt,
      pathOrUrl: item.pathOrUrl,
      providerType: item.providerType,
      providerName: item.providerName,
    });
  };

  return (
    <div className="space-y-6">
      {/* Header & Search Form */}
      <div className="bg-white p-5 rounded-2xl border border-slate-200 shadow-sm space-y-4">
        <div>
          <h2 className="text-lg font-bold text-slate-900 flex items-center gap-2">
            <Search className="w-5 h-5 text-indigo-600" />
            Tìm kiếm tệp theo tên
          </h2>
          <p className="text-xs text-slate-500">
            Nhập tên tệp để tìm kiếm nhanh trên các nguồn lưu trữ đã kết nối.
          </p>
        </div>

        <form onSubmit={handleSearch} className="flex flex-col sm:flex-row gap-2.5">
          <div className="relative flex-1">
            <Search className="w-4 h-4 text-slate-400 absolute left-3.5 top-1/2 -translate-y-1/2" />
            <input
              type="text"
              value={query}
              onChange={(e) => setQuery(e.target.value)}
              placeholder="Nhập tên tệp cần tìm (vd: bao-cao, .pdf, avatar...)"
              className="w-full pl-10 pr-4 py-2.5 text-sm border border-slate-300 rounded-xl focus:outline-none focus:ring-2 focus:ring-indigo-500 focus:border-indigo-500"
            />
          </div>
          <button
            type="submit"
            disabled={loading}
            className="px-5 py-2.5 rounded-xl bg-indigo-600 text-white hover:bg-indigo-700 disabled:opacity-50 text-xs font-semibold flex items-center justify-center gap-2 transition shadow-sm"
          >
            {loading ? <Loader2 className="w-4 h-4 animate-spin" /> : <Search className="w-4 h-4" />}
            Tìm kiếm
          </button>
        </form>
      </div>

      {/* Error */}
      {errorMsg && (
        <div className="p-3.5 rounded-xl bg-red-50 border border-red-200 text-red-700 text-xs flex items-center gap-2">
          <AlertCircle className="w-4 h-4 flex-shrink-0" />
          <span>{errorMsg}</span>
        </div>
      )}

      {/* Results */}
      {response && (
        <div className="bg-white rounded-2xl border border-slate-200 shadow-sm overflow-hidden">
          <div className="px-5 py-3 bg-slate-50 border-b border-slate-200 flex items-center justify-between text-xs">
            <span className="font-semibold text-slate-700">
              Tìm thấy <span className="text-indigo-600 font-bold">{response.total}</span> kết quả cho{' '}
              <span className="italic">"{response.query}"</span>
            </span>
          </div>

          {response.results.length === 0 ? (
            <div className="py-12 text-center text-slate-400 text-xs">
              Không tìm thấy tệp nào khớp với tên "{response.query}".
            </div>
          ) : (
            <div className="divide-y divide-slate-100">
              {response.results.map((item) => (
                <div
                  key={item.fileId}
                  className="p-4 hover:bg-slate-50 transition flex flex-col sm:flex-row sm:items-center justify-between gap-3"
                >
                  <div className="min-w-0 space-y-1 flex-1">
                    <div className="flex items-center gap-2 flex-wrap">
                      {renderIcon(item)}
                      {item.isDirectory ? (
                        <span className="text-sm font-semibold text-slate-800">{item.name}</span>
                      ) : (
                        <button
                          type="button"
                          onClick={() => openPreview(item)}
                          className="text-sm font-semibold text-slate-900 hover:text-indigo-600 hover:underline text-left truncate max-w-full"
                          title="Nhấn để xem trước"
                        >
                          {item.name}
                        </button>
                      )}
                      <span className="text-[10px] font-bold uppercase px-2 py-0.5 rounded-full bg-slate-100 text-slate-600 border border-slate-200">
                        {item.providerName || item.providerType}
                      </span>
                    </div>

                    <div className="flex flex-wrap items-center gap-2 text-[11px] text-slate-500">
                      <span>{item.isDirectory ? 'Thư mục' : item.mimeType || 'Không xác định'}</span>
                      {!item.isDirectory && (
                        <>
                          <span>•</span>
                          <span className="font-mono">{formatBytes(item.sizeBytes)}</span>
                        </>
                      )}
                      {item.modifiedAt && (
                        <>
                          <span>•</span>
                          <span>{formatDate(item.modifiedAt)}</span>
                        </>
                      )}
                      {item.pathOrUrl && (
                        <>
                          <span>•</span>
                          <span className="truncate max-w-md font-mono text-[10px]" title={item.pathOrUrl}>
                            {item.pathOrUrl}
                          </span>
                        </>
                      )}
                    </div>
                  </div>

                  {/* Actions */}
                  <div className="flex items-center gap-1.5 flex-shrink-0">
                    {!item.isDirectory && (
                      <>
                        <button
                          type="button"
                          onClick={() => openPreview(item)}
                          className="inline-flex items-center gap-1 px-2.5 py-1.5 rounded-lg bg-indigo-50 text-indigo-700 hover:bg-indigo-100 text-xs font-semibold transition"
                          title="Xem trước nội dung"
                        >
                          <Eye className="w-3.5 h-3.5" />
                          Xem
                        </button>
                        <button
                          type="button"
                          onClick={() => fileService.downloadFile(item.fileId, item.name)}
                          className="p-1.5 rounded-lg text-slate-500 hover:text-indigo-600 hover:bg-indigo-50 transition"
                          title="Tải xuống"
                        >
                          <Download className="w-4 h-4" />
                        </button>
                      </>
                    )}
                    <button
                      type="button"
                      onClick={() => onOpenProvider(item.connectionId)}
                      className="p-1.5 rounded-lg text-slate-500 hover:text-slate-800 hover:bg-slate-200/60 transition"
                      title="Mở nguồn lưu trữ này trong File Explorer"
                    >
                      <ExternalLink className="w-4 h-4" />
                    </button>
                  </div>
                </div>
              ))}
            </div>
          )}
        </div>
      )}

      {/* Preview Modal */}
      <FilePreviewModal file={previewTarget} onClose={() => setPreviewTarget(null)} />
    </div>
  );
};
