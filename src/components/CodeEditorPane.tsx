import { useMemo, useRef, useState } from 'react';
import { ExternalLink, RotateCcw, Search, Trash2, X } from 'lucide-react';
import type { StagedChange } from '../types';
import { DiffViewer } from './DiffViewer';

interface CodeEditorPaneProps {
  filePath: string | null;
  branch: string;
  originalContent: string;
  currentContent: string;
  isBinary: boolean;
  htmlUrl: string;
  stagedChange?: StagedChange;
  loading: boolean;
  error: string | null;
  onChangeContent: (newContent: string) => void;
  onDiscardChange: (path: string) => void;
  onDeleteFile: (path: string) => void;
  onRestoreDeleted: (path: string) => void;
}

export function CodeEditorPane({
  filePath,
  branch,
  originalContent,
  currentContent,
  isBinary,
  htmlUrl,
  stagedChange,
  loading,
  error,
  onChangeContent,
  onDiscardChange,
  onDeleteFile,
  onRestoreDeleted,
}: CodeEditorPaneProps) {
  const [mode, setMode] = useState<'edit' | 'diff'>('edit');
  const [showFind, setShowFind] = useState(false);
  const [findQuery, setFindQuery] = useState('');
  const [replaceQuery, setReplaceQuery] = useState('');
  const [findNotice, setFindNotice] = useState<string | null>(null);
  const textareaRef = useRef<HTMLTextAreaElement | null>(null);
  const gutterRef = useRef<HTMLDivElement | null>(null);

  const lineCount = useMemo(() => {
    if (!currentContent) return 1;
    return currentContent.split('\n').length;
  }, [currentContent]);

  const matchCount = useMemo(() => {
    if (!findQuery) return 0;
    let count = 0;
    let idx = 0;
    while ((idx = currentContent.indexOf(findQuery, idx)) !== -1) {
      count++;
      idx += findQuery.length;
    }
    return count;
  }, [currentContent, findQuery]);

  const handleScroll = () => {
    if (textareaRef.current && gutterRef.current) {
      gutterRef.current.scrollTop = textareaRef.current.scrollTop;
    }
  };

  const handleKeyDown = (e: React.KeyboardEvent<HTMLTextAreaElement>) => {
    if (e.key === 'Tab') {
      e.preventDefault();
      const target = e.currentTarget;
      const start = target.selectionStart;
      const end = target.selectionEnd;
      const next = `${currentContent.slice(0, start)}  ${currentContent.slice(end)}`;
      onChangeContent(next);
      window.requestAnimationFrame(() => {
        target.selectionStart = target.selectionEnd = start + 2;
      });
    } else if ((e.metaKey || e.ctrlKey) && e.key.toLowerCase() === 'f') {
      e.preventDefault();
      setShowFind(true);
    }
  };

  const handleReplaceAll = () => {
    if (!findQuery) return;
    const parts = currentContent.split(findQuery);
    const replaced = parts.length - 1;
    if (replaced === 0) {
      setFindNotice('Teks tidak ditemukan.');
      return;
    }
    onChangeContent(parts.join(replaceQuery));
    setFindNotice(`${replaced} kemunculan diganti.`);
  };

  if (!filePath) {
    return (
      <div className="flex flex-1 flex-col items-center justify-center px-6 py-16 text-center">
        <p className="text-base font-medium text-slate-900 dark:text-slate-100">
          Pilih file untuk mulai mengedit
        </p>
        <p className="mt-1.5 max-w-md text-sm text-slate-500 dark:text-slate-400">
          Klik file di panel kiri untuk melihat dan mengubah isinya, atau gunakan tombol File
          Baru dan Ganti Massal untuk mengelola perubahan kode proyek.
        </p>
      </div>
    );
  }

  if (loading) {
    return (
      <div className="flex flex-1 flex-col p-6">
        <div className="mb-4 h-6 w-64 animate-pulse rounded bg-slate-200 dark:bg-slate-800" />
        <div className="space-y-2.5">
          {Array.from({ length: 12 }).map((_, i) => (
            <div
              key={i}
              className="h-4 animate-pulse rounded bg-slate-100 dark:bg-slate-900"
              style={{ width: `${55 + ((i * 19) % 40)}%` }}
            />
          ))}
        </div>
      </div>
    );
  }

  if (error) {
    return (
      <div className="flex flex-1 items-center justify-center p-8">
        <div className="max-w-md rounded-lg border border-red-200 bg-red-50 px-4 py-3 text-sm text-red-800 dark:border-red-900/60 dark:bg-red-950/40 dark:text-red-200">
          {error}
        </div>
      </div>
    );
  }

  const isDeleted = stagedChange?.action === 'delete';
  const isNew = stagedChange?.action === 'create';
  const isModified = stagedChange?.action === 'update';

  const statusText = isDeleted
    ? 'Ditandai hapus'
    : isNew
      ? 'File baru (belum di-push)'
      : isModified
        ? 'Diubah (belum di-push)'
        : 'Tersinkron dengan GitHub';

  return (
    <div className="flex min-h-0 flex-1 flex-col bg-white dark:bg-slate-950">
      {/* File toolbar */}
      <div className="flex flex-wrap items-center justify-between gap-3 border-b border-slate-200 px-4 py-2.5 dark:border-slate-800">
        <div className="flex min-w-0 items-center gap-2">
          <span className="truncate font-mono text-xs font-medium text-slate-900 dark:text-slate-100">
            {filePath}
          </span>
          <span aria-hidden="true" className="text-slate-300 dark:text-slate-700">
            ·
          </span>
          <span className="whitespace-nowrap shrink-0 text-xs text-slate-500 dark:text-slate-400">
            {branch}
          </span>
          <span aria-hidden="true" className="text-slate-300 dark:text-slate-700">
            ·
          </span>
          <span
            className={`whitespace-nowrap shrink-0 text-xs font-medium ${
              isDeleted
                ? 'text-red-700 dark:text-red-400'
                : isNew
                  ? 'text-emerald-700 dark:text-emerald-400'
                  : isModified
                    ? 'text-amber-700 dark:text-amber-400'
                    : 'text-slate-500 dark:text-slate-400'
            }`}
          >
            {statusText}
          </span>
        </div>

        <div className="flex items-center gap-2 shrink-0">
          {!isBinary && !isDeleted && (
            <div className="flex items-center rounded-lg bg-slate-100 p-0.5 dark:bg-slate-900">
              <button
                type="button"
                onClick={() => setMode('edit')}
                className={`rounded-md px-2.5 py-1 text-xs font-medium transition-colors whitespace-nowrap shrink-0 ${
                  mode === 'edit'
                    ? 'bg-white text-slate-900 shadow-sm dark:bg-slate-800 dark:text-white'
                    : 'text-slate-600 hover:text-slate-900 dark:text-slate-400 dark:hover:text-slate-100'
                }`}
              >
                Editor
              </button>
              <button
                type="button"
                onClick={() => setMode('diff')}
                className={`rounded-md px-2.5 py-1 text-xs font-medium transition-colors whitespace-nowrap shrink-0 ${
                  mode === 'diff'
                    ? 'bg-white text-slate-900 shadow-sm dark:bg-slate-800 dark:text-white'
                    : 'text-slate-600 hover:text-slate-900 dark:text-slate-400 dark:hover:text-slate-100'
                }`}
              >
                Diff
              </button>
            </div>
          )}

          {!isBinary && !isDeleted && (
            <button
              type="button"
              onClick={() => {
                setShowFind((v) => !v);
                setFindNotice(null);
              }}
              className="inline-flex h-8 items-center gap-1.5 rounded-md border border-slate-200 px-2.5 text-xs font-medium text-slate-700 transition-colors hover:bg-slate-50 dark:border-slate-800 dark:text-slate-300 dark:hover:bg-slate-900 whitespace-nowrap shrink-0"
              title="Cari dan ganti di file ini"
            >
              <Search className="h-3.5 w-3.5" />
              <span>Cari</span>
            </button>
          )}

          {stagedChange && !isDeleted && (
            <button
              type="button"
              onClick={() => onDiscardChange(filePath)}
              className="inline-flex h-8 items-center gap-1.5 rounded-md border border-slate-200 px-2.5 text-xs font-medium text-slate-700 transition-colors hover:bg-slate-50 dark:border-slate-800 dark:text-slate-300 dark:hover:bg-slate-900 whitespace-nowrap shrink-0"
            >
              <RotateCcw className="h-3.5 w-3.5" />
              <span>Batalkan</span>
            </button>
          )}

          {isDeleted ? (
            <button
              type="button"
              onClick={() => onRestoreDeleted(filePath)}
              className="inline-flex h-8 items-center gap-1.5 rounded-md border border-slate-200 px-2.5 text-xs font-medium text-slate-700 transition-colors hover:bg-slate-50 dark:border-slate-800 dark:text-slate-300 dark:hover:bg-slate-900 whitespace-nowrap shrink-0"
            >
              <RotateCcw className="h-3.5 w-3.5" />
              <span>Pulihkan File</span>
            </button>
          ) : (
            <button
              type="button"
              onClick={() => onDeleteFile(filePath)}
              className="inline-flex h-8 items-center gap-1.5 rounded-md border border-red-200 px-2.5 text-xs font-medium text-red-700 transition-colors hover:bg-red-50 dark:border-red-900/60 dark:text-red-400 dark:hover:bg-red-950/40 whitespace-nowrap shrink-0"
            >
              <Trash2 className="h-3.5 w-3.5" />
              <span>Hapus</span>
            </button>
          )}

          {htmlUrl && (
            <a
              href={htmlUrl}
              target="_blank"
              rel="noopener noreferrer"
              className="inline-flex h-8 w-8 items-center justify-center rounded-md border border-slate-200 text-slate-600 transition-colors hover:bg-slate-50 hover:text-slate-900 dark:border-slate-800 dark:text-slate-400 dark:hover:bg-slate-900 dark:hover:text-white shrink-0"
              title="Buka file di GitHub"
              aria-label="Buka file di GitHub"
            >
              <ExternalLink className="h-3.5 w-3.5" />
            </a>
          )}
        </div>
      </div>

      {/* Find & Replace bar */}
      {showFind && !isBinary && !isDeleted && (
        <div className="flex flex-wrap items-center gap-2 border-b border-slate-200 bg-slate-50 px-4 py-2 dark:border-slate-800 dark:bg-slate-900/70">
          <input
            type="text"
            value={findQuery}
            onChange={(e) => {
              setFindQuery(e.target.value);
              setFindNotice(null);
            }}
            placeholder="Cari teks..."
            className="h-8 w-44 rounded-md border border-slate-300 bg-white px-2.5 font-mono text-xs text-slate-900 focus:border-blue-500 focus:outline-none dark:border-slate-700 dark:bg-slate-950 dark:text-slate-100"
          />
          <input
            type="text"
            value={replaceQuery}
            onChange={(e) => {
              setReplaceQuery(e.target.value);
              setFindNotice(null);
            }}
            placeholder="Ganti dengan..."
            className="h-8 w-44 rounded-md border border-slate-300 bg-white px-2.5 font-mono text-xs text-slate-900 focus:border-blue-500 focus:outline-none dark:border-slate-700 dark:bg-slate-950 dark:text-slate-100"
          />
          <button
            type="button"
            onClick={handleReplaceAll}
            disabled={!findQuery}
            className="h-8 rounded-md bg-slate-900 px-3 text-xs font-medium text-white transition-colors hover:bg-slate-800 disabled:opacity-50 dark:bg-slate-100 dark:text-slate-900 dark:hover:bg-white whitespace-nowrap shrink-0"
          >
            Ganti Semua
          </button>
          <span className="text-xs text-slate-500 tabular-nums dark:text-slate-400">
            {findNotice || (findQuery ? `${matchCount} ditemukan` : '')}
          </span>
          <button
            type="button"
            onClick={() => setShowFind(false)}
            className="ml-auto inline-flex h-7 w-7 items-center justify-center rounded text-slate-500 hover:bg-slate-200 hover:text-slate-900 dark:text-slate-400 dark:hover:bg-slate-800 dark:hover:text-white"
            aria-label="Tutup pencarian"
          >
            <X className="h-3.5 w-3.5" />
          </button>
        </div>
      )}

      {/* Body */}
      {isBinary ? (
        <div className="flex flex-1 flex-col items-center justify-center p-10 text-center">
          <p className="text-sm font-medium text-slate-900 dark:text-slate-100">
            File biner tidak dapat diedit sebagai teks
          </p>
          <p className="mt-1 text-xs text-slate-500 dark:text-slate-400">
            Anda tetap dapat menghapus file ini atau membukanya langsung di GitHub.
          </p>
        </div>
      ) : isDeleted ? (
        <DiffViewer
          original={originalContent}
          modified=""
          label={`${filePath} (akan dihapus)`}
        />
      ) : mode === 'diff' ? (
        <DiffViewer original={originalContent} modified={currentContent} label={filePath} />
      ) : (
        <div className="relative flex min-h-0 flex-1 overflow-hidden">
          <div
            ref={gutterRef}
            aria-hidden="true"
            className="w-14 shrink-0 select-none overflow-hidden border-r border-slate-200 bg-slate-50 py-3 pr-3 text-right font-mono text-[13px] leading-6 text-slate-400 tabular-nums dark:border-slate-800 dark:bg-slate-900/50 dark:text-slate-600"
          >
            {Array.from({ length: lineCount }).map((_, idx) => (
              <div key={idx}>{idx + 1}</div>
            ))}
          </div>
          <textarea
            ref={textareaRef}
            value={currentContent}
            onChange={(e) => onChangeContent(e.target.value)}
            onScroll={handleScroll}
            onKeyDown={handleKeyDown}
            spellCheck={false}
            wrap="off"
            aria-label={`Editor kode untuk ${filePath}`}
            className="studio-scroll min-h-0 flex-1 resize-none overflow-auto bg-white px-4 py-3 font-mono text-[13px] leading-6 text-slate-900 focus:outline-none dark:bg-slate-950 dark:text-slate-100"
          />
        </div>
      )}
    </div>
  );
}
