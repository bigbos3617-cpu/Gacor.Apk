package com.example.data

data class GitHubUser(
    val id: Long,
    val login: String,
    val name: String?,
    val avatarUrl: String,
    val htmlUrl: String
)

data class RepoOwner(
    val login: String,
    val avatarUrl: String
)

data class RepoPermissions(
    val admin: Boolean = false,
    val push: Boolean = false,
    val pull: Boolean = false
)

data class RepoSummary(
    val id: Long,
    val name: String,
    val fullName: String,
    val owner: RepoOwner,
    val isPrivate: Boolean,
    val description: String?,
    val htmlUrl: String,
    val defaultBranch: String,
    val language: String?,
    val updatedAt: String,
    val pushedAt: String,
    val stargazersCount: Int,
    val size: Int,
    val permissions: RepoPermissions = RepoPermissions()
)

data class BranchSummary(
    val name: String,
    val commitSha: String,
    val isProtected: Boolean
)

enum class TreeNodeType {
    BLOB,
    TREE
}

data class TreeNode(
    val path: String,
    val type: TreeNodeType,
    val sha: String,
    val size: Long? = null
)

data class RepoTreeResult(
    val tree: List<TreeNode>,
    val truncated: Boolean,
    val commitSha: String?
)

data class FileContent(
    val path: String,
    val sha: String,
    val size: Long,
    val content: String,
    val isBinary: Boolean,
    val htmlUrl: String
)

enum class ChangeAction(val code: String, val label: String, val title: String) {
    CREATE("A", "Baru", "File baru"),
    UPDATE("M", "Diubah", "Diubah"),
    DELETE("D", "Dihapus", "Akan dihapus")
}

data class StagedChange(
    val path: String,
    val action: ChangeAction,
    val originalContent: String,
    val content: String
)

data class CommitSummary(
    val sha: String,
    val message: String,
    val authorName: String,
    val authorLogin: String?,
    val authorAvatar: String,
    val date: String,
    val htmlUrl: String
)

data class CommitBatchResult(
    val commitSha: String,
    val branch: String,
    val htmlUrl: String,
    val filesCount: Int
)

data class PullRequestResult(
    val number: Int,
    val htmlUrl: String,
    val title: String
)

data class PushSuccessInfo(
    val commitUrl: String,
    val branch: String,
    val prUrl: String? = null,
    val prNumber: Int? = null
)

data class DeviceCodeResponse(
    val deviceCode: String,
    val userCode: String,
    val verificationUri: String,
    val expiresIn: Int,
    val interval: Int
)

data class BulkReplaceResult(
    val filesChanged: Int,
    val totalMatches: Int
)

enum class DiffLineType {
    CONTEXT,
    ADD,
    REMOVE
}

data class DiffLine(
    val type: DiffLineType,
    val oldLine: Int?,
    val newLine: Int?,
    val text: String
)

data class DiffResult(
    val lines: List<DiffLine>,
    val additions: Int,
    val deletions: Int,
    val truncated: Boolean
)

enum class WorkspaceTab(val label: String) {
    EDITOR("Editor"),
    CHANGES("Perubahan"),
    COMMITS("Riwayat"),
    REPOS("Repositori")
}
