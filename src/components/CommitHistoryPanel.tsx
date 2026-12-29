import { ExternalLink, RefreshCw } from 'lucide-react';
import type { CommitSummary } from '../types';

interface CommitHistoryPanelProps {
  repoName: string;
  branch: string;
  commits: CommitSummary[];
  loading: boolean;
  onRefresh: () => void;
}

function formatDateTime(iso: string): string {
  if (!iso) return '—';
  try {
    return new Intl.DateTimeFormat('id-ID', {
      day: '2-digit',
      month: 'short',
      year: 'numeric',
      hour: '2-digit',
      minute: '2-digit',
    }).format(new Date(iso));
  } catch {
    return iso;
  }
}

export function CommitHistoryPanel({
  repoName,
  branch,
  commits,
  loading,
  onRefresh,
}: CommitHistoryPanelProps) {
  return (
    <div className="flex min-h-0 flex-1 flex-col bg-white dark:bg-slate-950">
      <div className="flex items-center justify-between gap-4 border-b border-slate-200 px-6 py-4 dark:border-slate-800">
        <div>
          <h2 className="text-base font-semibold text-slate-900 dark:text-slate-100">
            Riwayat Commit
          </h2>
          <p className="mt-0.5 text-xs text-slate-500 dark:text-slate-400">
            {repoName} <span aria-hidden="true">·</span> <span className="font-mono">{branch}</span>
          </p>
        </div>

        <button
          type="button"
          onClick={onRefresh}
          disabled={loading}
          className="inline-flex h-9 items-center gap-1.5 rounded-lg border border-slate-200 px-3 text-xs font-medium text-slate-700 transition-colors hover:bg-slate-50 disabled:opacity-50 dark:border-slate-800 dark:text-slate-300 dark:hover:bg-slate-900 whitespace-nowrap shrink-0"
        >
          <RefreshCw className={`h-3.5 w-3.5 ${loading ? 'animate-spin' : ''}`} />
          <span>Muat Ulang</span>
        </button>
      </div>

      <div className="studio-scroll min-h-0 flex-1 overflow-auto">
        {loading ? (
          <div className="space-y-3 p-6">
            {Array.from({ length: 8 }).map((_, i) => (
              <div
                key={i}
                className="h-10 animate-pulse rounded bg-slate-100 dark:bg-slate-900"
              />
            ))}
          </div>
        ) : commits.length === 0 ? (
          <div className="flex flex-col items-center justify-center p-12 text-center">
            <p className="text-sm font-medium text-slate-900 dark:text-slate-100">
              Belum ada commit di branch ini
            </p>
            <p className="mt-1 text-xs text-slate-500 dark:text-slate-400">
              Kirim perubahan pertama Anda dari tab Editor Kode atau Perubahan &amp; Push.
            </p>
          </div>
        ) : (
          <table className="w-full border-collapse text-left text-sm">
            <thead className="sticky top-0 z-10 border-b border-slate-200 bg-slate-50 text-xs font-medium text-slate-500 dark:border-slate-800 dark:bg-slate-900 dark:text-slate-400">
              <tr>
                <th className="px-6 py-2.5">SHA</th>
                <th className="px-4 py-2.5">Pesan Commit</th>
                <th className="px-4 py-2.5">Penulis</th>
                <th className="px-6 py-2.5 text-right">Waktu</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-slate-100 dark:divide-slate-900">
              {commits.map((commit) => {
                const titleLine = commit.message.split('\n')[0];
                return (
                  <tr
                    key={commit.sha}
                    className="transition-colors hover:bg-slate-50 dark:hover:bg-slate-900/40"
                  >
                    <td className="px-6 py-3 font-mono text-xs text-slate-600 tabular-nums dark:text-slate-400 whitespace-nowrap">
                      {commit.html_url ? (
                        <a
                          href={commit.html_url}
                          target="_blank"
                          rel="noopener noreferrer"
                          className="inline-flex items-center gap-1 hover:text-blue-700 hover:underline dark:hover:text-blue-400"
                        >
                          <span>{commit.sha.slice(0, 7)}</span>
                          <ExternalLink className="h-3 w-3" />
                        </a>
                      ) : (
                        commit.sha.slice(0, 7)
                      )}
                    </td>
                    <td className="max-w-lg truncate px-4 py-3 text-xs font-medium text-slate-900 dark:text-slate-100">
                      {titleLine}
                    </td>
                    <td className="px-4 py-3 text-xs text-slate-600 dark:text-slate-400 whitespace-nowrap">
                      {commit.authorName}
                    </td>
                    <td className="px-6 py-3 text-right text-xs text-slate-500 tabular-nums dark:text-slate-400 whitespace-nowrap">
                      {formatDateTime(commit.date)}
                    </td>
                  </tr>
                );
              })}
            </tbody>
          </table>
        )}
      </div>
    </div>
  );
}
