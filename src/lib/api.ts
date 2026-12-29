import type {
  AuthStatus,
  BranchSummary,
  CommitSummary,
  FileContent,
  RepoSummary,
  StagedChange,
  TreeNode,
} from '../types';

async function requestJson<T>(url: string, init: RequestInit = {}): Promise<T> {
  const resp = await fetch(url, {
    credentials: 'include',
    ...init,
    headers: {
      ...(init.body ? { 'Content-Type': 'application/json' } : {}),
      ...(init.headers || {}),
    },
  });

  const data = (await resp.json().catch(() => ({}))) as T & { error?: string };
  if (!resp.ok) {
    throw new Error(data.error || `Permintaan gagal (HTTP ${resp.status}).`);
  }
  return data;
}

export function fetchAuthStatus(): Promise<AuthStatus> {
  return requestJson<AuthStatus>('/api/auth/status');
}

export function fetchAuthUrl(): Promise<{ url: string }> {
  return requestJson<{ url: string }>('/api/auth/url');
}

export function logoutGitHub(): Promise<{ ok: boolean }> {
  return requestJson<{ ok: boolean }>('/api/auth/logout', { method: 'POST' });
}

export function fetchRepos(): Promise<{ repos: RepoSummary[] }> {
  return requestJson<{ repos: RepoSummary[] }>('/api/github/repos');
}

export function fetchBranches(
  owner: string,
  repo: string,
): Promise<{ branches: BranchSummary[] }> {
  return requestJson<{ branches: BranchSummary[] }>(
    `/api/github/repos/${encodeURIComponent(owner)}/${encodeURIComponent(repo)}/branches`,
  );
}

export function createBranchApi(
  owner: string,
  repo: string,
  newBranch: string,
  fromBranch: string,
): Promise<{ name: string; sha: string }> {
  return requestJson<{ name: string; sha: string }>(
    `/api/github/repos/${encodeURIComponent(owner)}/${encodeURIComponent(repo)}/branches`,
    {
      method: 'POST',
      body: JSON.stringify({ newBranch, fromBranch }),
    },
  );
}

export function fetchRepoTree(
  owner: string,
  repo: string,
  ref: string,
): Promise<{ tree: TreeNode[]; truncated: boolean; commitSha: string | null }> {
  return requestJson<{ tree: TreeNode[]; truncated: boolean; commitSha: string | null }>(
    `/api/github/repos/${encodeURIComponent(owner)}/${encodeURIComponent(repo)}/tree?ref=${encodeURIComponent(ref)}`,
  );
}

export function fetchRepoFile(
  owner: string,
  repo: string,
  filePath: string,
  ref: string,
): Promise<FileContent> {
  return requestJson<FileContent>(
    `/api/github/repos/${encodeURIComponent(owner)}/${encodeURIComponent(repo)}/file?path=${encodeURIComponent(filePath)}&ref=${encodeURIComponent(ref)}`,
  );
}

export function commitBatchApi(
  owner: string,
  repo: string,
  payload: {
    branch: string;
    newBranch?: string;
    message: string;
    changes: Array<Pick<StagedChange, 'path' | 'action' | 'content'>>;
  },
): Promise<{ commitSha: string; branch: string; html_url: string; filesCount: number }> {
  return requestJson<{
    commitSha: string;
    branch: string;
    html_url: string;
    filesCount: number;
  }>(
    `/api/github/repos/${encodeURIComponent(owner)}/${encodeURIComponent(repo)}/commit-batch`,
    {
      method: 'POST',
      body: JSON.stringify(payload),
    },
  );
}

export function fetchCommits(
  owner: string,
  repo: string,
  ref: string,
): Promise<{ commits: CommitSummary[] }> {
  return requestJson<{ commits: CommitSummary[] }>(
    `/api/github/repos/${encodeURIComponent(owner)}/${encodeURIComponent(repo)}/commits?ref=${encodeURIComponent(ref)}`,
  );
}

export function createPullRequestApi(
  owner: string,
  repo: string,
  payload: { title: string; body: string; head: string; base: string },
): Promise<{ number: number; html_url: string; title: string }> {
  return requestJson<{ number: number; html_url: string; title: string }>(
    `/api/github/repos/${encodeURIComponent(owner)}/${encodeURIComponent(repo)}/pulls`,
    {
      method: 'POST',
      body: JSON.stringify(payload),
    },
  );
}
