package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.BuildConfig
import com.example.data.BranchSummary
import com.example.data.BulkReplaceResult
import com.example.data.ChangeAction
import com.example.data.CommitSummary
import com.example.data.DeviceCodeResponse
import com.example.data.FileContent
import com.example.data.GitHubApiClient
import com.example.data.GitHubApiException
import com.example.data.GitHubUser
import com.example.data.GitHubValidators
import com.example.data.PushSuccessInfo
import com.example.data.RepoSummary
import com.example.data.SecureTokenStore
import com.example.data.StagedChange
import com.example.data.TreeNode
import com.example.data.TreeNodeType
import com.example.data.WorkspaceTab
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed interface PendingSwitch {
    data class Repo(val repo: RepoSummary) : PendingSwitch
    data class Branch(val branch: String) : PendingSwitch
}

data class MainUiState(
    val darkMode: Boolean = false,
    val authLoading: Boolean = true,
    val connected: Boolean = false,
    val oauthClientConfigured: Boolean = false,
    val user: GitHubUser? = null,
    val connecting: Boolean = false,
    val connectError: String? = null,
    val deviceCode: DeviceCodeResponse? = null,
    val activeTab: WorkspaceTab = WorkspaceTab.EDITOR,
    val repos: List<RepoSummary> = emptyList(),
    val reposLoading: Boolean = false,
    val activeRepo: RepoSummary? = null,
    val branches: List<BranchSummary> = emptyList(),
    val activeBranch: String = "",
    val tree: List<TreeNode> = emptyList(),
    val treeTruncated: Boolean = false,
    val treeLoading: Boolean = false,
    val treeSearch: String = "",
    val fileCache: Map<String, FileContent> = emptyMap(),
    val activeFilePath: String? = null,
    val fileLoading: Boolean = false,
    val fileError: String? = null,
    val stagedChanges: Map<String, StagedChange> = emptyMap(),
    val commits: List<CommitSummary> = emptyList(),
    val commitsLoading: Boolean = false,
    val globalError: String? = null,
    val pendingSwitch: PendingSwitch? = null,
    val lastPushSuccess: PushSuccessInfo? = null,
    val showNewFileModal: Boolean = false,
    val showNewBranchModal: Boolean = false,
    val showBulkReplaceModal: Boolean = false,
    val showFileDrawer: Boolean = false
) {
    val stagedList: List<StagedChange> get() = stagedChanges.values.toList()
    val textLoadedCount: Int get() = fileCache.values.count { !it.isBinary }
    val activeFileOriginal: String
        get() {
            val path = activeFilePath ?: return ""
            return if (stagedChanges[path]?.action == ChangeAction.CREATE) {
                ""
            } else {
                fileCache[path]?.content.orEmpty()
            }
        }
    val activeFileCurrent: String
        get() {
            val path = activeFilePath ?: return ""
            return stagedChanges[path]?.content ?: fileCache[path]?.content.orEmpty()
        }
    val activeFileMeta: FileContent? get() = activeFilePath?.let { fileCache[it] }
    val activeStagedChange: StagedChange? get() = activeFilePath?.let { stagedChanges[it] }
}

class KendaliRepoViewModel(application: Application) : AndroidViewModel(application) {
    private val tokenStore = SecureTokenStore(application)
    private val api = GitHubApiClient()
    private val oauthClientId: String = BuildConfig.GITHUB_CLIENT_ID.trim()
        .takeUnless { it.isEmpty() || it == "GITHUB_CLIENT_ID_DEFAULT_VALUE" }
        .orEmpty()

    private val _uiState = MutableStateFlow(
        MainUiState(
            darkMode = tokenStore.isDarkMode(),
            oauthClientConfigured = oauthClientId.isNotEmpty()
        )
    )
    val uiState: StateFlow<MainUiState> = _uiState.asStateFlow()

    private var activeToken: String? = null
    private var devicePollJob: Job? = null

    init {
        checkSavedSession()
    }

    fun toggleDarkMode() {
        val next = !_uiState.value.darkMode
        tokenStore.setDarkMode(next)
        _uiState.update { it.copy(darkMode = next) }
    }

    fun setActiveTab(tab: WorkspaceTab) {
        _uiState.update { it.copy(activeTab = tab) }
    }

    fun setTreeSearch(query: String) {
        _uiState.update { it.copy(treeSearch = query) }
    }

    fun dismissGlobalError() {
        _uiState.update { it.copy(globalError = null) }
    }

    fun clearConnectError() {
        _uiState.update { it.copy(connectError = null) }
    }

    fun setShowNewFileModal(show: Boolean) {
        _uiState.update { it.copy(showNewFileModal = show) }
    }

    fun setShowNewBranchModal(show: Boolean) {
        _uiState.update { it.copy(showNewBranchModal = show) }
    }

    fun setShowBulkReplaceModal(show: Boolean) {
        _uiState.update { it.copy(showBulkReplaceModal = show) }
    }

    fun setShowFileDrawer(show: Boolean) {
        _uiState.update { it.copy(showFileDrawer = show) }
    }

    fun dismissPushSuccess() {
        _uiState.update { it.copy(lastPushSuccess = null) }
    }

    private fun checkSavedSession() {
        viewModelScope.launch {
            _uiState.update { it.copy(authLoading = true) }
            val saved = tokenStore.getToken()
            if (saved.isNullOrBlank()) {
                _uiState.update { it.copy(authLoading = false, connected = false, user = null) }
                return@launch
            }
            try {
                val user = api.fetchUser(saved)
                activeToken = saved
                _uiState.update {
                    it.copy(
                        authLoading = false,
                        connected = true,
                        user = user,
                        connectError = null
                    )
                }
                loadRepos()
            } catch (_: Exception) {
                tokenStore.clearToken()
                activeToken = null
                _uiState.update {
                    it.copy(
                        authLoading = false,
                        connected = false,
                        user = null
                    )
                }
            }
        }
    }

    fun connectWithToken(rawToken: String) {
        val token = rawToken.trim()
        if (token.isEmpty()) {
            _uiState.update { it.copy(connectError = "Masukkan Personal Access Token GitHub.") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(connecting = true, connectError = null) }
            try {
                val user = api.fetchUser(token)
                tokenStore.saveToken(token)
                activeToken = token
                _uiState.update {
                    it.copy(
                        connecting = false,
                        connected = true,
                        user = user,
                        deviceCode = null,
                        connectError = null,
                        activeTab = WorkspaceTab.EDITOR
                    )
                }
                loadRepos()
            } catch (err: Exception) {
                val msg = if (err is GitHubApiException && err.status == 401) {
                    "Token GitHub tidak valid atau tidak memiliki izin akses."
                } else {
                    err.message ?: "Tidak dapat menghubungkan akun GitHub saat ini."
                }
                _uiState.update { it.copy(connecting = false, connectError = msg) }
            }
        }
    }

    fun startOAuthDeviceFlow() {
        if (oauthClientId.isEmpty()) {
            _uiState.update {
                it.copy(
                    connectError = "GITHUB_CLIENT_ID belum diatur di Secrets. Gunakan tab Token Akses (PAT) untuk terhubung langsung."
                )
            }
            return
        }
        devicePollJob?.cancel()
        viewModelScope.launch {
            _uiState.update { it.copy(connecting = true, connectError = null, deviceCode = null) }
            try {
                val codeResp = api.requestDeviceCode(oauthClientId)
                _uiState.update { it.copy(deviceCode = codeResp) }
                startPollingDeviceToken(codeResp)
            } catch (err: Exception) {
                _uiState.update {
                    it.copy(
                        connecting = false,
                        connectError = err.message ?: "Gagal memulai koneksi OAuth GitHub."
                    )
                }
            }
        }
    }

    fun cancelOAuthDeviceFlow() {
        devicePollJob?.cancel()
        devicePollJob = null
        _uiState.update { it.copy(connecting = false, deviceCode = null) }
    }

    private fun startPollingDeviceToken(codeResp: DeviceCodeResponse) {
        devicePollJob?.cancel()
        devicePollJob = viewModelScope.launch {
            var intervalSeconds = maxOf(5, codeResp.interval)
            val deadlineMs = System.currentTimeMillis() + codeResp.expiresIn * 1000L
            while (System.currentTimeMillis() < deadlineMs) {
                delay(intervalSeconds * 1000L)
                when (val result = api.pollDeviceAccessToken(oauthClientId, codeResp.deviceCode)) {
                    is GitHubApiClient.DevicePollResult.Success -> {
                        try {
                            val user = api.fetchUser(result.accessToken)
                            tokenStore.saveToken(result.accessToken)
                            activeToken = result.accessToken
                            _uiState.update {
                                it.copy(
                                    connecting = false,
                                    connected = true,
                                    user = user,
                                    deviceCode = null,
                                    connectError = null,
                                    activeTab = WorkspaceTab.EDITOR
                                )
                            }
                            loadRepos()
                        } catch (err: Exception) {
                            _uiState.update {
                                it.copy(
                                    connecting = false,
                                    deviceCode = null,
                                    connectError = err.message ?: "Gagal mengambil profil GitHub."
                                )
                            }
                        }
                        return@launch
                    }

                    GitHubApiClient.DevicePollResult.Pending -> continue
                    GitHubApiClient.DevicePollResult.SlowDown -> intervalSeconds += 5
                    is GitHubApiClient.DevicePollResult.Error -> {
                        _uiState.update {
                            it.copy(
                                connecting = false,
                                deviceCode = null,
                                connectError = result.message
                            )
                        }
                        return@launch
                    }
                }
            }
            _uiState.update {
                it.copy(
                    connecting = false,
                    deviceCode = null,
                    connectError = "Waktu otorisasi OAuth habis. Silakan coba kembali."
                )
            }
        }
    }

    fun logout() {
        devicePollJob?.cancel()
        devicePollJob = null
        tokenStore.clearToken()
        activeToken = null
        _uiState.update {
            MainUiState(
                darkMode = it.darkMode,
                authLoading = false,
                connected = false,
                oauthClientConfigured = oauthClientId.isNotEmpty()
            )
        }
    }

    fun loadRepos() {
        val token = activeToken ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(reposLoading = true, globalError = null) }
            try {
                val list = api.listUserRepos(token)
                _uiState.update { it.copy(repos = list, reposLoading = false) }
                if (list.isNotEmpty()) {
                    applyRepoSelection(list.first())
                } else {
                    _uiState.update { it.copy(activeRepo = null, activeTab = WorkspaceTab.REPOS) }
                }
            } catch (err: Exception) {
                _uiState.update {
                    it.copy(
                        reposLoading = false,
                        globalError = err.message ?: "Gagal memuat daftar repositori GitHub."
                    )
                }
            }
        }
    }

    fun refreshTreeAndCommits() {
        val state = _uiState.value
        val repo = state.activeRepo ?: return
        if (state.activeBranch.isBlank()) return
        viewModelScope.launch {
            loadRepoTreeAndCommits(repo, state.activeBranch)
        }
    }

    private suspend fun loadRepoTreeAndCommits(repo: RepoSummary, branch: String) {
        val token = activeToken ?: return
        _uiState.update { it.copy(treeLoading = true, commitsLoading = true, globalError = null) }
        try {
            val treeDeferred = viewModelScope.async {
                api.getRepoTree(token, repo.owner.login, repo.name, branch)
            }
            val commitsDeferred = viewModelScope.async {
                api.listCommits(token, repo.owner.login, repo.name, branch)
            }
            val treeRes = treeDeferred.await()
            val commitsRes = commitsDeferred.await()
            _uiState.update {
                it.copy(
                    tree = treeRes.tree,
                    treeTruncated = treeRes.truncated,
                    commits = commitsRes,
                    treeLoading = false,
                    commitsLoading = false
                )
            }
        } catch (err: Exception) {
            _uiState.update {
                it.copy(
                    treeLoading = false,
                    commitsLoading = false,
                    globalError = err.message ?: "Gagal memuat struktur file dari GitHub."
                )
            }
        }
    }

    private fun applyRepoSelection(repo: RepoSummary) {
        val token = activeToken ?: return
        val defaultBranch = repo.defaultBranch.ifBlank { "main" }
        _uiState.update {
            it.copy(
                activeRepo = repo,
                fileCache = emptyMap(),
                stagedChanges = emptyMap(),
                activeFilePath = null,
                fileError = null,
                tree = emptyList(),
                treeTruncated = false,
                commits = emptyList(),
                treeSearch = "",
                activeTab = WorkspaceTab.EDITOR,
                activeBranch = defaultBranch,
                branches = emptyList(),
                lastPushSuccess = null
            )
        }
        viewModelScope.launch {
            try {
                val branches = api.listBranches(token, repo.owner.login, repo.name)
                val chosen = branches.find { it.name == defaultBranch }?.name
                    ?: branches.firstOrNull()?.name
                    ?: defaultBranch
                _uiState.update { it.copy(branches = branches, activeBranch = chosen) }
                loadRepoTreeAndCommits(repo, chosen)
            } catch (err: Exception) {
                _uiState.update {
                    it.copy(globalError = err.message ?: "Gagal memuat informasi branch repositori.")
                }
            }
        }
    }

    private fun applyBranchSelection(repo: RepoSummary, branch: String) {
        _uiState.update {
            it.copy(
                activeBranch = branch,
                fileCache = emptyMap(),
                stagedChanges = emptyMap(),
                activeFilePath = null,
                fileError = null,
                lastPushSuccess = null
            )
        }
        viewModelScope.launch {
            loadRepoTreeAndCommits(repo, branch)
        }
    }

    fun requestSelectRepo(repo: RepoSummary) {
        val state = _uiState.value
        if (state.activeRepo?.id == repo.id) {
            _uiState.update { it.copy(activeTab = WorkspaceTab.EDITOR) }
            return
        }
        if (state.stagedChanges.isNotEmpty()) {
            _uiState.update { it.copy(pendingSwitch = PendingSwitch.Repo(repo)) }
            return
        }
        applyRepoSelection(repo)
    }

    fun requestSelectBranch(branch: String) {
        val state = _uiState.value
        val repo = state.activeRepo ?: return
        if (branch == state.activeBranch) return
        if (state.stagedChanges.isNotEmpty()) {
            _uiState.update { it.copy(pendingSwitch = PendingSwitch.Branch(branch)) }
            return
        }
        applyBranchSelection(repo, branch)
    }

    fun cancelPendingSwitch() {
        _uiState.update { it.copy(pendingSwitch = null) }
    }

    fun confirmPendingSwitch() {
        val state = _uiState.value
        val target = state.pendingSwitch ?: return
        _uiState.update { it.copy(pendingSwitch = null) }
        when (target) {
            is PendingSwitch.Repo -> applyRepoSelection(target.repo)
            is PendingSwitch.Branch -> {
                val repo = state.activeRepo ?: return
                applyBranchSelection(repo, target.branch)
            }
        }
    }

    fun selectFile(filePath: String) {
        val state = _uiState.value
        val repo = state.activeRepo ?: return
        val token = activeToken ?: return

        _uiState.update {
            it.copy(
                activeFilePath = filePath,
                activeTab = WorkspaceTab.EDITOR,
                showFileDrawer = false,
                fileError = null
            )
        }

        if (state.stagedChanges[filePath]?.action == ChangeAction.CREATE) return
        if (state.fileCache.containsKey(filePath)) return

        viewModelScope.launch {
            _uiState.update { it.copy(fileLoading = true) }
            try {
                val file = api.getRepoFile(
                    token = token,
                    owner = repo.owner.login,
                    repo = repo.name,
                    filePath = filePath,
                    branch = state.activeBranch
                )
                _uiState.update {
                    it.copy(
                        fileCache = it.fileCache + (filePath to file),
                        fileLoading = false
                    )
                }
            } catch (err: Exception) {
                _uiState.update {
                    it.copy(
                        fileLoading = false,
                        fileError = err.message ?: "Gagal membaca isi file dari GitHub."
                    )
                }
            }
        }
    }

    fun updateActiveFileContent(newContent: String) {
        _uiState.update { state ->
            val path = state.activeFilePath ?: return@update state
            val existing = state.stagedChanges[path]
            if (existing?.action == ChangeAction.CREATE) {
                return@update state.copy(
                    stagedChanges = state.stagedChanges + (path to existing.copy(content = newContent))
                )
            }
            val original = state.fileCache[path]?.content.orEmpty()
            val updatedMap = if (newContent == original) {
                state.stagedChanges - path
            } else {
                state.stagedChanges + (
                    path to StagedChange(
                        path = path,
                        action = ChangeAction.UPDATE,
                        originalContent = original,
                        content = newContent
                    )
                    )
            }
            state.copy(stagedChanges = updatedMap)
        }
    }

    fun discardChange(path: String) {
        _uiState.update { state ->
            val target = state.stagedChanges[path]
            val nextActive = if (target?.action == ChangeAction.CREATE && state.activeFilePath == path) {
                null
            } else {
                state.activeFilePath
            }
            state.copy(
                stagedChanges = state.stagedChanges - path,
                activeFilePath = nextActive
            )
        }
    }

    fun discardAllChanges() {
        _uiState.update { state ->
            val nextActive = if (
                state.activeFilePath != null &&
                state.stagedChanges[state.activeFilePath]?.action == ChangeAction.CREATE
            ) {
                null
            } else {
                state.activeFilePath
            }
            state.copy(stagedChanges = emptyMap(), activeFilePath = nextActive)
        }
    }

    fun deleteFile(path: String) {
        val state = _uiState.value
        val existing = state.stagedChanges[path]
        if (existing?.action == ChangeAction.CREATE) {
            discardChange(path)
            return
        }
        val original = state.fileCache[path]?.content.orEmpty()
        _uiState.update {
            it.copy(
                stagedChanges = it.stagedChanges + (
                    path to StagedChange(
                        path = path,
                        action = ChangeAction.DELETE,
                        originalContent = original,
                        content = ""
                    )
                    )
            )
        }
    }

    fun createNewFile(rawPath: String, initialContent: String = ""): String? {
        val cleaned = try {
            GitHubValidators.assertValidRepoPath(rawPath)
        } catch (err: GitHubApiException) {
            return err.message
        }
        val state = _uiState.value
        val existsInTree = state.tree.any { it.type == TreeNodeType.BLOB && it.path == cleaned }
        if (existsInTree) {
            selectFile(cleaned)
            return null
        }
        _uiState.update {
            it.copy(
                stagedChanges = it.stagedChanges + (
                    cleaned to StagedChange(
                        path = cleaned,
                        action = ChangeAction.CREATE,
                        originalContent = "",
                        content = initialContent
                    )
                    ),
                activeFilePath = cleaned,
                activeTab = WorkspaceTab.EDITOR,
                showFileDrawer = false
            )
        }
        return null
    }

    suspend fun createNewBranch(newBranchName: String): Result<Unit> {
        val state = _uiState.value
        val repo = state.activeRepo ?: return Result.failure(IllegalStateException("Repositori belum dipilih."))
        val token = activeToken ?: return Result.failure(IllegalStateException("Belum terhubung ke GitHub."))
        return try {
            val (createdName, _) = api.createBranch(
                token = token,
                owner = repo.owner.login,
                repo = repo.name,
                newBranch = newBranchName,
                fromBranch = state.activeBranch
            )
            val updatedBranches = api.listBranches(token, repo.owner.login, repo.name)
            _uiState.update { it.copy(branches = updatedBranches) }
            applyBranchSelection(repo, createdName)
            Result.success(Unit)
        } catch (err: Exception) {
            Result.failure(err)
        }
    }

    fun bulkReplace(findText: String, replaceText: String): BulkReplaceResult {
        if (findText.isEmpty()) return BulkReplaceResult(0, 0)
        val state = _uiState.value
        var filesChanged = 0
        var totalMatches = 0
        val updates = mutableMapOf<String, StagedChange>()

        for ((path, file) in state.fileCache) {
            if (file.isBinary) continue
            val existing = state.stagedChanges[path]
            if (existing?.action == ChangeAction.DELETE) continue
            val current = existing?.content ?: file.content
            val parts = current.split(findText)
            val count = parts.size - 1
            if (count > 0) {
                filesChanged++
                totalMatches += count
                updates[path] = StagedChange(
                    path = path,
                    action = if (existing?.action == ChangeAction.CREATE) ChangeAction.CREATE else ChangeAction.UPDATE,
                    originalContent = file.content,
                    content = parts.joinToString(replaceText)
                )
            }
        }

        for ((path, change) in state.stagedChanges) {
            if (change.action != ChangeAction.CREATE || updates.containsKey(path)) continue
            val parts = change.content.split(findText)
            val count = parts.size - 1
            if (count > 0) {
                filesChanged++
                totalMatches += count
                updates[path] = change.copy(content = parts.joinToString(replaceText))
            }
        }

        if (filesChanged > 0) {
            _uiState.update { it.copy(stagedChanges = it.stagedChanges + updates) }
        }
        return BulkReplaceResult(filesChanged = filesChanged, totalMatches = totalMatches)
    }

    suspend fun commitAndPush(
        message: String,
        newBranch: String?,
        openPr: Boolean,
        prTitle: String,
        prBody: String
    ): Result<PushSuccessInfo> {
        val state = _uiState.value
        val repo = state.activeRepo
            ?: return Result.failure(IllegalStateException("Tidak ada repositori yang aktif."))
        val token = activeToken
            ?: return Result.failure(IllegalStateException("Silakan hubungkan akun GitHub terlebih dahulu."))

        return try {
            val commitRes = api.commitBatchChanges(
                token = token,
                owner = repo.owner.login,
                repo = repo.name,
                branch = state.activeBranch,
                newBranch = newBranch?.trim()?.takeIf { it.isNotEmpty() },
                message = message,
                changes = state.stagedList
            )

            var prUrl: String? = null
            var prNumber: Int? = null
            if (!newBranch.isNullOrBlank() && openPr && commitRes.branch != state.activeBranch) {
                val pr = api.createPullRequest(
                    token = token,
                    owner = repo.owner.login,
                    repo = repo.name,
                    title = prTitle.trim().ifEmpty { message.trim() },
                    body = prBody.trim(),
                    head = commitRes.branch,
                    base = state.activeBranch
                )
                prUrl = pr.htmlUrl
                prNumber = pr.number
            }

            val branches = api.listBranches(token, repo.owner.login, repo.name)
            val nextBranch = if (!newBranch.isNullOrBlank()) commitRes.branch else state.activeBranch
            val success = PushSuccessInfo(
                commitUrl = commitRes.htmlUrl,
                branch = commitRes.branch,
                prUrl = prUrl,
                prNumber = prNumber
            )
            _uiState.update {
                it.copy(
                    branches = branches,
                    activeBranch = nextBranch,
                    fileCache = emptyMap(),
                    stagedChanges = emptyMap(),
                    activeFilePath = null,
                    lastPushSuccess = success
                )
            }
            loadRepoTreeAndCommits(repo, nextBranch)
            Result.success(success)
        } catch (err: Exception) {
            Result.failure(err)
        }
    }

    override fun onCleared() {
        devicePollJob?.cancel()
        super.onCleared()
    }
}
