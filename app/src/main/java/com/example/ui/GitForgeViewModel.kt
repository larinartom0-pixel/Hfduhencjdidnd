package com.example.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.DraftFolderHelper
import com.example.data.local.TokenPreferences
import com.example.data.remote.GitHubBranch
import com.example.data.remote.GitHubCommitEntry
import com.example.data.remote.GitHubContentItem
import com.example.data.remote.GitHubIssue
import com.example.data.remote.GitHubRelease
import com.example.data.remote.GitHubRepo
import com.example.data.remote.GitHubUser
import com.example.data.repository.BatchUploadItem
import com.example.data.repository.GitHubRepository
import com.example.data.repository.PickedUploadFile
import com.example.data.repository.SkipReason
import com.example.data.repository.SkippedUploadFile
import com.example.data.repository.UploadArchiveHelper
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class RepoFilter {
    ALL, PRIVATE, PUBLIC
}

enum class ReposTab {
    MY_REPOS, EXPLORE
}

enum class ExploreSort(val apiValue: String?) {
    BEST_MATCH(null),
    STARS("stars"),
    UPDATED("updated")
}

data class EditorFileState(
    val path: String,
    val fileName: String,
    val branch: String,
    val originalContent: String,
    val currentContent: String,
    val sha: String?,
    val isNewFile: Boolean,
    val isBinary: Boolean = false,
    val isImage: Boolean = false,
    val downloadUrl: String? = null,
    val sizeBytes: Long = 0L,
    val isLoading: Boolean = false,
    val isSaving: Boolean = false,
    val undoStack: List<String> = emptyList(),
    val redoStack: List<String> = emptyList()
) {
    val hasChanges: Boolean
        get() = isNewFile || currentContent != originalContent
}

data class GitForgeUiState(
    val isInitializing: Boolean = true,
    val isConnecting: Boolean = false,
    val hasToken: Boolean = false,
    val currentUser: GitHubUser? = null,
    val darkTheme: Boolean = true,
    val editorFontSp: Int = 13,
    val wordWrap: Boolean = false,

    // Repositories
    val repos: List<GitHubRepo> = emptyList(),
    val isLoadingRepos: Boolean = false,
    val isCreatingRepo: Boolean = false,
    val isDeletingRepo: Boolean = false,
    val repoSearchQuery: String = "",
    val repoFilter: RepoFilter = RepoFilter.ALL,
    val recentRepoSlugs: List<String> = emptyList(),

    // Global Search / Explore
    val reposTab: ReposTab = ReposTab.MY_REPOS,
    val exploreQuery: String = "",
    val exploreSort: ExploreSort = ExploreSort.STARS,
    val exploreResults: List<GitHubRepo> = emptyList(),
    val isSearchingExplore: Boolean = false,
    val exploreHasSearched: Boolean = false,

    // Active Workspace
    val activeRepo: GitHubRepo? = null,
    val branches: List<GitHubBranch> = emptyList(),
    val currentBranch: String = "main",
    val currentPath: String = "",
    val directoryItems: List<GitHubContentItem> = emptyList(),
    val isLoadingDirectory: Boolean = false,
    val isCreatingBranch: Boolean = false,
    val isActiveRepoStarred: Boolean = false,
    val isTogglingStar: Boolean = false,
    val isForkingRepo: Boolean = false,

    // Local Draft Folders
    val draftFolders: Set<String> = emptySet(),

    // Multi-Select & Bulk Delete
    val isSelectionMode: Boolean = false,
    val selectedPaths: Set<String> = emptySet(),
    val selectedDraftPaths: Set<String> = emptySet(),
    val isBulkDeleting: Boolean = false,

    // Commits
    val commits: List<GitHubCommitEntry> = emptyList(),
    val isLoadingCommits: Boolean = false,

    // Releases
    val releases: List<GitHubRelease> = emptyList(),
    val isLoadingReleases: Boolean = false,
    val isCreatingRelease: Boolean = false,

    // Issues & Pull Requests
    val issues: List<GitHubIssue> = emptyList(),
    val issuesFilterState: String = "open",
    val isLoadingIssues: Boolean = false,
    val isCreatingIssue: Boolean = false,

    // Multi-file / Folder / ZIP Upload
    val uploadQueue: List<PickedUploadFile> = emptyList(),
    val isScanningUpload: Boolean = false,
    val includeUploadRootFolder: Boolean = true,
    val uploadSkippedCount: Int = 0,
    val uploadSkippedFiles: List<SkippedUploadFile> = emptyList(),
    val isUploading: Boolean = false,
    val uploadProgressIndex: Int = 0,
    val uploadTotal: Int = 0,
    val uploadCurrentFileName: String = "",

    // Editor
    val editorState: EditorFileState? = null,

    // Feedback
    val snackbarMessage: String? = null,
    val errorMessage: String? = null
)

class GitForgeViewModel(application: Application) : AndroidViewModel(application) {

    private val prefs = TokenPreferences(application.applicationContext)
    private val repository = GitHubRepository()

    private val _uiState = MutableStateFlow(GitForgeUiState())
    val uiState: StateFlow<GitForgeUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            prefs.darkThemeFlow.collect { dark ->
                _uiState.update { it.copy(darkTheme = dark) }
            }
        }
        viewModelScope.launch {
            prefs.editorFontSpFlow.collect { fontSp ->
                _uiState.update { it.copy(editorFontSp = fontSp) }
            }
        }
        viewModelScope.launch {
            prefs.wordWrapFlow.collect { wrap ->
                _uiState.update { it.copy(wordWrap = wrap) }
            }
        }
        viewModelScope.launch {
            prefs.recentReposFlow.collect { recent ->
                _uiState.update { it.copy(recentRepoSlugs = recent) }
            }
        }
        viewModelScope.launch {
            prefs.draftFoldersFlow.collect { drafts ->
                _uiState.update { it.copy(draftFolders = drafts) }
            }
        }
        restoreSession()
    }

    private fun restoreSession() {
        viewModelScope.launch {
            val savedToken = prefs.tokenFlow.first()
            if (!savedToken.isNullOrBlank()) {
                repository.setAuthToken(savedToken)
                val userResult = repository.getCurrentUser()
                userResult.onSuccess { user ->
                    _uiState.update {
                        it.copy(
                            isInitializing = false,
                            hasToken = true,
                            currentUser = user
                        )
                    }
                    loadRepositories()
                }.onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isInitializing = false,
                            hasToken = false,
                            currentUser = null,
                            errorMessage = err.message
                        )
                    }
                }
            } else {
                _uiState.update { it.copy(isInitializing = false, hasToken = false) }
            }
        }
    }

    fun connectWithToken(token: String, onSuccess: () -> Unit) {
        val clean = token.trim()
        if (clean.isEmpty()) {
            showError("Введіть GitHub Personal Access Token")
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isConnecting = true, errorMessage = null) }
            repository.verifyAndGetUser(clean)
                .onSuccess { user ->
                    prefs.saveToken(clean)
                    _uiState.update {
                        it.copy(
                            isConnecting = false,
                            hasToken = true,
                            currentUser = user,
                            snackbarMessage = "Підключено як @${user.login}"
                        )
                    }
                    loadRepositories()
                    onSuccess()
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isConnecting = false,
                            errorMessage = err.message ?: "Не вдалося перевірити токен"
                        )
                    }
                }
        }
    }

    fun logout(onLoggedOut: () -> Unit) {
        viewModelScope.launch {
            prefs.clearToken()
            repository.setAuthToken(null)
            _uiState.update {
                it.copy(
                    hasToken = false,
                    currentUser = null,
                    repos = emptyList(),
                    reposTab = ReposTab.MY_REPOS,
                    activeRepo = null,
                    directoryItems = emptyList(),
                    releases = emptyList(),
                    issues = emptyList(),
                    isActiveRepoStarred = false,
                    isSelectionMode = false,
                    selectedPaths = emptySet(),
                    selectedDraftPaths = emptySet(),
                    editorState = null,
                    snackbarMessage = "Ви вийшли з облікового запису"
                )
            }
            onLoggedOut()
        }
    }

    fun toggleDarkTheme() {
        viewModelScope.launch {
            prefs.setDarkTheme(!_uiState.value.darkTheme)
        }
    }

    fun setEditorFontSp(sp: Int) {
        viewModelScope.launch {
            prefs.setEditorFontSp(sp)
        }
    }

    fun toggleWordWrap() {
        viewModelScope.launch {
            prefs.setWordWrap(!_uiState.value.wordWrap)
        }
    }

    fun loadRepositories() {
        if (!_uiState.value.hasToken) return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingRepos = true) }
            repository.getMyRepositories()
                .onSuccess { list ->
                    _uiState.update {
                        it.copy(isLoadingRepos = false, repos = list)
                    }
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(isLoadingRepos = false, errorMessage = err.message)
                    }
                }
        }
    }

    fun updateRepoSearch(query: String) {
        _uiState.update { it.copy(repoSearchQuery = query) }
    }

    fun updateRepoFilter(filter: RepoFilter) {
        _uiState.update { it.copy(repoFilter = filter) }
    }

    fun setReposTab(tab: ReposTab) {
        _uiState.update { it.copy(reposTab = tab) }
    }

    fun updateExploreQuery(query: String) {
        _uiState.update { it.copy(exploreQuery = query) }
    }

    fun updateExploreSort(sort: ExploreSort) {
        _uiState.update { it.copy(exploreSort = sort) }
        if (_uiState.value.exploreQuery.isNotBlank()) {
            searchGlobalRepos()
        }
    }

    fun searchGlobalRepos() {
        val query = _uiState.value.exploreQuery.trim()
        if (query.isEmpty()) {
            showError("Введіть запит для пошуку репозиторіїв")
            return
        }
        val sort = _uiState.value.exploreSort.apiValue
        viewModelScope.launch {
            _uiState.update { it.copy(isSearchingExplore = true, exploreHasSearched = true) }
            repository.searchRepositories(query = query, sort = sort)
                .onSuccess { list ->
                    _uiState.update {
                        it.copy(isSearchingExplore = false, exploreResults = list)
                    }
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isSearchingExplore = false,
                            errorMessage = err.message ?: "Помилка пошуку репозиторіїв"
                        )
                    }
                }
        }
    }

    fun deleteRepository(owner: String, repo: String, onDeleted: () -> Unit) {
        viewModelScope.launch {
            _uiState.update { it.copy(isDeletingRepo = true) }
            repository.deleteRepository(owner, repo)
                .onSuccess {
                    val targetFull = "$owner/$repo"
                    _uiState.update { state ->
                        val activeMatches = state.activeRepo?.fullName.equals(targetFull, ignoreCase = true)
                        state.copy(
                            isDeletingRepo = false,
                            repos = state.repos.filterNot { it.fullName.equals(targetFull, ignoreCase = true) },
                            exploreResults = state.exploreResults.filterNot { it.fullName.equals(targetFull, ignoreCase = true) },
                            activeRepo = if (activeMatches) null else state.activeRepo,
                            directoryItems = if (activeMatches) emptyList() else state.directoryItems,
                            snackbarMessage = "Репозиторій $repo видалено"
                        )
                    }
                    onDeleted()
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isDeletingRepo = false,
                            errorMessage = err.message ?: "Не вдалося видалити репозиторій"
                        )
                    }
                }
        }
    }

    fun createRepository(
        name: String,
        description: String,
        isPrivate: Boolean,
        autoInit: Boolean,
        onCreated: (GitHubRepo) -> Unit
    ) {
        if (name.isBlank()) {
            showError("Вкажіть назву репозиторію")
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isCreatingRepo = true) }
            repository.createRepository(name, description, isPrivate, autoInit)
                .onSuccess { repo ->
                    _uiState.update {
                        it.copy(
                            isCreatingRepo = false,
                            repos = listOf(repo) + it.repos,
                            snackbarMessage = "Репозиторій ${repo.name} створено"
                        )
                    }
                    onCreated(repo)
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(isCreatingRepo = false, errorMessage = err.message)
                    }
                }
        }
    }

    fun openRepositoryBySlug(slugOrUrl: String, onOpened: () -> Unit) {
        val parsed = parseRepoSlug(slugOrUrl)
        if (parsed == null) {
            showError("Введіть у форматі owner/repo або посилання GitHub")
            return
        }
        val (owner, repoName) = parsed
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingDirectory = true, isConnecting = true) }
            repository.getRepository(owner, repoName)
                .onSuccess { repo ->
                    prefs.addRecentRepo(repo.fullName)
                    _uiState.update { it.copy(isConnecting = false) }
                    openRepository(repo)
                    onOpened()
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isLoadingDirectory = false,
                            isConnecting = false,
                            errorMessage = err.message
                        )
                    }
                }
        }
    }

    fun openRepository(repo: GitHubRepo) {
        viewModelScope.launch {
            prefs.addRecentRepo(repo.fullName)
            _uiState.update {
                it.copy(
                    activeRepo = repo,
                    currentBranch = repo.defaultBranch,
                    currentPath = "",
                    directoryItems = emptyList(),
                    branches = emptyList(),
                    commits = emptyList(),
                    releases = emptyList(),
                    issues = emptyList(),
                    isActiveRepoStarred = false,
                    isSelectionMode = false,
                    selectedPaths = emptySet(),
                    selectedDraftPaths = emptySet(),
                    isLoadingDirectory = true
                )
            }
            // Fetch branches, star state, and root directory in parallel
            launch {
                repository.getBranches(repo.owner.login, repo.name)
                    .onSuccess { branchList ->
                        _uiState.update { it.copy(branches = branchList) }
                    }
            }
            if (_uiState.value.hasToken) {
                launch {
                    repository.isRepoStarred(repo.owner.login, repo.name)
                        .onSuccess { starred ->
                            _uiState.update { it.copy(isActiveRepoStarred = starred) }
                        }
                }
            }
            loadDirectoryInternal(repo.owner.login, repo.name, "", repo.defaultBranch)
        }
    }

    fun toggleStarActiveRepo() {
        val repo = _uiState.value.activeRepo ?: return
        if (!_uiState.value.hasToken) {
            showError("Додайте токен, щоб ставити зірки репозиторіям")
            return
        }
        val target = !_uiState.value.isActiveRepoStarred
        viewModelScope.launch {
            _uiState.update { it.copy(isTogglingStar = true) }
            repository.setRepoStarred(repo.owner.login, repo.name, target)
                .onSuccess { newStarred ->
                    val delta = if (newStarred) 1 else -1
                    _uiState.update { state ->
                        val updatedRepo = state.activeRepo?.let { current ->
                            current.copy(stargazersCount = (current.stargazersCount + delta).coerceAtLeast(0))
                        }
                        state.copy(
                            isTogglingStar = false,
                            isActiveRepoStarred = newStarred,
                            activeRepo = updatedRepo,
                            snackbarMessage = if (newStarred) "Додано в зірочки" else "Зірочку знято"
                        )
                    }
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isTogglingStar = false,
                            errorMessage = err.message ?: "Не вдалося оновити зірку"
                        )
                    }
                }
        }
    }

    fun forkActiveRepo(onForked: (GitHubRepo) -> Unit) {
        val repo = _uiState.value.activeRepo ?: return
        if (!_uiState.value.hasToken) {
            showError("Додайте токен, щоб зробити форк репозиторію")
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isForkingRepo = true) }
            repository.forkRepository(repo.owner.login, repo.name)
                .onSuccess { forked ->
                    _uiState.update { state ->
                        val exists = state.repos.any { it.id == forked.id }
                        state.copy(
                            isForkingRepo = false,
                            repos = if (exists) state.repos else listOf(forked) + state.repos,
                            snackbarMessage = "Форк створено: ${forked.fullName}"
                        )
                    }
                    onForked(forked)
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isForkingRepo = false,
                            errorMessage = err.message ?: "Не вдалося зробити форк"
                        )
                    }
                }
        }
    }

    fun updateActiveRepoDetails(
        newDescription: String,
        newPrivate: Boolean,
        onDone: () -> Unit
    ) {
        val repo = _uiState.value.activeRepo ?: return
        viewModelScope.launch {
            repository.updateRepository(
                owner = repo.owner.login,
                repo = repo.name,
                description = newDescription,
                isPrivate = newPrivate
            ).onSuccess { updated ->
                _uiState.update { state ->
                    state.copy(
                        activeRepo = updated,
                        repos = state.repos.map { if (it.id == updated.id) updated else it },
                        snackbarMessage = "Налаштування репозиторію оновлено"
                    )
                }
                onDone()
            }.onFailure { err ->
                showError(err.message ?: "Не вдалося оновити налаштування")
            }
        }
    }

    fun switchBranch(branchName: String) {
        val repo = _uiState.value.activeRepo ?: return
        _uiState.update {
            it.copy(
                currentBranch = branchName,
                currentPath = "",
                isSelectionMode = false,
                selectedPaths = emptySet(),
                selectedDraftPaths = emptySet()
            )
        }
        viewModelScope.launch {
            loadDirectoryInternal(repo.owner.login, repo.name, "", branchName)
        }
    }

    fun createNewBranch(newBranchName: String, onCreated: () -> Unit) {
        val repo = _uiState.value.activeRepo ?: return
        val cleanName = newBranchName.trim()
        if (cleanName.isEmpty()) {
            showError("Вкажіть назву нової гілки")
            return
        }
        val baseSha = _uiState.value.branches
            .firstOrNull { it.name == _uiState.value.currentBranch }
            ?.commit?.sha
        if (baseSha == null) {
            showError("Не знайдено базовий коміт гілки")
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isCreatingBranch = true) }
            repository.createBranch(repo.owner.login, repo.name, cleanName, baseSha)
                .onSuccess {
                    val refreshed = repository.getBranches(repo.owner.login, repo.name).getOrNull()
                    _uiState.update {
                        it.copy(
                            isCreatingBranch = false,
                            branches = refreshed ?: it.branches,
                            currentBranch = cleanName,
                            currentPath = "",
                            isSelectionMode = false,
                            selectedPaths = emptySet(),
                            selectedDraftPaths = emptySet(),
                            snackbarMessage = "Створено гілку $cleanName"
                        )
                    }
                    loadDirectoryInternal(repo.owner.login, repo.name, "", cleanName)
                    onCreated()
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(isCreatingBranch = false, errorMessage = err.message)
                    }
                }
        }
    }

    fun navigateToDirectory(path: String) {
        val repo = _uiState.value.activeRepo ?: return
        val cleanPath = path.trim('/')
        _uiState.update {
            it.copy(
                currentPath = cleanPath,
                isSelectionMode = false,
                selectedPaths = emptySet(),
                selectedDraftPaths = emptySet()
            )
        }
        viewModelScope.launch {
            loadDirectoryInternal(repo.owner.login, repo.name, cleanPath, _uiState.value.currentBranch)
        }
    }

    fun navigateUpDirectory(): Boolean {
        val current = _uiState.value.currentPath
        if (current.isEmpty()) return false
        val parent = current.substringBeforeLast('/', "")
        navigateToDirectory(parent)
        return true
    }

    fun refreshDirectory() {
        val repo = _uiState.value.activeRepo ?: return
        viewModelScope.launch {
            loadDirectoryInternal(
                repo.owner.login,
                repo.name,
                _uiState.value.currentPath,
                _uiState.value.currentBranch
            )
        }
    }

    fun createLocalDraftFolder(nameOrPath: String) {
        val repo = _uiState.value.activeRepo ?: return
        val branch = _uiState.value.currentBranch
        val segments = nameOrPath
            .replace('\\', '/')
            .split("/")
            .map { it.trim() }
            .filter { it.isNotEmpty() && it != "." }
        if (segments.isEmpty()) {
            showError("Введіть коректну назву папки")
            return
        }
        if (segments.any { it == ".." }) {
            showError("Недопустимий шлях папки")
            return
        }
        val relPath = segments.joinToString("/")
        val baseDir = _uiState.value.currentPath.trim('/')
        val fullPath = if (baseDir.isEmpty()) relPath else "$baseDir/$relPath"
        viewModelScope.launch {
            prefs.addDraftFolder(repo.fullName, branch, fullPath)
            _uiState.update {
                it.copy(snackbarMessage = "Локальну папку «$relPath» створено. Додайте файл, щоб зберегти її на GitHub.")
            }
        }
    }

    fun deleteLocalDraftFolder(folderPath: String) {
        val repo = _uiState.value.activeRepo ?: return
        val branch = _uiState.value.currentBranch
        viewModelScope.launch {
            prefs.removeDraftFolderAndChildren(repo.fullName, branch, folderPath)
            _uiState.update { state ->
                val nextSelectedDrafts = state.selectedDraftPaths - folderPath
                val stillInSelection = state.isSelectionMode &&
                    (state.selectedPaths.isNotEmpty() || nextSelectedDrafts.isNotEmpty())
                state.copy(
                    selectedDraftPaths = nextSelectedDrafts,
                    isSelectionMode = stillInSelection,
                    snackbarMessage = "Локальну папку видалено"
                )
            }
        }
    }

    fun toggleSelectionMode() {
        _uiState.update { state ->
            if (state.isSelectionMode) {
                state.copy(
                    isSelectionMode = false,
                    selectedPaths = emptySet(),
                    selectedDraftPaths = emptySet()
                )
            } else {
                state.copy(isSelectionMode = true)
            }
        }
    }

    fun toggleFileSelection(path: String) {
        _uiState.update { state ->
            val next = if (path in state.selectedPaths) {
                state.selectedPaths - path
            } else {
                state.selectedPaths + path
            }
            state.copy(
                isSelectionMode = true,
                selectedPaths = next
            )
        }
    }

    fun toggleDraftSelection(path: String) {
        _uiState.update { state ->
            val next = if (path in state.selectedDraftPaths) {
                state.selectedDraftPaths - path
            } else {
                state.selectedDraftPaths + path
            }
            state.copy(
                isSelectionMode = true,
                selectedDraftPaths = next
            )
        }
    }

    fun selectAllVisible(visibleDraftPaths: List<String>) {
        _uiState.update { state ->
            state.copy(
                isSelectionMode = true,
                selectedPaths = state.directoryItems.map { it.path }.toSet(),
                selectedDraftPaths = visibleDraftPaths.toSet()
            )
        }
    }

    fun clearSelection() {
        _uiState.update {
            it.copy(
                isSelectionMode = false,
                selectedPaths = emptySet(),
                selectedDraftPaths = emptySet()
            )
        }
    }

    fun deleteSelectedItems(commitMessage: String, onDone: () -> Unit) {
        val repo = _uiState.value.activeRepo ?: return
        val branch = _uiState.value.currentBranch
        val selectedRemote = _uiState.value.selectedPaths
        val selectedDrafts = _uiState.value.selectedDraftPaths

        if (selectedRemote.isEmpty() && selectedDrafts.isEmpty()) {
            clearSelection()
            onDone()
            return
        }

        val itemsByPath = _uiState.value.directoryItems.associateBy { it.path }
        val filePaths = selectedRemote.filter { itemsByPath[it]?.type != "dir" }.toSet()
        val dirPaths = selectedRemote.filter { itemsByPath[it]?.type == "dir" }.toSet()

        viewModelScope.launch {
            _uiState.update { it.copy(isBulkDeleting = true) }

            selectedDrafts.forEach { draftPath ->
                prefs.removeDraftFolderAndChildren(repo.fullName, branch, draftPath)
            }

            if (filePaths.isEmpty() && dirPaths.isEmpty()) {
                _uiState.update {
                    it.copy(
                        isBulkDeleting = false,
                        isSelectionMode = false,
                        selectedPaths = emptySet(),
                        selectedDraftPaths = emptySet(),
                        snackbarMessage = "Локальні папки видалено"
                    )
                }
                onDone()
                return@launch
            }

            repository.deleteBatchAtomically(
                owner = repo.owner.login,
                repo = repo.name,
                branch = branch,
                filePaths = filePaths,
                dirPaths = dirPaths,
                commitMessage = commitMessage
            ).onSuccess { deletedCount ->
                _uiState.update {
                    it.copy(
                        isBulkDeleting = false,
                        isSelectionMode = false,
                        selectedPaths = emptySet(),
                        selectedDraftPaths = emptySet(),
                        snackbarMessage = "Видалено файлів одним комітом: $deletedCount"
                    )
                }
                loadDirectoryInternal(
                    repo.owner.login,
                    repo.name,
                    _uiState.value.currentPath,
                    branch
                )
                onDone()
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isBulkDeleting = false,
                        errorMessage = err.message ?: "Помилка масового видалення"
                    )
                }
            }
        }
    }

    private suspend fun loadDirectoryInternal(
        owner: String,
        repo: String,
        path: String,
        branch: String
    ) {
        val cleanPath = path.trim('/')
        _uiState.update { it.copy(isLoadingDirectory = true) }
        repository.getDirectoryContents(owner, repo, cleanPath, branch)
            .onSuccess { items ->
                _uiState.update {
                    it.copy(isLoadingDirectory = false, directoryItems = items)
                }
            }
            .onFailure { err ->
                val isNotFound = err.message?.contains("404") == true ||
                    err.message?.contains("empty", ignoreCase = true) == true ||
                    err.message?.contains("Not Found", ignoreCase = true) == true
                val draftPrefix = "${owner}/${repo}::${branch}::"
                val isLocalDraftPath = cleanPath.isNotEmpty() && _uiState.value.draftFolders.any { entry ->
                    if (!entry.startsWith(draftPrefix)) return@any false
                    val draftPath = entry.removePrefix(draftPrefix).trim('/')
                    draftPath == cleanPath || draftPath.startsWith("$cleanPath/")
                }
                val treatAsEmpty = isNotFound && (cleanPath.isEmpty() || isLocalDraftPath)
                _uiState.update {
                    it.copy(
                        isLoadingDirectory = false,
                        directoryItems = if (treatAsEmpty) emptyList() else it.directoryItems,
                        errorMessage = if (treatAsEmpty) null else err.message
                    )
                }
            }
    }

    fun loadCommits() {
        val repo = _uiState.value.activeRepo ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingCommits = true) }
            repository.getCommits(repo.owner.login, repo.name, _uiState.value.currentBranch)
                .onSuccess { list ->
                    _uiState.update { it.copy(isLoadingCommits = false, commits = list) }
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(isLoadingCommits = false, errorMessage = err.message)
                    }
                }
        }
    }

    fun loadReleases() {
        val repo = _uiState.value.activeRepo ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingReleases = true) }
            repository.getReleases(repo.owner.login, repo.name)
                .onSuccess { list ->
                    _uiState.update { it.copy(isLoadingReleases = false, releases = list) }
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isLoadingReleases = false,
                            errorMessage = err.message ?: "Не вдалося завантажити релізи"
                        )
                    }
                }
        }
    }

    fun createRelease(
        tag: String,
        name: String,
        body: String,
        prerelease: Boolean,
        onCreated: () -> Unit
    ) {
        val repo = _uiState.value.activeRepo ?: return
        val cleanTag = tag.trim()
        if (cleanTag.isEmpty()) {
            showError("Вкажіть тег релізу (напр. v1.0.0)")
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isCreatingRelease = true) }
            repository.createRelease(
                owner = repo.owner.login,
                repo = repo.name,
                tagName = cleanTag,
                targetBranch = _uiState.value.currentBranch,
                name = name,
                body = body,
                prerelease = prerelease
            ).onSuccess { created ->
                _uiState.update { state ->
                    state.copy(
                        isCreatingRelease = false,
                        releases = listOf(created) + state.releases,
                        snackbarMessage = "Реліз ${created.tagName} опубліковано"
                    )
                }
                onCreated()
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isCreatingRelease = false,
                        errorMessage = err.message ?: "Не вдалося створити реліз"
                    )
                }
            }
        }
    }

    fun deleteRelease(releaseId: Long) {
        val repo = _uiState.value.activeRepo ?: return
        viewModelScope.launch {
            repository.deleteRelease(repo.owner.login, repo.name, releaseId)
                .onSuccess {
                    _uiState.update { state ->
                        state.copy(
                            releases = state.releases.filterNot { it.id == releaseId },
                            snackbarMessage = "Реліз видалено"
                        )
                    }
                }
                .onFailure { err ->
                    showError(err.message ?: "Не вдалося видалити реліз")
                }
        }
    }

    fun loadIssues(stateFilter: String = _uiState.value.issuesFilterState) {
        val repo = _uiState.value.activeRepo ?: return
        _uiState.update { it.copy(issuesFilterState = stateFilter, isLoadingIssues = true) }
        viewModelScope.launch {
            repository.getIssues(repo.owner.login, repo.name, stateFilter)
                .onSuccess { list ->
                    _uiState.update { it.copy(isLoadingIssues = false, issues = list) }
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isLoadingIssues = false,
                            errorMessage = err.message ?: "Не вдалося завантажити Issues"
                        )
                    }
                }
        }
    }

    fun createIssue(title: String, body: String, onCreated: () -> Unit) {
        val repo = _uiState.value.activeRepo ?: return
        if (title.isBlank()) {
            showError("Вкажіть заголовок Issue")
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isCreatingIssue = true) }
            repository.createIssue(repo.owner.login, repo.name, title, body)
                .onSuccess { created ->
                    _uiState.update { state ->
                        val nextList = if (state.issuesFilterState == "open") {
                            listOf(created) + state.issues
                        } else {
                            state.issues
                        }
                        state.copy(
                            isCreatingIssue = false,
                            issues = nextList,
                            activeRepo = state.activeRepo?.copy(
                                openIssuesCount = (state.activeRepo.openIssuesCount + 1)
                            ),
                            snackbarMessage = "Issue #${created.number} створено"
                        )
                    }
                    onCreated()
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isCreatingIssue = false,
                            errorMessage = err.message ?: "Не вдалося створити Issue"
                        )
                    }
                }
        }
    }

    fun toggleIssueState(issue: GitHubIssue) {
        val repo = _uiState.value.activeRepo ?: return
        val newState = if (issue.state == "open") "closed" else "open"
        viewModelScope.launch {
            repository.updateIssueState(repo.owner.login, repo.name, issue.number, newState)
                .onSuccess { updated ->
                    _uiState.update { state ->
                        val nextList = if (state.issuesFilterState == updated.state) {
                            state.issues.map { if (it.id == updated.id) updated else it }
                        } else {
                            state.issues.filterNot { it.id == updated.id }
                        }
                        val delta = if (updated.state == "open") 1 else -1
                        state.copy(
                            issues = nextList,
                            activeRepo = state.activeRepo?.let { cur ->
                                cur.copy(openIssuesCount = (cur.openIssuesCount + delta).coerceAtLeast(0))
                            },
                            snackbarMessage = if (newState == "closed") {
                                "#${issue.number} закрито"
                            } else {
                                "#${issue.number} знову відкрито"
                            }
                        )
                    }
                }
                .onFailure { err ->
                    showError(err.message ?: "Не вдалося оновити статус")
                }
        }
    }

    fun addPickedFilesToQueue(uris: List<Uri>) {
        if (uris.isEmpty()) return
        val context = getApplication<Application>().applicationContext
        viewModelScope.launch {
            _uiState.update { it.copy(isScanningUpload = true) }
            val picked = mutableListOf<PickedUploadFile>()
            val newSkipped = mutableListOf<SkippedUploadFile>()
            uris.forEach { uri ->
                val meta = runCatching { repository.readUriMetadata(context, uri) }.getOrNull()
                if (meta == null) {
                    val fallbackName = uri.lastPathSegment?.substringAfterLast('/') ?: uri.toString()
                    newSkipped.add(SkippedUploadFile(fallbackName, SkipReason.UNREADABLE))
                } else if (meta.sizeBytes > UploadArchiveHelper.MAX_SINGLE_FILE_BYTES) {
                    newSkipped.add(
                        SkippedUploadFile(meta.fileName, SkipReason.TOO_LARGE, meta.sizeBytes)
                    )
                } else {
                    picked.add(meta)
                }
            }
            _uiState.update { state ->
                val existingIds = state.uploadQueue.map { it.id }.toSet()
                val uniqueNew = picked.filter { it.id !in existingIds }
                val remainingSlots = (UploadArchiveHelper.MAX_BATCH_FILES - state.uploadQueue.size).coerceAtLeast(0)
                val accepted = uniqueNew.take(remainingSlots)
                val overflow = uniqueNew.drop(remainingSlots).map {
                    SkippedUploadFile(it.rawRelativePath, SkipReason.BATCH_LIMIT, it.sizeBytes)
                }
                val batchSkipped = newSkipped + overflow
                val mergedSkipped = (state.uploadSkippedFiles + batchSkipped)
                    .distinctBy { it.path to it.reason }
                    .take(UploadArchiveHelper.MAX_SKIPPED_DETAILS)
                state.copy(
                    isScanningUpload = false,
                    uploadQueue = state.uploadQueue + accepted,
                    uploadSkippedFiles = mergedSkipped,
                    uploadSkippedCount = state.uploadSkippedCount + batchSkipped.size,
                    snackbarMessage = if (batchSkipped.isNotEmpty()) {
                        "Додано: ${accepted.size}, не додано: ${batchSkipped.size}"
                    } else null
                )
            }
        }
    }

    fun addPickedFolderToQueue(treeUri: Uri) {
        val context = getApplication<Application>().applicationContext
        viewModelScope.launch {
            _uiState.update { it.copy(isScanningUpload = true, errorMessage = null) }
            runCatching {
                UploadArchiveHelper.scanDocumentTree(context, treeUri)
            }.onSuccess { result ->
                if (result.files.isEmpty()) {
                    _uiState.update { state ->
                        val mergedSkipped = (state.uploadSkippedFiles + result.skippedFiles)
                            .distinctBy { it.path to it.reason }
                            .take(UploadArchiveHelper.MAX_SKIPPED_DETAILS)
                        state.copy(
                            isScanningUpload = false,
                            uploadSkippedFiles = mergedSkipped,
                            uploadSkippedCount = state.uploadSkippedCount + result.skippedCount,
                            errorMessage = if (result.skippedCount > 0) {
                                "Не вдалося додати файли (${result.skippedCount}). Перегляньте список нижче."
                            } else {
                                "У вибраній папці немає доступних файлів"
                            }
                        )
                    }
                } else {
                    _uiState.update { state ->
                        val existingIds = state.uploadQueue.map { it.id }.toSet()
                        val uniqueNew = result.files.filter { it.id !in existingIds }
                        val remainingSlots = (UploadArchiveHelper.MAX_BATCH_FILES - state.uploadQueue.size).coerceAtLeast(0)
                        val accepted = uniqueNew.take(remainingSlots)
                        val overflow = uniqueNew.drop(remainingSlots).map {
                            SkippedUploadFile(it.rawRelativePath, SkipReason.BATCH_LIMIT, it.sizeBytes)
                        }
                        val totalNewSkippedCount = result.skippedCount + overflow.size
                        val mergedSkipped = (state.uploadSkippedFiles + result.skippedFiles + overflow)
                            .distinctBy { it.path to it.reason }
                            .take(UploadArchiveHelper.MAX_SKIPPED_DETAILS)
                        state.copy(
                            isScanningUpload = false,
                            uploadQueue = state.uploadQueue + accepted,
                            uploadSkippedFiles = mergedSkipped,
                            uploadSkippedCount = state.uploadSkippedCount + totalNewSkippedCount,
                            snackbarMessage = "Додано файлів із папки: ${accepted.size}" +
                                if (totalNewSkippedCount > 0) " (пропущено: $totalNewSkippedCount)" else ""
                        )
                    }
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isScanningUpload = false,
                        errorMessage = err.message ?: "Не вдалося прочитати папку"
                    )
                }
            }
        }
    }

    fun addPickedZipToQueue(zipUri: Uri) {
        val context = getApplication<Application>().applicationContext
        viewModelScope.launch {
            _uiState.update { it.copy(isScanningUpload = true, errorMessage = null) }
            runCatching {
                UploadArchiveHelper.extractZipToQueue(context, zipUri)
            }.onSuccess { result ->
                if (result.files.isEmpty()) {
                    _uiState.update { state ->
                        val mergedSkipped = (state.uploadSkippedFiles + result.skippedFiles)
                            .distinctBy { it.path to it.reason }
                            .take(UploadArchiveHelper.MAX_SKIPPED_DETAILS)
                        state.copy(
                            isScanningUpload = false,
                            uploadSkippedFiles = mergedSkipped,
                            uploadSkippedCount = state.uploadSkippedCount + result.skippedCount,
                            errorMessage = if (result.skippedCount > 0) {
                                "Не вдалося додати файли із ZIP (${result.skippedCount}). Перегляньте список нижче."
                            } else {
                                "У ZIP-архіві не знайдено файлів для завантаження"
                            }
                        )
                    }
                } else {
                    _uiState.update { state ->
                        val remainingSlots = (UploadArchiveHelper.MAX_BATCH_FILES - state.uploadQueue.size).coerceAtLeast(0)
                        val accepted = result.files.take(remainingSlots)
                        val overflowFiles = result.files.drop(remainingSlots)
                        if (overflowFiles.isNotEmpty()) {
                            UploadArchiveHelper.cleanupTempFiles(overflowFiles)
                        }
                        val overflow = overflowFiles.map {
                            SkippedUploadFile(it.rawRelativePath, SkipReason.BATCH_LIMIT, it.sizeBytes)
                        }
                        val totalNewSkippedCount = result.skippedCount + overflow.size
                        val mergedSkipped = (state.uploadSkippedFiles + result.skippedFiles + overflow)
                            .distinctBy { it.path to it.reason }
                            .take(UploadArchiveHelper.MAX_SKIPPED_DETAILS)
                        state.copy(
                            isScanningUpload = false,
                            uploadQueue = state.uploadQueue + accepted,
                            uploadSkippedFiles = mergedSkipped,
                            uploadSkippedCount = state.uploadSkippedCount + totalNewSkippedCount,
                            snackbarMessage = "Розпаковано файлів із ZIP: ${accepted.size}" +
                                if (totalNewSkippedCount > 0) " (пропущено: $totalNewSkippedCount)" else ""
                        )
                    }
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isScanningUpload = false,
                        errorMessage = err.message ?: "Не вдалося розпакувати ZIP-архів"
                    )
                }
            }
        }
    }

    fun setIncludeUploadRootFolder(include: Boolean) {
        _uiState.update { it.copy(includeUploadRootFolder = include) }
    }

    fun removeFileFromUploadQueue(fileId: String) {
        val removed = _uiState.value.uploadQueue.filter { it.id == fileId }
        if (removed.isNotEmpty()) {
            UploadArchiveHelper.cleanupTempFiles(removed)
        }
        _uiState.update { state ->
            val nextQueue = state.uploadQueue.filterNot { it.id == fileId }
            state.copy(
                uploadQueue = nextQueue,
                uploadSkippedCount = if (nextQueue.isEmpty()) 0 else state.uploadSkippedCount,
                uploadSkippedFiles = if (nextQueue.isEmpty()) emptyList() else state.uploadSkippedFiles
            )
        }
    }

    fun clearUploadSkipped() {
        _uiState.update {
            it.copy(
                uploadSkippedCount = 0,
                uploadSkippedFiles = emptyList()
            )
        }
    }

    fun clearUploadQueue() {
        val currentQueue = _uiState.value.uploadQueue
        if (currentQueue.isNotEmpty()) {
            UploadArchiveHelper.cleanupTempFiles(currentQueue)
        }
        _uiState.update {
            it.copy(
                uploadQueue = emptyList(),
                uploadSkippedCount = 0,
                uploadSkippedFiles = emptyList(),
                uploadCurrentFileName = ""
            )
        }
    }

    fun uploadQueuedFiles(commitMessage: String, onAllUploaded: () -> Unit) {
        val repo = _uiState.value.activeRepo ?: return
        val queue = _uiState.value.uploadQueue
        if (queue.isEmpty()) {
            showError("Оберіть файли, папку або ZIP-архів для завантаження")
            return
        }
        val context = getApplication<Application>().applicationContext
        val baseDir = _uiState.value.currentPath.trim('/')
        val branch = _uiState.value.currentBranch
        val includeRoot = _uiState.value.includeUploadRootFolder
        val canStripRoot = UploadArchiveHelper.hasSharedRootFolder(queue)

        // Deduplicate by resolved target path (last entry wins)
        val batchByPath = linkedMapOf<String, BatchUploadItem>()
        queue.forEach { file ->
            val relative = UploadArchiveHelper.resolveRelativePath(file, includeRoot, canStripRoot)
            val targetPath = if (baseDir.isEmpty()) relative else "$baseDir/$relative"
            batchByPath[targetPath] = BatchUploadItem(
                targetPath = targetPath,
                bytesProvider = { repository.readPickedFileBytes(context, file) }
            )
        }
        val batchItems = batchByPath.values.toList()

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isUploading = true,
                    uploadProgressIndex = 0,
                    uploadTotal = batchItems.size,
                    uploadCurrentFileName = ""
                )
            }

            val defaultMessage = if (batchItems.size == 1) {
                "Upload ${batchItems.first().targetPath.substringAfterLast('/')}"
            } else {
                "Upload ${batchItems.size} files via GitForge"
            }
            val finalMessage = commitMessage.trim().ifEmpty { defaultMessage }

            repository.uploadBatchAtomically(
                owner = repo.owner.login,
                repo = repo.name,
                branch = branch,
                items = batchItems,
                commitMessage = finalMessage,
                onProgress = { current, total, path ->
                    _uiState.update {
                        it.copy(
                            uploadProgressIndex = current,
                            uploadTotal = total,
                            uploadCurrentFileName = path
                        )
                    }
                }
            ).onSuccess { count ->
                UploadArchiveHelper.cleanupTempFiles(queue)
                batchItems.forEach { uploaded ->
                    prefs.clearDraftFoldersCoveredByFile(repo.fullName, branch, uploaded.targetPath)
                }
                _uiState.update {
                    it.copy(
                        isUploading = false,
                        uploadProgressIndex = 0,
                        uploadTotal = 0,
                        uploadCurrentFileName = "",
                        uploadQueue = emptyList(),
                        uploadSkippedCount = 0,
                        uploadSkippedFiles = emptyList(),
                        snackbarMessage = "Закомічено файлів: $count"
                    )
                }
                loadDirectoryInternal(repo.owner.login, repo.name, baseDir, branch)
                onAllUploaded()
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isUploading = false,
                        uploadProgressIndex = 0,
                        uploadTotal = 0,
                        uploadCurrentFileName = "",
                        errorMessage = err.message ?: "Помилка завантаження файлів"
                    )
                }
            }
        }
    }

    fun openExistingFile(item: GitHubContentItem, onReady: () -> Unit) {
        val repo = _uiState.value.activeRepo ?: return
        val branch = _uiState.value.currentBranch
        val isImage = com.example.ui.components.isLikelyImageFile(item.name)
        val isBinary = com.example.ui.components.isLikelyBinaryFile(item.name) || item.size > 900_000

        _uiState.update {
            it.copy(
                editorState = EditorFileState(
                    path = item.path,
                    fileName = item.name,
                    branch = branch,
                    originalContent = "",
                    currentContent = "",
                    sha = item.sha,
                    isNewFile = false,
                    isBinary = isBinary,
                    isImage = isImage,
                    downloadUrl = item.downloadUrl,
                    sizeBytes = item.size,
                    isLoading = !isBinary
                )
            )
        }
        onReady()

        if (!isBinary) {
            viewModelScope.launch {
                repository.getFile(repo.owner.login, repo.name, item.path, branch)
                    .onSuccess { fullItem ->
                        val decoded = repository.decodeBase64ToText(fullItem.content)
                        _uiState.update { state ->
                            val current = state.editorState ?: return@update state
                            state.copy(
                                editorState = current.copy(
                                    originalContent = decoded,
                                    currentContent = decoded,
                                    sha = fullItem.sha,
                                    downloadUrl = fullItem.downloadUrl,
                                    isLoading = false
                                )
                            )
                        }
                    }
                    .onFailure { err ->
                        _uiState.update { state ->
                            state.copy(
                                editorState = state.editorState?.copy(isLoading = false),
                                errorMessage = err.message
                            )
                        }
                    }
            }
        }
    }

    fun openNewFileInEditor(fileNameOrRelativePath: String, onReady: () -> Unit) {
        val raw = fileNameOrRelativePath.trim().trimStart('/')
        if (raw.isEmpty()) {
            showError("Вкажіть назву файлу")
            return
        }
        val normalizedInput = if (raw.endsWith("/")) "${raw}.gitkeep" else raw
        val cleanInput = normalizedInput.trim('/')
        val baseDir = _uiState.value.currentPath.trim('/')
        val fullPath = if (baseDir.isEmpty()) cleanInput else "$baseDir/$cleanInput"
        val justName = fullPath.substringAfterLast('/')
        _uiState.update {
            it.copy(
                editorState = EditorFileState(
                    path = fullPath,
                    fileName = justName,
                    branch = it.currentBranch,
                    originalContent = "",
                    currentContent = "",
                    sha = null,
                    isNewFile = true,
                    isBinary = false,
                    isLoading = false
                )
            )
        }
        onReady()
    }

    fun updateEditorText(newText: String) {
        _uiState.update { state ->
            val editor = state.editorState ?: return@update state
            if (newText == editor.currentContent) return@update state
            val nextUndo = (editor.undoStack + editor.currentContent).takeLast(40)
            state.copy(
                editorState = editor.copy(
                    currentContent = newText,
                    undoStack = nextUndo,
                    redoStack = emptyList()
                )
            )
        }
    }

    fun undoEditor() {
        _uiState.update { state ->
            val editor = state.editorState ?: return@update state
            val prev = editor.undoStack.lastOrNull() ?: return@update state
            state.copy(
                editorState = editor.copy(
                    currentContent = prev,
                    undoStack = editor.undoStack.dropLast(1),
                    redoStack = (editor.redoStack + editor.currentContent).takeLast(40)
                )
            )
        }
    }

    fun redoEditor() {
        _uiState.update { state ->
            val editor = state.editorState ?: return@update state
            val next = editor.redoStack.lastOrNull() ?: return@update state
            state.copy(
                editorState = editor.copy(
                    currentContent = next,
                    undoStack = (editor.undoStack + editor.currentContent).takeLast(40),
                    redoStack = editor.redoStack.dropLast(1)
                )
            )
        }
    }

    fun commitAndPushEditorFile(commitMessage: String) {
        val repo = _uiState.value.activeRepo ?: return
        val editor = _uiState.value.editorState ?: return
        if (!_uiState.value.hasToken) {
            showError("Для збереження змін потрібен GitHub токен")
            return
        }
        viewModelScope.launch {
            _uiState.update {
                it.copy(editorState = editor.copy(isSaving = true))
            }
            val msg = commitMessage.trim().ifEmpty {
                if (editor.isNewFile) "Create ${editor.fileName}" else "Update ${editor.fileName}"
            }
            repository.saveTextFile(
                owner = repo.owner.login,
                repo = repo.name,
                path = editor.path,
                branch = editor.branch,
                contentText = editor.currentContent,
                commitMessage = msg,
                existingSha = editor.sha
            ).onSuccess { response ->
                val newSha = response.content?.sha ?: editor.sha
                prefs.clearDraftFoldersCoveredByFile(repo.fullName, editor.branch, editor.path)
                _uiState.update { state ->
                    state.copy(
                        editorState = state.editorState?.copy(
                            originalContent = editor.currentContent,
                            sha = newSha,
                            isNewFile = false,
                            isSaving = false
                        ),
                        snackbarMessage = "Збережено та запушено на GitHub"
                    )
                }
                loadDirectoryInternal(
                    repo.owner.login,
                    repo.name,
                    _uiState.value.currentPath,
                    editor.branch
                )
            }.onFailure { err ->
                _uiState.update { state ->
                    state.copy(
                        editorState = state.editorState?.copy(isSaving = false),
                        errorMessage = err.message
                    )
                }
            }
        }
    }

    fun deleteEditorFile(commitMessage: String, onDeleted: () -> Unit) {
        val repo = _uiState.value.activeRepo ?: return
        val editor = _uiState.value.editorState ?: return
        val sha = editor.sha ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(editorState = editor.copy(isSaving = true)) }
            repository.deleteFile(
                owner = repo.owner.login,
                repo = repo.name,
                path = editor.path,
                branch = editor.branch,
                sha = sha,
                commitMessage = commitMessage.trim().ifEmpty { "Delete ${editor.fileName}" }
            ).onSuccess {
                _uiState.update {
                    it.copy(
                        editorState = null,
                        snackbarMessage = "Файл ${editor.fileName} видалено"
                    )
                }
                loadDirectoryInternal(
                    repo.owner.login,
                    repo.name,
                    _uiState.value.currentPath,
                    editor.branch
                )
                onDeleted()
            }.onFailure { err ->
                _uiState.update { state ->
                    state.copy(
                        editorState = state.editorState?.copy(isSaving = false),
                        errorMessage = err.message
                    )
                }
            }
        }
    }

    fun closeEditor() {
        _uiState.update { it.copy(editorState = null) }
    }

    fun clearMessages() {
        _uiState.update { it.copy(snackbarMessage = null, errorMessage = null) }
    }

    fun showError(message: String) {
        _uiState.update { it.copy(errorMessage = message) }
    }

    fun showSnackbar(message: String) {
        _uiState.update { it.copy(snackbarMessage = message) }
    }

    override fun onCleared() {
        super.onCleared()
        UploadArchiveHelper.cleanupTempFiles(_uiState.value.uploadQueue)
    }

    companion object {
        fun parseRepoSlug(raw: String): Pair<String, String>? {
            val cleaned = raw.trim()
                .removePrefix("https://")
                .removePrefix("http://")
                .removePrefix("github.com/")
                .removeSuffix(".git")
                .trim('/')
            val parts = cleaned.split("/").filter { it.isNotBlank() }
            if (parts.size < 2) return null
            return parts[0] to parts[1]
        }
    }
}
