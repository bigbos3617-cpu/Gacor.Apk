package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.NoteAdd
import androidx.compose.material.icons.outlined.AccountTree
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.FindReplace
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.example.data.BranchSummary
import com.example.data.ChangeAction
import com.example.data.GitHubUser
import com.example.data.RepoSummary
import com.example.data.StagedChange
import com.example.data.TreeNode
import com.example.data.TreeNodeType
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalStudioColors

private data class FileTreeNode(
    val name: String,
    val path: String,
    val isDir: Boolean,
    val children: MutableList<FileTreeNode> = mutableListOf()
)

private data class FlatTreeRow(
    val name: String,
    val path: String,
    val isDir: Boolean,
    val depth: Int
)

private fun buildHierarchy(
    tree: List<TreeNode>,
    stagedChanges: Map<String, StagedChange>
): List<FileTreeNode> {
    val root = FileTreeNode(name = "", path = "", isDir = true)
    val dirMap = mutableMapOf("" to root)

    fun ensureDir(dirPath: String): FileTreeNode {
        dirMap[dirPath]?.let { return it }
        val parts = dirPath.split('/')
        val name = parts.last()
        val parentPath = parts.dropLast(1).joinToString("/")
        val parent = ensureDir(parentPath)
        val node = FileTreeNode(name = name, path = dirPath, isDir = true)
        parent.children.add(node)
        dirMap[dirPath] = node
        return node
    }

    val seen = mutableSetOf<String>()
    val allFiles = mutableListOf<String>()
    for (item in tree) {
        if (item.type == TreeNodeType.BLOB) {
            seen.add(item.path)
            allFiles.add(item.path)
        }
    }
    for (change in stagedChanges.values) {
        if (change.action == ChangeAction.CREATE && change.path !in seen) {
            allFiles.add(change.path)
        }
    }

    for (filePath in allFiles) {
        val parts = filePath.split('/')
        val fileName = parts.last()
        val dirPath = parts.dropLast(1).joinToString("/")
        val parent = ensureDir(dirPath)
        parent.children.add(FileTreeNode(name = fileName, path = filePath, isDir = false))
    }

    fun sortNodes(nodes: MutableList<FileTreeNode>) {
        nodes.sortWith(compareBy<FileTreeNode> { !it.isDir }.thenBy { it.name.lowercase() })
        nodes.forEach { if (it.isDir) sortNodes(it.children) }
    }

    sortNodes(root.children)
    return root.children
}

private fun flattenVisibleTree(
    nodes: List<FileTreeNode>,
    expanded: Set<String>,
    depth: Int = 0
): List<FlatTreeRow> {
    val out = mutableListOf<FlatTreeRow>()
    for (node in nodes) {
        out.add(FlatTreeRow(name = node.name, path = node.path, isDir = node.isDir, depth = depth))
        if (node.isDir && node.path in expanded) {
            out.addAll(flattenVisibleTree(node.children, expanded, depth + 1))
        }
    }
    return out
}

@Composable
fun FileTreeSidebar(
    repos: List<RepoSummary>,
    activeRepo: RepoSummary,
    branches: List<BranchSummary>,
    activeBranch: String,
    tree: List<TreeNode>,
    treeTruncated: Boolean,
    treeLoading: Boolean,
    searchQuery: String,
    stagedChanges: Map<String, StagedChange>,
    activeFilePath: String?,
    user: GitHubUser?,
    onSelectRepo: (RepoSummary) -> Unit,
    onSelectBranch: (String) -> Unit,
    onSearchChange: (String) -> Unit,
    onSelectFile: (String) -> Unit,
    onRefresh: () -> Unit,
    onOpenNewBranch: () -> Unit,
    onOpenNewFile: () -> Unit,
    onOpenBulkReplace: () -> Unit,
    onLogout: () -> Unit,
    modifier: Modifier = Modifier
) {
    val studio = LocalStudioColors.current
    var repoMenuExpanded by remember { mutableStateOf(false) }
    var branchMenuExpanded by remember { mutableStateOf(false) }
    var expandedDirs by remember { mutableStateOf(setOf("src", "app", "pages", "components")) }

    val hierarchy = remember(tree, stagedChanges) { buildHierarchy(tree, stagedChanges) }
    val normalizedQuery = searchQuery.trim().lowercase()

    val flatSearchMatches = remember(tree, stagedChanges, normalizedQuery) {
        if (normalizedQuery.isEmpty()) {
            emptyList()
        } else {
            val seen = mutableSetOf<String>()
            val list = mutableListOf<String>()
            for (node in tree) {
                if (node.type == TreeNodeType.BLOB && node.path.lowercase().contains(normalizedQuery)) {
                    seen.add(node.path)
                    list.add(node.path)
                }
            }
            for (change in stagedChanges.values) {
                if (change.action == ChangeAction.CREATE &&
                    change.path !in seen &&
                    change.path.lowercase().contains(normalizedQuery)
                ) {
                    list.add(change.path)
                }
            }
            list.sorted()
        }
    }

    val visibleRows = remember(hierarchy, expandedDirs) {
        flattenVisibleTree(hierarchy, expandedDirs)
    }

    Column(
        modifier = modifier
            .fillMaxHeight()
            .background(MaterialTheme.colorScheme.surface)
    ) {
        // Controls header
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Repo dropdown + refresh
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(modifier = Modifier.weight(1f)) {
                    Surface(
                        onClick = { repoMenuExpanded = true },
                        shape = RoundedCornerShape(6.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("repo_selector_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = activeRepo.fullName,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Icon(
                                imageVector = Icons.Outlined.KeyboardArrowDown,
                                contentDescription = "Pilih repositori",
                                modifier = Modifier.size(18.dp),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    DropdownMenu(
                        expanded = repoMenuExpanded,
                        onDismissRequest = { repoMenuExpanded = false }
                    ) {
                        repos.forEach { repo ->
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = repo.fullName,
                                        fontWeight = if (repo.id == activeRepo.id) FontWeight.SemiBold else FontWeight.Normal
                                    )
                                },
                                onClick = {
                                    repoMenuExpanded = false
                                    onSelectRepo(repo)
                                }
                            )
                        }
                    }
                }

                IconButton(
                    onClick = onRefresh,
                    modifier = Modifier.testTag("refresh_tree_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Refresh,
                        contentDescription = "Muat ulang file",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Branch dropdown + New Branch
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(modifier = Modifier.weight(1f)) {
                    Surface(
                        onClick = { branchMenuExpanded = true },
                        shape = RoundedCornerShape(6.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("branch_selector_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.AccountTree,
                                contentDescription = null,
                                modifier = Modifier.size(15.dp),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = activeBranch,
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Icon(
                                imageVector = Icons.Outlined.KeyboardArrowDown,
                                contentDescription = "Pilih branch",
                                modifier = Modifier.size(18.dp),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    DropdownMenu(
                        expanded = branchMenuExpanded,
                        onDismissRequest = { branchMenuExpanded = false }
                    ) {
                        val list = if (branches.isEmpty()) listOf(activeBranch) else branches.map { it.name }
                        list.forEach { branchName ->
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = branchName,
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontSize = 13.sp,
                                        fontWeight = if (branchName == activeBranch) FontWeight.SemiBold else FontWeight.Normal
                                    )
                                },
                                onClick = {
                                    branchMenuExpanded = false
                                    onSelectBranch(branchName)
                                }
                            )
                        }
                    }
                }

                OutlinedButton(
                    onClick = onOpenNewBranch,
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("new_branch_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Add,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(2.dp))
                    Text("Branch", maxLines = 1)
                }
            }

            // Search input
            OutlinedTextField(
                value = searchQuery,
                onValueChange = onSearchChange,
                placeholder = { Text("Cari file...", style = MaterialTheme.typography.bodySmall) },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Outlined.Search,
                        contentDescription = "Cari file",
                        modifier = Modifier.size(18.dp)
                    )
                },
                singleLine = true,
                textStyle = MaterialTheme.typography.bodySmall,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("file_search_input")
            )

            // Quick actions
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onOpenNewFile,
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("new_file_button")
                ) {
                    Icon(Icons.AutoMirrored.Outlined.NoteAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("File Baru", maxLines = 1, fontSize = 12.sp)
                }
                OutlinedButton(
                    onClick = onOpenBulkReplace,
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("bulk_replace_button")
                ) {
                    Icon(Icons.Outlined.FindReplace, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Ganti Massal", maxLines = 1, fontSize = 12.sp)
                }
            }
        }

        HorizontalDivider(color = studio.border)

        // Tree area
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            when {
                treeLoading -> {
                    Box(
                        modifier = Modifier.fillMaxWidth().padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.dp)
                    }
                }
                normalizedQuery.isNotEmpty() -> {
                    if (flatSearchMatches.isEmpty()) {
                        Text(
                            text = "Tidak ada file yang cocok dengan \"$searchQuery\".",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(16.dp)
                        )
                    } else {
                        LazyColumn(modifier = Modifier.fillMaxWidth()) {
                            items(flatSearchMatches, key = { it }) { filePath ->
                                FileTreeItemRow(
                                    label = filePath,
                                    isActive = activeFilePath == filePath,
                                    staged = stagedChanges[filePath],
                                    indentDp = 12,
                                    onClick = { onSelectFile(filePath) }
                                )
                            }
                        }
                    }
                }
                hierarchy.isEmpty() -> {
                    Text(
                        text = "Repositori atau branch ini belum memiliki file.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(16.dp)
                    )
                }
                else -> {
                    LazyColumn(modifier = Modifier.fillMaxWidth()) {
                        items(visibleRows, key = { "${it.isDir}:${it.path}" }) { row ->
                            if (row.isDir) {
                                val isOpen = row.path in expandedDirs
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(44.dp)
                                        .clickable {
                                            expandedDirs = if (isOpen) {
                                                expandedDirs - row.path
                                            } else {
                                                expandedDirs + row.path
                                            }
                                        }
                                        .padding(start = (10 + row.depth * 14).dp, end = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = if (isOpen) {
                                            Icons.Outlined.KeyboardArrowDown
                                        } else {
                                            Icons.AutoMirrored.Outlined.KeyboardArrowRight
                                        },
                                        contentDescription = if (isOpen) "Tutup folder" else "Buka folder",
                                        modifier = Modifier.size(16.dp),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Icon(
                                        imageVector = if (isOpen) {
                                            Icons.Outlined.FolderOpen
                                        } else {
                                            Icons.Outlined.Folder
                                        },
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = row.name,
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.Medium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            } else {
                                FileTreeItemRow(
                                    label = row.name,
                                    isActive = activeFilePath == row.path,
                                    staged = stagedChanges[row.path],
                                    indentDp = 28 + row.depth * 14,
                                    onClick = { onSelectFile(row.path) }
                                )
                            }
                        }
                        if (treeTruncated) {
                            item {
                                Text(
                                    text = "Repositori sangat besar; sebagian struktur file dipotong oleh batas API GitHub.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = studio.statusModified,
                                    modifier = Modifier.padding(16.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        HorizontalDivider(color = studio.border)

        // Account footer
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f)
            ) {
                if (!user?.avatarUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = user?.avatarUrl,
                        contentDescription = user?.login ?: "Avatar GitHub",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(24.dp)
                            .clip(CircleShape)
                    )
                }
                Text(
                    text = user?.login.orEmpty(),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            TextButton(
                onClick = onLogout,
                modifier = Modifier.testTag("sidebar_logout_button")
            ) {
                Text("Keluar", color = studio.statusDeleted)
            }
        }
    }
}

@Composable
private fun FileTreeItemRow(
    label: String,
    isActive: Boolean,
    staged: StagedChange?,
    indentDp: Int,
    onClick: () -> Unit
) {
    val studio = LocalStudioColors.current
    val badgeColor = when (staged?.action) {
        ChangeAction.CREATE -> studio.statusCreated
        ChangeAction.UPDATE -> studio.statusModified
        ChangeAction.DELETE -> studio.statusDeleted
        null -> null
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(44.dp)
            .background(
                if (isActive) MaterialTheme.colorScheme.surfaceVariant
                else androidx.compose.ui.graphics.Color.Transparent
            )
            .clickable(onClick = onClick)
            .padding(start = indentDp.dp, end = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Icon(
            imageVector = Icons.Outlined.Code,
            contentDescription = null,
            modifier = Modifier.size(15.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = label,
            fontFamily = JetBrainsMonoFontFamily,
            fontSize = 12.sp,
            fontWeight = if (isActive) FontWeight.SemiBold else FontWeight.Normal,
            color = MaterialTheme.colorScheme.onSurface.copy(
                alpha = if (staged?.action == ChangeAction.DELETE) 0.65f else 1f
            ),
            textDecoration = if (staged?.action == ChangeAction.DELETE) TextDecoration.LineThrough else TextDecoration.None,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        if (staged != null && badgeColor != null) {
            Text(
                text = staged.action.code,
                fontFamily = JetBrainsMonoFontFamily,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = badgeColor
            )
        }
    }
}
