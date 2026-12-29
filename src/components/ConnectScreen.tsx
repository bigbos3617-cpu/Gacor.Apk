import { useEffect, useRef, useState } from 'react';
import { Check, Copy, ExternalLink, GitBranch, GitCommitHorizontal, FolderTree, AlertCircle } from 'lucide-react';
import { fetchAuthStatus, fetchAuthUrl } from '../lib/api';
import { isTrustedOAuthOrigin } from '../lib/oauthOrigin';

interface ConnectScreenProps {
  configured: boolean;
  onConnected: () => void;
}

export function ConnectScreen({ configured, onConnected }: ConnectScreenProps) {
  const [connecting, setConnecting] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [copiedKey, setCopiedKey] = useState<string | null>(null);
  const popupRef = useRef<Window | null>(null);
  const pollTimerRef = useRef<number | null>(null);

  const callbackUrl =
    typeof window !== 'undefined' ? `${window.location.origin}/auth/callback` : '';

  const stopPolling = () => {
    if (pollTimerRef.current !== null) {
      window.clearInterval(pollTimerRef.current);
      pollTimerRef.current = null;
    }
  };

  useEffect(() => {
    const handleMessage = (event: MessageEvent) => {
      if (!isTrustedOAuthOrigin(event.origin)) return;
      if (!popupRef.current || event.source !== popupRef.current) return;
      if (event.data?.type === 'OAUTH_AUTH_SUCCESS') {
        stopPolling();
        popupRef.current = null;
        setConnecting(false);
        setError(null);
        onConnected();
      } else if (event.data?.type === 'OAUTH_AUTH_ERROR') {
        stopPolling();
        popupRef.current = null;
        setConnecting(false);
        setError(event.data.error || 'Autentikasi GitHub gagal.');
      }
    };

    window.addEventListener('message', handleMessage);
    return () => {
      window.removeEventListener('message', handleMessage);
      stopPolling();
    };
  }, [onConnected]);

  const handleConnect = async () => {
    setError(null);
    setConnecting(true);
    try {
      const { url } = await fetchAuthUrl();
      const popup = window.open(url, 'github_oauth_popup', 'width=600,height=720');
      if (!popup) {
        setConnecting(false);
        setError('Popup diblokir browser. Izinkan popup untuk situs ini lalu coba kembali.');
        return;
      }

      popupRef.current = popup;
      stopPolling();
      pollTimerRef.current = window.setInterval(async () => {
        if (!popup.closed) return;
        stopPolling();
        popupRef.current = null;
        setConnecting(false);
        try {
          const status = await fetchAuthStatus();
          if (status.connected) {
            onConnected();
          }
        } catch {
          // Ignore transient status check failure on manual close
        }
      }, 500);
    } catch (err) {
      setConnecting(false);
      setError(
        err instanceof Error
          ? err.message
          : 'Tidak dapat memulai koneksi GitHub saat ini.',
      );
    }
  };

  const copyValue = async (key: string, value: string) => {
    try {
      await navigator.clipboard.writeText(value);
      setCopiedKey(key);
      window.setTimeout(() => setCopiedKey(null), 1800);
    } catch {
      setError('Gagal menyalin teks ke clipboard.');
    }
  };

  return (
    <main className="mx-auto flex w-full max-w-[1120px] flex-1 flex-col justify-center px-6 py-14 lg:py-20">
      <div className="grid grid-cols-1 items-stretch gap-12 lg:grid-cols-12">
        {/* Left editorial hero */}
        <section className="flex flex-col justify-center lg:col-span-7">
          <p className="mb-4 text-xs font-medium text-slate-500 dark:text-slate-400">
            Ruang kerja repositori GitHub
          </p>
          <h1
            className="max-w-xl text-4xl font-semibold tracking-tight text-slate-900 dark:text-slate-50 sm:text-5xl"
            style={{ textWrap: 'balance', lineHeight: 1.08 }}
          >
            Kendalikan seluruh kode proyek Anda langsung dari GitHub
          </h1>
          <p className="mt-5 max-w-xl text-base leading-relaxed text-slate-600 dark:text-slate-300">
            Telusuri struktur file, ubah banyak file sekaligus, tinjau perbedaan baris demi
            baris, lalu kirim seluruh perubahan dalam satu commit atomik atau Pull Request
            langsung ke repositori GitHub Anda.
          </p>

          <div className="mt-8 flex flex-wrap items-center gap-4">
            <button
              type="button"
              onClick={handleConnect}
              disabled={connecting}
              className="inline-flex min-h-[44px] items-center justify-center gap-2 rounded-lg bg-slate-900 px-5 py-2.5 text-sm font-medium text-white transition-colors hover:bg-slate-800 focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-blue-600 disabled:cursor-not-allowed disabled:opacity-60 dark:bg-slate-100 dark:text-slate-900 dark:hover:bg-white whitespace-nowrap shrink-0"
            >
              {connecting ? 'Menghubungkan ke GitHub...' : 'Hubungkan Akun GitHub'}
            </button>
            <a
              href="https://github.com/settings/developers"
              target="_blank"
              rel="noopener noreferrer"
              className="inline-flex min-h-[44px] items-center gap-1.5 text-sm font-medium text-slate-700 underline decoration-slate-300 underline-offset-4 transition-colors hover:text-slate-900 hover:decoration-slate-600 dark:text-slate-300 dark:decoration-slate-600 dark:hover:text-white whitespace-nowrap shrink-0"
            >
              <span>Buka Pengaturan OAuth GitHub</span>
              <ExternalLink className="h-3.5 w-3.5" />
            </a>
          </div>

          {error && (
            <div
              role="alert"
              className="mt-5 flex max-w-xl items-start gap-2.5 rounded-lg border border-red-200 bg-red-50 px-4 py-3 text-sm text-red-800 dark:border-red-900/60 dark:bg-red-950/40 dark:text-red-200"
            >
              <AlertCircle className="mt-0.5 h-4 w-4 shrink-0" />
              <span>{error}</span>
            </div>
          )}

          {/* Clean feature list with hairline dividers */}
          <dl className="mt-12 grid grid-cols-1 gap-6 border-t border-slate-200 pt-8 sm:grid-cols-3 dark:border-slate-800">
            <div>
              <dt className="flex items-center gap-2 text-sm font-semibold text-slate-900 dark:text-slate-100">
                <FolderTree className="h-4 w-4 text-slate-500 dark:text-slate-400" />
                <span>Manajemen File</span>
              </dt>
              <dd className="mt-1.5 text-sm leading-relaxed text-slate-600 dark:text-slate-400">
                Baca, buat, perbarui, hapus, dan lakukan ganti teks massal di seluruh cabang.
              </dd>
            </div>
            <div>
              <dt className="flex items-center gap-2 text-sm font-semibold text-slate-900 dark:text-slate-100">
                <GitCommitHorizontal className="h-4 w-4 text-slate-500 dark:text-slate-400" />
                <span>Commit Atomik</span>
              </dt>
              <dd className="mt-1.5 text-sm leading-relaxed text-slate-600 dark:text-slate-400">
                Tinjau diff setiap file dan dorong semua perubahan dalam satu commit rapi.
              </dd>
            </div>
            <div>
              <dt className="flex items-center gap-2 text-sm font-semibold text-slate-900 dark:text-slate-100">
                <GitBranch className="h-4 w-4 text-slate-500 dark:text-slate-400" />
                <span>Branch & PR</span>
              </dt>
              <dd className="mt-1.5 text-sm leading-relaxed text-slate-600 dark:text-slate-400">
                Buat branch baru untuk perubahan besar dan buka Pull Request langsung.
              </dd>
            </div>
          </dl>
        </section>

        {/* Right OAuth setup panel */}
        <aside className="flex flex-col justify-center lg:col-span-5">
          <div className="rounded-xl border border-slate-200 bg-white p-6 dark:border-slate-800 dark:bg-slate-900">
            <div className="flex items-baseline justify-between gap-4 border-b border-slate-200 pb-4 dark:border-slate-800">
              <h2 className="text-base font-semibold text-slate-900 dark:text-slate-100">
                Panduan Koneksi OAuth GitHub
              </h2>
              <span className="text-xs font-medium text-slate-500 dark:text-slate-400 whitespace-nowrap shrink-0">
                {configured ? 'Kredensial siap' : 'Perlu konfigurasi'}
              </span>
            </div>

            <ol className="mt-5 space-y-5 text-sm text-slate-700 dark:text-slate-300">
              <li>
                <p className="font-medium text-slate-900 dark:text-slate-100">
                  1. Buat OAuth App di GitHub
                </p>
                <p className="mt-1 text-slate-600 dark:text-slate-400">
                  Buka Developer Settings lalu pilih New OAuth App. Masukkan Authorization
                  callback URL berikut:
                </p>
                <div className="mt-2 flex items-center gap-2 rounded-lg border border-slate-200 bg-slate-50 px-3 py-2 dark:border-slate-700 dark:bg-slate-950">
                  <code className="min-w-0 flex-1 truncate font-mono text-xs text-slate-800 dark:text-slate-200">
                    {callbackUrl}
                  </code>
                  <button
                    type="button"
                    onClick={() => copyValue('callback', callbackUrl)}
                    className="inline-flex h-7 w-7 shrink-0 items-center justify-center rounded text-slate-500 transition-colors hover:bg-slate-200 hover:text-slate-900 dark:text-slate-400 dark:hover:bg-slate-800 dark:hover:text-slate-100"
                    aria-label="Salin callback URL"
                    title="Salin callback URL"
                  >
                    {copiedKey === 'callback' ? (
                      <Check className="h-3.5 w-3.5 text-emerald-600 dark:text-emerald-400" />
                    ) : (
                      <Copy className="h-3.5 w-3.5" />
                    )}
                  </button>
                </div>
              </li>

              <li>
                <p className="font-medium text-slate-900 dark:text-slate-100">
                  2. Simpan kredensial di Settings &gt; Secrets
                </p>
                <p className="mt-1 text-slate-600 dark:text-slate-400">
                  Tambahkan dua variabel berikut pada panel Secrets. Token akses GitHub Anda
                  disimpan di sisi server dan tidak pernah dikirim ke browser.
                </p>
                <div className="mt-2 space-y-2">
                  {['GITHUB_CLIENT_ID', 'GITHUB_CLIENT_SECRET'].map((varName) => (
                    <div
                      key={varName}
                      className="flex items-center justify-between gap-2 rounded-lg border border-slate-200 bg-slate-50 px-3 py-2 dark:border-slate-700 dark:bg-slate-950"
                    >
                      <code className="font-mono text-xs text-slate-800 dark:text-slate-200">
                        {varName}
                      </code>
                      <button
                        type="button"
                        onClick={() => copyValue(varName, varName)}
                        className="inline-flex h-7 w-7 shrink-0 items-center justify-center rounded text-slate-500 transition-colors hover:bg-slate-200 hover:text-slate-900 dark:text-slate-400 dark:hover:bg-slate-800 dark:hover:text-slate-100"
                        aria-label={`Salin ${varName}`}
                        title={`Salin ${varName}`}
                      >
                        {copiedKey === varName ? (
                          <Check className="h-3.5 w-3.5 text-emerald-600 dark:text-emerald-400" />
                        ) : (
                          <Copy className="h-3.5 w-3.5" />
                        )}
                      </button>
                    </div>
                  ))}
                </div>
              </li>

              <li>
                <p className="font-medium text-slate-900 dark:text-slate-100">
                  3. Hubungkan dan pilih repositori
                </p>
                <p className="mt-1 text-slate-600 dark:text-slate-400">
                  Klik tombol Hubungkan Akun GitHub untuk memberi izin baca dan tulis ke
                  repositori yang ingin Anda kendalikan.
                </p>
              </li>
            </ol>
          </div>
        </aside>
      </div>
    </main>
  );
}
