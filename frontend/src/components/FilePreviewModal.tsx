import React, { useEffect, useState } from 'react';
import type { FileTextResponse, ProviderType } from '../types';
import { fileService } from '../services/fileService';
import { formatBytes, formatDate } from '../utils/formatters';
import {
  X,
  Download,
  FileText,
  Image as ImageIcon,
  Film,
  Music,
  File as FileIcon,
  AlertCircle,
  Loader2,
  Eye,
} from 'lucide-react';

export interface PreviewTarget {
  id: number;
  name: string;
  mimeType?: string | null;
  sizeBytes?: number | null;
  modifiedAt?: string | null;
  pathOrUrl?: string | null;
  providerType?: ProviderType;
  providerName?: string;
}

interface Props {
  file: PreviewTarget | null;
  onClose: () => void;
}

type PreviewKind = 'image' | 'pdf' | 'text' | 'audio' | 'video' | 'unsupported';

const TEXT_EXTENSIONS = new Set([
  'txt', 'md', 'markdown', 'csv', 'tsv', 'json', 'xml', 'yaml', 'yml', 'log',
  'ini', 'conf', 'env', 'properties', 'sql', 'html', 'htm', 'css', 'scss',
  'js', 'jsx', 'ts', 'tsx', 'py', 'java', 'kt', 'go', 'rs', 'c', 'cpp', 'h',
  'sh', 'bat', 'ps1', 'dockerfile', 'gitignore',
]);

const IMAGE_EXTENSIONS = new Set(['png', 'jpg', 'jpeg', 'gif', 'webp', 'svg', 'bmp', 'ico']);
const AUDIO_EXTENSIONS = new Set(['mp3', 'wav', 'ogg', 'flac', 'm4a', 'aac']);
const VIDEO_EXTENSIONS = new Set(['mp4', 'webm', 'mov', 'mkv']);

function getExtension(name: string): string {
  const idx = name.lastIndexOf('.');
  return idx >= 0 ? name.slice(idx + 1).toLowerCase() : '';
}

function detectPreviewKind(name: string, mimeType?: string | null): PreviewKind {
  const mime = (mimeType || '').toLowerCase();
  const ext = getExtension(name);

  if (mime.startsWith('image/') || IMAGE_EXTENSIONS.has(ext)) return 'image';
  if (mime === 'application/pdf' || ext === 'pdf') return 'pdf';
  if (mime.startsWith('audio/') || AUDIO_EXTENSIONS.has(ext)) return 'audio';
  if (mime.startsWith('video/') || VIDEO_EXTENSIONS.has(ext)) return 'video';
  if (
    mime.startsWith('text/') ||
    mime.includes('json') ||
    mime.includes('xml') ||
    mime.includes('javascript') ||
    mime.includes('typescript') ||
    mime.includes('yaml') ||
    mime.includes('csv') ||
    mime.includes('wordprocessingml') ||
    mime === 'application/msword' ||
    TEXT_EXTENSIONS.has(ext) ||
    ext === 'docx' ||
    ext === 'doc'
  ) {
    return 'text';
  }
  return 'unsupported';
}

export const FilePreviewModal: React.FC<Props> = ({ file, onClose }) => {
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [blobUrl, setBlobUrl] = useState<string | null>(null);
  const [textData, setTextData] = useState<FileTextResponse | null>(null);
  const [pdfViewMode, setPdfViewMode] = useState<'rendered' | 'text'>('rendered');

  const kind = file ? detectPreviewKind(file.name, file.mimeType) : 'unsupported';

  useEffect(() => {
    if (!file) return;
    const onKeyDown = (e: KeyboardEvent) => {
      if (e.key === 'Escape') onClose();
    };
    window.addEventListener('keydown', onKeyDown);
    return () => window.removeEventListener('keydown', onKeyDown);
  }, [file, onClose]);

  useEffect(() => {
    let active = true;
    let createdUrl: string | null = null;

    setBlobUrl(null);
    setTextData(null);
    setError(null);
    setPdfViewMode('rendered');

    if (!file) return;

    const loadPreview = async () => {
      if (kind === 'unsupported') {
        return;
      }

      setLoading(true);
      try {
        if (kind === 'text') {
          try {
            const data = await fileService.getFileText(file.id, 50000);
            if (active) setTextData(data);
          } catch (extractErr) {
            // Fallback to raw text blob for code/plain-text extensions not handled by backend textExtractor
            const ext = getExtension(file.name);
            const mime = (file.mimeType || '').toLowerCase();
            if (mime.startsWith('text/') || TEXT_EXTENSIONS.has(ext)) {
              const { blob } = await fileService.getFileBlob(file.id);
              const raw = await blob.text();
              const max = 50000;
              const truncated = raw.length > max;
              if (active) {
                setTextData({
                  file_id: file.id,
                  name: file.name,
                  source: 'raw_blob',
                  content: truncated ? raw.slice(0, max) : raw,
                  truncated,
                });
              }
            } else {
              throw extractErr;
            }
          }
        } else {
          const { blob } = await fileService.getFileBlob(file.id);
          createdUrl = URL.createObjectURL(blob);
          if (active) {
            setBlobUrl(createdUrl);
          } else {
            URL.revokeObjectURL(createdUrl);
          }
        }
      } catch (err: unknown) {
        if (active) {
          setError(err instanceof Error ? err.message : 'Không thể tải bản xem trước của tệp');
        }
      } finally {
        if (active) setLoading(false);
      }
    };

    loadPreview();

    return () => {
      active = false;
      if (createdUrl) {
        URL.revokeObjectURL(createdUrl);
      }
    };
  }, [file?.id, kind]);

  const handleLoadPdfText = async () => {
    if (!file) return;
    setPdfViewMode('text');
    if (textData) return;
    try {
      setLoading(true);
      setError(null);
      const data = await fileService.getFileText(file.id, 50000);
      setTextData(data);
    } catch (err: unknown) {
      setError(err instanceof Error ? err.message : 'Không thể trích xuất văn bản PDF');
    } finally {
      setLoading(false);
    }
  };

  if (!file) return null;

  const renderHeaderIcon = () => {
    if (kind === 'image') return <ImageIcon className="w-4 h-4 text-emerald-600" />;
    if (kind === 'pdf' || kind === 'text') return <FileText className="w-4 h-4 text-indigo-600" />;
    if (kind === 'audio') return <Music className="w-4 h-4 text-amber-600" />;
    if (kind === 'video') return <Film className="w-4 h-4 text-purple-600" />;
    return <FileIcon className="w-4 h-4 text-slate-500" />;
  };

  return (
    <div
      className="fixed inset-0 bg-slate-900/60 backdrop-blur-sm z-50 flex items-center justify-center p-4"
      onClick={onClose}
    >
      <div
        className="bg-white rounded-2xl shadow-2xl border border-slate-200 w-full max-w-5xl max-h-[90vh] flex flex-col overflow-hidden"
        onClick={(e) => e.stopPropagation()}
      >
        {/* Header */}
        <div className="px-5 py-3.5 border-b border-slate-200 bg-slate-50 flex items-center justify-between gap-4">
          <div className="flex items-center gap-2.5 min-w-0">
            <div className="p-2 rounded-xl bg-white border border-slate-200 shadow-sm">
              {renderHeaderIcon()}
            </div>
            <div className="min-w-0">
              <h3 className="text-sm font-bold text-slate-900 truncate" title={file.name}>
                {file.name}
              </h3>
              <div className="flex flex-wrap items-center gap-2 text-[11px] text-slate-500">
                <span>{file.mimeType || 'Không xác định'}</span>
                {file.sizeBytes !== undefined && file.sizeBytes !== null && (
                  <>
                    <span>•</span>
                    <span className="font-mono">{formatBytes(file.sizeBytes)}</span>
                  </>
                )}
                {file.modifiedAt && (
                  <>
                    <span>•</span>
                    <span>{formatDate(file.modifiedAt)}</span>
                  </>
                )}
                {file.providerName && (
                  <>
                    <span>•</span>
                    <span className="font-semibold text-indigo-600">{file.providerName}</span>
                  </>
                )}
              </div>
            </div>
          </div>

          <div className="flex items-center gap-2 flex-shrink-0">
            {kind === 'pdf' && (
              <div className="flex items-center bg-slate-200/70 p-0.5 rounded-lg text-[11px] font-semibold">
                <button
                  type="button"
                  onClick={() => setPdfViewMode('rendered')}
                  className={`px-2.5 py-1 rounded-md transition ${
                    pdfViewMode === 'rendered'
                      ? 'bg-white text-indigo-700 shadow-sm'
                      : 'text-slate-600 hover:text-slate-900'
                  }`}
                >
                  Xem PDF
                </button>
                <button
                  type="button"
                  onClick={handleLoadPdfText}
                  className={`px-2.5 py-1 rounded-md transition ${
                    pdfViewMode === 'text'
                      ? 'bg-white text-indigo-700 shadow-sm'
                      : 'text-slate-600 hover:text-slate-900'
                  }`}
                >
                  Văn bản trích xuất
                </button>
              </div>
            )}

            <button
              type="button"
              onClick={() => fileService.downloadFile(file.id, file.name)}
              className="flex items-center gap-1.5 px-3 py-1.5 rounded-lg bg-indigo-600 text-white hover:bg-indigo-700 text-xs font-semibold transition shadow-sm"
            >
              <Download className="w-3.5 h-3.5" />
              Tải xuống
            </button>
            <button
              type="button"
              onClick={onClose}
              className="p-1.5 rounded-lg text-slate-400 hover:text-slate-700 hover:bg-slate-200/60 transition"
              title="Đóng (Esc)"
            >
              <X className="w-5 h-5" />
            </button>
          </div>
        </div>

        {/* Body */}
        <div className="flex-1 overflow-auto bg-slate-100/70 p-4 flex flex-col">
          {loading && (
            <div className="flex-1 min-h-[320px] flex flex-col items-center justify-center gap-2 text-slate-500 text-xs">
              <Loader2 className="w-6 h-6 animate-spin text-indigo-600" />
              <span>Đang tải nội dung xem trước...</span>
            </div>
          )}

          {!loading && error && (
            <div className="m-auto max-w-md bg-white border border-red-200 rounded-2xl p-6 text-center space-y-3 shadow-sm">
              <AlertCircle className="w-8 h-8 text-red-500 mx-auto" />
              <div className="text-xs font-semibold text-red-700">{error}</div>
              <button
                type="button"
                onClick={() => fileService.downloadFile(file.id, file.name)}
                className="inline-flex items-center gap-1.5 px-4 py-2 rounded-xl bg-indigo-600 text-white hover:bg-indigo-700 text-xs font-semibold transition"
              >
                <Download className="w-3.5 h-3.5" />
                Tải xuống để xem
              </button>
            </div>
          )}

          {!loading && !error && kind === 'image' && blobUrl && (
            <div className="flex-1 min-h-[320px] flex items-center justify-center bg-slate-900/5 rounded-xl p-4">
              <img
                src={blobUrl}
                alt={file.name}
                className="max-w-full max-h-[70vh] object-contain rounded-lg shadow-md"
              />
            </div>
          )}

          {!loading && !error && kind === 'pdf' && pdfViewMode === 'rendered' && blobUrl && (
            <iframe
              src={blobUrl}
              title={file.name}
              className="w-full h-[72vh] rounded-xl border border-slate-200 bg-white"
            />
          )}

          {!loading && !error && kind === 'audio' && blobUrl && (
            <div className="m-auto w-full max-w-md bg-white p-6 rounded-2xl border border-slate-200 shadow-sm space-y-3 text-center">
              <Music className="w-10 h-10 text-amber-500 mx-auto" />
              <p className="text-xs font-semibold text-slate-700 truncate">{file.name}</p>
              <audio src={blobUrl} controls className="w-full" />
            </div>
          )}

          {!loading && !error && kind === 'video' && blobUrl && (
            <div className="flex-1 flex items-center justify-center">
              <video
                src={blobUrl}
                controls
                className="max-w-full max-h-[70vh] rounded-xl shadow-lg bg-black"
              />
            </div>
          )}

          {!loading && !error && (kind === 'text' || (kind === 'pdf' && pdfViewMode === 'text')) && textData && (
            <div className="bg-white rounded-xl border border-slate-200 shadow-sm overflow-hidden flex flex-col">
              <div className="px-4 py-2 bg-slate-50 border-b border-slate-200 flex items-center justify-between text-[11px] text-slate-500">
                <div className="flex items-center gap-2">
                  <Eye className="w-3.5 h-3.5 text-indigo-500" />
                  <span>
                    Nguồn nội dung:{' '}
                    <code className="px-1.5 py-0.5 rounded bg-slate-200/70 text-slate-700 font-mono">
                      {textData.source}
                    </code>
                  </span>
                </div>
                {textData.truncated && (
                  <span className="text-amber-700 bg-amber-50 border border-amber-200 px-2 py-0.5 rounded-full font-medium">
                    Nội dung đã rút gọn (tối đa 50.000 ký tự)
                  </span>
                )}
              </div>
              <pre className="p-4 text-xs text-slate-800 font-mono whitespace-pre-wrap break-words leading-relaxed overflow-auto max-h-[65vh]">
                {textData.content || '(Tệp không có nội dung văn bản)'}
              </pre>
            </div>
          )}

          {!loading && !error && kind === 'unsupported' && (
            <div className="m-auto max-w-md bg-white border border-slate-200 rounded-2xl p-6 text-center space-y-3 shadow-sm">
              <FileIcon className="w-10 h-10 text-slate-400 mx-auto" />
              <div>
                <p className="text-sm font-bold text-slate-800">Không hỗ trợ xem trước trực tiếp</p>
                <p className="text-xs text-slate-500 mt-1">
                  Định dạng <code className="font-mono bg-slate-100 px-1 rounded">{file.mimeType || getExtension(file.name) || 'nhị phân'}</code> chưa hỗ trợ xem trực tiếp trên trình duyệt.
                </p>
              </div>
              <button
                type="button"
                onClick={() => fileService.downloadFile(file.id, file.name)}
                className="inline-flex items-center gap-1.5 px-4 py-2 rounded-xl bg-indigo-600 text-white hover:bg-indigo-700 text-xs font-semibold transition"
              >
                <Download className="w-3.5 h-3.5" />
                Tải xuống tệp
              </button>
            </div>
          )}
        </div>
      </div>
    </div>
  );
};
