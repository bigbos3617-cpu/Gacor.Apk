import { useState } from 'react';
import { X } from 'lucide-react';

interface ModalShellProps {
  title: string;
  onClose: () => void;
  children: React.ReactNode;
}

function ModalShell({ title, onClose, children }: ModalShellProps) {
  return (
    <div
      className="fixed inset-0 z-50 flex items-center justify-center bg-slate-950/40 p-4 backdrop-blur-[1px]"
      role="dialog"
      aria-modal="true"
      aria-label={title}
    >
      <div className="w-full max-w-md rounded-xl border border-slate-200 bg-white shadow-xl dark:border-slate-800 dark:bg-slate-900">
        <div className="flex items-center justify-between gap-4 border-b border-slate-200 px-5 py-3.5 dark:border-slate-800">
          <h3 className="text-sm font-semibold text-slate-900 dark:text-slate-100">
            {title}
          </h3>
          <button
            type="button"
            onClick={onClose}
            className="inline-flex h-7 w-7 items-center justify-center rounded text-slate-500 hover:bg-slate-100 hover:text-slate-900 dark:text-slate-400 dark:hover:bg-slate-800 dark:hover:text-white"
            aria-label="Tutup dialog"
          >
            <X className="h-4 w-4" />
          </button>
        </div>
        <div className="p-5">{children}</div>
      </div>
    </div>
  );
}

export function NewFileModal({
  onClose,
  onCreate,
}: {
  onClose: () => void;
  onCreate: (path: string, initialContent: string) => void;
}) {
  const [path, setPath] = useState('');
  const [error, setError] = useState<string | null>(null);

  const handleSubmit = (e: React.FormEvent) => {
    e.preventDefault();
    const cleaned = path.replace(/^\/+/, '').trim();
    if (!cleaned || cleaned.includes('..') || cleaned.includes('\\')) {
      setError('Masukkan path file yang valid, misalnya src/utils/helper.ts');
      return;
    }
    onCreate(cleaned, '');
    onClose();
  };

  return (
    <ModalShell title="Buat File Baru" onClose={onClose}>
      <form onSubmit={handleSubmit} className="space-y-4">
        <div>
          <label
            htmlFor="new-file-path"
            className="block text-xs font-medium text-slate-700 dark:text-slate-300"
          >
            Path file dalam repositori
          </label>
          <input
            id="new-file-path"
            type="text"
            autoFocus
            value={path}
            onChange={(e) => {
              setPath(e.target.value);
              setError(null);
            }}
            placeholder="src/components/Tombol.tsx"
            className="mt-1.5 h-10 w-full rounded-lg border border-slate-300 bg-white px-3 font-mono text-xs text-slate-900 focus:border-blue-500 focus:outline-none dark:border-slate-700 dark:bg-slate-950 dark:text-slate-100"
          />
          {error && <p className="mt-1.5 text-xs text-red-600 dark:text-red-400">{error}</p>}
        </div>

        <div className="flex justify-end gap-2">
          <button
            type="button"
            onClick={onClose}
            className="h-9 rounded-lg border border-slate-200 px-3.5 text-xs font-medium text-slate-700 hover:bg-slate-50 dark:border-slate-700 dark:text-slate-300 dark:hover:bg-slate-800"
          >
            Batal
          </button>
          <button
            type="submit"
            className="h-9 rounded-lg bg-slate-900 px-4 text-xs font-medium text-white hover:bg-slate-800 dark:bg-slate-100 dark:text-slate-900 dark:hover:bg-white"
          >
            Tambahkan File
          </button>
        </div>
      </form>
    </ModalShell>
  );
}

export function NewBranchModal({
  baseBranch,
  onClose,
  onCreate,
}: {
  baseBranch: string;
  onClose: () => void;
  onCreate: (newBranch: string) => Promise<void>;
}) {
  const [name, setName] = useState('');
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    const cleaned = name.trim();
    if (!cleaned) {
      setError('Nama branch baru wajib diisi.');
      return;
    }
    setSubmitting(true);
    setError(null);
    try {
      await onCreate(cleaned);
      onClose();
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Gagal membuat branch baru.');
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <ModalShell title="Buat Branch Baru" onClose={onClose}>
      <form onSubmit={handleSubmit} className="space-y-4">
        <p className="text-xs text-slate-600 dark:text-slate-400">
          Branch baru akan dibuat dari <span className="font-mono font-medium text-slate-900 dark:text-slate-100">{baseBranch}</span>.
        </p>
        <div>
          <label
            htmlFor="create-branch-input"
            className="block text-xs font-medium text-slate-700 dark:text-slate-300"
          >
            Nama branch
          </label>
          <input
            id="create-branch-input"
            type="text"
            autoFocus
            value={name}
            onChange={(e) => setName(e.target.value)}
            placeholder="feature/perubahan-baru"
            className="mt-1.5 h-10 w-full rounded-lg border border-slate-300 bg-white px-3 font-mono text-xs text-slate-900 focus:border-blue-500 focus:outline-none dark:border-slate-700 dark:bg-slate-950 dark:text-slate-100"
          />
          {error && <p className="mt-1.5 text-xs text-red-600 dark:text-red-400">{error}</p>}
        </div>

        <div className="flex justify-end gap-2">
          <button
            type="button"
            onClick={onClose}
            className="h-9 rounded-lg border border-slate-200 px-3.5 text-xs font-medium text-slate-700 hover:bg-slate-50 dark:border-slate-700 dark:text-slate-300 dark:hover:bg-slate-800"
          >
            Batal
          </button>
          <button
            type="submit"
            disabled={submitting}
            className="h-9 rounded-lg bg-slate-900 px-4 text-xs font-medium text-white hover:bg-slate-800 disabled:opacity-60 dark:bg-slate-100 dark:text-slate-900 dark:hover:bg-white"
          >
            {submitting ? 'Membuat...' : 'Buat Branch'}
          </button>
        </div>
      </form>
    </ModalShell>
  );
}

export function BulkReplaceModal({
  loadedFileCount,
  onClose,
  onReplace,
}: {
  loadedFileCount: number;
  onClose: () => void;
  onReplace: (findText: string, replaceText: string) => { filesChanged: number; totalMatches: number };
}) {
  const [findText, setFindText] = useState('');
  const [replaceText, setReplaceText] = useState('');
  const [resultMsg, setResultMsg] = useState<string | null>(null);

  const handleSubmit = (e: React.FormEvent) => {
    e.preventDefault();
    if (!findText) return;
    const res = onReplace(findText, replaceText);
    if (res.totalMatches === 0) {
      setResultMsg('Tidak ditemukan kecocokan pada file yang sudah dibuka.');
    } else {
      setResultMsg(
        `Berhasil mengganti ${res.totalMatches} kemunculan di ${res.filesChanged} file. Tinjau hasilnya di tab Perubahan & Push.`,
      );
    }
  };

  return (
    <ModalShell title="Ganti Teks Massal" onClose={onClose}>
      <form onSubmit={handleSubmit} className="space-y-4">
        <p className="text-xs leading-relaxed text-slate-600 dark:text-slate-400">
          Mengganti teks secara serentak pada <span className="font-mono font-medium tabular-nums">{loadedFileCount}</span> file
          yang sudah dimuat di editor dan langsung memasukkannya ke daftar perubahan tertunda.
        </p>

        <div>
          <label
            htmlFor="bulk-find"
            className="block text-xs font-medium text-slate-700 dark:text-slate-300"
          >
            Teks yang dicari
          </label>
          <input
            id="bulk-find"
            type="text"
            autoFocus
            value={findText}
            onChange={(e) => {
              setFindText(e.target.value);
              setResultMsg(null);
            }}
            placeholder="https://lama.example.com"
            className="mt-1.5 h-10 w-full rounded-lg border border-slate-300 bg-white px-3 font-mono text-xs text-slate-900 focus:border-blue-500 focus:outline-none dark:border-slate-700 dark:bg-slate-950 dark:text-slate-100"
          />
        </div>

        <div>
          <label
            htmlFor="bulk-replace"
            className="block text-xs font-medium text-slate-700 dark:text-slate-300"
          >
            Ganti dengan
          </label>
          <input
            id="bulk-replace"
            type="text"
            value={replaceText}
            onChange={(e) => {
              setReplaceText(e.target.value);
              setResultMsg(null);
            }}
            placeholder="https://baru.example.com"
            className="mt-1.5 h-10 w-full rounded-lg border border-slate-300 bg-white px-3 font-mono text-xs text-slate-900 focus:border-blue-500 focus:outline-none dark:border-slate-700 dark:bg-slate-950 dark:text-slate-100"
          />
        </div>

        {resultMsg && (
          <p className="rounded-lg border border-slate-200 bg-slate-50 px-3 py-2 text-xs text-slate-700 dark:border-slate-700 dark:bg-slate-950 dark:text-slate-300">
            {resultMsg}
          </p>
        )}

        <div className="flex justify-end gap-2">
          <button
            type="button"
            onClick={onClose}
            className="h-9 rounded-lg border border-slate-200 px-3.5 text-xs font-medium text-slate-700 hover:bg-slate-50 dark:border-slate-700 dark:text-slate-300 dark:hover:bg-slate-800"
          >
            Tutup
          </button>
          <button
            type="submit"
            disabled={!findText || loadedFileCount === 0}
            className="h-9 rounded-lg bg-slate-900 px-4 text-xs font-medium text-white hover:bg-slate-800 disabled:opacity-50 dark:bg-slate-100 dark:text-slate-900 dark:hover:bg-white"
          >
            Jalankan Penggantian
          </button>
        </div>
      </form>
    </ModalShell>
  );
}
