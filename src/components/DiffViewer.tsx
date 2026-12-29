import { useMemo } from 'react';
import { computeLineDiff } from '../lib/diff';

interface DiffViewerProps {
  original: string;
  modified: string;
  label?: string;
}

export function DiffViewer({ original, modified, label }: DiffViewerProps) {
  const diff = useMemo(() => computeLineDiff(original, modified), [original, modified]);

  if (original === modified) {
    return (
      <div className="flex flex-1 items-center justify-center p-10 text-sm text-slate-500 dark:text-slate-400">
        Tidak ada perubahan antara versi GitHub dan editor saat ini.
      </div>
    );
  }

  return (
    <div className="flex min-h-0 flex-1 flex-col bg-white dark:bg-slate-950">
      <div className="flex items-center justify-between gap-4 border-b border-slate-200 px-4 py-2 text-xs text-slate-600 dark:border-slate-800 dark:text-slate-400">
        <span className="truncate font-mono">{label || 'Perbandingan perubahan'}</span>
        <div className="flex items-center gap-3 font-mono tabular-nums whitespace-nowrap shrink-0">
          <span className="text-emerald-700 dark:text-emerald-400">+{diff.additions}</span>
          <span className="text-red-700 dark:text-red-400">-{diff.deletions}</span>
          {diff.truncated && (
            <span className="text-amber-700 dark:text-amber-400">Ringkasan cepat</span>
          )}
        </div>
      </div>

      <div className="studio-scroll min-h-0 flex-1 overflow-auto font-mono text-[13px] leading-6">
        <table className="w-full border-collapse">
          <tbody>
            {diff.lines.map((line, idx) => {
              const rowClass =
                line.type === 'add'
                  ? 'bg-emerald-50 text-emerald-950 dark:bg-emerald-950/35 dark:text-emerald-100'
                  : line.type === 'remove'
                    ? 'bg-red-50 text-red-950 dark:bg-red-950/35 dark:text-red-100'
                    : 'text-slate-700 dark:text-slate-300';
              const gutterClass =
                line.type === 'add'
                  ? 'text-emerald-700/80 dark:text-emerald-400/80'
                  : line.type === 'remove'
                    ? 'text-red-700/80 dark:text-red-400/80'
                    : 'text-slate-400 dark:text-slate-600';
              const marker = line.type === 'add' ? '+' : line.type === 'remove' ? '-' : ' ';

              return (
                <tr key={idx} className={rowClass}>
                  <td
                    className={`w-12 select-none px-2 text-right tabular-nums ${gutterClass}`}
                  >
                    {line.oldLine ?? ''}
                  </td>
                  <td
                    className={`w-12 select-none px-2 text-right tabular-nums ${gutterClass}`}
                  >
                    {line.newLine ?? ''}
                  </td>
                  <td className={`w-6 select-none text-center font-semibold ${gutterClass}`}>
                    {marker}
                  </td>
                  <td className="whitespace-pre pr-4">{line.text || ' '}</td>
                </tr>
              );
            })}
          </tbody>
        </table>
      </div>
    </div>
  );
}
