import type { GitHubUserProfile } from './oauthHelpers.ts';

const GITHUB_API_BASE = 'https://api.github.com';
const SLUG_RE = /^[A-Za-z0-9._-]{1,100}$/;
const BRANCH_FORBIDDEN_RE = /[\s~^:?*[\\\x00-\x1f\x7f]|\.\.|\/\.|\.lock$|^\/|\/$/;

const BINARY_EXTENSIONS = new Set([
  'png', 'jpg', 'jpeg', 'gif', 'webp', 'ico', 'bmp', 'tiff', 'avif',
  'pdf', 'zip', 'tar', 'gz', '7z', 'rar',
  'woff', 'woff2', 'ttf', 'otf', 'eot',
  'mp3', 'wav', 'ogg', 'mp4', 'webm', 'mov',
  'exe', 'dll', 'so', 'dylib', 'wasm', 'bin', 'class', 'jar', 'db', 'sqlite',
]);

export class GitHubApiError extends Error {
  status: number;
  constructor(status: number, message: string) {
    super(message);
    this.status = status;
  }
}

export function assertValidSlug(value: string, label: string): string {
  const trimmed = value.trim();
  if (!SLUG_RE.test(trimmed) || trimmed === '.' || trimmed === '..') {
    throw new GitHubApiError(400, `${label} tidak valid.`);
  }
  return trimmed;
}

export function assertValidRepoPath(rawPath: string): string {
  const normalized = rawPath.replace(/^\/+/, '').trim();
  if (!normalized) {
    throw new GitHubApiError(400, 'Path file tidak boleh kosong.');
  }
  if (normalized.includes('\\') || /[\x00-\x1f\x7f]/.test(normalized)) {
    throw new GitHubApiError(400, 'Path file mengandung karakter tidak valid.');
  }
  const segments = normalized.split('/');
  for (const seg of segments) {
    if (!seg || seg === '.' || seg === '..') {
      throw new GitHubApiError(400, 'Path file tidak valid.');
    }
  }
  return segments.join('/');
}

export function assertValidBranchName(rawBranch: string): string {
  const trimmed = rawBranch.trim();
  if (
    !trimmed ||
    trimmed.length > 200 ||
    BRANCH_FORBIDDEN_RE.test(trimmed) ||
    trimmed === '@'
  ) {
    throw new GitHubApiError(400, 'Nama branch tidak valid.');
  }
  return trimmed;
}

function encodePathSegments(pathValue: string): string {
  return pathValue.split('/').map(encodeURIComponent).join('/');
}

function sanitizeHttpsUrl(url: string | undefined): string {
  if (!url) return '';
  try {
    const parsed = new URL(url);
    return parsed.protocol === 'https:' ? parsed.toString() : '';
  } catch {
    return '';
  }
}

async function githubFetch<T>(
  token: string,
  apiPath: string,
  init: RequestInit = {},
): Promise<T> {
  const url = `${GITHUB_API_BASE}${apiPath}`;
  const resp = await fetch(url, {
    ...init,
    headers: {
      Accept: 'application/vnd.github+json',
      Authorization: `Bearer ${token}`,
      'X-GitHub-Api-Version': '2022-11-28',
      'User-Agent': 'KendaliRepo-Control-Studio',
      ...(init.body ? { 'Content-Type': 'application/json' } : {}),
      ...(init.headers || {}),
    },
  });

  if (resp.status === 204) {
    return undefined as T;
  }

  let data: unknown = null;
  const contentType = resp.headers.get('content-type') || '';
  if (contentType.includes('application/json')) {
    data = await resp.json().catch(() => null);
  } else {
    const text = await resp.text().catch(() => '');
    data = text ? { message: text } : null;
  }

  if (!resp.ok) {
    const msg =
      typeof data === 'object' &&
      data !== null &&
      'message' in data &&
      typeof (data as { message: unknown }).message === 'string'
        ? (data as { message: string }).message
        : `Permintaan GitHub gagal (HTTP ${resp.status}).`;
    throw new GitHubApiError(resp.status, msg);
  }

  return data as T;
}

export async function fetchGitHubUser(token: string): Promise<GitHubUserProfile> {
  const raw = await githubFetch<GitHubUserProfile>(token, '/user');
  return {
    id: raw.id,
    login: raw.login,
    name: raw.name,
    avatar_url: sanitizeHttpsUrl(raw.avatar_url),
    html_url: sanitizeHttpsUrl(raw.html_url),
  };
}

export interface RepoSummary {
  id: number;
  name: string;
  full_name: string;
  owner: { login: string; avatar_url: string };
  private: boolean;
  description: string | null;
  html_url: string;
  default_branch: string;
  language: string | null;
  updated_at: string;
  pushed_at: string;
  stargazers_count: number;
  size: number;
  permissions?: {
    admin?: boolean;
    push?: boolean;
    pull?: boolean;
  };
}

export async function listUserRepos(token: string): Promise<RepoSummary[]> {
  const repos = await githubFetch<RepoSummary[]>(
    token,
    '/user/repos?sort=updated&per_page=100&affiliation=owner,collaborator,organization_member',
  );
  return repos.map((r) => ({
    ...r,
    html_url: sanitizeHttpsUrl(r.html_url),
    owner: {
      login: r.owner.login,
      avatar_url: sanitizeHttpsUrl(r.owner.avatar_url),
    },
  }));
}

export interface BranchSummary {
  name: string;
  commit: { sha: string };
  protected: boolean;
}

export async function listBranches(
  token: string,
  owner: string,
  repo: string,
): Promise<BranchSummary[]> {
  return githubFetch<BranchSummary[]>(
    token,
    `/repos/${encodeURIComponent(owner)}/${encodeURIComponent(repo)}/branches?per_page=100`,
  );
}

export async function createBranch(
  token: string,
  owner: string,
  repo: string,
  newBranch: string,
  fromBranch: string,
): Promise<{ name: string; sha: string }> {
  const safeNew = assertValidBranchName(newBranch);
  const safeFrom = assertValidBranchName(fromBranch);

  const baseRef = await githubFetch<{ object: { sha: string } }>(
    token,
    `/repos/${encodeURIComponent(owner)}/${encodeURIComponent(repo)}/git/ref/heads/${encodePathSegments(safeFrom)}`,
  );

  await githubFetch(
    token,
    `/repos/${encodeURIComponent(owner)}/${encodeURIComponent(repo)}/git/refs`,
    {
      method: 'POST',
      body: JSON.stringify({
        ref: `refs/heads/${safeNew}`,
        sha: baseRef.object.sha,
      }),
    },
  );

  return { name: safeNew, sha: baseRef.object.sha };
}

export interface TreeNode {
  path: string;
  type: 'blob' | 'tree';
  sha: string;
  size?: number;
}

export async function getRepoTree(
  token: string,
  owner: string,
  repo: string,
  branch: string,
): Promise<{ tree: TreeNode[]; truncated: boolean; commitSha: string | null }> {
  const safeBranch = assertValidBranchName(branch);
  try {
    const refData = await githubFetch<{ object: { sha: string } }>(
      token,
      `/repos/${encodeURIComponent(owner)}/${encodeURIComponent(repo)}/git/ref/heads/${encodePathSegments(safeBranch)}`,
    );
    const commitSha = refData.object.sha;
    const commitData = await githubFetch<{ tree: { sha: string } }>(
      token,
      `/repos/${encodeURIComponent(owner)}/${encodeURIComponent(repo)}/git/commits/${encodeURIComponent(commitSha)}`,
    );
    const treeData = await githubFetch<{ tree: TreeNode[]; truncated: boolean }>(
      token,
      `/repos/${encodeURIComponent(owner)}/${encodeURIComponent(repo)}/git/trees/${encodeURIComponent(commitData.tree.sha)}?recursive=1`,
    );
    return {
      tree: treeData.tree.filter((item) => item.type === 'blob' || item.type === 'tree'),
      truncated: Boolean(treeData.truncated),
      commitSha,
    };
  } catch (err) {
    if (err instanceof GitHubApiError && (err.status === 404 || err.status === 409)) {
      return { tree: [], truncated: false, commitSha: null };
    }
    throw err;
  }
}

export interface FileContentResult {
  path: string;
  sha: string;
  size: number;
  content: string;
  isBinary: boolean;
  html_url: string;
}

function isLikelyBinary(filePath: string, buffer: Buffer): boolean {
  const ext = filePath.split('.').pop()?.toLowerCase() || '';
  if (BINARY_EXTENSIONS.has(ext)) return true;
  const sampleLen = Math.min(buffer.length, 4096);
  for (let i = 0; i < sampleLen; i++) {
    if (buffer[i] === 0) return true;
  }
  return false;
}

export async function getRepoFile(
  token: string,
  owner: string,
  repo: string,
  filePath: string,
  branch: string,
): Promise<FileContentResult> {
  const safePath = assertValidRepoPath(filePath);
  const safeBranch = assertValidBranchName(branch);

  const data = await githubFetch<{
    type: string;
    path: string;
    sha: string;
    size: number;
    content?: string;
    encoding?: string;
    html_url?: string;
    download_url?: string;
  }>(
    token,
    `/repos/${encodeURIComponent(owner)}/${encodeURIComponent(repo)}/contents/${encodePathSegments(safePath)}?ref=${encodeURIComponent(safeBranch)}`,
  );

  if (data.type !== 'file') {
    throw new GitHubApiError(400, 'Item yang dipilih bukan file.');
  }

  let rawBuffer: Buffer;
  if (data.content && data.encoding === 'base64') {
    rawBuffer = Buffer.from(data.content.replace(/\s/g, ''), 'base64');
  } else {
    // Fallback for files > 1MB using git blob endpoint
    const blob = await githubFetch<{ content?: string; encoding?: string }>(
      token,
      `/repos/${encodeURIComponent(owner)}/${encodeURIComponent(repo)}/git/blobs/${encodeURIComponent(data.sha)}`,
    );
    rawBuffer = Buffer.from((blob.content || '').replace(/\s/g, ''), 'base64');
  }

  const binary = isLikelyBinary(safePath, rawBuffer);
  return {
    path: data.path,
    sha: data.sha,
    size: data.size,
    content: binary ? '' : rawBuffer.toString('utf8'),
    isBinary: binary,
    html_url: sanitizeHttpsUrl(data.html_url),
  };
}

export interface BatchChangeItem {
  path: string;
  action: 'create' | 'update' | 'delete';
  content?: string;
}

export async function commitBatchChanges(
  token: string,
  owner: string,
  repo: string,
  options: {
    branch: string;
    newBranch?: string;
    message: string;
    changes: BatchChangeItem[];
  },
): Promise<{
  commitSha: string;
  branch: string;
  html_url: string;
  filesCount: number;
}> {
  const baseBranch = assertValidBranchName(options.branch);
  const targetBranch = options.newBranch
    ? assertValidBranchName(options.newBranch)
    : baseBranch;
  const commitMessage = options.message.trim();
  if (!commitMessage) {
    throw new GitHubApiError(400, 'Pesan commit wajib diisi.');
  }
  if (!Array.isArray(options.changes) || options.changes.length === 0) {
    throw new GitHubApiError(400, 'Tidak ada perubahan file untuk di-commit.');
  }
  if (options.changes.length > 100) {
    throw new GitHubApiError(400, 'Maksimal 100 file dalam satu commit sekaligus.');
  }

  const sanitizedChanges = options.changes.map((c) => {
    const safePath = assertValidRepoPath(c.path);
    if (c.action !== 'create' && c.action !== 'update' && c.action !== 'delete') {
      throw new GitHubApiError(400, `Aksi perubahan tidak valid untuk ${safePath}.`);
    }
    if (c.action !== 'delete' && typeof c.content !== 'string') {
      throw new GitHubApiError(400, `Konten file tidak valid untuk ${safePath}.`);
    }
    return {
      path: safePath,
      action: c.action,
      content: c.content ?? '',
    };
  });

  const repoPath = `/repos/${encodeURIComponent(owner)}/${encodeURIComponent(repo)}`;

  // Special case: empty repo (single or multi-file initial commit via contents API)
  let baseCommitSha: string | null = null;
  let baseTreeSha: string | null = null;
  try {
    const refData = await githubFetch<{ object: { sha: string } }>(
      token,
      `${repoPath}/git/ref/heads/${encodePathSegments(baseBranch)}`,
    );
    baseCommitSha = refData.object.sha;
    const commitData = await githubFetch<{ tree: { sha: string } }>(
      token,
      `${repoPath}/git/commits/${encodeURIComponent(baseCommitSha)}`,
    );
    baseTreeSha = commitData.tree.sha;
  } catch (err) {
    if (!(err instanceof GitHubApiError && (err.status === 404 || err.status === 409))) {
      throw err;
    }
  }

  if (!baseCommitSha || !baseTreeSha) {
    // Initialize empty repo sequentially using Contents API
    let lastSha = '';
    for (const change of sanitizedChanges) {
      if (change.action === 'delete') continue;
      const res = await githubFetch<{ commit: { sha: string } }>(
        token,
        `${repoPath}/contents/${encodePathSegments(change.path)}`,
        {
          method: 'PUT',
          body: JSON.stringify({
            message: commitMessage,
            content: Buffer.from(change.content, 'utf8').toString('base64'),
            branch: targetBranch,
          }),
        },
      );
      lastSha = res.commit.sha;
    }
    return {
      commitSha: lastSha,
      branch: targetBranch,
      html_url: sanitizeHttpsUrl(`https://github.com/${owner}/${repo}/commit/${lastSha}`),
      filesCount: sanitizedChanges.filter((c) => c.action !== 'delete').length,
    };
  }

  // Create blobs for created/updated files
  const treeEntries: Array<{
    path: string;
    mode: '100644';
    type: 'blob';
    sha: string | null;
  }> = [];

  for (const change of sanitizedChanges) {
    if (change.action === 'delete') {
      treeEntries.push({
        path: change.path,
        mode: '100644',
        type: 'blob',
        sha: null,
      });
    } else {
      const blob = await githubFetch<{ sha: string }>(token, `${repoPath}/git/blobs`, {
        method: 'POST',
        body: JSON.stringify({
          content: Buffer.from(change.content, 'utf8').toString('base64'),
          encoding: 'base64',
        }),
      });
      treeEntries.push({
        path: change.path,
        mode: '100644',
        type: 'blob',
        sha: blob.sha,
      });
    }
  }

  const newTree = await githubFetch<{ sha: string }>(token, `${repoPath}/git/trees`, {
    method: 'POST',
    body: JSON.stringify({
      base_tree: baseTreeSha,
      tree: treeEntries,
    }),
  });

  const newCommit = await githubFetch<{ sha: string; html_url: string }>(
    token,
    `${repoPath}/git/commits`,
    {
      method: 'POST',
      body: JSON.stringify({
        message: commitMessage,
        tree: newTree.sha,
        parents: [baseCommitSha],
      }),
    },
  );

  if (options.newBranch && targetBranch !== baseBranch) {
    await githubFetch(token, `${repoPath}/git/refs`, {
      method: 'POST',
      body: JSON.stringify({
        ref: `refs/heads/${targetBranch}`,
        sha: newCommit.sha,
      }),
    });
  } else {
    await githubFetch(
      token,
      `${repoPath}/git/refs/heads/${encodePathSegments(targetBranch)}`,
      {
        method: 'PATCH',
        body: JSON.stringify({
          sha: newCommit.sha,
          force: false,
        }),
      },
    );
  }

  return {
    commitSha: newCommit.sha,
    branch: targetBranch,
    html_url: sanitizeHttpsUrl(newCommit.html_url),
    filesCount: sanitizedChanges.length,
  };
}

export interface CommitSummary {
  sha: string;
  message: string;
  authorName: string;
  authorLogin: string | null;
  authorAvatar: string;
  date: string;
  html_url: string;
}

export async function listCommits(
  token: string,
  owner: string,
  repo: string,
  branch: string,
): Promise<CommitSummary[]> {
  const safeBranch = assertValidBranchName(branch);
  try {
    const raw = await githubFetch<
      Array<{
        sha: string;
        html_url: string;
        commit: {
          message: string;
          author: { name: string; date: string } | null;
        };
        author: { login: string; avatar_url: string } | null;
      }>
    >(
      token,
      `/repos/${encodeURIComponent(owner)}/${encodeURIComponent(repo)}/commits?sha=${encodeURIComponent(safeBranch)}&per_page=30`,
    );
    return raw.map((c) => ({
      sha: c.sha,
      message: c.commit.message,
      authorName: c.commit.author?.name || c.author?.login || 'Unknown',
      authorLogin: c.author?.login || null,
      authorAvatar: sanitizeHttpsUrl(c.author?.avatar_url),
      date: c.commit.author?.date || '',
      html_url: sanitizeHttpsUrl(c.html_url),
    }));
  } catch (err) {
    if (err instanceof GitHubApiError && (err.status === 404 || err.status === 409)) {
      return [];
    }
    throw err;
  }
}

export async function createPullRequest(
  token: string,
  owner: string,
  repo: string,
  options: { title: string; body: string; head: string; base: string },
): Promise<{ number: number; html_url: string; title: string }> {
  const safeHead = assertValidBranchName(options.head);
  const safeBase = assertValidBranchName(options.base);
  const title = options.title.trim();
  if (!title) {
    throw new GitHubApiError(400, 'Judul Pull Request wajib diisi.');
  }

  const pr = await githubFetch<{ number: number; html_url: string; title: string }>(
    token,
    `/repos/${encodeURIComponent(owner)}/${encodeURIComponent(repo)}/pulls`,
    {
      method: 'POST',
      body: JSON.stringify({
        title,
        body: options.body || '',
        head: safeHead,
        base: safeBase,
      }),
    },
  );
  return {
    number: pr.number,
    html_url: sanitizeHttpsUrl(pr.html_url),
    title: pr.title,
  };
}
