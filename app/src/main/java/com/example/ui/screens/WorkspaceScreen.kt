package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.AccountTree
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.DriveFolderUpload
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.NoteAdd
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.remote.GitHubBranch
import com.example.data.remote.GitHubCommitEntry
import com.example.data.remote.GitHubContentItem
import com.example.data.remote.GitHubRepo
import com.example.data.repository.PickedUploadFile
import com.example.ui.components.FileTypeBadgeIcon
import com.example.ui.components.QuickActionTile
import com.example.ui.components.formatFileSize
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalGitForgeColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WorkspaceScreen(
    repo: GitHubRepo,
    hasToken: Boolean,
    branches: List<GitHubBranch>,
    currentBranch: String,
    currentPath: String,
    items: List<GitHubContentItem>,
    isLoadingDirectory: Boolean,
    isCreatingBranch: Boolean,
    commits: List<GitHubCommitEntry>,
    isLoadingCommits: Boolean,
    uploadQueue: List<PickedUploadFile>,
    isScanningUpload: Boolean,
    includeUploadRootFolder: Boolean,
    uploadSkippedCount: Int,
    isUploading: Boolean,
    uploadProgressIndex: Int,
    uploadTotal: Int,
    uploadCurrentFileName: String,
    onBack: () -> Unit,
    onNavigateUpDir: () -> Boolean,
    onNavigateToDir: (String) -> Unit,
    onRefresh: () -> Unit,
    onSwitchBranch: (String) -> Unit,
    onCreateBranch: (String, () -> Unit) -> Unit,
    onLoadCommits: () -> Unit,
    onOpenFile: (GitHubContentItem) -> Unit,
    onCreateNewFile: (String) -> Unit,
    onFilesPicked: (List<Uri>) -> Unit,
    onFolderPicked: (Uri) -> Unit,
    onZipPicked: (Uri) -> Unit,
    onToggleIncludeRootFolder: (Boolean) -> Unit,
    onRemoveUploadFile: (String) -> Unit,
    onClearUploadQueue: () -> Unit,
    onStartUpload: (String, () -> Unit) -> Unit,
    onUpdateRepoSettings: (String, Boolean, () -> Unit) -> Unit,
    onCopyUrlFeedback: () -> Unit,
    onRequestAddToken: () -> Unit
) {
    val gitColors = LocalGitForgeColors.current
    val canWrite = hasToken && (repo.permissions?.push != false)

    var showBranchesSheet by rememberSaveable { mutableStateOf(false) }
    var showUploadSheet by rememberSaveable { mutableStateOf(false) }
    var showCommitsSheet by rememberSaveable { mutableStateOf(false) }
    var showNewFileDialog by rememberSaveable { mutableStateOf(false) }
    var showRepoSettingsDialog by rememberSaveable { mutableStateOf(false) }

    BackHandler(enabled = currentPath.isNotEmpty()) {
        onNavigateUpDir()
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                ),
                navigationIcon = {
                    IconButton(
                        onClick = {
                            if (!onNavigateUpDir()) onBack()
                        },
                        modifier = Modifier.testTag("workspace_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.action_back)
                        )
                    }
                },
                title = {
                    Column {
                        Text(
                            text = repo.name,
                            style = MaterialTheme.typography.titleLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = repo.owner.login,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                actions = {
                    Surface(
                        onClick = { showBranchesSheet = true },
                        shape = RoundedCornerShape(10.dp),
                        color = gitColors.branchAmber.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, gitColors.branchAmber.copy(alpha = 0.4f)),
                        modifier = Modifier
                            .padding(end = 6.dp)
                            .testTag("branch_selector_button")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AccountTree,
                                contentDescription = "Гілка",
                                tint = gitColors.branchAmber,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(Modifier.width(5.dp))
                            Text(
                                text = currentBranch,
                                fontFamily = JetBrainsMonoFamily,
                                style = MaterialTheme.typography.labelMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.widthIn(max = 96.dp)
                            )
                            Icon(
                                imageVector = Icons.Rounded.ExpandMore,
                                contentDescription = null,
                                tint = gitColors.branchAmber,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }

                    IconButton(
                        onClick = { showRepoSettingsDialog = true },
                        modifier = Modifier.testTag("repo_settings_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Tune,
                            contentDescription = "Налаштування репозиторію"
                        )
                    }
                }
            )
        }
    ) { innerPadding ->
        Box(
            contentAlignment = Alignment.TopCenter,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 820.dp)
                    .padding(horizontal = 16.dp)
            ) {
                Spacer(Modifier.height(10.dp))

                if (!hasToken) {
                    Surface(
                        onClick = onRequestAddToken,
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 10.dp)
                            .testTag("read_only_connect_banner")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Info,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = stringResource(R.string.workspace_read_only_banner),
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                // Quick Tactile Action Dock
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    QuickActionTile(
                        label = stringResource(R.string.workspace_upload),
                        icon = Icons.Rounded.CloudUpload,
                        accentColor = gitColors.commitGreen,
                        enabled = canWrite,
                        onClick = { showUploadSheet = true },
                        modifier = Modifier.weight(1f),
                        testTag = "quick_upload_button"
                    )
                    QuickActionTile(
                        label = stringResource(R.string.workspace_new_file),
                        icon = Icons.Rounded.NoteAdd,
                        accentColor = MaterialTheme.colorScheme.primary,
                        enabled = canWrite,
                        onClick = { showNewFileDialog = true },
                        modifier = Modifier.weight(1f),
                        testTag = "quick_new_file_button"
                    )
                    QuickActionTile(
                        label = stringResource(R.string.workspace_commits),
                        icon = Icons.Rounded.History,
                        accentColor = gitColors.branchAmber,
                        enabled = true,
                        onClick = {
                            onLoadCommits()
                            showCommitsSheet = true
                        },
                        modifier = Modifier.weight(1f),
                        testTag = "quick_commits_button"
                    )
                    QuickActionTile(
                        label = stringResource(R.string.action_refresh),
                        icon = Icons.Rounded.Refresh,
                        accentColor = gitColors.syntaxPurple,
                        enabled = !isLoadingDirectory,
                        onClick = onRefresh,
                        modifier = Modifier.weight(1f),
                        testTag = "quick_refresh_button"
                    )
                }

                Spacer(Modifier.height(12.dp))

                // Breadcrumbs
                BreadcrumbRow(
                    currentPath = currentPath,
                    onNavigateToPath = onNavigateToDir
                )

                Spacer(Modifier.height(10.dp))

                if (isLoadingDirectory) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.fillMaxSize()
                    ) {
                        CircularProgressIndicator()
                    }
                } else if (items.isEmpty()) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp)
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                imageVector = Icons.Rounded.DriveFolderUpload,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(48.dp)
                            )
                            Spacer(Modifier.height(12.dp))
                            Text(
                                text = stringResource(R.string.workspace_empty_dir),
                                style = MaterialTheme.typography.titleMedium
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = stringResource(R.string.workspace_empty_dir_hint),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(bottom = 24.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(items, key = { it.path }) { item ->
                            FileTreeRow(
                                item = item,
                                canWrite = canWrite,
                                onClick = {
                                    if (item.type == "dir") {
                                        onNavigateToDir(item.path)
                                    } else {
                                        onOpenFile(item)
                                    }
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showBranchesSheet) {
        BranchSelectorSheet(
            branches = branches,
            currentBranch = currentBranch,
            canWrite = canWrite,
            isCreatingBranch = isCreatingBranch,
            onSelectBranch = { branch ->
                showBranchesSheet = false
                onSwitchBranch(branch)
            },
            onCreateBranch = { name ->
                onCreateBranch(name) {
                    showBranchesSheet = false
                }
            },
            onDismiss = { showBranchesSheet = false }
        )
    }

    if (showUploadSheet) {
        UploadFilesSheet(
            targetPath = currentPath,
            branch = currentBranch,
            uploadQueue = uploadQueue,
            isScanning = isScanningUpload,
            includeRootFolder = includeUploadRootFolder,
            skippedCount = uploadSkippedCount,
            isUploading = isUploading,
            uploadProgressIndex = uploadProgressIndex,
            uploadTotal = uploadTotal,
            currentUploadingPath = uploadCurrentFileName,
            onFilesPicked = onFilesPicked,
            onFolderPicked = onFolderPicked,
            onZipPicked = onZipPicked,
            onToggleIncludeRootFolder = onToggleIncludeRootFolder,
            onRemoveFile = onRemoveUploadFile,
            onClearQueue = onClearUploadQueue,
            onStartUpload = { msg ->
                onStartUpload(msg) {
                    showUploadSheet = false
                }
            },
            onDismiss = { showUploadSheet = false }
        )
    }

    if (showCommitsSheet) {
        CommitsHistorySheet(
            branch = currentBranch,
            commits = commits,
            isLoading = isLoadingCommits,
            onDismiss = { showCommitsSheet = false }
        )
    }

    if (showNewFileDialog) {
        NewFileDialog(
            currentPath = currentPath,
            onDismiss = { showNewFileDialog = false },
            onCreate = { fileName ->
                showNewFileDialog = false
                onCreateNewFile(fileName)
            }
        )
    }

    if (showRepoSettingsDialog) {
        RepoSettingsDialog(
            repo = repo,
            canEdit = hasToken && (repo.permissions?.admin == true),
            onDismiss = { showRepoSettingsDialog = false },
            onCopyUrl = onCopyUrlFeedback,
            onSave = { desc, priv ->
                onUpdateRepoSettings(desc, priv) {
                    showRepoSettingsDialog = false
                }
            }
        )
    }
}

@Composable
private fun BreadcrumbRow(
    currentPath: String,
    onNavigateToPath: (String) -> Unit
) {
    val gitColors = LocalGitForgeColors.current
    val segments = remember(currentPath) {
        currentPath.split("/").filter { it.isNotBlank() }
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
    ) {
        Surface(
            onClick = { onNavigateToPath("") },
            shape = RoundedCornerShape(8.dp),
            color = if (segments.isEmpty()) {
                MaterialTheme.colorScheme.primaryContainer
            } else {
                MaterialTheme.colorScheme.surfaceVariant
            },
            border = BorderStroke(1.dp, gitColors.borderHairline),
            modifier = Modifier.testTag("breadcrumb_root")
        ) {
            Text(
                text = stringResource(R.string.workspace_root),
                fontFamily = JetBrainsMonoFamily,
                style = MaterialTheme.typography.labelMedium,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
            )
        }

        segments.forEachIndexed { index, segment ->
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp)
            )
            val cumulative = segments.take(index + 1).joinToString("/")
            val isLast = index == segments.lastIndex
            Surface(
                onClick = { onNavigateToPath(cumulative) },
                shape = RoundedCornerShape(8.dp),
                color = if (isLast) {
                    MaterialTheme.colorScheme.primaryContainer
                } else {
                    MaterialTheme.colorScheme.surfaceVariant
                },
                border = BorderStroke(1.dp, gitColors.borderHairline),
                modifier = Modifier.testTag("breadcrumb_$segment")
            ) {
                Text(
                    text = segment,
                    fontFamily = JetBrainsMonoFamily,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = if (isLast) FontWeight.Bold else FontWeight.Normal,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                )
            }
        }
    }
}

@Composable
private fun FileTreeRow(
    item: GitHubContentItem,
    canWrite: Boolean,
    onClick: () -> Unit
) {
    val gitColors = LocalGitForgeColors.current
    val isDir = item.type == "dir"

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, gitColors.borderHairline),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("file_item_${item.name}")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 11.dp)
        ) {
            FileTypeBadgeIcon(name = item.name, isDirectory = isDir)
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.name,
                    fontFamily = JetBrainsMonoFamily,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = if (isDir) FontWeight.SemiBold else FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (!isDir && item.size > 0) {
                    Text(
                        text = formatFileSize(item.size),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Icon(
                imageVector = if (isDir) {
                    Icons.AutoMirrored.Rounded.KeyboardArrowRight
                } else if (canWrite) {
                    Icons.Rounded.Edit
                } else {
                    Icons.AutoMirrored.Rounded.KeyboardArrowRight
                },
                contentDescription = if (isDir) "Відкрити папку" else "Редагувати",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}
