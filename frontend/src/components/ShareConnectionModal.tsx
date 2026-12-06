import React, { useEffect, useState } from 'react';
import type { ConnectionMember, ConnectionRole, ProviderConnection } from '../types';
import { providerService } from '../services/providerService';
import { Users, UserPlus, Trash2, X } from 'lucide-react';

interface Props {
  provider: ProviderConnection | null;
  onClose: () => void;
}

export const ShareConnectionModal: React.FC<Props> = ({ provider, onClose }) => {
  const [members, setMembers] = useState<ConnectionMember[]>([]);
  const [email, setEmail] = useState('');
  const [role, setRole] = useState<ConnectionRole>('VIEWER');
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const fetchMembers = async () => {
    if (!provider) return;
    try {
      const list = await providerService.listProviderMembers(provider.id);
      setMembers(list);
    } catch (err: unknown) {
      setError(err instanceof Error ? err.message : 'Không thể tải danh sách thành viên');
    }
  };

  useEffect(() => {
    if (provider) {
      setError(null);
      setEmail('');
      setRole('VIEWER');
      fetchMembers();
    }
  }, [provider]);

  if (!provider) return null;

  const handleAdd = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!email.trim()) return;
    setLoading(true);
    setError(null);
    try {
      await providerService.addProviderMember(provider.id, email.trim(), role);
      setEmail('');
      await fetchMembers();
    } catch (err: unknown) {
      setError(err instanceof Error ? err.message : 'Không thể thêm thành viên');
    } finally {
      setLoading(false);
    }
  };

  const handleRoleChange = async (memberId: number, newRole: ConnectionRole) => {
    setError(null);
    try {
      await providerService.updateProviderMemberRole(provider.id, memberId, newRole);
      await fetchMembers();
    } catch (err: unknown) {
      setError(err instanceof Error ? err.message : 'Không thể cập nhật vai trò');
    }
  };

  const handleRemove = async (memberId: number) => {
    setError(null);
    try {
      await providerService.removeProviderMember(provider.id, memberId);
      await fetchMembers();
    } catch (err: unknown) {
      setError(err instanceof Error ? err.message : 'Không thể xóa thành viên');
    }
  };

  return (
    <div className="fixed inset-0 z-50 bg-slate-900/40 flex items-center justify-center p-4">
      <div className="bg-white rounded-2xl border border-slate-200 shadow-xl w-full max-w-lg p-6 space-y-4">
        <div className="flex items-center justify-between">
          <h3 className="text-sm font-bold text-slate-900 flex items-center gap-2">
            <Users className="w-4 h-4 text-indigo-600" />
            Chia sẻ nguồn: {provider.displayName || provider.providerType}
          </h3>
          <button onClick={onClose} className="text-slate-400 hover:text-slate-600">
            <X className="w-4 h-4" />
          </button>
        </div>

        <p className="text-xs text-slate-500">
          Người được chia sẻ có thể truy cập trực tiếp nguồn lưu trữ này bằng tài khoản UniFile của họ mà không cần đăng nhập lại Google Drive.
        </p>

        {error && (
          <div className="p-2.5 rounded-lg bg-red-50 border border-red-200 text-red-700 text-xs">{error}</div>
        )}

        <form onSubmit={handleAdd} className="flex flex-col sm:flex-row gap-2">
          <input
            type="email"
            value={email}
            onChange={(e) => setEmail(e.target.value)}
            placeholder="Email người dùng UniFile..."
            required
            className="flex-1 text-xs px-3 py-2 rounded-xl border border-slate-200 focus:outline-none focus:ring-2 focus:ring-indigo-500"
          />
          <select
            value={role}
            onChange={(e) => setRole(e.target.value as ConnectionRole)}
            className="text-xs px-2.5 py-2 rounded-xl border border-slate-200 bg-white focus:outline-none focus:ring-2 focus:ring-indigo-500"
          >
            <option value="VIEWER">VIEWER (Chỉ xem)</option>
            <option value="EDITOR">EDITOR (Chỉnh sửa)</option>
          </select>
          <button
            type="submit"
            disabled={loading}
            className="px-3.5 py-2 text-xs font-semibold text-white bg-indigo-600 hover:bg-indigo-700 rounded-xl flex items-center justify-center gap-1 disabled:opacity-50"
          >
            <UserPlus className="w-3.5 h-3.5" />
            Mời
          </button>
        </form>

        <div className="divide-y divide-slate-100 max-h-60 overflow-y-auto border border-slate-100 rounded-xl">
          {members.map((m) => (
            <div key={m.id} className="p-3 flex items-center justify-between gap-2 text-xs">
              <div className="min-w-0">
                <div className="font-semibold text-slate-800 truncate">{m.displayName || m.email}</div>
                <div className="text-[11px] text-slate-400 truncate">{m.email}</div>
              </div>
              {m.role === 'OWNER' ? (
                <span className="text-[11px] font-bold px-2.5 py-1 rounded-full bg-indigo-50 text-indigo-700">
                  OWNER
                </span>
              ) : (
                <div className="flex items-center gap-1.5">
                  <select
                    value={m.role}
                    onChange={(e) => handleRoleChange(m.id, e.target.value as ConnectionRole)}
                    className="text-[11px] px-2 py-1 rounded-lg border border-slate-200 bg-white"
                  >
                    <option value="VIEWER">VIEWER</option>
                    <option value="EDITOR">EDITOR</option>
                  </select>
                  <button
                    type="button"
                    onClick={() => handleRemove(m.id)}
                    className="p-1.5 text-slate-400 hover:text-red-600 hover:bg-red-50 rounded-lg transition"
                    title="Thu hồi quyền"
                  >
                    <Trash2 className="w-3.5 h-3.5" />
                  </button>
                </div>
              )}
            </div>
          ))}
        </div>
      </div>
    </div>
  );
};
