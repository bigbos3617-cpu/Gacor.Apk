export interface GitHubUser {
  id: number;
  login: string;
  name: string | null;
  avatar_url: string;
  html_url: string;
}

export interface AuthStatus {
  connected: boolean;
  configured: boolean;
  user: GitHubUser | null;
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

export interface BranchSummary {
  name: string;
  commit: { sha: string };
  protected: boolean;
}

export interface TreeNode {
  path: string;
  type: 'blob' | 'tree';
  sha: string;
  size?: number;
}

export interface FileContent {
  path: string;
  sha: string;
  size: number;
  content: string;
  isBinary: boolean;
  html_url: string;
}

export type ChangeAction = 'create' | 'update' | 'delete';

export interface StagedChange {
  path: string;
  action: ChangeAction;
  originalContent: string;
  content: string;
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

export type WorkspaceTab = 'editor' | 'changes' | 'commits' | 'repos';
