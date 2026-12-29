export interface DiffLine {
  type: 'context' | 'add' | 'remove';
  oldLine: number | null;
  newLine: number | null;
  text: string;
}

export interface DiffResult {
  lines: DiffLine[];
  additions: number;
  deletions: number;
  truncated: boolean;
}

const MAX_LCS_CELLS = 250_000;

export function computeLineDiff(original: string, modified: string): DiffResult {
  if (original === modified) {
    return { lines: [], additions: 0, deletions: 0, truncated: false };
  }

  const a = original.length === 0 ? [] : original.replace(/\r\n/g, '\n').split('\n');
  const b = modified.length === 0 ? [] : modified.replace(/\r\n/g, '\n').split('\n');

  // Trim common prefix and suffix to keep LCS compact
  let prefix = 0;
  while (prefix < a.length && prefix < b.length && a[prefix] === b[prefix]) {
    prefix++;
  }

  let aEnd = a.length - 1;
  let bEnd = b.length - 1;
  while (aEnd >= prefix && bEnd >= prefix && a[aEnd] === b[bEnd]) {
    aEnd--;
    bEnd--;
  }

  const midA = a.slice(prefix, aEnd + 1);
  const midB = b.slice(prefix, bEnd + 1);

  const lines: DiffLine[] = [];
  let additions = 0;
  let deletions = 0;

  // Prefix context lines (at most last 3 before change)
  const prefixStart = Math.max(0, prefix - 3);
  for (let i = prefixStart; i < prefix; i++) {
    lines.push({
      type: 'context',
      oldLine: i + 1,
      newLine: i + 1,
      text: a[i],
    });
  }

  let truncated = false;
  if (midA.length * midB.length > MAX_LCS_CELLS) {
    // Fallback linear diff for very large files
    truncated = true;
    for (let i = 0; i < midA.length; i++) {
      lines.push({ type: 'remove', oldLine: prefix + i + 1, newLine: null, text: midA[i] });
      deletions++;
    }
    for (let j = 0; j < midB.length; j++) {
      lines.push({ type: 'add', oldLine: null, newLine: prefix + j + 1, text: midB[j] });
      additions++;
    }
  } else {
    const m = midA.length;
    const n = midB.length;
    const dp: Int32Array[] = Array.from({ length: m + 1 }, () => new Int32Array(n + 1));

    for (let i = m - 1; i >= 0; i--) {
      for (let j = n - 1; j >= 0; j--) {
        if (midA[i] === midB[j]) {
          dp[i][j] = dp[i + 1][j + 1] + 1;
        } else {
          dp[i][j] = dp[i + 1][j] >= dp[i][j + 1] ? dp[i + 1][j] : dp[i][j + 1];
        }
      }
    }

    let i = 0;
    let j = 0;
    while (i < m && j < n) {
      if (midA[i] === midB[j]) {
        lines.push({
          type: 'context',
          oldLine: prefix + i + 1,
          newLine: prefix + j + 1,
          text: midA[i],
        });
        i++;
        j++;
      } else if (dp[i + 1][j] >= dp[i][j + 1]) {
        lines.push({
          type: 'remove',
          oldLine: prefix + i + 1,
          newLine: null,
          text: midA[i],
        });
        deletions++;
        i++;
      } else {
        lines.push({
          type: 'add',
          oldLine: null,
          newLine: prefix + j + 1,
          text: midB[j],
        });
        additions++;
        j++;
      }
    }
    while (i < m) {
      lines.push({
        type: 'remove',
        oldLine: prefix + i + 1,
        newLine: null,
        text: midA[i],
      });
      deletions++;
      i++;
    }
    while (j < n) {
      lines.push({
        type: 'add',
        oldLine: null,
        newLine: prefix + j + 1,
        text: midB[j],
      });
      additions++;
      j++;
    }
  }

  // Suffix context lines (at most first 3 after change)
  const suffixStartA = aEnd + 1;
  const suffixStartB = bEnd + 1;
  const suffixCount = Math.min(3, a.length - suffixStartA);
  for (let k = 0; k < suffixCount; k++) {
    lines.push({
      type: 'context',
      oldLine: suffixStartA + k + 1,
      newLine: suffixStartB + k + 1,
      text: a[suffixStartA + k],
    });
  }

  return { lines, additions, deletions, truncated };
}
