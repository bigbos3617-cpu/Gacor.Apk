import { useState } from 'react';
import { CheckCircle2, ExternalLink, RotateCcw, AlertCircle } from 'lucide-react';
import type { RepoSummary, StagedChange } from '../types';
import { DiffViewer } from './DiffViewer';

interface ChangesPanelProps {
  repo: RepoSummary;
  branch: string;
  changes: StagedChange[];
  onDiscardChange: (path: string) => void;
  onDiscardAll: () => void;
  onCommitAndPush: (payload: {
    message: string;
    newBranch?: string;
    openPr: boolean;
    prTitle?: string;
    prBody?: string;
  }) => Promise<{ commitUrl: string; branch: string; prUrl?: string; prNumber?: number }>;
}

const ACTION_META: Record<
  StagedChange['action'],
  { label: string; className: string }
> = {
  create: { label: 'Baru', className: 'text-emerald-700 dark:text-emerald-400' },
  update: { label: 'Diubah', className: 'text-amber-700 dark:text-amber-400' },
  delete: { label: 'Dihapus', className: 'text-red-700 dark:text-red-400' },
};

export function ChangesPanel({
  repo,
  branch,
  changes,
  onDiscardChange,
  onDiscardAll,
  onCommitAndPush,
}: ChangesPanelProps) {
  const [selectedPath, setSelectedPath] = useState<string | null>(
    changes[0]?.path ?? null,
  );
  const [message, setMessage] = useState('');
  const [targetMode, setTargetMode] = useState<'direct' | 'new-branch'>('direct');
  const [newBranch, setNewBranch] = useState('');
  const [openPr, setOpenPr] = useState(true);
  const [prTitle, setPrTitle] = useState('');
  const [prBody, setPrBody] = useState('');
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [successInfo, setSuccessInfo] = useState<{
    commitUrl: string;
    branch: string;
    prUrl?: string;
    prNumber?: number;
  } | null>(null);

  const activeChange =
    changes.find((c) => c.path === selectedPath) ?? changes[0] ?? null;

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    setError(null);
    setSuccessInfo(null);

    if (!message.trim()) {
      setError('Masukkan pesan commit terlebih dahulu.');
      return;
    }
    if (targetMode === 'new-branch' && !newBranch.trim()) {
      setError('Masukkan nama branch baru.');
      return;
    }

    setSubmitting(true);
    try {
      const result = await onCommitAndPush({
        message: message.trim(),
        newBranch: targetMode === 'new-branch' ? newBranch.trim() : undefined,
        openPr: targetMode === 'new-branch' && openPr,
        prTitle: prTitle.trim() || message.trim(),
        prBody: prBody.trim(),
      });
      setSuccessInfo(result);
      setMessage('');
      setNewBranch('');
      setPrTitle('');
      setPrBody('');
    } catch (err) {
      setError(
        err instanceof Error ? err.message : 'Gagal mengirim perubahan ke GitHub.',
      );
    } finally {
      setSubmitting(false);
    }
  };

  if (changes.length === 0) {
    return (
      <div className="flex flex-1 flex-col items-center justify-center px-6 py-16 text-center">
        {successInfo ? (
          <div className="max-w-md rounded-xl border border-emerald-200 bg-emerald-50 p-6 text-left dark:border-emerald-900/60 dark:bg-emerald-950/40">
            <div className="flex items-center gap-2 text-sm font-semibold text-emerald-900 dark:text-emerald-200">
              <CheckCircle2 className="h-4 w-4 shrink-0" />
              <span>Perubahan berhasil dikirim ke GitHub</span>
            </div>
            <p className="mt-2 text-xs text-emerald-800 dark:text-emerald-300">
              Branch tujuan: <span className="font-mono font-medium">{successInfo.branch}</span>
            </p>
            <div className="mt-4 flex flex-wrap gap-3">
              {successInfo.commitUrl && (
                <a
                  href={successInfo.commitUrl}
                  target="_blank"
                  rel="noopener noreferrer"
                  className="inline-flex items-center gap-1.5 text-xs font-medium text-emerald-900 underline underline-offset-4 dark:text-emerald-200"
                >
                  <span>Lihat Commit</span>
                  <ExternalLink className="h-3.5 w-3.5" />
                </a>
              )}
              {successInfo.prUrl && (
                <a
                  href={successInfo.prUrl}
                  target="_blank"
                  rel="noopener noreferrer"
                  className="inline-flex items-center gap-1.5 text-xs font-medium text-emerald-900 underline underline-offset-4 dark:text-emerald-200"
                >
                  <span>Buka Pull Request #{successInfo.prNumber}</span>
                  <ExternalLink className="h-3.5 w-3.5" />
                </a>
              )}
            </div>
          </div>
        ) : (
          <>
            <p className="text-base font-medium text-slate-900 dark:text-slate-100">
              Belum ada perubahan yang tertunda
            </p>
            <p className="mt-1.5 max-w-md text-sm text-slate-500 dark:text-slate-400">
              Ubah, tambah, atau hapus file di tab Editor Kode. Seluruh perubahan akan
              terkumpul di sini agar Anda bisa meninjau diff lalu mendorongnya dalam satu
              commit ke GitHub.
            </p>
          </>
        )}
      </div>
    );
  }

  return (
    <div className="grid min-h-0 flex-1 grid-cols-1 lg:grid-cols-12">
      {/* Left staged files & commit form */}
      <div className="flex min-h-0 flex-col border-b border-slate-200 bg-white lg:col-span-5 lg:border-r lg:border-b-0 dark:border-slate-800 dark:bg-slate-950">
        <div className="flex items-center justify-between gap-3 border-b border-slate-200 px-4 py-3 dark:border-slate-800">
          <div className="text-sm font-semibold text-slate-900 dark:text-slate-100">
            Perubahan Tertunda <span className="font-mono text-xs text-slate-500 tabular-nums">({changes.length})</span>
          </div>
          <button
            type="button"
            onClick={onDiscardAll}
            className="text-xs font-medium text-slate-600 transition-colors hover:text-red-700 dark:text-slate-400 dark:hover:text-red-400 whitespace-nowrap shrink-0"
          >
            Batalkan Semua
          </button>
        </div>

        {/* File list */}
        <ul className="studio-scroll max-h-60 overflow-y-auto border-b border-slate-200 divide-y divide-slate-100 dark:border-slate-800 dark:divide-slate-900">
          {changes.map((change) => {
            const meta = ACTION_META[change.action];
            const isSelected = activeChange?.path === change.path;
            return (
              <li
                key={change.path}
                className={`flex items-center gap-2 px-4 py-2 text-xs transition-colors ${
                  isSelected
                    ? 'bg-slate-100 dark:bg-slate-900'
                    : 'hover:bg-slate-50 dark:hover:bg-slate-900/50'
                }`}
              >
                <button
                  type="button"
                  onClick={() => setSelectedPath(change.path)}
                  className="flex min-w-0 flex-1 items-center gap-2 text-left"
                >
                  <span className={`w-14 shrink-0 font-medium ${meta.className}`}>
                    {meta.label}
                  </span>
                  <span className="min-w-0 flex-1 truncate font-mono text-slate-800 dark:text-slate-200">
                    {change.path}
                  </span>
                </button>
                <button
                  type="button"
                  onClick={() => onDiscardChange(change.path)}
                  className="inline-flex h-6 w-6 shrink-0 items-center justify-center rounded text-slate-400 hover:bg-slate-200 hover:text-slate-900 dark:hover:bg-slate-800 dark:hover:text-white"
                  title="Batalkan perubahan file ini"
                  aria-label={`Batalkan perubahan ${change.path}`}
                >
                  <RotateCcw className="h-3.5 w-3.5" />
                </button>
              </li>
            );
          })}
        </ul>

        {/* Commit & Push form */}
        <form onSubmit={handleSubmit} className="studio-scroll flex-1 space-y-4 overflow-y-auto p-4">
          <div>
            <label
              htmlFor="commit-message"
              className="block text-xs font-medium text-slate-700 dark:text-slate-300"
            >
              Pesan commit
            </label>
            <textarea
              id="commit-message"
              rows={3}
              value={message}
              onChange={(e) => setMessage(e.target.value)}
              placeholder="Contoh: Perbarui konfigurasi dan rapikan kode komponen"
              className="mt-1.5 w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm text-slate-900 focus:border-blue-500 focus:outline-none dark:border-slate-700 dark:bg-slate-900 dark:text-slate-100"
            />
          </div>

          <div>
            <span className="block text-xs font-medium text-slate-700 dark:text-slate-300">
              Tujuan push
            </span>
            <div className="mt-1.5 grid grid-cols-2 gap-1 rounded-lg bg-slate-100 p-1 dark:bg-slate-900">
              <button
                type="button"
                onClick={() => setTargetMode('direct')}
                className={`rounded-md px-3 py-1.5 text-xs font-medium transition-colors whitespace-nowrap ${
                  targetMode === 'direct'
                    ? 'bg-white text-slate-900 shadow-sm dark:bg-slate-800 dark:text-white'
                    : 'text-slate-600 hover:text-slate-900 dark:text-slate-400 dark:hover:text-slate-100'
                }`}
              >
                Branch {branch}
              </button>
              <button
                type="button"
                onClick={() => setTargetMode('new-branch')}
                className={`rounded-md px-3 py-1.5 text-xs font-medium transition-colors whitespace-nowrap ${
                  targetMode === 'new-branch'
                    ? 'bg-white text-slate-900 shadow-sm dark:bg-slate-800 dark:text-white'
                    : 'text-slate-600 hover:text-slate-900 dark:text-slate-400 dark:hover:text-slate-100'
                }`}
              >
                Branch Baru
              </button>
            </div>
          </div>

          {targetMode === 'new-branch' && (
            <div className="space-y-3 rounded-lg border border-slate-200 bg-slate-50 p-3 dark:border-slate-800 dark:bg-slate-900/60">
              <div>
                <label
                  htmlFor="new-branch-name"
                  className="block text-xs font-medium text-slate-700 dark:text-slate-300"
                >
                  Nama branch baru
                </label>
                <input
                  id="new-branch-name"
                  type="text"
                  value={newBranch}
                  onChange={(e) => setNewBranch(e.target.value)}
                  placeholder="refactor/pembaruan-kode"
                  className="mt-1 h-9 w-full rounded-md border border-slate-300 bg-white px-3 font-mono text-xs text-slate-900 focus:border-blue-500 focus:outline-none dark:border-slate-700 dark:bg-slate-950 dark:text-slate-100"
                />
              </div>

              <label className="flex items-center gap-2 text-xs text-slate-700 dark:text-slate-300">
                <input
                  type="checkbox"
                  checked={openPr}
                  onChange={(e) => setOpenPr(e.target.checked)}
                  className="h-4 w-4 rounded border-slate-300 text-blue-600 focus:ring-blue-500"
                />
                <span>Buat Pull Request otomatis ke branch {branch}</span>
              </label>

              {openPr && (
                <div className="space-y-2 pt-1">
                  <input
                    type="text"
                    value={prTitle}
                    onChange={(e) => setPrTitle(e.target.value)}
                    placeholder="Judul Pull Request (opsional, ikut pesan commit)"
                    className="h-9 w-full rounded-md border border-slate-300 bg-white px-3 text-xs text-slate-900 focus:border-blue-500 focus:outline-none dark:border-slate-700 dark:bg-slate-950 dark:text-slate-100"
                  />
                  <textarea
                    rows={2}
                    value={prBody}
                    onChange={(e) => setPrBody(e.target.value)}
                    placeholder="Deskripsi Pull Request (opsional)"
                    className="w-full rounded-md border border-slate-300 bg-white px-3 py-2 text-xs text-slate-900 focus:border-blue-500 focus:outline-none dark:border-slate-700 dark:bg-slate-950 dark:text-slate-100"
                  />
                </div>
              )}
            </div>
          )}

          {error && (
            <div
              role="alert"
              className="flex items-start gap-2 rounded-lg border border-red-200 bg-red-50 px-3 py-2.5 text-xs text-red-800 dark:border-red-900/60 dark:bg-red-950/40 dark:text-red-200"
            >
              <AlertCircle className="mt-0.5 h-3.5 w-3.5 shrink-0" />
              <span>{error}</span>
            </div>
          )}

          <button
            type="submit"
            disabled={submitting}
            className="inline-flex min-h-[42px] w-full items-center justify-center rounded-lg bg-slate-900 px-4 py-2 text-sm font-medium text-white transition-colors hover:bg-slate-800 disabled:cursor-not-allowed disabled:opacity-60 dark:bg-slate-100 dark:text-slate-900 dark:hover:bg-white"
          >
            {submitting
              ? 'Mengirim commit ke GitHub...'
              : `Commit & Push ${changes.length} file ke ${repo.name}`}
          </button>
        </form>
      </div>

      {/* Right diff preview */}
      <div className="flex min-h-[320px] flex-col lg:col-span-7">
        {activeChange ? (
          <DiffViewer
            original={activeChange.action === 'create' ? '' : activeChange.originalContent}
            modified={activeChange.action === 'delete' ? '' : activeChange.content}
            label={`${activeChange.path} (${ACTION_META[activeChange.action].label})`}
          />
        ) : (
          <div className="flex flex-1 items-center justify-center p-10 text-sm text-slate-500">
            Pilih file untuk meninjau perubahan.
          </div>
        )}
      </div>
    </div>
  );
}
