package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.ui.GitForgeViewModel
import com.example.ui.screens.ConnectScreen
import com.example.ui.screens.EditorScreen
import com.example.ui.screens.ReposScreen
import com.example.ui.screens.WorkspaceScreen
import com.example.ui.theme.GitForgeTheme

object Routes {
    const val CONNECT = "connect"
    const val REPOS = "repos"
    const val WORKSPACE = "workspace"
    const val EDITOR = "editor"
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            GitForgeApp()
        }
    }
}

@Composable
fun GitForgeApp(
    viewModel: GitForgeViewModel = viewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(state.snackbarMessage, state.errorMessage) {
        val msg = state.errorMessage ?: state.snackbarMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(
                message = msg,
                duration = SnackbarDuration.Short
            )
            viewModel.clearMessages()
        }
    }

    GitForgeTheme(darkTheme = state.darkTheme) {
        if (state.isInitializing) {
            Scaffold(containerColor = MaterialTheme.colorScheme.background) { innerPadding ->
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    CircularProgressIndicator()
                }
            }
        } else {
            val navController = rememberNavController()
            val startDestination = if (state.hasToken) Routes.REPOS else Routes.CONNECT

            Box(modifier = Modifier.fillMaxSize()) {
                NavHost(
                    navController = navController,
                    startDestination = startDestination
                ) {
                    composable(Routes.CONNECT) {
                        ConnectScreen(
                            isConnecting = state.isConnecting,
                            darkTheme = state.darkTheme,
                            recentRepos = state.recentRepoSlugs,
                            onToggleTheme = viewModel::toggleDarkTheme,
                            onConnectToken = { token ->
                                viewModel.connectWithToken(token) {
                                    navController.navigate(Routes.REPOS) {
                                        popUpTo(Routes.CONNECT) { inclusive = true }
                                    }
                                }
                            },
                            onOpenPublicRepo = { slug ->
                                viewModel.openRepositoryBySlug(slug) {
                                    navController.navigate(Routes.WORKSPACE)
                                }
                            }
                        )
                    }

                    composable(Routes.REPOS) {
                        ReposScreen(
                            user = state.currentUser,
                            hasToken = state.hasToken,
                            repos = state.repos,
                            isLoading = state.isLoadingRepos,
                            isCreatingRepo = state.isCreatingRepo,
                            isDeletingRepo = state.isDeletingRepo,
                            searchQuery = state.repoSearchQuery,
                            filter = state.repoFilter,
                            reposTab = state.reposTab,
                            exploreQuery = state.exploreQuery,
                            exploreSort = state.exploreSort,
                            exploreResults = state.exploreResults,
                            isSearchingExplore = state.isSearchingExplore,
                            exploreHasSearched = state.exploreHasSearched,
                            darkTheme = state.darkTheme,
                            onSelectTab = viewModel::setReposTab,
                            onSearchChange = viewModel::updateRepoSearch,
                            onFilterChange = viewModel::updateRepoFilter,
                            onExploreQueryChange = viewModel::updateExploreQuery,
                            onExploreSortChange = viewModel::updateExploreSort,
                            onSearchExplore = viewModel::searchGlobalRepos,
                            onRefresh = viewModel::loadRepositories,
                            onToggleTheme = viewModel::toggleDarkTheme,
                            onOpenRepo = { repo ->
                                viewModel.openRepository(repo)
                                navController.navigate(Routes.WORKSPACE)
                            },
                            onOpenRepoBySlug = { slug ->
                                viewModel.openRepositoryBySlug(slug) {
                                    navController.navigate(Routes.WORKSPACE)
                                }
                            },
                            onCreateRepo = { name, desc, isPriv, autoInit, onDone ->
                                viewModel.createRepository(name, desc, isPriv, autoInit) { created ->
                                    onDone()
                                    viewModel.openRepository(created)
                                    navController.navigate(Routes.WORKSPACE)
                                }
                            },
                            onDeleteRepo = { owner, repoName, onDone ->
                                viewModel.deleteRepository(owner, repoName, onDone)
                            },
                            onLogout = {
                                viewModel.logout {
                                    navController.navigate(Routes.CONNECT) {
                                        popUpTo(0) { inclusive = true }
                                    }
                                }
                            }
                        )
                    }

                    composable(Routes.WORKSPACE) {
                        val activeRepo = state.activeRepo
                        if (activeRepo != null) {
                            WorkspaceScreen(
                                repo = activeRepo,
                                hasToken = state.hasToken,
                                currentUserLogin = state.currentUser?.login,
                                branches = state.branches,
                                currentBranch = state.currentBranch,
                                currentPath = state.currentPath,
                                items = state.directoryItems,
                                draftFolders = state.draftFolders,
                                isLoadingDirectory = state.isLoadingDirectory,
                                isCreatingBranch = state.isCreatingBranch,
                                isDeletingRepo = state.isDeletingRepo,
                                isActiveRepoStarred = state.isActiveRepoStarred,
                                isTogglingStar = state.isTogglingStar,
                                isForkingRepo = state.isForkingRepo,
                                isSelectionMode = state.isSelectionMode,
                                selectedPaths = state.selectedPaths,
                                selectedDraftPaths = state.selectedDraftPaths,
                                isBulkDeleting = state.isBulkDeleting,
                                commits = state.commits,
                                isLoadingCommits = state.isLoadingCommits,
                                releases = state.releases,
                                isLoadingReleases = state.isLoadingReleases,
                                isCreatingRelease = state.isCreatingRelease,
                                issues = state.issues,
                                issuesFilterState = state.issuesFilterState,
                                isLoadingIssues = state.isLoadingIssues,
                                isCreatingIssue = state.isCreatingIssue,
                                uploadQueue = state.uploadQueue,
                                isScanningUpload = state.isScanningUpload,
                                includeUploadRootFolder = state.includeUploadRootFolder,
                                uploadSkippedCount = state.uploadSkippedCount,
                                uploadSkippedFiles = state.uploadSkippedFiles,
                                isUploading = state.isUploading,
                                uploadProgressIndex = state.uploadProgressIndex,
                                uploadTotal = state.uploadTotal,
                                uploadCurrentFileName = state.uploadCurrentFileName,
                                onBack = { navController.popBackStack() },
                                onNavigateUpDir = viewModel::navigateUpDirectory,
                                onNavigateToDir = viewModel::navigateToDirectory,
                                onRefresh = viewModel::refreshDirectory,
                                onSwitchBranch = viewModel::switchBranch,
                                onCreateBranch = viewModel::createNewBranch,
                                onToggleStar = viewModel::toggleStarActiveRepo,
                                onForkRepo = {
                                    viewModel.forkActiveRepo { forked ->
                                        viewModel.openRepository(forked)
                                    }
                                },
                                onLoadCommits = viewModel::loadCommits,
                                onLoadReleases = viewModel::loadReleases,
                                onCreateRelease = viewModel::createRelease,
                                onDeleteRelease = viewModel::deleteRelease,
                                onLoadIssues = viewModel::loadIssues,
                                onCreateIssue = viewModel::createIssue,
                                onToggleIssueState = viewModel::toggleIssueState,
                                onOpenFile = { item ->
                                    viewModel.openExistingFile(item) {
                                        navController.navigate(Routes.EDITOR)
                                    }
                                },
                                onCreateNewFile = { fileName ->
                                    viewModel.openNewFileInEditor(fileName) {
                                        navController.navigate(Routes.EDITOR)
                                    }
                                },
                                onCreateDraftFolder = viewModel::createLocalDraftFolder,
                                onDeleteDraftFolder = viewModel::deleteLocalDraftFolder,
                                onToggleSelectionMode = viewModel::toggleSelectionMode,
                                onToggleFileSelection = viewModel::toggleFileSelection,
                                onToggleDraftSelection = viewModel::toggleDraftSelection,
                                onSelectAllVisible = viewModel::selectAllVisible,
                                onClearSelection = viewModel::clearSelection,
                                onConfirmBulkDelete = viewModel::deleteSelectedItems,
                                onFilesPicked = viewModel::addPickedFilesToQueue,
                                onFolderPicked = viewModel::addPickedFolderToQueue,
                                onZipPicked = viewModel::addPickedZipToQueue,
                                onToggleIncludeRootFolder = viewModel::setIncludeUploadRootFolder,
                                onRemoveUploadFile = viewModel::removeFileFromUploadQueue,
                                onClearUploadQueue = viewModel::clearUploadQueue,
                                onClearUploadSkipped = viewModel::clearUploadSkipped,
                                onCopySkippedFeedback = {
                                    viewModel.showSnackbar("Список пропущених файлів скопійовано")
                                },
                                onStartUpload = viewModel::uploadQueuedFiles,
                                onUpdateRepoSettings = viewModel::updateActiveRepoDetails,
                                onDeleteRepo = {
                                    viewModel.deleteRepository(activeRepo.owner.login, activeRepo.name) {
                                        navController.popBackStack()
                                    }
                                },
                                onCopyUrlFeedback = { viewModel.showSnackbar("Clone URL скопійовано") },
                                onRequestAddToken = {
                                    navController.navigate(Routes.CONNECT)
                                }
                            )
                        }
                    }

                    composable(Routes.EDITOR) {
                        val editorState = state.editorState
                        val repo = state.activeRepo
                        if (editorState != null && repo != null) {
                            val isOwner = state.currentUser?.login?.equals(repo.owner.login, ignoreCase = true) == true
                            EditorScreen(
                                editorState = editorState,
                                canWrite = state.hasToken && (repo.permissions?.push == true || isOwner),
                                editorFontSp = state.editorFontSp,
                                wordWrap = state.wordWrap,
                                onTextChanged = viewModel::updateEditorText,
                                onUndo = viewModel::undoEditor,
                                onRedo = viewModel::redoEditor,
                                onToggleWordWrap = viewModel::toggleWordWrap,
                                onChangeFontSize = viewModel::setEditorFontSp,
                                onCommitAndPush = viewModel::commitAndPushEditorFile,
                                onDeleteFile = { msg ->
                                    viewModel.deleteEditorFile(msg) {
                                        navController.popBackStack()
                                    }
                                },
                                onBack = {
                                    viewModel.closeEditor()
                                    navController.popBackStack()
                                }
                            )
                        }
                    }
                }

                SnackbarHost(
                    hostState = snackbarHostState,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                ) { data ->
                    Snackbar(
                        snackbarData = data,
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        contentColor = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
    }
}
