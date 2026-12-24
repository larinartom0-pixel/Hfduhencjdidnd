package com.example.data.remote

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class GitHubUser(
    val login: String,
    val name: String? = null,
    @Json(name = "avatar_url") val avatarUrl: String? = null,
    @Json(name = "public_repos") val publicRepos: Int = 0,
    @Json(name = "total_private_repos") val totalPrivateRepos: Int? = null,
    @Json(name = "html_url") val htmlUrl: String = ""
)

@JsonClass(generateAdapter = true)
data class GitHubOwner(
    val login: String = "",
    @Json(name = "avatar_url") val avatarUrl: String? = null
)

@JsonClass(generateAdapter = true)
data class GitHubPermissions(
    val admin: Boolean = false,
    val push: Boolean = false,
    val pull: Boolean = true
)

@JsonClass(generateAdapter = true)
data class GitHubRepo(
    val id: Long,
    val name: String,
    @Json(name = "full_name") val fullName: String,
    val owner: GitHubOwner,
    @Json(name = "private") val isPrivate: Boolean = false,
    val description: String? = null,
    val language: String? = null,
    @Json(name = "stargazers_count") val stargazersCount: Int = 0,
    @Json(name = "forks_count") val forksCount: Int = 0,
    @Json(name = "open_issues_count") val openIssuesCount: Int = 0,
    @Json(name = "default_branch") val defaultBranch: String = "main",
    @Json(name = "updated_at") val updatedAt: String = "",
    @Json(name = "html_url") val htmlUrl: String = "",
    val topics: List<String> = emptyList(),
    val permissions: GitHubPermissions? = null
)

@JsonClass(generateAdapter = true)
data class GitHubBranchCommit(
    val sha: String,
    val url: String = ""
)

@JsonClass(generateAdapter = true)
data class GitHubBranch(
    val name: String,
    val commit: GitHubBranchCommit,
    @Json(name = "protected") val isProtected: Boolean = false
)

@JsonClass(generateAdapter = true)
data class GitHubContentItem(
    val name: String,
    val path: String,
    val sha: String,
    val size: Long = 0L,
    val type: String, // "file", "dir", "symlink", "submodule"
    val content: String? = null,
    val encoding: String? = null,
    @Json(name = "download_url") val downloadUrl: String? = null,
    @Json(name = "html_url") val htmlUrl: String? = null
)

@JsonClass(generateAdapter = true)
data class GitHubCommitAuthor(
    val name: String = "",
    val email: String = "",
    val date: String = ""
)

@JsonClass(generateAdapter = true)
data class GitHubCommitDetail(
    val message: String,
    val author: GitHubCommitAuthor? = null
)

@JsonClass(generateAdapter = true)
data class GitHubCommitEntry(
    val sha: String,
    val commit: GitHubCommitDetail,
    val author: GitHubOwner? = null,
    @Json(name = "html_url") val htmlUrl: String = ""
)

@JsonClass(generateAdapter = true)
data class CreateRepoRequest(
    val name: String,
    val description: String? = null,
    @Json(name = "private") val isPrivate: Boolean = false,
    @Json(name = "auto_init") val autoInit: Boolean = true
)

@JsonClass(generateAdapter = true)
data class UpdateRepoRequest(
    val name: String? = null,
    val description: String? = null,
    @Json(name = "private") val isPrivate: Boolean? = null
)

@JsonClass(generateAdapter = true)
data class UpsertFileRequest(
    val message: String,
    val content: String,
    val sha: String? = null,
    val branch: String
)

@JsonClass(generateAdapter = true)
data class UpsertCommitInfo(
    val sha: String = "",
    val message: String = "",
    val author: GitHubCommitAuthor? = null,
    @Json(name = "html_url") val htmlUrl: String = ""
)

@JsonClass(generateAdapter = true)
data class UpsertFileResponse(
    val content: GitHubContentItem? = null,
    val commit: UpsertCommitInfo? = null
)

@JsonClass(generateAdapter = true)
data class DeleteFileRequest(
    val message: String,
    val sha: String,
    val branch: String
)

@JsonClass(generateAdapter = true)
data class CreateRefRequest(
    val ref: String,
    val sha: String
)

@JsonClass(generateAdapter = true)
data class GitHubErrorBody(
    val message: String? = null
)

@JsonClass(generateAdapter = true)
data class GitObjectSha(
    val sha: String = "",
    val type: String = ""
)

@JsonClass(generateAdapter = true)
data class GitRefResponse(
    val ref: String = "",
    @Json(name = "object") val gitObject: GitObjectSha = GitObjectSha()
)

@JsonClass(generateAdapter = true)
data class GitCommitObjectResponse(
    val sha: String = "",
    val tree: GitObjectSha = GitObjectSha()
)

@JsonClass(generateAdapter = true)
data class CreateBlobRequest(
    val content: String,
    val encoding: String = "base64"
)

@JsonClass(generateAdapter = true)
data class GitShaResponse(
    val sha: String = ""
)

@JsonClass(generateAdapter = true)
data class GitTreeEntryRequest(
    val path: String,
    val mode: String = "100644",
    val type: String = "blob",
    val sha: String
)

@JsonClass(generateAdapter = true)
data class CreateTreeRequest(
    @Json(name = "base_tree") val baseTree: String,
    val tree: List<GitTreeEntryRequest>
)

@JsonClass(generateAdapter = true)
data class CreateGitCommitRequest(
    val message: String,
    val tree: String,
    val parents: List<String>
)

@JsonClass(generateAdapter = true)
data class UpdateRefRequest(
    val sha: String,
    val force: Boolean = false
)

@JsonClass(generateAdapter = true)
data class GitTreeNode(
    val path: String = "",
    val mode: String = "",
    val type: String = "", // "blob" or "tree"
    val sha: String = "",
    val size: Long? = null
)

@JsonClass(generateAdapter = true)
data class GitTreeResponse(
    val sha: String = "",
    val tree: List<GitTreeNode> = emptyList(),
    val truncated: Boolean = false
)

@JsonClass(generateAdapter = true)
data class GitHubSearchReposResponse(
    @Json(name = "total_count") val totalCount: Int = 0,
    val items: List<GitHubRepo> = emptyList()
)

@JsonClass(generateAdapter = true)
data class GitHubReleaseAsset(
    val id: Long = 0L,
    val name: String = "",
    val size: Long = 0L,
    @Json(name = "download_count") val downloadCount: Int = 0,
    @Json(name = "browser_download_url") val browserDownloadUrl: String = "",
    @Json(name = "content_type") val contentType: String = ""
)

@JsonClass(generateAdapter = true)
data class GitHubRelease(
    val id: Long,
    @Json(name = "tag_name") val tagName: String = "",
    val name: String? = null,
    val body: String? = null,
    val draft: Boolean = false,
    val prerelease: Boolean = false,
    @Json(name = "published_at") val publishedAt: String? = null,
    @Json(name = "created_at") val createdAt: String = "",
    @Json(name = "html_url") val htmlUrl: String = "",
    val author: GitHubOwner? = null,
    val assets: List<GitHubReleaseAsset> = emptyList()
)

@JsonClass(generateAdapter = true)
data class CreateReleaseRequest(
    @Json(name = "tag_name") val tagName: String,
    @Json(name = "target_commitish") val targetCommitish: String,
    val name: String,
    val body: String = "",
    val draft: Boolean = false,
    val prerelease: Boolean = false,
    @Json(name = "generate_release_notes") val generateReleaseNotes: Boolean = true
)

@JsonClass(generateAdapter = true)
data class GitHubLabel(
    val id: Long = 0L,
    val name: String = "",
    val color: String = "2F81F7"
)

@JsonClass(generateAdapter = true)
data class GitHubIssuePullRequestRef(
    val url: String? = null
)

@JsonClass(generateAdapter = true)
data class GitHubIssue(
    val id: Long,
    val number: Int,
    val title: String = "",
    val body: String? = null,
    val state: String = "open",
    val comments: Int = 0,
    @Json(name = "created_at") val createdAt: String = "",
    @Json(name = "html_url") val htmlUrl: String = "",
    val user: GitHubOwner? = null,
    val labels: List<GitHubLabel> = emptyList(),
    @Json(name = "pull_request") val pullRequest: GitHubIssuePullRequestRef? = null
) {
    val isPullRequest: Boolean get() = pullRequest != null
}

@JsonClass(generateAdapter = true)
data class CreateIssueRequest(
    val title: String,
    val body: String? = null
)

@JsonClass(generateAdapter = true)
data class UpdateIssueRequest(
    val state: String
)


