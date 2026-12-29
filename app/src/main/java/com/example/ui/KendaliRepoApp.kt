package com.example.ui

import androidx.activity.compose.BackHandler

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.CompareArrows
import androidx.compose.material.icons.automirrored.outlined.CompareArrows
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.Menu
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.WorkspaceTab
import com.example.ui.components.BulkReplaceDialog
import com.example.ui.components.ChangesPanel
import com.example.ui.components.CodeEditorPane
import com.example.ui.components.CommitHistoryPanel
import com.example.ui.components.ConnectScreen
import com.example.ui.components.FileTreeSidebar
import com.example.ui.components.NewBranchDialog
import com.example.ui.components.NewFileDialog
import com.example.ui.components.RepoListPanel
import com.example.ui.theme.KendaliRepoTheme
import com.example.ui.theme.LocalStudioColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun KendaliRepoApp(viewModel: KendaliRepoViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    KendaliRepoTheme(darkTheme = state.darkMode) {
        val studio = LocalStudioColors.current
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val isWide = maxWidth >= 840.dp
            val drawerState = rememberDrawerState(
                initialValue = if (state.showFileDrawer) DrawerValue.Open else DrawerValue.Closed
            )

            LaunchedEffect(state.showFileDrawer, isWide) {
                if (!isWide) {
                    if (state.showFileDrawer) drawerState.open() else drawerState.close()
                }
            }
            LaunchedEffect(drawerState.currentValue) {
                if (drawerState.currentValue == DrawerValue.Closed && state.showFileDrawer) {
                    viewModel.setShowFileDrawer(false)
                }
            }

            BackHandler(enabled = !isWide && state.showFileDrawer) {
                viewModel.setShowFileDrawer(false)
            }
            BackHandler(enabled = state.connected && !state.showFileDrawer && state.activeTab != WorkspaceTab.EDITOR) {
                viewModel.setActiveTab(WorkspaceTab.EDITOR)
            }

            val showSidebarOption = state.connected && state.activeRepo != null &&
                (state.activeTab == WorkspaceTab.EDITOR || state.activeTab == WorkspaceTab.CHANGES)

            val sidebarContent: @Composable () -> Unit = {
                val repo = state.activeRepo
                if (repo != null) {
                    FileTreeSidebar(
                        repos = state.repos,
                        activeRepo = repo,
                        branches = state.branches,
                        activeBranch = state.activeBranch,
                        tree = state.tree,
                        treeTruncated = state.treeTruncated,
                        treeLoading = state.treeLoading,
                        searchQuery = state.treeSearch,
                        stagedChanges = state.stagedChanges,
                        activeFilePath = state.activeFilePath,
                        user = state.user,
                        onSelectRepo = viewModel::requestSelectRepo,
                        onSelectBranch = viewModel::requestSelectBranch,
                        onSearchChange = viewModel::setTreeSearch,
                        onSelectFile = viewModel::selectFile,
                        onRefresh = viewModel::refreshTreeAndCommits,
                        onOpenNewBranch = { viewModel.setShowNewBranchModal(true) },
                        onOpenNewFile = { viewModel.setShowNewFileModal(true) },
                        onOpenBulkReplace = { viewModel.setShowBulkReplaceModal(true) },
                        onLogout = viewModel::logout
                    )
                }
            }

            val mainScaffold: @Composable () -> Unit = {
                Scaffold(
                    contentWindowInsets = WindowInsets.safeDrawing,
                    topBar = {
                        Column {
                            TopAppBar(
                                colors = TopAppBarDefaults.topAppBarColors(
                                    containerColor = MaterialTheme.colorScheme.surface,
                                    titleContentColor = MaterialTheme.colorScheme.onSurface
                                ),
                                navigationIcon = {
                                    if (showSidebarOption && !isWide) {
                                        IconButton(
                                            onClick = { viewModel.setShowFileDrawer(!state.showFileDrawer) },
                                            modifier = Modifier.testTag("toggle_file_drawer_button")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.Menu,
                                                contentDescription = "Tampilkan daftar file"
                                            )
                                        }
                                    }
                                },
                                title = {
                                    Text(
                                        text = "KendaliRepo",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                },
                                actions = {
                                    IconButton(
                                        onClick = viewModel::toggleDarkMode,
                                        modifier = Modifier.testTag("toggle_theme_button")
                                    ) {
                                        Icon(
                                            imageVector = if (state.darkMode) {
                                                Icons.Outlined.LightMode
                                            } else {
                                                Icons.Outlined.DarkMode
                                            },
                                            contentDescription = if (state.darkMode) {
                                                "Aktifkan mode terang"
                                            } else {
                                                "Aktifkan mode gelap"
                                            }
                                        )
                                    }
                                    if (state.connected) {
                                        if (state.stagedList.isNotEmpty()) {
                                            Button(
                                                onClick = { viewModel.setActiveTab(WorkspaceTab.CHANGES) },
                                                shape = RoundedCornerShape(8.dp),
                                                modifier = Modifier
                                                    .padding(end = 8.dp)
                                                    .height(40.dp)
                                                    .testTag("top_push_button")
                                            ) {
                                                Text("Push (${state.stagedList.size})")
                                            }
                                        } else {
                                            OutlinedButton(
                                                onClick = viewModel::logout,
                                                shape = RoundedCornerShape(8.dp),
                                                modifier = Modifier
                                                    .padding(end = 8.dp)
                                                    .height(40.dp)
                                                    .testTag("top_logout_button")
                                            ) {
                                                Icon(
                                                    imageVector = Icons.AutoMirrored.Outlined.Logout,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text("Keluar")
                                            }
                                        }
                                    }
                                }
                            )
                            HorizontalDivider(color = studio.border)
                        }
                    },
                    bottomBar = {
                        if (state.connected && !isWide) {
                            Column {
                                HorizontalDivider(color = studio.border)
                                NavigationBar(
                                    containerColor = MaterialTheme.colorScheme.surface
                                ) {
                                    WorkspaceTab.entries.forEach { tab ->
                                        val selected = state.activeTab == tab
                                        val stagedCount = state.stagedList.size
                                        NavigationBarItem(
                                            selected = selected,
                                            onClick = { viewModel.setActiveTab(tab) },
                                            icon = {
                                                val iconVec = when (tab) {
                                                    WorkspaceTab.EDITOR -> if (selected) Icons.Filled.Code else Icons.Outlined.Code
                                                    WorkspaceTab.CHANGES -> if (selected) Icons.AutoMirrored.Filled.CompareArrows else Icons.AutoMirrored.Outlined.CompareArrows
                                                    WorkspaceTab.COMMITS -> if (selected) Icons.Filled.History else Icons.Outlined.History
                                                    WorkspaceTab.REPOS -> if (selected) Icons.Filled.Folder else Icons.Outlined.Folder
                                                }
                                                if (tab == WorkspaceTab.CHANGES && stagedCount > 0) {
                                                    BadgedBox(
                                                        badge = {
                                                            Badge { Text(stagedCount.toString()) }
                                                        }
                                                    ) {
                                                        Icon(iconVec, contentDescription = tab.label)
                                                    }
                                                } else {
                                                    Icon(iconVec, contentDescription = tab.label)
                                                }
                                            },
                                            label = { Text(tab.label) },
                                            modifier = Modifier.testTag("nav_tab_${tab.name.lowercase()}")
                                        )
                                    }
                                }
                            }
                        }
                    }
                ) { innerPadding ->
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                            .background(MaterialTheme.colorScheme.background)
                    ) {
                        // Pending switch warning banner
                        state.pendingSwitch?.let {
                            Surface(
                                color = studio.warningBg,
                                border = BorderStroke(1.dp, studio.warningBorder),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = "Anda memiliki ${state.stagedList.size} perubahan yang belum di-push. Berpindah sekarang akan membatalkan perubahan tersebut.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = studio.warningText
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        OutlinedButton(
                                            onClick = viewModel::cancelPendingSwitch,
                                            modifier = Modifier.height(40.dp)
                                        ) {
                                            Text("Tetap di Sini", color = studio.warningText)
                                        }
                                        Button(
                                            onClick = viewModel::confirmPendingSwitch,
                                            modifier = Modifier.height(40.dp)
                                        ) {
                                            Text("Buang & Pindah")
                                        }
                                    }
                                }
                            }
                        }

                        // Global error banner
                        if (state.globalError != null && state.connected) {
                            Surface(
                                color = studio.errorBg,
                                border = BorderStroke(1.dp, studio.errorBorder),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 8.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = state.globalError.orEmpty(),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = studio.errorText,
                                        modifier = Modifier.weight(1f)
                                    )
                                    TextButton(onClick = viewModel::dismissGlobalError) {
                                        Text("Tutup", color = studio.errorText)
                                    }
                                }
                            }
                        }

                        when {
                            state.authLoading -> {
                                Box(
                                    modifier = Modifier.fillMaxSize(),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        CircularProgressIndicator(modifier = Modifier.size(30.dp), strokeWidth = 2.5.dp)
                                        Text(
                                            text = "Memeriksa status koneksi GitHub...",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }

                            !state.connected -> {
                                ConnectScreen(
                                    oauthClientConfigured = state.oauthClientConfigured,
                                    connecting = state.connecting,
                                    error = state.connectError,
                                    deviceCode = state.deviceCode,
                                    isWide = isWide,
                                    onConnectToken = viewModel::connectWithToken,
                                    onStartOAuthDevice = viewModel::startOAuthDeviceFlow,
                                    onCancelOAuthDevice = viewModel::cancelOAuthDeviceFlow,
                                    onClearError = viewModel::clearConnectError
                                )
                            }

                            else -> {
                                Row(modifier = Modifier.fillMaxSize()) {
                                    if (isWide) {
                                        NavigationRail(
                                            containerColor = MaterialTheme.colorScheme.surface
                                        ) {
                                            Spacer(modifier = Modifier.height(8.dp))
                                            WorkspaceTab.entries.forEach { tab ->
                                                val selected = state.activeTab == tab
                                                val stagedCount = state.stagedList.size
                                                NavigationRailItem(
                                                    selected = selected,
                                                    onClick = { viewModel.setActiveTab(tab) },
                                                    icon = {
                                                        val iconVec = when (tab) {
                                                            WorkspaceTab.EDITOR -> if (selected) Icons.Filled.Code else Icons.Outlined.Code
                                                            WorkspaceTab.CHANGES -> if (selected) Icons.AutoMirrored.Filled.CompareArrows else Icons.AutoMirrored.Outlined.CompareArrows
                                                            WorkspaceTab.COMMITS -> if (selected) Icons.Filled.History else Icons.Outlined.History
                                                            WorkspaceTab.REPOS -> if (selected) Icons.Filled.Folder else Icons.Outlined.Folder
                                                        }
                                                        if (tab == WorkspaceTab.CHANGES && stagedCount > 0) {
                                                            BadgedBox(
                                                                badge = { Badge { Text(stagedCount.toString()) } }
                                                            ) {
                                                                Icon(iconVec, contentDescription = tab.label)
                                                            }
                                                        } else {
                                                            Icon(iconVec, contentDescription = tab.label)
                                                        }
                                                    },
                                                    label = { Text(tab.label) },
                                                    modifier = Modifier.testTag("rail_tab_${tab.name.lowercase()}")
                                                )
                                            }
                                        }
                                        Box(
                                            modifier = Modifier
                                                .width(1.dp)
                                                .fillMaxHeight()
                                                .background(studio.border)
                                        )
                                    }

                                    if (isWide && showSidebarOption) {
                                        Box(modifier = Modifier.width(288.dp).fillMaxHeight()) {
                                            sidebarContent()
                                        }
                                        Box(
                                            modifier = Modifier
                                                .width(1.dp)
                                                .fillMaxHeight()
                                                .background(studio.border)
                                        )
                                    }

                                    Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                                        val activeRepo = state.activeRepo
                                        when {
                                            state.activeTab == WorkspaceTab.REPOS || activeRepo == null -> {
                                                RepoListPanel(
                                                    repos = state.repos,
                                                    activeRepoId = activeRepo?.id,
                                                    loading = state.reposLoading,
                                                    onSelectRepo = viewModel::requestSelectRepo
                                                )
                                            }
                                            state.activeTab == WorkspaceTab.CHANGES -> {
                                                ChangesPanel(
                                                    repo = activeRepo,
                                                    branch = state.activeBranch,
                                                    changes = state.stagedList,
                                                    lastPushSuccess = state.lastPushSuccess,
                                                    isWide = isWide,
                                                    onDiscardChange = viewModel::discardChange,
                                                    onDiscardAll = viewModel::discardAllChanges,
                                                    onCommitAndPush = viewModel::commitAndPush
                                                )
                                            }
                                            state.activeTab == WorkspaceTab.COMMITS -> {
                                                CommitHistoryPanel(
                                                    repoName = activeRepo.fullName,
                                                    branch = state.activeBranch,
                                                    commits = state.commits,
                                                    loading = state.commitsLoading,
                                                    onRefresh = viewModel::refreshTreeAndCommits
                                                )
                                            }
                                            else -> {
                                                CodeEditorPane(
                                                    filePath = state.activeFilePath,
                                                    branch = state.activeBranch,
                                                    originalContent = state.activeFileOriginal,
                                                    currentContent = state.activeFileCurrent,
                                                    isBinary = state.activeFileMeta?.isBinary ?: false,
                                                    htmlUrl = state.activeFileMeta?.htmlUrl.orEmpty(),
                                                    stagedChange = state.activeStagedChange,
                                                    loading = state.fileLoading,
                                                    error = state.fileError,
                                                    showOpenExplorerButton = !isWide,
                                                    onOpenExplorer = { viewModel.setShowFileDrawer(true) },
                                                    onChangeContent = viewModel::updateActiveFileContent,
                                                    onDiscardChange = viewModel::discardChange,
                                                    onDeleteFile = viewModel::deleteFile,
                                                    onRestoreDeleted = viewModel::discardChange
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (!isWide && showSidebarOption) {
                ModalNavigationDrawer(
                    drawerState = drawerState,
                    drawerContent = {
                        ModalDrawerSheet(
                            drawerContainerColor = MaterialTheme.colorScheme.surface,
                            modifier = Modifier.width(304.dp)
                        ) {
                            sidebarContent()
                        }
                    },
                    content = mainScaffold
                )
            } else {
                mainScaffold()
            }

            // Modals
            if (state.showNewFileModal) {
                NewFileDialog(
                    onDismiss = { viewModel.setShowNewFileModal(false) },
                    onCreate = { path -> viewModel.createNewFile(path) }
                )
            }
            if (state.showNewBranchModal && state.activeRepo != null) {
                NewBranchDialog(
                    baseBranch = state.activeBranch,
                    onDismiss = { viewModel.setShowNewBranchModal(false) },
                    onCreate = viewModel::createNewBranch
                )
            }
            if (state.showBulkReplaceModal) {
                val createdCount = state.stagedList.count { it.action == com.example.data.ChangeAction.CREATE }
                BulkReplaceDialog(
                    loadedFileCount = state.textLoadedCount + createdCount,
                    onDismiss = { viewModel.setShowBulkReplaceModal(false) },
                    onReplace = viewModel::bulkReplace
                )
            }
        }
    }
}
