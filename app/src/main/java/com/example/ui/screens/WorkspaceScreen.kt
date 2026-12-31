package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DriveFolderUpload
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.ForkRight
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.NewReleases
import androidx.compose.material.icons.rounded.NoteAdd
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.DraftFolderHelper
import com.example.data.remote.GitHubBranch
import com.example.data.remote.GitHubCommitEntry
import com.example.data.remote.GitHubContentItem
import com.example.data.remote.GitHubIssue
import com.example.data.remote.GitHubRelease
import com.example.data.remote.GitHubRepo
import com.example.data.repository.PickedUploadFile
import com.example.data.repository.SkippedUploadFile
import com.example.ui.components.FileTypeBadgeIcon
import com.example.ui.components.QuickActionTile
import com.example.ui.components.TactileActionButton
import com.example.ui.components.formatFileSize
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalGitForgeColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WorkspaceScreen(
    repo: GitHubRepo,
    hasToken: Boolean,
    currentUserLogin: String?,
    branches: List<GitHubBranch>,
    currentBranch: String,
    currentPath: String,
    items: List<GitHubContentItem>,
    draftFolders: Set<String>,
    isLoadingDirectory: Boolean,
    isCreatingBranch: Boolean,
    isDeletingRepo: Boolean,
    isActiveRepoStarred: Boolean,
    isTogglingStar: Boolean,
    isForkingRepo: Boolean,
    isSelectionMode: Boolean,
    selectedPaths: Set<String>,
    selectedDraftPaths: Set<String>,
    isBulkDeleting: Boolean,
    commits: List<GitHubCommitEntry>,
    isLoadingCommits: Boolean,
    releases: List<GitHubRelease>,
    isLoadingReleases: Boolean,
    isCreatingRelease: Boolean,
    issues: List<GitHubIssue>,
    issuesFilterState: String,
    isLoadingIssues: Boolean,
    isCreatingIssue: Boolean,
    uploadQueue: List<PickedUploadFile>,
    isScanningUpload: Boolean,
    includeUploadRootFolder: Boolean,
    uploadSkippedCount: Int,
    uploadSkippedFiles: List<SkippedUploadFile>,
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
    onToggleStar: () -> Unit,
    onForkRepo: () -> Unit,
    onLoadCommits: () -> Unit,
    onLoadReleases: () -> Unit,
    onCreateRelease: (tag: String, name: String, body: String, prerelease: Boolean, onDone: () -> Unit) -> Unit,
    onDeleteRelease: (Long) -> Unit,
    onLoadIssues: (String) -> Unit,
    onCreateIssue: (title: String, body: String, onDone: () -> Unit) -> Unit,
    onToggleIssueState: (GitHubIssue) -> Unit,
    onOpenFile: (GitHubContentItem) -> Unit,
    onCreateNewFile: (String) -> Unit,
    onCreateDraftFolder: (String) -> Unit,
    onDeleteDraftFolder: (String) -> Unit,
    onToggleSelectionMode: () -> Unit,
    onToggleFileSelection: (String) -> Unit,
    onToggleDraftSelection: (String) -> Unit,
    onSelectAllVisible: (List<String>) -> Unit,
    onClearSelection: () -> Unit,
    onConfirmBulkDelete: (commitMessage: String, onDone: () -> Unit) -> Unit,
    onFilesPicked: (List<Uri>) -> Unit,
    onFolderPicked: (Uri) -> Unit,
    onZipPicked: (Uri) -> Unit,
    onToggleIncludeRootFolder: (Boolean) -> Unit,
    onRemoveUploadFile: (String) -> Unit,
    onClearUploadQueue: () -> Unit,
    onClearUploadSkipped: () -> Unit,
    onCopySkippedFeedback: () -> Unit,
    onStartUpload: (String, () -> Unit) -> Unit,
    onUpdateRepoSettings: (String, Boolean, () -> Unit) -> Unit,
    onDeleteRepo: () -> Unit,
    onCopyUrlFeedback: () -> Unit,
    onRequestAddToken: () -> Unit
) {
    val gitColors = LocalGitForgeColors.current
    val isOwner = currentUserLogin != null && repo.owner.login.equals(currentUserLogin, ignoreCase = true)
    val canWrite = hasToken && (repo.permissions?.push == true || isOwner)
    val canAdmin = hasToken && (repo.permissions?.admin == true || isOwner)

    var showBranchesSheet by rememberSaveable { mutableStateOf(false) }
    var showUploadSheet by rememberSaveable { mutableStateOf(false) }
    var showCommitsSheet by rememberSaveable { mutableStateOf(false) }
    var showReleasesSheet by rememberSaveable { mutableStateOf(false) }
    var showIssuesSheet by rememberSaveable { mutableStateOf(false) }
    var showNewFileDialog by rememberSaveable { mutableStateOf(false) }
    var showNewFolderDialog by rememberSaveable { mutableStateOf(false) }
    var showBulkDeleteDialog by rememberSaveable { mutableStateOf(false) }
    var showRepoSettingsDialog by rememberSaveable { mutableStateOf(false) }
    var showDeleteRepoDialog by rememberSaveable { mutableStateOf(false) }

    val draftFolderPaths = remember(draftFolders, repo.fullName, currentBranch, currentPath, items) {
        val existingDirs = items.filter { it.type == "dir" }.map { it.path.trim('/') }.toSet()
        DraftFolderHelper.directChildDraftPaths(
            allDraftEntries = draftFolders,
            repoFullName = repo.fullName,
            branch = currentBranch,
            currentPath = currentPath
        ).filterNot { it in existingDirs }
    }

    val totalSelected = selectedPaths.size + selectedDraftPaths.size

    BackHandler(enabled = isSelectionMode || currentPath.isNotEmpty()) {
        if (isSelectionMode) {
            onClearSelection()
        } else {
            onNavigateUpDir()
        }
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
                            if (isSelectionMode) {
                                onClearSelection()
                            } else if (!onNavigateUpDir()) {
                                onBack()
                            }
                        },
                        modifier = Modifier.testTag("workspace_back_button")
                    ) {
                        Icon(
                            imageVector = if (isSelectionMode) Icons.Rounded.Close else Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.action_back)
                        )
                    }
                },
                title = {
                    Column {
                        Text(
                            text = if (isSelectionMode) {
                                stringResource(R.string.selection_count, totalSelected)
                            } else {
                                repo.name
                            },
                            style = MaterialTheme.typography.titleLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (!isSelectionMode) {
                            Text(
                                text = repo.owner.login,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                },
                actions = {
                    if (!isSelectionMode) {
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

                // Compact Social / Repo Meta Action Bar (Star, Fork, Issues)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                ) {
                    RepoMetaChip(
                        label = "${if (isActiveRepoStarred) stringResource(R.string.workspace_starred) else stringResource(R.string.workspace_star)} • ${repo.stargazersCount}",
                        icon = if (isActiveRepoStarred) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                        accentColor = gitColors.branchAmber,
                        highlighted = isActiveRepoStarred,
                        enabled = !isTogglingStar,
                        onClick = onToggleStar,
                        testTag = "workspace_star_button"
                    )
                    if (!isOwner) {
                        RepoMetaChip(
                            label = "${stringResource(R.string.workspace_fork)} • ${repo.forksCount}",
                            icon = Icons.Rounded.ForkRight,
                            accentColor = gitColors.folderBlue,
                            highlighted = false,
                            enabled = !isForkingRepo,
                            onClick = onForkRepo,
                            testTag = "workspace_fork_button"
                        )
                    } else {
                        RepoMetaChip(
                            label = "${stringResource(R.string.workspace_fork)} • ${repo.forksCount}",
                            icon = Icons.Rounded.ForkRight,
                            accentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            highlighted = false,
                            enabled = false,
                            onClick = {},
                            testTag = "workspace_forks_count"
                        )
                    }
                    RepoMetaChip(
                        label = "${stringResource(R.string.workspace_issues)} • ${repo.openIssuesCount}",
                        icon = Icons.Rounded.BugReport,
                        accentColor = gitColors.syntaxPurple,
                        highlighted = false,
                        enabled = true,
                        onClick = {
                            onLoadIssues(issuesFilterState)
                            showIssuesSheet = true
                        },
                        testTag = "workspace_issues_chip"
                    )
                }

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
                } else if (!canWrite) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                        border = BorderStroke(1.dp, gitColors.borderHairline),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 10.dp)
                            .testTag("read_only_other_repo_banner")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Info,
                                contentDescription = null,
                                tint = gitColors.folderBlue,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = stringResource(R.string.workspace_read_only_other_repo),
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                // Quick Tactile Action Dock (Horizontally Scrollable)
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                ) {
                    QuickActionTile(
                        label = stringResource(R.string.workspace_upload),
                        icon = Icons.Rounded.CloudUpload,
                        accentColor = gitColors.commitGreen,
                        enabled = canWrite,
                        onClick = { showUploadSheet = true },
                        modifier = Modifier.width(92.dp),
                        testTag = "quick_upload_button"
                    )
                    QuickActionTile(
                        label = stringResource(R.string.workspace_new_file),
                        icon = Icons.Rounded.NoteAdd,
                        accentColor = MaterialTheme.colorScheme.primary,
                        enabled = canWrite,
                        onClick = { showNewFileDialog = true },
                        modifier = Modifier.width(92.dp),
                        testTag = "quick_new_file_button"
                    )
                    QuickActionTile(
                        label = stringResource(R.string.workspace_new_folder),
                        icon = Icons.Rounded.CreateNewFolder,
                        accentColor = gitColors.branchAmber,
                        enabled = canWrite,
                        onClick = { showNewFolderDialog = true },
                        modifier = Modifier.width(92.dp),
                        testTag = "quick_new_folder_button"
                    )
                    QuickActionTile(
                        label = stringResource(R.string.workspace_select),
                        icon = Icons.Rounded.Checklist,
                        accentColor = gitColors.diffDelete,
                        enabled = canWrite || draftFolderPaths.isNotEmpty(),
                        onClick = onToggleSelectionMode,
                        modifier = Modifier.width(84.dp),
                        testTag = "quick_select_button"
                    )
                    QuickActionTile(
                        label = stringResource(R.string.workspace_releases),
                        icon = Icons.Rounded.NewReleases,
                        accentColor = gitColors.commitGreen,
                        enabled = true,
                        onClick = {
                            onLoadReleases()
                            showReleasesSheet = true
                        },
                        modifier = Modifier.width(84.dp),
                        testTag = "quick_releases_button"
                    )
                    QuickActionTile(
                        label = stringResource(R.string.workspace_issues),
                        icon = Icons.Rounded.BugReport,
                        accentColor = gitColors.syntaxPurple,
                        enabled = true,
                        onClick = {
                            onLoadIssues(issuesFilterState)
                            showIssuesSheet = true
                        },
                        modifier = Modifier.width(84.dp),
                        testTag = "quick_issues_button"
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
                        modifier = Modifier.width(84.dp),
                        testTag = "quick_commits_button"
                    )
                    QuickActionTile(
                        label = stringResource(R.string.action_refresh),
                        icon = Icons.Rounded.Refresh,
                        accentColor = gitColors.folderBlue,
                        enabled = !isLoadingDirectory,
                        onClick = onRefresh,
                        modifier = Modifier.width(84.dp),
                        testTag = "quick_refresh_button"
                    )
                }

                Spacer(Modifier.height(12.dp))

                if (isSelectionMode) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = gitColors.diffDelete.copy(alpha = 0.1f),
                        border = BorderStroke(1.dp, gitColors.diffDelete.copy(alpha = 0.45f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 10.dp)
                            .testTag("selection_action_bar")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                TextButton(
                                    onClick = { onSelectAllVisible(draftFolderPaths) },
                                    modifier = Modifier.testTag("selection_select_all_button")
                                ) {
                                    Text(stringResource(R.string.selection_all))
                                }
                                TextButton(
                                    onClick = onClearSelection,
                                    modifier = Modifier.testTag("selection_cancel_button")
                                ) {
                                    Text(stringResource(R.string.action_cancel))
                                }
                            }
                            TactileActionButton(
                                text = "${stringResource(R.string.selection_delete)} ($totalSelected)",
                                onClick = { showBulkDeleteDialog = true },
                                icon = Icons.Rounded.Delete,
                                enabled = totalSelected > 0 && !isBulkDeleting,
                                isLoading = isBulkDeleting,
                                containerColor = gitColors.diffDelete,
                                contentColor = Color.White,
                                testTag = "selection_delete_button"
                            )
                        }
                    }
                }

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
                } else if (items.isEmpty() && draftFolderPaths.isEmpty()) {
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
                        items(draftFolderPaths, key = { "draft::$it" }) { draftPath ->
                            val folderName = draftPath.substringAfterLast('/')
                            DraftFolderRow(
                                folderName = folderName,
                                isSelectionMode = isSelectionMode,
                                isSelected = draftPath in selectedDraftPaths,
                                onClick = {
                                    if (isSelectionMode) {
                                        onToggleDraftSelection(draftPath)
                                    } else {
                                        onNavigateToDir(draftPath)
                                    }
                                },
                                onLongClick = { onToggleDraftSelection(draftPath) },
                                onDeleteLocal = { onDeleteDraftFolder(draftPath) }
                            )
                        }

                        items(items, key = { it.path }) { item ->
                            FileTreeRow(
                                item = item,
                                canWrite = canWrite,
                                isSelectionMode = isSelectionMode,
                                isSelected = item.path in selectedPaths,
                                onClick = {
                                    if (isSelectionMode) {
                                        onToggleFileSelection(item.path)
                                    } else if (item.type == "dir") {
                                        onNavigateToDir(item.path)
                                    } else {
                                        onOpenFile(item)
                                    }
                                },
                                onLongClick = {
                                    if (canWrite) onToggleFileSelection(item.path)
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
            skippedFiles = uploadSkippedFiles,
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
            onClearSkipped = onClearUploadSkipped,
            onCopySkippedFeedback = onCopySkippedFeedback,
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

    if (showReleasesSheet) {
        ReleasesSheet(
            releases = releases,
            isLoading = isLoadingReleases,
            isCreatingRelease = isCreatingRelease,
            canWrite = canWrite,
            currentBranch = currentBranch,
            onCreateRelease = onCreateRelease,
            onDeleteRelease = onDeleteRelease,
            onDismiss = { showReleasesSheet = false }
        )
    }

    if (showIssuesSheet) {
        IssuesSheet(
            issues = issues,
            filterState = issuesFilterState,
            isLoading = isLoadingIssues,
            isCreatingIssue = isCreatingIssue,
            canWrite = canWrite,
            hasToken = hasToken,
            onSelectFilter = onLoadIssues,
            onCreateIssue = onCreateIssue,
            onToggleIssueState = onToggleIssueState,
            onDismiss = { showIssuesSheet = false }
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

    if (showNewFolderDialog) {
        CreateFolderDialog(
            currentPath = currentPath,
            onDismiss = { showNewFolderDialog = false },
            onCreate = { folderName ->
                showNewFolderDialog = false
                onCreateDraftFolder(folderName)
            }
        )
    }

    if (showBulkDeleteDialog) {
        BulkDeleteConfirmDialog(
            remoteCount = selectedPaths.size,
            draftCount = selectedDraftPaths.size,
            isDeleting = isBulkDeleting,
            onDismiss = { showBulkDeleteDialog = false },
            onConfirm = { msg ->
                onConfirmBulkDelete(msg) {
                    showBulkDeleteDialog = false
                }
            }
        )
    }

    if (showRepoSettingsDialog) {
        RepoSettingsDialog(
            repo = repo,
            canEdit = canAdmin,
            onDismiss = { showRepoSettingsDialog = false },
            onCopyUrl = onCopyUrlFeedback,
            onRequestDeleteRepo = {
                showRepoSettingsDialog = false
                showDeleteRepoDialog = true
            },
            onSave = { desc, priv ->
                onUpdateRepoSettings(desc, priv) {
                    showRepoSettingsDialog = false
                }
            }
        )
    }

    if (showDeleteRepoDialog) {
        DeleteRepoConfirmDialog(
            repo = repo,
            isDeleting = isDeletingRepo,
            onDismiss = { showDeleteRepoDialog = false },
            onConfirmDelete = onDeleteRepo
        )
    }
}

@Composable
private fun RepoMetaChip(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    accentColor: Color,
    highlighted: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    val gitColors = LocalGitForgeColors.current
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(10.dp),
        color = if (highlighted) {
            accentColor.copy(alpha = 0.18f)
        } else {
            MaterialTheme.colorScheme.surface
        },
        border = BorderStroke(
            1.dp,
            if (highlighted) accentColor.copy(alpha = 0.55f) else gitColors.borderHairline
        ),
        modifier = Modifier
            .testTag(testTag)
            .let { mod ->
                if (enabled) mod.then(Modifier.height(48.dp)) else mod.then(Modifier.height(40.dp))
            }
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accentColor,
                modifier = Modifier.size(16.dp)
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Medium,
                maxLines = 1
            )
        }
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

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun DraftFolderRow(
    folderName: String,
    isSelectionMode: Boolean,
    isSelected: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onDeleteLocal: () -> Unit
) {
    val gitColors = LocalGitForgeColors.current
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (isSelected) {
            gitColors.diffDelete.copy(alpha = 0.12f)
        } else {
            gitColors.branchAmber.copy(alpha = 0.08f)
        },
        border = BorderStroke(
            1.dp,
            if (isSelected) gitColors.diffDelete.copy(alpha = 0.6f) else gitColors.branchAmber.copy(alpha = 0.55f)
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick
            )
            .testTag("draft_folder_$folderName")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
        ) {
            if (isSelectionMode) {
                Checkbox(
                    checked = isSelected,
                    onCheckedChange = { onClick() },
                    modifier = Modifier.testTag("checkbox_draft_$folderName")
                )
                Spacer(Modifier.width(4.dp))
            }
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = gitColors.branchAmber.copy(alpha = 0.16f),
                modifier = Modifier.size(36.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.FolderOpen,
                        contentDescription = null,
                        tint = gitColors.branchAmber,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = folderName,
                        fontFamily = JetBrainsMonoFamily,
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    StatusPill(
                        text = stringResource(R.string.draft_folder_badge),
                        color = gitColors.branchAmber
                    )
                }
                Text(
                    text = stringResource(R.string.draft_folder_hint),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (!isSelectionMode) {
                IconButton(
                    onClick = onDeleteLocal,
                    modifier = Modifier.testTag("delete_draft_folder_$folderName")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Delete,
                        contentDescription = "Видалити локальну папку",
                        tint = gitColors.diffDelete,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FileTreeRow(
    item: GitHubContentItem,
    canWrite: Boolean,
    isSelectionMode: Boolean,
    isSelected: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {
    val gitColors = LocalGitForgeColors.current
    val isDir = item.type == "dir"

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (isSelected) {
            gitColors.diffDelete.copy(alpha = 0.1f)
        } else {
            MaterialTheme.colorScheme.surface
        },
        border = BorderStroke(
            1.dp,
            if (isSelected) gitColors.diffDelete.copy(alpha = 0.6f) else gitColors.borderHairline
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick
            )
            .testTag("file_item_${item.name}")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 11.dp)
        ) {
            if (isSelectionMode) {
                Checkbox(
                    checked = isSelected,
                    onCheckedChange = { onClick() },
                    modifier = Modifier.testTag("checkbox_item_${item.name}")
                )
                Spacer(Modifier.width(4.dp))
            }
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
            if (!isSelectionMode) {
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
}
