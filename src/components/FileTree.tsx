import { useMemo, useState } from 'react';
import { ChevronDown, ChevronRight, FileCode2, Folder, FolderOpen } from 'lucide-react';
import type { ChangeAction, StagedChange, TreeNode } from '../types';

interface FileTreeNode {
  name: string;
  path: string;
  type: 'tree' | 'blob';
  children: FileTreeNode[];
}

interface FileTreeProps {
  tree: TreeNode[];
  stagedChanges: Record<string, StagedChange>;
  activeFilePath: string | null;
  searchQuery: string;
  onSelectFile: (path: string) => void;
}

function buildHierarchy(
  tree: TreeNode[],
  stagedChanges: Record<string, StagedChange>,
): FileTreeNode[] {
  const root: FileTreeNode = { name: '', path: '', type: 'tree', children: [] };
  const dirMap = new Map<string, FileTreeNode>();
  dirMap.set('', root);

  const ensureDir = (dirPath: string): FileTreeNode => {
    const existing = dirMap.get(dirPath);
    if (existing) return existing;
    const parts = dirPath.split('/');
    const name = parts[parts.length - 1];
    const parentPath = parts.slice(0, -1).join('/');
    const parent = ensureDir(parentPath);
    const node: FileTreeNode = { name, path: dirPath, type: 'tree', children: [] };
    parent.children.push(node);
    dirMap.set(dirPath, node);
    return node;
  };

  const seenPaths = new Set<string>();
  const allFiles: string[] = [];

  for (const item of tree) {
    if (item.type === 'blob') {
      seenPaths.add(item.path);
      allFiles.push(item.path);
    }
  }

  // Include newly created staged files so they appear in the tree immediately
  for (const change of Object.values(stagedChanges)) {
    if (change.action === 'create' && !seenPaths.has(change.path)) {
      allFiles.push(change.path);
    }
  }

  for (const filePath of allFiles) {
    const parts = filePath.split('/');
    const fileName = parts[parts.length - 1];
    const dirPath = parts.slice(0, -1).join('/');
    const parent = ensureDir(dirPath);
    parent.children.push({
      name: fileName,
      path: filePath,
      type: 'blob',
      children: [],
    });
  }

  const sortNodes = (nodes: FileTreeNode[]) => {
    nodes.sort((a, b) => {
      if (a.type !== b.type) return a.type === 'tree' ? -1 : 1;
      return a.name.localeCompare(b.name);
    });
    for (const node of nodes) {
      if (node.children.length > 0) sortNodes(node.children);
    }
  };

  sortNodes(root.children);
  return root.children;
}

const ACTION_LABEL: Record<ChangeAction, { code: string; title: string; className: string }> = {
  create: {
    code: 'A',
    title: 'File baru',
    className: 'text-emerald-700 dark:text-emerald-400',
  },
  update: {
    code: 'M',
    title: 'Diubah',
    className: 'text-amber-700 dark:text-amber-400',
  },
  delete: {
    code: 'D',
    title: 'Akan dihapus',
    className: 'text-red-700 dark:text-red-400',
  },
};

export function FileTree({
  tree,
  stagedChanges,
  activeFilePath,
  searchQuery,
  onSelectFile,
}: FileTreeProps) {
  const [expanded, setExpanded] = useState<Set<string>>(() => new Set(['src', 'app', 'pages', 'components']));

  const normalizedQuery = searchQuery.trim().toLowerCase();

  const hierarchy = useMemo(
    () => buildHierarchy(tree, stagedChanges),
    [tree, stagedChanges],
  );

  const flatMatches = useMemo(() => {
    if (!normalizedQuery) return [];
    const results: string[] = [];
    const seen = new Set<string>();
    for (const node of tree) {
      if (node.type === 'blob' && node.path.toLowerCase().includes(normalizedQuery)) {
        seen.add(node.path);
        results.push(node.path);
      }
    }
    for (const change of Object.values(stagedChanges)) {
      if (
        change.action === 'create' &&
        !seen.has(change.path) &&
        change.path.toLowerCase().includes(normalizedQuery)
      ) {
        results.push(change.path);
      }
    }
    return results.sort((a, b) => a.localeCompare(b));
  }, [tree, stagedChanges, normalizedQuery]);

  const toggleDir = (dirPath: string) => {
    setExpanded((prev) => {
      const next = new Set(prev);
      if (next.has(dirPath)) next.delete(dirPath);
      else next.add(dirPath);
      return next;
    });
  };

  if (normalizedQuery) {
    if (flatMatches.length === 0) {
      return (
        <div className="px-4 py-6 text-xs text-slate-500 dark:text-slate-400">
          Tidak ada file yang cocok dengan &ldquo;{searchQuery}&rdquo;.
        </div>
      );
    }

    return (
      <div className="py-1">
        {flatMatches.map((filePath) => {
          const isActive = activeFilePath === filePath;
          const change = stagedChanges[filePath];
          const status = change ? ACTION_LABEL[change.action] : null;
          return (
            <button
              key={filePath}
              type="button"
              onClick={() => onSelectFile(filePath)}
              className={`flex w-full items-center gap-2 px-3 py-1.5 text-left text-xs transition-colors ${
                isActive
                  ? 'bg-slate-200/80 font-medium text-slate-900 dark:bg-slate-800 dark:text-white'
                  : 'text-slate-700 hover:bg-slate-100 dark:text-slate-300 dark:hover:bg-slate-800/60'
              }`}
            >
              <FileCode2 className="h-3.5 w-3.5 shrink-0 text-slate-400" />
              <span
                className={`min-w-0 flex-1 truncate font-mono ${
                  change?.action === 'delete' ? 'line-through opacity-70' : ''
                }`}
              >
                {filePath}
              </span>
              {status && (
                <span
                  title={status.title}
                  className={`shrink-0 font-mono text-[11px] font-semibold ${status.className}`}
                >
                  {status.code}
                </span>
              )}
            </button>
          );
        })}
      </div>
    );
  }

  const renderNodes = (nodes: FileTreeNode[], depth: number) =>
    nodes.map((node) => {
      if (node.type === 'tree') {
        const isOpen = expanded.has(node.path);
        return (
          <div key={node.path}>
            <button
              type="button"
              onClick={() => toggleDir(node.path)}
              style={{ paddingLeft: `${10 + depth * 12}px` }}
              className="flex w-full items-center gap-1.5 pr-3 py-1.5 text-left text-xs text-slate-700 transition-colors hover:bg-slate-100 dark:text-slate-300 dark:hover:bg-slate-800/60"
            >
              {isOpen ? (
                <ChevronDown className="h-3.5 w-3.5 shrink-0 text-slate-400" />
              ) : (
                <ChevronRight className="h-3.5 w-3.5 shrink-0 text-slate-400" />
              )}
              {isOpen ? (
                <FolderOpen className="h-3.5 w-3.5 shrink-0 text-slate-500 dark:text-slate-400" />
              ) : (
                <Folder className="h-3.5 w-3.5 shrink-0 text-slate-500 dark:text-slate-400" />
              )}
              <span className="min-w-0 flex-1 truncate font-medium">{node.name}</span>
            </button>
            {isOpen && <div>{renderNodes(node.children, depth + 1)}</div>}
          </div>
        );
      }

      const isActive = activeFilePath === node.path;
      const change = stagedChanges[node.path];
      const status = change ? ACTION_LABEL[change.action] : null;
      return (
        <button
          key={node.path}
          type="button"
          onClick={() => onSelectFile(node.path)}
          style={{ paddingLeft: `${26 + depth * 12}px` }}
          className={`flex w-full items-center gap-1.5 pr-3 py-1.5 text-left text-xs transition-colors ${
            isActive
              ? 'bg-slate-200/80 font-medium text-slate-900 dark:bg-slate-800 dark:text-white'
              : 'text-slate-700 hover:bg-slate-100 dark:text-slate-300 dark:hover:bg-slate-800/60'
          }`}
        >
          <FileCode2 className="h-3.5 w-3.5 shrink-0 text-slate-400" />
          <span
            className={`min-w-0 flex-1 truncate font-mono ${
              change?.action === 'delete' ? 'line-through opacity-70' : ''
            }`}
          >
            {node.name}
          </span>
          {status && (
            <span
              title={status.title}
              className={`shrink-0 font-mono text-[11px] font-semibold ${status.className}`}
            >
              {status.code}
            </span>
          )}
        </button>
      );
    });

  if (hierarchy.length === 0) {
    return (
      <div className="px-4 py-6 text-xs text-slate-500 dark:text-slate-400">
        Repositori atau branch ini belum memiliki file.
      </div>
    );
  }

  return <div className="py-1">{renderNodes(hierarchy, 0)}</div>;
}
