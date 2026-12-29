import { useCallback, useEffect, useMemo, useState } from 'react';
import {
  FilePlus2,
  GitBranch,
  LogOut,
  Menu,
  Moon,
  RefreshCw,
  Replace,
  Search,
  Sun,
  X,
} from 'lucide-react';
import {
  commitBatchApi,
  createBranchApi,
  createPullRequestApi,
  fetchAuthStatus,
  fetchBranches,
  fetchCommits,
  fetchRepoFile,
  fetchRepoTree,
  fetchRepos,
  logoutGitHub,
} from './lib/api';
import type {
  AuthStatus,
  BranchSummary,
  CommitSummary,
  FileContent,
  RepoSummary,
  StagedChange,
  TreeNode,
  WorkspaceTab,
} from './types';
import { ConnectScreen } from './components/ConnectScreen';
import { FileTree } from './components/FileTree';
import { CodeEditorPane } from './components/CodeEditorPane';
import { ChangesPanel } from './components/ChangesPanel';
import { RepoListPanel } from './components/RepoListPanel';
import { CommitHistoryPanel } from './components/CommitHistoryPanel';
import { BulkReplaceModal, NewBranchModal, NewFileModal } from './components/Modals';

export default function App() {
  const [darkMode, setDarkMode] = useState<boolean>(() => {
    if (typeof window === 'undefined') return false;
    return window.localStorage.getItem('kendalirepo_theme') === 'dark';
  });

  const [auth, setAuth] = useState<AuthStatus | null>(null);
  const [authLoading, setAuthLoading] = useState(true);
  const [activeTab, setActiveTab] = useState<WorkspaceTab>('editor');

  const [repos, setRepos] = useState<RepoSummary[]>([]);
  const [reposLoading, setReposLoading] = useState(false);
  const [activeRepo, setActiveRepo] = useState<RepoSummary | null>(null);

  const [branches, setBranches] = useState<BranchSummary[]>([]);
  const [activeBranch, setActiveBranch] = useState<string>('');
  const [tree, setTree] = useState<TreeNode[]>([]);
  const [treeTruncated, setTreeTruncated] = useState(false);
  const [treeLoading, setTreeLoading] = useState(false);
  const [treeSearch, setTreeSearch] = useState('');

  const [fileCache, setFileCache] = useState<Record<string, FileContent>>({});
  const [activeFilePath, setActiveFilePath] = useState<string | null>(null);
  const [fileLoading, setFileLoading] = useState(false);
  const [fileError, setFileError] = useState<string | null>(null);

  const [stagedChanges, setStagedChanges] = useState<Record<string, StagedChange>>({});

  const [commits, setCommits] = useState<CommitSummary[]>([]);
  const [commitsLoading, setCommitsLoading] = useState(false);

  const [globalError, setGlobalError] = useState<string | null>(null);
  const [sidebarOpen, setSidebarOpen] = useState(false);

  const [showNewFileModal, setShowNewFileModal] = useState(false);
  const [showNewBranchModal, setShowNewBranchModal] = useState(false);
  const [showBulkReplaceModal, setShowBulkReplaceModal] = useState(false);

  const [pendingSwitch, setPendingSwitch] = useState<
    | { type: 'repo'; repo: RepoSummary }
    | { type: 'branch'; branch: string }
    | null
  >(null);

  useEffect(() => {
    const root = document.documentElement;
    if (darkMode) root.classList.add('dark');
    else root.classList.remove('dark');
    window.localStorage.setItem('kendalirepo_theme', darkMode ? 'dark' : 'light');
  }, [darkMode]);

  const stagedList = useMemo(() => Object.values(stagedChanges), [stagedChanges]);
  const textLoadedCount = useMemo(
    () => Object.values(fileCache).filter((f) => !f.isBinary).length,
    [fileCache],
  );

  const loadRepoTreeAndCommits = useCallback(
    async (repo: RepoSummary, branch: string) => {
      setTreeLoading(true);
      setCommitsLoading(true);
      setGlobalError(null);
      try {
        const [treeRes, commitsRes] = await Promise.all([
          fetchRepoTree(repo.owner.login, repo.name, branch),
          fetchCommits(repo.owner.login, repo.name, branch),
        ]);
        setTree(treeRes.tree);
        setTreeTruncated(treeRes.truncated);
        setCommits(commitsRes.commits);
      } catch (err) {
        setGlobalError(
          err instanceof Error
            ? err.message
            : 'Gagal memuat struktur file dari GitHub.',
        );
      } finally {
        setTreeLoading(false);
        setCommitsLoading(false);
      }
    },
    [],
  );

  const applyRepoSelection = useCallback(
    async (repo: RepoSummary) => {
      setActiveRepo(repo);
      setFileCache({});
      setStagedChanges({});
      setActiveFilePath(null);
      setFileError(null);
      setTree([]);
      setCommits([]);
      setTreeSearch('');
      setActiveTab('editor');

      const defaultBranch = repo.default_branch || 'main';
      setActiveBranch(defaultBranch);
      setBranches([]);

      try {
        const branchRes = await fetchBranches(repo.owner.login, repo.name);
        setBranches(branchRes.branches);
        const chosen =
          branchRes.branches.find((b) => b.name === defaultBranch)?.name ||
          branchRes.branches[0]?.name ||
          defaultBranch;
        setActiveBranch(chosen);
        await loadRepoTreeAndCommits(repo, chosen);
      } catch (err) {
        setGlobalError(
          err instanceof Error ? err.message : 'Gagal memuat informasi branch repositori.',
        );
      }
    },
    [loadRepoTreeAndCommits],
  );

  const applyBranchSelection = useCallback(
    async (repo: RepoSummary, branch: string) => {
      setActiveBranch(branch);
      setFileCache({});
      setStagedChanges({});
      setActiveFilePath(null);
      setFileError(null);
      await loadRepoTreeAndCommits(repo, branch);
    },
    [loadRepoTreeAndCommits],
  );

  const loadRepos = useCallback(async () => {
    setReposLoading(true);
    setGlobalError(null);
    try {
      const { repos: list } = await fetchRepos();
      setRepos(list);
      if (list.length > 0) {
        await applyRepoSelection(list[0]);
      } else {
        setActiveRepo(null);
        setActiveTab('repos');
      }
    } catch (err) {
      setGlobalError(
        err instanceof Error ? err.message : 'Gagal memuat daftar repositori GitHub.',
      );
    } finally {
      setReposLoading(false);
    }
  }, [applyRepoSelection]);

  const checkAuth = useCallback(async () => {
    setAuthLoading(true);
    try {
      const status = await fetchAuthStatus();
      setAuth(status);
      if (status.connected) {
        await loadRepos();
      }
    } catch {
      setAuth({ connected: false, configured: false, user: null });
    } finally {
      setAuthLoading(false);
    }
  }, [loadRepos]);

  useEffect(() => {
    checkAuth();
  }, [checkAuth]);

  const handleLogout = async () => {
    try {
      await logoutGitHub();
    } finally {
      setAuth({ connected: false, configured: auth?.configured ?? false, user: null });
      setRepos([]);
      setActiveRepo(null);
      setBranches([]);
      setActiveBranch('');
      setTree([]);
      setFileCache({});
      setStagedChanges({});
      setActiveFilePath(null);
      setCommits([]);
      setGlobalError(null);
    }
  };

  const requestSelectRepo = (repo: RepoSummary) => {
    if (activeRepo?.id === repo.id) {
      setActiveTab('editor');
      return;
    }
    if (stagedList.length > 0) {
      setPendingSwitch({ type: 'repo', repo });
      return;
    }
    applyRepoSelection(repo);
  };

  const requestSelectBranch = (branch: string) => {
    if (!activeRepo || branch === activeBranch) return;
    if (stagedList.length > 0) {
      setPendingSwitch({ type: 'branch', branch });
      return;
    }
    applyBranchSelection(activeRepo, branch);
  };

  const confirmPendingSwitch = async () => {
    const target = pendingSwitch;
    setPendingSwitch(null);
    if (!target) return;
    if (target.type === 'repo') {
      await applyRepoSelection(target.repo);
    } else if (activeRepo) {
      await applyBranchSelection(activeRepo, target.branch);
    }
  };

  const handleSelectFile = async (filePath: string) => {
    if (!activeRepo) return;
    setActiveFilePath(filePath);
    setActiveTab('editor');
    setSidebarOpen(false);
    setFileError(null);

    if (stagedChanges[filePath]?.action === 'create') {
      return;
    }
    if (fileCache[filePath]) {
      return;
    }

    setFileLoading(true);
    try {
      const file = await fetchRepoFile(
        activeRepo.owner.login,
        activeRepo.name,
        filePath,
        activeBranch,
      );
      setFileCache((prev) => ({ ...prev, [filePath]: file }));
    } catch (err) {
      setFileError(
        err instanceof Error ? err.message : 'Gagal membaca isi file dari GitHub.',
      );
    } finally {
      setFileLoading(false);
    }
  };

  const handleChangeContent = (newContent: string) => {
    if (!activeFilePath) return;
    const existing = stagedChanges[activeFilePath];
    if (existing?.action === 'create') {
      setStagedChanges((prev) => ({
        ...prev,
        [activeFilePath]: { ...existing, content: newContent },
      }));
      return;
    }

    const original = fileCache[activeFilePath]?.content ?? '';
    if (newContent === original) {
      setStagedChanges((prev) => {
        const next = { ...prev };
        delete next[activeFilePath];
        return next;
      });
    } else {
      setStagedChanges((prev) => ({
        ...prev,
        [activeFilePath]: {
          path: activeFilePath,
          action: 'update',
          originalContent: original,
          content: newContent,
        },
      }));
    }
  };

  const handleDiscardChange = (path: string) => {
    setStagedChanges((prev) => {
      const next = { ...prev };
      const target = next[path];
      delete next[path];
      if (target?.action === 'create' && activeFilePath === path) {
        setActiveFilePath(null);
      }
      return next;
    });
  };

  const handleDiscardAll = () => {
    setStagedChanges((prev) => {
      if (activeFilePath && prev[activeFilePath]?.action === 'create') {
        setActiveFilePath(null);
      }
      return {};
    });
  };

  const handleDeleteFile = (path: string) => {
    const existing = stagedChanges[path];
    if (existing?.action === 'create') {
      handleDiscardChange(path);
      return;
    }
    const original = fileCache[path]?.content ?? '';
    setStagedChanges((prev) => ({
      ...prev,
      [path]: {
        path,
        action: 'delete',
        originalContent: original,
        content: '',
      },
    }));
  };

  const handleRestoreDeleted = (path: string) => {
    handleDiscardChange(path);
  };

  const handleCreateNewFile = (path: string, initialContent: string) => {
    const existsInTree = tree.some((n) => n.type === 'blob' && n.path === path);
    if (existsInTree) {
      handleSelectFile(path);
      return;
    }
    setStagedChanges((prev) => ({
      ...prev,
      [path]: {
        path,
        action: 'create',
        originalContent: '',
        content: initialContent,
      },
    }));
    setActiveFilePath(path);
    setActiveTab('editor');
    setSidebarOpen(false);
  };

  const handleCreateNewBranch = async (newBranchName: string) => {
    if (!activeRepo) return;
    const created = await createBranchApi(
      activeRepo.owner.login,
      activeRepo.name,
      newBranchName,
      activeBranch,
    );
    const branchRes = await fetchBranches(activeRepo.owner.login, activeRepo.name);
    setBranches(branchRes.branches);
    await applyBranchSelection(activeRepo, created.name);
  };

  const handleBulkReplace = (
    findText: string,
    replaceText: string,
  ): { filesChanged: number; totalMatches: number } => {
    let filesChanged = 0;
    let totalMatches = 0;
    const updates: Record<string, StagedChange> = {};

    for (const [path, file] of Object.entries(fileCache)) {
      if (file.isBinary) continue;
      const existing = stagedChanges[path];
      if (existing?.action === 'delete') continue;
      const current = existing ? existing.content : file.content;
      const parts = current.split(findText);
      const count = parts.length - 1;
      if (count > 0) {
        filesChanged++;
        totalMatches += count;
        const nextContent = parts.join(replaceText);
        updates[path] = {
          path,
          action: existing?.action === 'create' ? 'create' : 'update',
          originalContent: file.content,
          content: nextContent,
        };
      }
    }

    // Also include newly created staged files
    for (const [path, change] of Object.entries(stagedChanges)) {
      if (change.action !== 'create' || updates[path]) continue;
      const parts = change.content.split(findText);
      const count = parts.length - 1;
      if (count > 0) {
        filesChanged++;
        totalMatches += count;
        updates[path] = {
          ...change,
          content: parts.join(replaceText),
        };
      }
    }

    if (filesChanged > 0) {
      setStagedChanges((prev) => ({ ...prev, ...updates }));
    }
    return { filesChanged, totalMatches };
  };

  const handleCommitAndPush = async (payload: {
    message: string;
    newBranch?: string;
    openPr: boolean;
    prTitle?: string;
    prBody?: string;
  }) => {
    if (!activeRepo) {
      throw new Error('Tidak ada repositori yang aktif.');
    }

    const commitRes = await commitBatchApi(activeRepo.owner.login, activeRepo.name, {
      branch: activeBranch,
      newBranch: payload.newBranch,
      message: payload.message,
      changes: stagedList.map((c) => ({
        path: c.path,
        action: c.action,
        content: c.content,
      })),
    });

    let prUrl: string | undefined;
    let prNumber: number | undefined;
    if (payload.newBranch && payload.openPr && commitRes.branch !== activeBranch) {
      const pr = await createPullRequestApi(activeRepo.owner.login, activeRepo.name, {
        title: payload.prTitle || payload.message,
        body: payload.prBody || '',
        head: commitRes.branch,
        base: activeBranch,
      });
      prUrl = pr.html_url;
      prNumber = pr.number;
    }

    // Refresh branches, tree, commits, and clear staged changes
    const branchRes = await fetchBranches(activeRepo.owner.login, activeRepo.name);
    setBranches(branchRes.branches);
    const nextBranch = payload.newBranch ? commitRes.branch : activeBranch;
    setActiveBranch(nextBranch);
    setFileCache({});
    setStagedChanges({});
    setActiveFilePath(null);
    await loadRepoTreeAndCommits(activeRepo, nextBranch);

    return {
      commitUrl: commitRes.html_url,
      branch: commitRes.branch,
      prUrl,
      prNumber,
    };
  };

  const activeFileOriginal = activeFilePath
    ? stagedChanges[activeFilePath]?.action === 'create'
      ? ''
      : fileCache[activeFilePath]?.content ?? ''
    : '';
  const activeFileCurrent = activeFilePath
    ? stagedChanges[activeFilePath]?.content ?? fileCache[activeFilePath]?.content ?? ''
    : '';
  const activeFileMeta = activeFilePath ? fileCache[activeFilePath] : undefined;

  return (
    <div className="flex min-h-screen flex-col bg-slate-50 text-slate-900 dark:bg-slate-950 dark:text-slate-100">
      {/* Top Bar — clean 3-zone contract */}
      <header className="sticky top-0 z-30 flex h-14 items-center justify-between gap-8 border-b border-slate-200 bg-white px-4 lg:px-6 dark:border-slate-800 dark:bg-slate-950">
        <div className="flex items-center gap-3 shrink-0">
          {auth?.connected && activeRepo && (
            <button
              type="button"
              onClick={() => setSidebarOpen((v) => !v)}
              className="inline-flex h-8 w-8 items-center justify-center rounded-md text-slate-600 hover:bg-slate-100 lg:hidden dark:text-slate-300 dark:hover:bg-slate-800"
              aria-label="Tampilkan daftar file"
            >
              {sidebarOpen ? <X className="h-4 w-4" /> : <Menu className="h-4 w-4" />}
            </button>
          )}
          <span className="text-base font-bold tracking-tight text-slate-900 dark:text-white whitespace-nowrap shrink-0">
            KendaliRepo
          </span>
        </div>

        {auth?.connected && (
          <nav
            className="hidden items-center gap-6 md:flex"
            aria-label="Navigasi ruang kerja"
          >
            {(
              [
                ['editor', 'Editor'],
                [
                  'changes',
                  stagedList.length > 0
                    ? `Perubahan (${stagedList.length})`
                    : 'Perubahan',
                ],
                ['commits', 'Riwayat'],
                ['repos', 'Repositori'],
              ] as Array<[WorkspaceTab, string]>
            ).map(([tabKey, label]) => (
              <button
                key={tabKey}
                type="button"
                onClick={() => setActiveTab(tabKey)}
                className={`relative py-4 text-sm font-medium transition-colors whitespace-nowrap shrink-0 ${
                  activeTab === tabKey
                    ? 'text-slate-900 dark:text-white'
                    : 'text-slate-500 hover:text-slate-900 dark:text-slate-400 dark:hover:text-slate-100'
                }`}
              >
                {label}
                {activeTab === tabKey && (
                  <span className="absolute right-0 bottom-0 left-0 h-0.5 bg-slate-900 dark:bg-slate-100" />
                )}
              </button>
            ))}
          </nav>
        )}

        <div className="flex items-center gap-3 shrink-0">
          <button
            type="button"
            onClick={() => setDarkMode((v) => !v)}
            className="inline-flex h-8 w-8 items-center justify-center rounded-md text-slate-600 transition-colors hover:bg-slate-100 hover:text-slate-900 dark:text-slate-400 dark:hover:bg-slate-800 dark:hover:text-white shrink-0"
            aria-label={darkMode ? 'Aktifkan mode terang' : 'Aktifkan mode gelap'}
            title={darkMode ? 'Mode terang' : 'Mode gelap'}
          >
            {darkMode ? <Sun className="h-4 w-4" /> : <Moon className="h-4 w-4" />}
          </button>

          {auth?.connected && (
            <>
              {stagedList.length > 0 ? (
                <button
                  type="button"
                  onClick={() => setActiveTab('changes')}
                  className="inline-flex h-8 items-center rounded-lg bg-slate-900 px-3.5 text-xs font-medium text-white transition-colors hover:bg-slate-800 dark:bg-slate-100 dark:text-slate-900 dark:hover:bg-white whitespace-nowrap shrink-0 tabular-nums"
                >
                  Push ({stagedList.length})
                </button>
              ) : (
                <button
                  type="button"
                  onClick={handleLogout}
                  className="inline-flex h-8 items-center gap-1.5 rounded-lg border border-slate-200 px-3 text-xs font-medium text-slate-700 transition-colors hover:bg-slate-50 dark:border-slate-800 dark:text-slate-300 dark:hover:bg-slate-900 whitespace-nowrap shrink-0"
                >
                  <LogOut className="h-3.5 w-3.5" />
                  <span>Keluar</span>
                </button>
              )}
            </>
          )}
        </div>
      </header>

      {/* Mobile tab switcher */}
      {auth?.connected && (
        <div className="flex items-center gap-1 overflow-x-auto border-b border-slate-200 bg-white px-4 py-1.5 md:hidden dark:border-slate-800 dark:bg-slate-950">
          {(
            [
              ['editor', 'Editor'],
              ['changes', `Perubahan (${stagedList.length})`],
              ['commits', 'Riwayat'],
              ['repos', 'Repositori'],
            ] as Array<[WorkspaceTab, string]>
          ).map(([tabKey, label]) => (
            <button
              key={tabKey}
              type="button"
              onClick={() => setActiveTab(tabKey)}
              className={`rounded-md px-3 py-1.5 text-xs font-medium whitespace-nowrap shrink-0 ${
                activeTab === tabKey
                  ? 'bg-slate-900 text-white dark:bg-slate-100 dark:text-slate-900'
                  : 'text-slate-600 dark:text-slate-400'
              }`}
            >
              {label}
            </button>
          ))}
        </div>
      )}

      {/* Unsaved changes confirmation banner */}
      {pendingSwitch && (
        <div className="flex flex-wrap items-center justify-between gap-3 border-b border-amber-200 bg-amber-50 px-6 py-2.5 text-xs text-amber-900 dark:border-amber-900/60 dark:bg-amber-950/50 dark:text-amber-200">
          <span>
            Anda memiliki <strong className="tabular-nums">{stagedList.length}</strong> perubahan
            yang belum di-push. Berpindah sekarang akan membatalkan perubahan tersebut.
          </span>
          <div className="flex items-center gap-2 shrink-0">
            <button
              type="button"
              onClick={() => setPendingSwitch(null)}
              className="rounded-md border border-amber-300 px-2.5 py-1 font-medium hover:bg-amber-100 dark:border-amber-800 dark:hover:bg-amber-900/60"
            >
              Tetap di Sini
            </button>
            <button
              type="button"
              onClick={confirmPendingSwitch}
              className="rounded-md bg-amber-900 px-2.5 py-1 font-medium text-white hover:bg-amber-800 dark:bg-amber-200 dark:text-amber-950 dark:hover:bg-amber-100"
            >
              Buang &amp; Pindah
            </button>
          </div>
        </div>
      )}

      {/* Global error notice */}
      {globalError && auth?.connected && (
        <div className="flex items-center justify-between gap-3 border-b border-red-200 bg-red-50 px-6 py-2 text-xs text-red-800 dark:border-red-900/60 dark:bg-red-950/50 dark:text-red-200">
          <span>{globalError}</span>
          <button
            type="button"
            onClick={() => setGlobalError(null)}
            className="text-red-700 hover:underline dark:text-red-300"
          >
            Tutup
          </button>
        </div>
      )}

      {/* Main Content */}
      {authLoading ? (
        <main className="flex flex-1 items-center justify-center p-12 text-sm text-slate-500 dark:text-slate-400">
          Memeriksa status koneksi GitHub...
        </main>
      ) : !auth?.connected ? (
        <ConnectScreen configured={auth?.configured ?? false} onConnected={checkAuth} />
      ) : (
        <div className="flex min-h-0 flex-1 overflow-hidden">
          {/* Sidebar (Repo, Branch & File Tree) */}
          {activeRepo && (activeTab === 'editor' || activeTab === 'changes') && (
            <aside
              className={`${
                sidebarOpen ? 'fixed inset-y-14 left-0 z-40 flex' : 'hidden'
              } w-72 shrink-0 flex-col border-r border-slate-200 bg-white lg:static lg:flex dark:border-slate-800 dark:bg-slate-950`}
            >
              {/* Repo & Branch selectors */}
              <div className="space-y-2.5 border-b border-slate-200 p-3 dark:border-slate-800">
                <div className="flex items-center justify-between gap-2">
                  <select
                    aria-label="Pilih repositori"
                    value={activeRepo.id}
                    onChange={(e) => {
                      const next = repos.find((r) => r.id === Number(e.target.value));
                      if (next) requestSelectRepo(next);
                    }}
                    className="h-8 min-w-0 flex-1 rounded-md border border-slate-300 bg-white px-2 text-xs font-medium text-slate-900 focus:border-blue-500 focus:outline-none dark:border-slate-700 dark:bg-slate-900 dark:text-slate-100"
                  >
                    {repos.map((r) => (
                      <option key={r.id} value={r.id}>
                        {r.full_name}
                      </option>
                    ))}
                  </select>
                  <button
                    type="button"
                    onClick={() => loadRepoTreeAndCommits(activeRepo, activeBranch)}
                    className="inline-flex h-8 w-8 shrink-0 items-center justify-center rounded-md border border-slate-200 text-slate-600 hover:bg-slate-50 dark:border-slate-800 dark:text-slate-400 dark:hover:bg-slate-900"
                    title="Muat ulang file"
                    aria-label="Muat ulang file"
                  >
                    <RefreshCw className={`h-3.5 w-3.5 ${treeLoading ? 'animate-spin' : ''}`} />
                  </button>
                </div>

                <div className="flex items-center gap-2">
                  <div className="relative min-w-0 flex-1">
                    <GitBranch className="pointer-events-none absolute top-1/2 left-2 h-3.5 w-3.5 -translate-y-1/2 text-slate-400" />
                    <select
                      aria-label="Pilih branch"
                      value={activeBranch}
                      onChange={(e) => requestSelectBranch(e.target.value)}
                      className="h-8 w-full rounded-md border border-slate-300 bg-white pl-7 pr-2 font-mono text-xs text-slate-900 focus:border-blue-500 focus:outline-none dark:border-slate-700 dark:bg-slate-900 dark:text-slate-100"
                    >
                      {branches.length === 0 ? (
                        <option value={activeBranch}>{activeBranch}</option>
                      ) : (
                        branches.map((b) => (
                          <option key={b.name} value={b.name}>
                            {b.name}
                          </option>
                        ))
                      )}
                    </select>
                  </div>
                  <button
                    type="button"
                    onClick={() => setShowNewBranchModal(true)}
                    className="inline-flex h-8 shrink-0 items-center rounded-md border border-slate-200 px-2 text-xs font-medium text-slate-700 hover:bg-slate-50 dark:border-slate-800 dark:text-slate-300 dark:hover:bg-slate-900 whitespace-nowrap"
                    title="Buat branch baru"
                  >
                    + Branch
                  </button>
                </div>

                {/* Search & quick actions */}
                <div className="relative">
                  <Search className="pointer-events-none absolute top-1/2 left-2.5 h-3.5 w-3.5 -translate-y-1/2 text-slate-400" />
                  <input
                    type="text"
                    value={treeSearch}
                    onChange={(e) => setTreeSearch(e.target.value)}
                    placeholder="Cari file..."
                    className="h-8 w-full rounded-md border border-slate-300 bg-slate-50 pl-8 pr-2.5 text-xs text-slate-900 focus:border-blue-500 focus:bg-white focus:outline-none dark:border-slate-700 dark:bg-slate-900 dark:text-slate-100"
                  />
                </div>

                <div className="flex items-center gap-2 pt-0.5">
                  <button
                    type="button"
                    onClick={() => setShowNewFileModal(true)}
                    className="inline-flex h-8 flex-1 items-center justify-center gap-1.5 rounded-md border border-slate-200 px-2 text-xs font-medium text-slate-700 transition-colors hover:bg-slate-50 dark:border-slate-800 dark:text-slate-300 dark:hover:bg-slate-900 whitespace-nowrap"
                  >
                    <FilePlus2 className="h-3.5 w-3.5" />
                    <span>File Baru</span>
                  </button>
                  <button
                    type="button"
                    onClick={() => setShowBulkReplaceModal(true)}
                    className="inline-flex h-8 flex-1 items-center justify-center gap-1.5 rounded-md border border-slate-200 px-2 text-xs font-medium text-slate-700 transition-colors hover:bg-slate-50 dark:border-slate-800 dark:text-slate-300 dark:hover:bg-slate-900 whitespace-nowrap"
                  >
                    <Replace className="h-3.5 w-3.5" />
                    <span>Ganti Massal</span>
                  </button>
                </div>
              </div>

              {/* File tree scroll area */}
              <div className="studio-scroll min-h-0 flex-1 overflow-y-auto">
                {treeLoading ? (
                  <div className="space-y-2 p-3">
                    {Array.from({ length: 10 }).map((_, i) => (
                      <div
                        key={i}
                        className="h-5 animate-pulse rounded bg-slate-100 dark:bg-slate-900"
                      />
                    ))}
                  </div>
                ) : (
                  <>
                    <FileTree
                      tree={tree}
                      stagedChanges={stagedChanges}
                      activeFilePath={activeFilePath}
                      searchQuery={treeSearch}
                      onSelectFile={handleSelectFile}
                    />
                    {treeTruncated && (
                      <p className="px-4 py-3 text-[11px] text-amber-700 dark:text-amber-400">
                        Repositori sangat besar; sebagian struktur file dipotong oleh batas API GitHub.
                      </p>
                    )}
                  </>
                )}
              </div>

              {/* Account footer */}
              <div className="flex items-center justify-between gap-2 border-t border-slate-200 px-3 py-2.5 text-xs text-slate-600 dark:border-slate-800 dark:text-slate-400">
                <div className="flex min-w-0 items-center gap-2">
                  {auth.user?.avatar_url && (
                    <img
                      src={auth.user.avatar_url}
                      alt={auth.user.login}
                      referrerPolicy="no-referrer"
                      className="h-5 w-5 rounded-full object-cover"
                    />
                  )}
                  <span className="truncate font-medium text-slate-800 dark:text-slate-200">
                    {auth.user?.login}
                  </span>
                </div>
                <button
                  type="button"
                  onClick={handleLogout}
                  className="text-xs font-medium text-slate-500 hover:text-red-700 dark:hover:text-red-400 whitespace-nowrap shrink-0"
                >
                  Keluar
                </button>
              </div>
            </aside>
          )}

          {/* Mobile sidebar backdrop */}
          {sidebarOpen && (
            <button
              type="button"
              aria-label="Tutup daftar file"
              onClick={() => setSidebarOpen(false)}
              className="fixed inset-0 z-30 bg-slate-950/30 lg:hidden"
            />
          )}

          {/* Main Workspace Viewport */}
          <main className="flex min-h-0 min-w-0 flex-1 flex-col overflow-hidden">
            {activeTab === 'repos' || !activeRepo ? (
              <RepoListPanel
                repos={repos}
                activeRepoId={activeRepo?.id ?? null}
                loading={reposLoading}
                onSelectRepo={requestSelectRepo}
              />
            ) : activeTab === 'changes' ? (
              <ChangesPanel
                repo={activeRepo}
                branch={activeBranch}
                changes={stagedList}
                onDiscardChange={handleDiscardChange}
                onDiscardAll={handleDiscardAll}
                onCommitAndPush={handleCommitAndPush}
              />
            ) : activeTab === 'commits' ? (
              <CommitHistoryPanel
                repoName={activeRepo.full_name}
                branch={activeBranch}
                commits={commits}
                loading={commitsLoading}
                onRefresh={() => loadRepoTreeAndCommits(activeRepo, activeBranch)}
              />
            ) : (
              <CodeEditorPane
                filePath={activeFilePath}
                branch={activeBranch}
                originalContent={activeFileOriginal}
                currentContent={activeFileCurrent}
                isBinary={activeFileMeta?.isBinary ?? false}
                htmlUrl={activeFileMeta?.html_url ?? ''}
                stagedChange={activeFilePath ? stagedChanges[activeFilePath] : undefined}
                loading={fileLoading}
                error={fileError}
                onChangeContent={handleChangeContent}
                onDiscardChange={handleDiscardChange}
                onDeleteFile={handleDeleteFile}
                onRestoreDeleted={handleRestoreDeleted}
              />
            )}
          </main>
        </div>
      )}

      {/* Modals */}
      {showNewFileModal && (
        <NewFileModal
          onClose={() => setShowNewFileModal(false)}
          onCreate={handleCreateNewFile}
        />
      )}
      {showNewBranchModal && activeRepo && (
        <NewBranchModal
          baseBranch={activeBranch}
          onClose={() => setShowNewBranchModal(false)}
          onCreate={handleCreateNewBranch}
        />
      )}
      {showBulkReplaceModal && (
        <BulkReplaceModal
          loadedFileCount={textLoadedCount + stagedList.filter((c) => c.action === 'create').length}
          onClose={() => setShowBulkReplaceModal(false)}
          onReplace={handleBulkReplace}
        />
      )}
    </div>
  );
}
