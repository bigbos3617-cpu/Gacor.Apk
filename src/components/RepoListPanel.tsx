import { useMemo, useState } from 'react';
import { ExternalLink, Lock, Search } from 'lucide-react';
import type { RepoSummary } from '../types';

interface RepoListPanelProps {
  repos: RepoSummary[];
  activeRepoId: number | null;
  loading: boolean;
  onSelectRepo: (repo: RepoSummary) => void;
}

function formatDate(iso: string): string {
  if (!iso) return '—';
  try {
    return new Intl.DateTimeFormat('id-ID', {
      day: '2-digit',
      month: 'short',
      year: 'numeric',
    }).format(new Date(iso));
  } catch {
    return iso;
  }
}

export function RepoListPanel({
  repos,
  activeRepoId,
  loading,
  onSelectRepo,
}: RepoListPanelProps) {
  const [query, setQuery] = useState('');
  const [visibility, setVisibility] = useState<'all' | 'public' | 'private'>('all');

  const filtered = useMemo(() => {
    const q = query.trim().toLowerCase();
    return repos.filter((r) => {
      if (visibility === 'public' && r.private) return false;
      if (visibility === 'private' && !r.private) return false;
      if (!q) return true;
      return (
        r.full_name.toLowerCase().includes(q) ||
        (r.description || '').toLowerCase().includes(q) ||
        (r.language || '').toLowerCase().includes(q)
      );
    });
  }, [repos, query, visibility]);

  return (
    <div className="flex min-h-0 flex-1 flex-col bg-white dark:bg-slate-950">
      <div className="flex flex-wrap items-center justify-between gap-3 border-b border-slate-200 px-6 py-4 dark:border-slate-800">
        <div>
          <h2 className="text-base font-semibold text-slate-900 dark:text-slate-100">
            Repositori GitHub
          </h2>
          <p className="mt-0.5 text-xs text-slate-500 dark:text-slate-400">
            <span className="tabular-nums">{repos.length}</span> repositori terhubung ke akun Anda
          </p>
        </div>

        <div className="flex flex-wrap items-center gap-3">
          <div className="flex items-center rounded-lg bg-slate-100 p-0.5 dark:bg-slate-900">
            {(
              [
                ['all', 'Semua'],
                ['public', 'Publik'],
                ['private', 'Privat'],
              ] as const
            ).map(([key, label]) => (
              <button
                key={key}
                type="button"
                onClick={() => setVisibility(key)}
                className={`rounded-md px-3 py-1 text-xs font-medium transition-colors whitespace-nowrap shrink-0 ${
                  visibility === key
                    ? 'bg-white text-slate-900 shadow-sm dark:bg-slate-800 dark:text-white'
                    : 'text-slate-600 hover:text-slate-900 dark:text-slate-400 dark:hover:text-slate-100'
                }`}
              >
                {label}
              </button>
            ))}
          </div>

          <div className="relative">
            <Search className="pointer-events-none absolute top-1/2 left-2.5 h-3.5 w-3.5 -translate-y-1/2 text-slate-400" />
            <input
              type="text"
              value={query}
              onChange={(e) => setQuery(e.target.value)}
              placeholder="Cari repositori..."
              className="h-9 w-56 rounded-lg border border-slate-300 bg-white pl-8 pr-3 text-xs text-slate-900 focus:border-blue-500 focus:outline-none dark:border-slate-700 dark:bg-slate-900 dark:text-slate-100"
            />
          </div>
        </div>
      </div>

      <div className="studio-scroll min-h-0 flex-1 overflow-auto">
        {loading ? (
          <div className="space-y-3 p-6">
            {Array.from({ length: 6 }).map((_, i) => (
              <div
                key={i}
                className="h-11 animate-pulse rounded bg-slate-100 dark:bg-slate-900"
              />
            ))}
          </div>
        ) : filtered.length === 0 ? (
          <div className="flex flex-col items-center justify-center p-12 text-center">
            <p className="text-sm font-medium text-slate-900 dark:text-slate-100">
              Tidak ada repositori yang ditemukan
            </p>
            <p className="mt-1 text-xs text-slate-500 dark:text-slate-400">
              Ubah kata kunci pencarian atau pastikan repositori tersedia di akun GitHub Anda.
            </p>
          </div>
        ) : (
          <table className="w-full border-collapse text-left text-sm">
            <thead className="sticky top-0 z-10 border-b border-slate-200 bg-slate-50 text-xs font-medium text-slate-500 dark:border-slate-800 dark:bg-slate-900 dark:text-slate-400">
              <tr>
                <th className="px-6 py-2.5">Repositori</th>
                <th className="px-4 py-2.5">Akses</th>
                <th className="px-4 py-2.5">Bahasa</th>
                <th className="px-4 py-2.5">Branch</th>
                <th className="px-4 py-2.5 text-right">Diperbarui</th>
                <th className="px-6 py-2.5 text-right">Aksi</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-slate-100 dark:divide-slate-900">
              {filtered.map((repo) => {
                const isActive = repo.id === activeRepoId;
                return (
                  <tr
                    key={repo.id}
                    className={`transition-colors ${
                      isActive
                        ? 'bg-slate-50 dark:bg-slate-900/70'
                        : 'hover:bg-slate-50 dark:hover:bg-slate-900/40'
                    }`}
                  >
                    <td className="px-6 py-3">
                      <button
                        type="button"
                        onClick={() => onSelectRepo(repo)}
                        className="text-left font-medium text-slate-900 hover:underline dark:text-slate-100"
                      >
                        {repo.full_name}
                      </button>
                      {repo.description && (
                        <p className="mt-0.5 max-w-md truncate text-xs text-slate-500 dark:text-slate-400">
                          {repo.description}
                        </p>
                      )}
                    </td>
                    <td className="px-4 py-3 text-xs text-slate-600 dark:text-slate-400 whitespace-nowrap">
                      {repo.private ? (
                        <span className="inline-flex items-center gap-1">
                          <Lock className="h-3 w-3" />
                          <span>Privat</span>
                        </span>
                      ) : (
                        'Publik'
                      )}
                    </td>
                    <td className="px-4 py-3 text-xs text-slate-600 dark:text-slate-400 whitespace-nowrap">
                      {repo.language || '—'}
                    </td>
                    <td className="px-4 py-3 font-mono text-xs text-slate-600 dark:text-slate-400 whitespace-nowrap">
                      {repo.default_branch}
                    </td>
                    <td className="px-4 py-3 text-right text-xs text-slate-600 tabular-nums dark:text-slate-400 whitespace-nowrap">
                      {formatDate(repo.pushed_at || repo.updated_at)}
                    </td>
                    <td className="px-6 py-3 text-right whitespace-nowrap">
                      <div className="inline-flex items-center gap-3">
                        <button
                          type="button"
                          onClick={() => onSelectRepo(repo)}
                          className="text-xs font-medium text-blue-700 hover:underline dark:text-blue-400"
                        >
                          {isActive ? 'Sedang Dibuka' : 'Buka'}
                        </button>
                        {repo.html_url && (
                          <a
                            href={repo.html_url}
                            target="_blank"
                            rel="noopener noreferrer"
                            className="inline-flex text-slate-400 hover:text-slate-900 dark:hover:text-white"
                            aria-label={`Buka ${repo.full_name} di GitHub`}
                          >
                            <ExternalLink className="h-3.5 w-3.5" />
                          </a>
                        )}
                      </div>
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
