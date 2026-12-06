import React, { useEffect, useState } from 'react';
import type { ApiTokenItem } from '../types';
import { authService } from '../services/authService';
import { KeyRound, Plus, Trash2, Copy, Check, X } from 'lucide-react';

interface Props {
  open: boolean;
  onClose: () => void;
}

export const ApiTokenModal: React.FC<Props> = ({ open, onClose }) => {
  const [tokens, setTokens] = useState<ApiTokenItem[]>([]);
  const [name, setName] = useState('');
  const [createdToken, setCreatedToken] = useState<string | null>(null);
  const [copied, setCopied] = useState(false);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const fetchTokens = async () => {
    try {
      const list = await authService.listApiTokens();
      setTokens(list);
    } catch (err: unknown) {
      setError(err instanceof Error ? err.message : 'Không thể tải danh sách token');
    }
  };

  useEffect(() => {
    if (open) {
      setCreatedToken(null);
      setError(null);
      fetchTokens();
    }
  }, [open]);

  if (!open) return null;

  const handleCreate = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!name.trim()) return;
    setLoading(true);
    setError(null);
    try {
      const res = await authService.createApiToken(name.trim(), 90);
      setCreatedToken(res.rawToken || null);
      setName('');
      await fetchTokens();
    } catch (err: unknown) {
      setError(err instanceof Error ? err.message : 'Không thể tạo token');
    } finally {
      setLoading(false);
    }
  };

  const handleRevoke = async (id: number) => {
    try {
      await authService.revokeApiToken(id);
      await fetchTokens();
    } catch (err: unknown) {
      setError(err instanceof Error ? err.message : 'Không thể thu hồi token');
    }
  };

  const handleCopy = async () => {
    if (!createdToken) return;
    await navigator.clipboard.writeText(createdToken);
    setCopied(true);
    setTimeout(() => setCopied(false), 2000);
  };

  return (
    <div className="fixed inset-0 z-50 bg-slate-900/40 flex items-center justify-center p-4">
      <div className="bg-white rounded-2xl border border-slate-200 shadow-xl w-full max-w-lg p-6 space-y-4">
        <div className="flex items-center justify-between">
          <h3 className="text-sm font-bold text-slate-900 flex items-center gap-2">
            <KeyRound className="w-4 h-4 text-indigo-600" />
            Personal Access Tokens (MCP / CLI)
          </h3>
          <button onClick={onClose} className="text-slate-400 hover:text-slate-600">
            <X className="w-4 h-4" />
          </button>
        </div>

        <p className="text-xs text-slate-500">
          Dùng token này gán vào biến môi trường <code className="bg-slate-100 px-1 rounded">MCP_API_TOKEN</code> để MCP Server truy cập đúng tài khoản của bạn.
        </p>

        {error && (
          <div className="p-2.5 rounded-lg bg-red-50 border border-red-200 text-red-700 text-xs">{error}</div>
        )}

        {createdToken && (
          <div className="p-3 rounded-xl bg-emerald-50 border border-emerald-200 space-y-2">
            <p className="text-xs font-semibold text-emerald-800">
              Token mới (chỉ hiển thị 1 lần — hãy sao chép ngay):
            </p>
            <div className="flex items-center gap-2">
              <code className="flex-1 text-[11px] bg-white px-2.5 py-1.5 rounded-lg border border-emerald-200 font-mono break-all">
                {createdToken}
              </code>
              <button
                type="button"
                onClick={handleCopy}
                className="px-2.5 py-1.5 text-xs font-semibold bg-emerald-600 text-white rounded-lg hover:bg-emerald-700 flex items-center gap-1"
              >
                {copied ? <Check className="w-3.5 h-3.5" /> : <Copy className="w-3.5 h-3.5" />}
                {copied ? 'Đã chép' : 'Chép'}
              </button>
            </div>
          </div>
        )}

        <form onSubmit={handleCreate} className="flex gap-2">
          <input
            type="text"
            value={name}
            onChange={(e) => setName(e.target.value)}
            placeholder="Tên token (vd: Claude Desktop MCP)"
            required
            className="flex-1 text-xs px-3 py-2 rounded-xl border border-slate-200 focus:outline-none focus:ring-2 focus:ring-indigo-500"
          />
          <button
            type="submit"
            disabled={loading}
            className="px-3.5 py-2 text-xs font-semibold text-white bg-indigo-600 hover:bg-indigo-700 rounded-xl flex items-center gap-1 disabled:opacity-50"
          >
            <Plus className="w-3.5 h-3.5" />
            Tạo token
          </button>
        </form>

        <div className="divide-y divide-slate-100 max-h-56 overflow-y-auto border border-slate-100 rounded-xl">
          {tokens.length === 0 ? (
            <div className="p-4 text-center text-xs text-slate-400">Chưa có token nào</div>
          ) : (
            tokens.map((t) => (
              <div key={t.id} className="p-3 flex items-center justify-between text-xs">
                <div>
                  <div className="font-semibold text-slate-800">{t.name}</div>
                  <div className="text-[11px] text-slate-400">
                    Tạo: {new Date(t.createdAt).toLocaleDateString('vi-VN')}
                    {t.expiresAt ? ` • Hết hạn: ${new Date(t.expiresAt).toLocaleDateString('vi-VN')}` : ''}
                  </div>
                </div>
                <button
                  type="button"
                  onClick={() => handleRevoke(t.id)}
                  className="p-1.5 text-slate-400 hover:text-red-600 hover:bg-red-50 rounded-lg transition"
                  title="Thu hồi token"
                >
                  <Trash2 className="w-4 h-4" />
                </button>
              </div>
            ))
          )}
        </div>
      </div>
    </div>
  );
};
