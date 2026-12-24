package com.example.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.TokenPreferences
import com.example.data.remote.GitHubBranch
import com.example.data.remote.GitHubCommitEntry
import com.example.data.remote.GitHubContentItem
import com.example.data.remote.GitHubRepo
import com.example.data.remote.GitHubUser
import com.example.data.repository.BatchUploadItem
import com.example.data.repository.GitHubRepository
import com.example.data.repository.PickedUploadFile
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
    val repoSearchQuery: String = "",
    val repoFilter: RepoFilter = RepoFilter.ALL,
    val recentRepoSlugs: List<String> = emptyList(),

    // Active Workspace
    val activeRepo: GitHubRepo? = null,
    val branches: List<GitHubBranch> = emptyList(),
    val currentBranch: String = "main",
    val currentPath: String = "",
    val directoryItems: List<GitHubContentItem> = emptyList(),
    val isLoadingDirectory: Boolean = false,
    val isCreatingBranch: Boolean = false,

    // Commits
    val commits: List<GitHubCommitEntry> = emptyList(),
    val isLoadingCommits: Boolean = false,

    // Multi-file / Folder / ZIP Upload
    val uploadQueue: List<PickedUploadFile> = emptyList(),
    val isScanningUpload: Boolean = false,
    val includeUploadRootFolder: Boolean = true,
    val uploadSkippedCount: Int = 0,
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
                    activeRepo = null,
                    directoryItems = emptyList(),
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
                    isLoadingDirectory = true
                )
            }
            // Fetch branches and root directory in parallel
            launch {
                repository.getBranches(repo.owner.login, repo.name)
                    .onSuccess { branchList ->
                        _uiState.update { it.copy(branches = branchList) }
                    }
            }
            loadDirectoryInternal(repo.owner.login, repo.name, "", repo.defaultBranch)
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
        _uiState.update { it.copy(currentBranch = branchName, currentPath = "") }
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
        _uiState.update { it.copy(currentPath = cleanPath) }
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

    private suspend fun loadDirectoryInternal(
        owner: String,
        repo: String,
        path: String,
        branch: String
    ) {
        _uiState.update { it.copy(isLoadingDirectory = true) }
        repository.getDirectoryContents(owner, repo, path, branch)
            .onSuccess { items ->
                _uiState.update {
                    it.copy(isLoadingDirectory = false, directoryItems = items)
                }
            }
            .onFailure { err ->
                // Empty repo (404 on root contents) should show clean empty state rather than blocking crash
                val isEmptyRepo = path.isEmpty() && (err.message?.contains("404") == true || err.message?.contains("empty", ignoreCase = true) == true)
                _uiState.update {
                    it.copy(
                        isLoadingDirectory = false,
                        directoryItems = if (isEmptyRepo) emptyList() else it.directoryItems,
                        errorMessage = if (isEmptyRepo) null else err.message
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

    fun addPickedFilesToQueue(uris: List<Uri>) {
        if (uris.isEmpty()) return
        val context = getApplication<Application>().applicationContext
        viewModelScope.launch {
            _uiState.update { it.copy(isScanningUpload = true) }
            val picked = uris.mapNotNull { uri ->
                runCatching { repository.readUriMetadata(context, uri) }.getOrNull()
            }
            _uiState.update { state ->
                val existingIds = state.uploadQueue.map { it.id }.toSet()
                val merged = (state.uploadQueue + picked.filter { it.id !in existingIds })
                    .take(UploadArchiveHelper.MAX_BATCH_FILES)
                state.copy(
                    isScanningUpload = false,
                    uploadQueue = merged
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
                    _uiState.update {
                        it.copy(
                            isScanningUpload = false,
                            errorMessage = "У вибраній папці немає доступних файлів"
                        )
                    }
                } else {
                    _uiState.update { state ->
                        val existingIds = state.uploadQueue.map { it.id }.toSet()
                        val merged = (state.uploadQueue + result.files.filter { it.id !in existingIds })
                            .take(UploadArchiveHelper.MAX_BATCH_FILES)
                        state.copy(
                            isScanningUpload = false,
                            uploadQueue = merged,
                            uploadSkippedCount = state.uploadSkippedCount + result.skippedCount,
                            snackbarMessage = "Додано файлів із папки: ${result.files.size}" +
                                if (result.skippedCount > 0) " (пропущено: ${result.skippedCount})" else ""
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
                    _uiState.update {
                        it.copy(
                            isScanningUpload = false,
                            errorMessage = "У ZIP-архіві не знайдено файлів для завантаження"
                        )
                    }
                } else {
                    _uiState.update { state ->
                        val merged = (state.uploadQueue + result.files)
                            .take(UploadArchiveHelper.MAX_BATCH_FILES)
                        state.copy(
                            isScanningUpload = false,
                            uploadQueue = merged,
                            uploadSkippedCount = state.uploadSkippedCount + result.skippedCount,
                            snackbarMessage = "Розпаковано файлів із ZIP: ${result.files.size}" +
                                if (result.skippedCount > 0) " (пропущено: ${result.skippedCount})" else ""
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
                uploadSkippedCount = if (nextQueue.isEmpty()) 0 else state.uploadSkippedCount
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
                _uiState.update {
                    it.copy(
                        isUploading = false,
                        uploadProgressIndex = 0,
                        uploadTotal = 0,
                        uploadCurrentFileName = "",
                        uploadQueue = emptyList(),
                        uploadSkippedCount = 0,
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
