package com.example.data.repository

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Base64
import com.example.data.remote.CreateBlobRequest
import com.example.data.remote.CreateGitCommitRequest
import com.example.data.remote.CreateIssueRequest
import com.example.data.remote.CreateRefRequest
import com.example.data.remote.CreateReleaseRequest
import com.example.data.remote.CreateRepoRequest
import com.example.data.remote.CreateTreeRequest
import com.example.data.remote.DeleteFileRequest
import com.example.data.remote.GitHubApiService
import com.example.data.remote.GitHubBranch
import com.example.data.remote.GitHubCommitEntry
import com.example.data.remote.GitHubContentItem
import com.example.data.remote.GitHubErrorBody
import com.example.data.remote.GitHubIssue
import com.example.data.remote.GitHubRelease
import com.example.data.remote.GitHubRepo
import com.example.data.remote.GitHubUser
import com.example.data.remote.GitTreeEntryRequest
import com.example.data.remote.UpdateIssueRequest
import com.example.data.remote.UpdateRefRequest
import com.example.data.remote.UpdateRepoRequest
import com.example.data.remote.UpsertFileRequest
import com.example.data.remote.UpsertFileResponse
import com.squareup.moshi.Moshi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.logging.HttpLoggingInterceptor
import org.json.JSONArray
import org.json.JSONObject
import retrofit2.HttpException
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import java.io.File
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

data class BatchUploadItem(
    val targetPath: String,
    val bytesProvider: suspend () -> ByteArray
)

class GitHubRepository {

    private val moshi = Moshi.Builder().build()

    @Volatile
    private var currentToken: String? = null

    private val okHttpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(45, TimeUnit.SECONDS)
        .addInterceptor { chain ->
            val requestBuilder = chain.request().newBuilder()
                .header("Accept", "application/vnd.github+json")
                .header("X-GitHub-Api-Version", "2022-11-28")
                .header("User-Agent", "GitForge-Android")
            currentToken?.takeIf { it.isNotBlank() }?.let { token ->
                requestBuilder.header("Authorization", "Bearer $token")
            }
            chain.proceed(requestBuilder.build())
        }
        .addInterceptor(
            HttpLoggingInterceptor().apply {
                level = HttpLoggingInterceptor.Level.BASIC
            }
        )
        .build()

    private val api: GitHubApiService = Retrofit.Builder()
        .baseUrl("https://api.github.com/")
        .client(okHttpClient)
        .addConverterFactory(MoshiConverterFactory.create(moshi))
        .build()
        .create(GitHubApiService::class.java)

    fun setAuthToken(token: String?) {
        currentToken = token?.trim()?.takeIf { it.isNotEmpty() }
    }

    suspend fun verifyAndGetUser(token: String): Result<GitHubUser> = safeCall {
        setAuthToken(token)
        api.getCurrentUser()
    }.onFailure {
        setAuthToken(null)
    }

    suspend fun getCurrentUser(): Result<GitHubUser> = safeCall {
        api.getCurrentUser()
    }

    suspend fun getMyRepositories(): Result<List<GitHubRepo>> = safeCall {
        api.getUserRepos()
    }

    suspend fun getRepository(owner: String, repo: String): Result<GitHubRepo> = safeCall {
        api.getRepo(owner, repo)
    }

    suspend fun createRepository(
        name: String,
        description: String?,
        isPrivate: Boolean,
        autoInit: Boolean
    ): Result<GitHubRepo> = safeCall {
        api.createRepo(
            CreateRepoRequest(
                name = name.trim(),
                description = description?.trim()?.takeIf { it.isNotEmpty() },
                isPrivate = isPrivate,
                autoInit = autoInit
            )
        )
    }

    suspend fun updateRepository(
        owner: String,
        repo: String,
        name: String? = null,
        description: String? = null,
        isPrivate: Boolean? = null
    ): Result<GitHubRepo> = safeCall {
        api.updateRepo(
            owner = owner,
            repo = repo,
            request = UpdateRepoRequest(
                name = name?.trim()?.takeIf { it.isNotEmpty() },
                description = description?.trim(),
                isPrivate = isPrivate
            )
        )
    }

    suspend fun deleteRepository(owner: String, repo: String): Result<Unit> = safeCall {
        val response = api.deleteRepo(owner, repo)
        if (!response.isSuccessful) {
            if (response.code() == 403) {
                throw IllegalStateException("Потрібен дозвіл (scope) 'delete_repo' у вашому GitHub токені")
            }
            throw HttpException(response)
        }
    }

    suspend fun searchRepositories(
        query: String,
        sort: String? = null
    ): Result<List<GitHubRepo>> = safeCall {
        val clean = query.trim()
        if (clean.isEmpty()) return@safeCall emptyList()
        api.searchRepositories(query = clean, sort = sort).items
    }

    suspend fun getReleases(owner: String, repo: String): Result<List<GitHubRelease>> = safeCall {
        api.getReleases(owner, repo)
    }

    suspend fun createRelease(
        owner: String,
        repo: String,
        tagName: String,
        targetBranch: String,
        name: String,
        body: String,
        prerelease: Boolean
    ): Result<GitHubRelease> = safeCall {
        api.createRelease(
            owner = owner,
            repo = repo,
            request = CreateReleaseRequest(
                tagName = tagName.trim(),
                targetCommitish = targetBranch,
                name = name.trim().ifEmpty { tagName.trim() },
                body = body.trim(),
                prerelease = prerelease,
                generateReleaseNotes = body.isBlank()
            )
        )
    }

    suspend fun deleteRelease(owner: String, repo: String, releaseId: Long): Result<Unit> = safeCall {
        val response = api.deleteRelease(owner, repo, releaseId)
        if (!response.isSuccessful) throw HttpException(response)
    }

    suspend fun getIssues(
        owner: String,
        repo: String,
        state: String = "open"
    ): Result<List<GitHubIssue>> = safeCall {
        api.getIssues(owner, repo, state)
    }

    suspend fun createIssue(
        owner: String,
        repo: String,
        title: String,
        body: String?
    ): Result<GitHubIssue> = safeCall {
        api.createIssue(
            owner = owner,
            repo = repo,
            request = CreateIssueRequest(
                title = title.trim(),
                body = body?.trim()?.takeIf { it.isNotEmpty() }
            )
        )
    }

    suspend fun updateIssueState(
        owner: String,
        repo: String,
        issueNumber: Int,
        newState: String
    ): Result<GitHubIssue> = safeCall {
        api.updateIssue(
            owner = owner,
            repo = repo,
            issueNumber = issueNumber,
            request = UpdateIssueRequest(state = newState)
        )
    }

    suspend fun isRepoStarred(owner: String, repo: String): Result<Boolean> = safeCall {
        val response = api.checkRepoStarred(owner, repo)
        when (response.code()) {
            204 -> true
            404 -> false
            else -> throw HttpException(response)
        }
    }

    suspend fun setRepoStarred(owner: String, repo: String, starred: Boolean): Result<Boolean> = safeCall {
        val response = if (starred) api.starRepo(owner, repo) else api.unstarRepo(owner, repo)
        if (!response.isSuccessful) throw HttpException(response)
        starred
    }

    suspend fun forkRepository(owner: String, repo: String): Result<GitHubRepo> = safeCall {
        api.forkRepo(owner, repo)
    }

    suspend fun getBranches(owner: String, repo: String): Result<List<GitHubBranch>> = safeCall {
        api.getBranches(owner, repo)
    }

    suspend fun createBranch(
        owner: String,
        repo: String,
        newBranchName: String,
        fromSha: String
    ): Result<Unit> = safeCall {
        val cleanName = newBranchName.trim().removePrefix("refs/heads/")
        api.createBranchRef(
            owner = owner,
            repo = repo,
            request = CreateRefRequest(
                ref = "refs/heads/$cleanName",
                sha = fromSha
            )
        )
    }

    suspend fun getDirectoryContents(
        owner: String,
        repo: String,
        path: String,
        branch: String
    ): Result<List<GitHubContentItem>> = safeCall {
        val cleanPath = path.trim('/')
        val items = if (cleanPath.isEmpty()) {
            api.getRootContents(owner, repo, branch)
        } else {
            api.getDirectoryContents(owner, repo, encodeGitHubPath(cleanPath), branch)
        }
        items.sortedWith(
            compareBy<GitHubContentItem> { it.type != "dir" }
                .thenBy { it.name.lowercase() }
        )
    }

    suspend fun getFile(
        owner: String,
        repo: String,
        path: String,
        branch: String
    ): Result<GitHubContentItem> = safeCall {
        api.getFileContent(owner, repo, encodeGitHubPath(path.trim('/')), branch)
    }

    suspend fun saveTextFile(
        owner: String,
        repo: String,
        path: String,
        branch: String,
        contentText: String,
        commitMessage: String,
        existingSha: String?
    ): Result<UpsertFileResponse> = safeCall {
        val cleanPath = path.trim('/')
        val resolvedSha = existingSha ?: runCatching {
            api.getFileContent(owner, repo, encodeGitHubPath(cleanPath), branch).sha
        }.getOrNull()

        val encodedBytes = Base64.encodeToString(
            contentText.toByteArray(Charsets.UTF_8),
            Base64.NO_WRAP
        )
        api.upsertFile(
            owner = owner,
            repo = repo,
            path = encodeGitHubPath(cleanPath),
            request = UpsertFileRequest(
                message = commitMessage.trim().ifEmpty { "Update $cleanPath" },
                content = encodedBytes,
                sha = resolvedSha,
                branch = branch
            )
        )
    }

    suspend fun uploadBinaryFile(
        owner: String,
        repo: String,
        targetPath: String,
        branch: String,
        bytes: ByteArray,
        commitMessage: String
    ): Result<UpsertFileResponse> = safeCall {
        val cleanPath = targetPath.trim('/')
        val existingSha = runCatching {
            api.getFileContent(owner, repo, encodeGitHubPath(cleanPath), branch).sha
        }.getOrNull()

        val encodedBytes = Base64.encodeToString(bytes, Base64.NO_WRAP)
        api.upsertFile(
            owner = owner,
            repo = repo,
            path = encodeGitHubPath(cleanPath),
            request = UpsertFileRequest(
                message = commitMessage.trim().ifEmpty { "Upload $cleanPath" },
                content = encodedBytes,
                sha = existingSha,
                branch = branch
            )
        )
    }

    /**
     * Uploads multiple files with nested directory paths in a single atomic Git commit.
     * Falls back to sequential Contents API PUT requests when the repository is empty.
     */
    suspend fun uploadBatchAtomically(
        owner: String,
        repo: String,
        branch: String,
        items: List<BatchUploadItem>,
        commitMessage: String,
        onProgress: (current: Int, total: Int, currentPath: String) -> Unit
    ): Result<Int> = safeCall {
        if (items.isEmpty()) return@safeCall 0
        val encodedBranch = encodeGitHubPath(branch.removePrefix("refs/heads/"))
        val cleanCommitMessage = commitMessage.trim().ifEmpty { "Upload ${items.size} files via GitForge" }

        // Check if branch exists yet (empty repo returns 404 or 409)
        val refResult = try {
            api.getBranchRef(owner, repo, encodedBranch)
        } catch (e: HttpException) {
            if (e.code() == 404 || e.code() == 409) {
                null
            } else {
                throw e
            }
        }

        if (refResult == null) {
            // Empty repository fallback: upload sequentially via Contents API
            var uploadedCount = 0
            items.forEachIndexed { index, item ->
                val cleanPath = item.targetPath.trim('/')
                onProgress(index + 1, items.size, cleanPath)
                val bytes = item.bytesProvider()
                val existingSha = runCatching {
                    api.getFileContent(owner, repo, encodeGitHubPath(cleanPath), branch).sha
                }.getOrNull()
                val encodedBytes = Base64.encodeToString(bytes, Base64.NO_WRAP)
                api.upsertFile(
                    owner = owner,
                    repo = repo,
                    path = encodeGitHubPath(cleanPath),
                    request = UpsertFileRequest(
                        message = cleanCommitMessage,
                        content = encodedBytes,
                        sha = existingSha,
                        branch = branch
                    )
                )
                uploadedCount++
            }
            return@safeCall uploadedCount
        }

        val headCommitSha = refResult.gitObject.sha
        val baseTreeSha = api.getGitCommit(owner, repo, headCommitSha).tree.sha

        val treeEntries = mutableListOf<GitTreeEntryRequest>()
        items.forEachIndexed { index, item ->
            val cleanPath = item.targetPath.trim('/')
            onProgress(index + 1, items.size, cleanPath)
            val bytes = item.bytesProvider()
            val encodedBytes = Base64.encodeToString(bytes, Base64.NO_WRAP)
            val blob = api.createBlob(
                owner = owner,
                repo = repo,
                request = CreateBlobRequest(content = encodedBytes, encoding = "base64")
            )
            treeEntries.add(
                GitTreeEntryRequest(
                    path = cleanPath,
                    mode = "100644",
                    type = "blob",
                    sha = blob.sha
                )
            )
        }

        val newTree = api.createTree(
            owner = owner,
            repo = repo,
            request = CreateTreeRequest(
                baseTree = baseTreeSha,
                tree = treeEntries
            )
        )

        val newCommit = api.createGitCommit(
            owner = owner,
            repo = repo,
            request = CreateGitCommitRequest(
                message = cleanCommitMessage,
                tree = newTree.sha,
                parents = listOf(headCommitSha)
            )
        )

        api.updateBranchRef(
            owner = owner,
            repo = repo,
            branch = encodedBranch,
            request = UpdateRefRequest(sha = newCommit.sha, force = false)
        )

        items.size
    }

    /**
     * Deletes multiple files and/or entire directories in a single atomic Git commit
     * by posting a tree update with explicit `"sha": null` entries.
     */
    suspend fun deleteBatchAtomically(
        owner: String,
        repo: String,
        branch: String,
        filePaths: Set<String>,
        dirPaths: Set<String>,
        commitMessage: String
    ): Result<Int> = safeCall {
        val encodedBranch = encodeGitHubPath(branch.removePrefix("refs/heads/"))
        val refResult = api.getBranchRef(owner, repo, encodedBranch)
        val headCommitSha = refResult.gitObject.sha
        val baseTreeSha = api.getGitCommit(owner, repo, headCommitSha).tree.sha

        val pathsToDelete = linkedSetOf<String>()
        filePaths.forEach { pathsToDelete.add(it.trim('/')) }

        if (dirPaths.isNotEmpty()) {
            val fullTree = api.getGitTree(owner, repo, baseTreeSha, recursive = 1)
            val cleanDirs = dirPaths.map { it.trim('/') }.filter { it.isNotEmpty() }
            fullTree.tree.forEach { node ->
                if (node.type == "blob") {
                    val nodePath = node.path.trim('/')
                    if (cleanDirs.any { dir -> nodePath == dir || nodePath.startsWith("$dir/") }) {
                        pathsToDelete.add(nodePath)
                    }
                }
            }
        }

        if (pathsToDelete.isEmpty()) return@safeCall 0

        val treeArray = JSONArray()
        pathsToDelete.forEach { path ->
            val obj = JSONObject()
                .put("path", path)
                .put("mode", "100644")
                .put("type", "blob")
                .put("sha", JSONObject.NULL)
            treeArray.put(obj)
        }
        val payload = JSONObject()
            .put("base_tree", baseTreeSha)
            .put("tree", treeArray)
            .toString()

        val body = payload.toRequestBody("application/json; charset=utf-8".toMediaType())
        val newTree = api.createRawTree(owner, repo, body)

        val cleanMsg = commitMessage.trim().ifEmpty {
            if (pathsToDelete.size == 1) "Delete ${pathsToDelete.first()}"
            else "Delete ${pathsToDelete.size} items via GitForge"
        }

        val newCommit = api.createGitCommit(
            owner = owner,
            repo = repo,
            request = CreateGitCommitRequest(
                message = cleanMsg,
                tree = newTree.sha,
                parents = listOf(headCommitSha)
            )
        )

        api.updateBranchRef(
            owner = owner,
            repo = repo,
            branch = encodedBranch,
            request = UpdateRefRequest(sha = newCommit.sha, force = false)
        )

        pathsToDelete.size
    }

    suspend fun deleteFile(
        owner: String,
        repo: String,
        path: String,
        branch: String,
        sha: String,
        commitMessage: String
    ): Result<Unit> = safeCall {
        val cleanPath = path.trim('/')
        api.deleteFile(
            owner = owner,
            repo = repo,
            path = encodeGitHubPath(cleanPath),
            request = DeleteFileRequest(
                message = commitMessage.trim().ifEmpty { "Delete $cleanPath" },
                sha = sha,
                branch = branch
            )
        )
    }

    suspend fun getCommits(
        owner: String,
        repo: String,
        branch: String
    ): Result<List<GitHubCommitEntry>> = safeCall {
        api.getCommits(owner, repo, branch)
    }

    fun decodeBase64ToText(base64Content: String?): String {
        if (base64Content.isNullOrBlank()) return ""
        val cleaned = base64Content.replace("\n", "").replace("\r", "")
        val decoded = Base64.decode(cleaned, Base64.DEFAULT)
        return String(decoded, Charsets.UTF_8)
    }

    suspend fun readUriMetadata(context: Context, uri: Uri): PickedUploadFile =
        withContext(Dispatchers.IO) {
            var displayName = "uploaded_file"
            var size = -1L
            context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (nameIdx >= 0) {
                        displayName = cursor.getString(nameIdx) ?: displayName
                    }
                    if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) {
                        size = cursor.getLong(sizeIdx)
                    }
                }
            }
            PickedUploadFile(
                id = uri.toString(),
                uri = uri,
                fileName = displayName,
                rawRelativePath = displayName,
                sizeBytes = size,
                sourceType = UploadSourceType.FILES
            )
        }

    suspend fun readPickedFileBytes(context: Context, file: PickedUploadFile): ByteArray =
        withContext(Dispatchers.IO) {
            val tempPath = file.localTempPath
            if (tempPath != null) {
                File(tempPath).readBytes()
            } else {
                context.contentResolver.openInputStream(file.uri)?.use { it.readBytes() }
                    ?: throw IllegalStateException("Не вдалося прочитати файл ${file.fileName}")
            }
        }

    private fun encodeGitHubPath(path: String): String {
        return path.split("/")
            .filter { it.isNotEmpty() }
            .joinToString("/") { segment ->
                URLEncoder.encode(segment, "UTF-8").replace("+", "%20")
            }
    }

    private suspend fun <T> safeCall(block: suspend () -> T): Result<T> =
        withContext(Dispatchers.IO) {
            try {
                Result.success(block())
            } catch (e: HttpException) {
                val rawBody = e.response()?.errorBody()?.string()
                val apiMsg = rawBody?.let {
                    runCatching {
                        moshi.adapter(GitHubErrorBody::class.java).fromJson(it)?.message
                    }.getOrNull()
                }
                val friendly = when (e.code()) {
                    401 -> "Невірний або прострочений токен GitHub (401)"
                    403 -> apiMsg ?: "Доступ заборонено або перевищено ліміт запитів (403)"
                    404 -> apiMsg ?: "Репозиторій, гілка або файл не знайдено (404)"
                    409 -> "Конфлікт версій на GitHub. Оновіть файл і спробуйте знову (409)"
                    422 -> apiMsg ?: "Некоректний запит або файл вже існує (422)"
                    else -> apiMsg ?: "Помилка GitHub API (${e.code()})"
                }
                Result.failure(IllegalStateException(friendly, e))
            } catch (e: Exception) {
                Result.failure(IllegalStateException(e.localizedMessage ?: "Помилка мережі", e))
            }
        }
}
