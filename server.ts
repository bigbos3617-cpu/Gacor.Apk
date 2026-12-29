import 'dotenv/config';
import crypto from 'node:crypto';
import path from 'node:path';
import express, { type Request, type Response, type NextFunction } from 'express';
import cookieParser from 'cookie-parser';
import { createServer as createViteServer } from 'vite';
import {
  SESSION_COOKIE_NAME,
  STATE_COOKIE_NAME,
  consumeOAuthState,
  createOAuthState,
  deleteSession,
  getRedirectUri,
  getSession,
  isAllowedRequestOrigin,
  renderOAuthCallbackHtml,
  saveSession,
  updateSessionUser,
} from './server/oauthHelpers.ts';
import {
  GitHubApiError,
  assertValidBranchName,
  assertValidRepoPath,
  assertValidSlug,
  commitBatchChanges,
  createBranch,
  createPullRequest,
  fetchGitHubUser,
  getRepoFile,
  getRepoTree,
  listBranches,
  listCommits,
  listUserRepos,
} from './server/githubApi.ts';

const GITHUB_AUTHORIZE_URL = 'https://github.com/login/oauth/authorize';
const GITHUB_TOKEN_URL = 'https://github.com/login/oauth/access_token';
const GITHUB_SCOPE = 'repo read:user';

const app = express();
app.set('trust proxy', 1);
app.use(express.json({ limit: '4mb' }));
app.use(cookieParser());

const BASE_COOKIE_OPTIONS = {
  httpOnly: true,
  secure: true,
  sameSite: 'none' as const,
  path: '/',
};

const STATE_COOKIE_BASE = {
  httpOnly: true,
  secure: true,
  sameSite: 'none' as const,
  path: '/auth/callback',
};

function getSessionTokenFromReq(req: Request): string | null {
  const sid = req.cookies?.[SESSION_COOKIE_NAME] as string | undefined;
  return getSession(sid)?.accessToken ?? null;
}

function requireAuth(req: Request, res: Response, next: NextFunction): void {
  const token = getSessionTokenFromReq(req);
  if (!token) {
    res.status(401).json({ error: 'Silakan hubungkan akun GitHub terlebih dahulu.' });
    return;
  }
  next();
}

function requireAllowedOrigin(req: Request, res: Response, next: NextFunction): void {
  if (!isAllowedRequestOrigin(req.headers.origin)) {
    res.status(403).json({ error: 'Origin permintaan tidak diizinkan.' });
    return;
  }
  next();
}

function handleApiError(res: Response, err: unknown): void {
  if (err instanceof GitHubApiError) {
    res.status(err.status).json({ error: err.message });
    return;
  }
  console.error('Server API error:', err);
  res.status(500).json({ error: 'Terjadi kesalahan pada server saat mengakses GitHub.' });
}

// 1. GitHub OAuth authorize URL
app.get('/api/auth/url', (_req, res) => {
  const clientId = process.env['GITHUB_CLIENT_ID'];
  const clientSecret = process.env['GITHUB_CLIENT_SECRET'];
  if (!clientId || !clientSecret) {
    res.status(500).json({
      error:
        'GITHUB_CLIENT_ID dan GITHUB_CLIENT_SECRET belum diatur di Settings > Secrets.',
      configured: false,
    });
    return;
  }

  const { state, nonce } = createOAuthState();
  res.cookie(STATE_COOKIE_NAME, nonce, {
    ...STATE_COOKIE_BASE,
    maxAge: 10 * 60 * 1000,
  });

  const params = new URLSearchParams({
    client_id: clientId,
    redirect_uri: getRedirectUri('/auth/callback'),
    response_type: 'code',
    scope: GITHUB_SCOPE,
    state,
  });

  res.json({ url: `${GITHUB_AUTHORIZE_URL}?${params.toString()}` });
});

// 2. OAuth callback handler (with and without trailing slash)
app.get(['/auth/callback', '/auth/callback/'], async (req, res) => {
  const error = typeof req.query['error'] === 'string' ? req.query['error'] : undefined;
  const code = typeof req.query['code'] === 'string' ? req.query['code'] : undefined;
  const state = typeof req.query['state'] === 'string' ? req.query['state'] : undefined;
  const stateNonce = req.cookies?.[STATE_COOKIE_NAME] as string | undefined;

  res.clearCookie(STATE_COOKIE_NAME, STATE_COOKIE_BASE);

  if (error || !code || !consumeOAuthState(state, stateNonce)) {
    res
      .status(400)
      .type('html')
      .send(renderOAuthCallbackHtml(false, error || 'State OAuth tidak valid atau kadaluarsa.'));
    return;
  }

  try {
    const tokenResp = await fetch(GITHUB_TOKEN_URL, {
      method: 'POST',
      headers: {
        Accept: 'application/json',
        'Content-Type': 'application/x-www-form-urlencoded',
      },
      body: new URLSearchParams({
        grant_type: 'authorization_code',
        client_id: process.env['GITHUB_CLIENT_ID'] || '',
        client_secret: process.env['GITHUB_CLIENT_SECRET'] || '',
        code,
        redirect_uri: getRedirectUri('/auth/callback'),
      }),
    });

    const tokenData = (await tokenResp.json().catch(() => ({}))) as {
      access_token?: string;
      error?: string;
      error_description?: string;
    };

    if (!tokenResp.ok || !tokenData.access_token) {
      throw new Error(tokenData.error_description || tokenData.error || 'Penukaran token gagal');
    }

    const user = await fetchGitHubUser(tokenData.access_token).catch(() => undefined);
    const sessionId = crypto.randomBytes(32).toString('hex');
    saveSession(sessionId, tokenData.access_token, user);

    res.cookie(SESSION_COOKIE_NAME, sessionId, {
      ...BASE_COOKIE_OPTIONS,
      maxAge: 7 * 24 * 60 * 60 * 1000,
    });
    res.type('html').send(renderOAuthCallbackHtml(true));
  } catch (err) {
    console.error('OAuth callback error:', err);
    res
      .status(500)
      .type('html')
      .send(renderOAuthCallbackHtml(false, 'Penukaran token GitHub gagal.'));
  }
});

// 3. Auth status
app.get('/api/auth/status', async (req, res) => {
  const configured = Boolean(
    process.env['GITHUB_CLIENT_ID'] && process.env['GITHUB_CLIENT_SECRET'],
  );
  const sid = req.cookies?.[SESSION_COOKIE_NAME] as string | undefined;
  const session = getSession(sid);
  if (!session || !sid) {
    res.json({ connected: false, configured, user: null });
    return;
  }

  let user = session.user ?? null;
  if (!user) {
    try {
      user = await fetchGitHubUser(session.accessToken);
      updateSessionUser(sid, user);
    } catch {
      deleteSession(sid);
      res.clearCookie(SESSION_COOKIE_NAME, BASE_COOKIE_OPTIONS);
      res.json({ connected: false, configured, user: null });
      return;
    }
  }

  res.json({ connected: true, configured, user });
});

// 4. Logout (Origin-checked)
app.post('/api/auth/logout', requireAllowedOrigin, (req, res) => {
  const sid = req.cookies?.[SESSION_COOKIE_NAME] as string | undefined;
  deleteSession(sid);
  res.clearCookie(SESSION_COOKIE_NAME, BASE_COOKIE_OPTIONS);
  res.json({ ok: true });
});

// 5. GitHub REST API proxy routes
app.get('/api/github/repos', requireAuth, async (req, res) => {
  try {
    const token = getSessionTokenFromReq(req)!;
    const repos = await listUserRepos(token);
    res.json({ repos });
  } catch (err) {
    handleApiError(res, err);
  }
});

app.get('/api/github/repos/:owner/:repo/branches', requireAuth, async (req, res) => {
  try {
    const token = getSessionTokenFromReq(req)!;
    const owner = assertValidSlug(String(req.params['owner']), 'Owner');
    const repo = assertValidSlug(String(req.params['repo']), 'Repositori');
    const branches = await listBranches(token, owner, repo);
    res.json({ branches });
  } catch (err) {
    handleApiError(res, err);
  }
});

app.post(
  '/api/github/repos/:owner/:repo/branches',
  requireAuth,
  requireAllowedOrigin,
  async (req, res) => {
    try {
      const token = getSessionTokenFromReq(req)!;
      const owner = assertValidSlug(String(req.params['owner']), 'Owner');
      const repo = assertValidSlug(String(req.params['repo']), 'Repositori');
      const newBranch = typeof req.body?.newBranch === 'string' ? req.body.newBranch : '';
      const fromBranch = typeof req.body?.fromBranch === 'string' ? req.body.fromBranch : '';
      const created = await createBranch(token, owner, repo, newBranch, fromBranch);
      res.status(201).json(created);
    } catch (err) {
      handleApiError(res, err);
    }
  },
);

app.get('/api/github/repos/:owner/:repo/tree', requireAuth, async (req, res) => {
  try {
    const token = getSessionTokenFromReq(req)!;
    const owner = assertValidSlug(String(req.params['owner']), 'Owner');
    const repo = assertValidSlug(String(req.params['repo']), 'Repositori');
    const ref = typeof req.query['ref'] === 'string' ? req.query['ref'] : 'main';
    const data = await getRepoTree(token, owner, repo, ref);
    res.json(data);
  } catch (err) {
    handleApiError(res, err);
  }
});

app.get('/api/github/repos/:owner/:repo/file', requireAuth, async (req, res) => {
  try {
    const token = getSessionTokenFromReq(req)!;
    const owner = assertValidSlug(String(req.params['owner']), 'Owner');
    const repo = assertValidSlug(String(req.params['repo']), 'Repositori');
    const filePath = assertValidRepoPath(
      typeof req.query['path'] === 'string' ? req.query['path'] : '',
    );
    const ref = assertValidBranchName(
      typeof req.query['ref'] === 'string' ? req.query['ref'] : 'main',
    );
    const file = await getRepoFile(token, owner, repo, filePath, ref);
    res.json(file);
  } catch (err) {
    handleApiError(res, err);
  }
});

app.post(
  '/api/github/repos/:owner/:repo/commit-batch',
  requireAuth,
  requireAllowedOrigin,
  async (req, res) => {
    try {
      const token = getSessionTokenFromReq(req)!;
      const owner = assertValidSlug(String(req.params['owner']), 'Owner');
      const repo = assertValidSlug(String(req.params['repo']), 'Repositori');
      const branch = typeof req.body?.branch === 'string' ? req.body.branch : '';
      const newBranch =
        typeof req.body?.newBranch === 'string' && req.body.newBranch.trim()
          ? req.body.newBranch.trim()
          : undefined;
      const message = typeof req.body?.message === 'string' ? req.body.message : '';
      const changes = Array.isArray(req.body?.changes) ? req.body.changes : [];

      const result = await commitBatchChanges(token, owner, repo, {
        branch,
        newBranch,
        message,
        changes,
      });
      res.status(201).json(result);
    } catch (err) {
      handleApiError(res, err);
    }
  },
);

app.get('/api/github/repos/:owner/:repo/commits', requireAuth, async (req, res) => {
  try {
    const token = getSessionTokenFromReq(req)!;
    const owner = assertValidSlug(String(req.params['owner']), 'Owner');
    const repo = assertValidSlug(String(req.params['repo']), 'Repositori');
    const ref = typeof req.query['ref'] === 'string' ? req.query['ref'] : 'main';
    const commits = await listCommits(token, owner, repo, ref);
    res.json({ commits });
  } catch (err) {
    handleApiError(res, err);
  }
});

app.post(
  '/api/github/repos/:owner/:repo/pulls',
  requireAuth,
  requireAllowedOrigin,
  async (req, res) => {
    try {
      const token = getSessionTokenFromReq(req)!;
      const owner = assertValidSlug(String(req.params['owner']), 'Owner');
      const repo = assertValidSlug(String(req.params['repo']), 'Repositori');
      const title = typeof req.body?.title === 'string' ? req.body.title : '';
      const body = typeof req.body?.body === 'string' ? req.body.body : '';
      const head = typeof req.body?.head === 'string' ? req.body.head : '';
      const base = typeof req.body?.base === 'string' ? req.body.base : '';

      const pr = await createPullRequest(token, owner, repo, { title, body, head, base });
      res.status(201).json(pr);
    } catch (err) {
      handleApiError(res, err);
    }
  },
);

async function startServer() {
  const port = Number(process.env['PORT'] || 3000);
  if (process.env['NODE_ENV'] !== 'production') {
    const vite = await createViteServer({ server: { middlewareMode: true }, appType: 'spa' });
    app.use(vite.middlewares);
  } else {
    const distPath = path.resolve('dist');
    app.use(express.static(distPath));
    app.get(/.*/, (_req, res) => {
      res.sendFile(path.join(distPath, 'index.html'));
    });
  }
  app.listen(port, '0.0.0.0', () => {
    console.log(`Server listening on http://0.0.0.0:${port}`);
  });
}

startServer();
