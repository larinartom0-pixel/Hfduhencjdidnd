package com.example.data.repository

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Base64
import com.example.data.remote.CreateRefRequest
import com.example.data.remote.CreateRepoRequest
import com.example.data.remote.DeleteFileRequest
import com.example.data.remote.GitHubApiService
import com.example.data.remote.GitHubBranch
import com.example.data.remote.GitHubCommitEntry
import com.example.data.remote.GitHubContentItem
import com.example.data.remote.GitHubErrorBody
import com.example.data.remote.GitHubRepo
import com.example.data.remote.GitHubUser
import com.example.data.remote.UpdateRepoRequest
import com.example.data.remote.UpsertFileRequest
import com.example.data.remote.UpsertFileResponse
import com.squareup.moshi.Moshi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.HttpException
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

data class PickedUploadFile(
    val uri: Uri,
    val fileName: String,
    val sizeBytes: Long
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
            PickedUploadFile(uri = uri, fileName = displayName, sizeBytes = size)
        }

    suspend fun readUriBytes(context: Context, uri: Uri): ByteArray =
        withContext(Dispatchers.IO) {
            context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                ?: throw IllegalStateException("Не вдалося прочитати вибраний файл")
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
