package com.example

import com.example.data.local.DraftFolderHelper
import com.example.data.repository.SkipReason
import com.example.data.repository.UploadArchiveHelper
import com.example.ui.GitForgeViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {
    @Test
    fun parseRepoSlug_handlesOwnerRepoAndUrls() {
        assertEquals("octocat" to "Hello-World", GitForgeViewModel.parseRepoSlug("octocat/Hello-World"))
        assertEquals("torvalds" to "linux", GitForgeViewModel.parseRepoSlug("https://github.com/torvalds/linux"))
        assertEquals("user" to "my-app", GitForgeViewModel.parseRepoSlug("https://github.com/user/my-app.git"))
        assertNull(GitForgeViewModel.parseRepoSlug("invalid-only-one-part"))
    }

    @Test
    fun sanitizeRelativePath_preservesNestedDirectoriesAndBlocksUnsafePaths() {
        assertEquals(
            "project/src/Main.kt",
            UploadArchiveHelper.sanitizeRelativePath("project\\src\\Main.kt")
        )
        assertEquals(
            "assets/img/logo.png",
            UploadArchiveHelper.sanitizeRelativePath("/assets/./img/logo.png")
        )
        assertNull(UploadArchiveHelper.sanitizeRelativePath("folder/"))
        assertNull(UploadArchiveHelper.sanitizeRelativePath("../etc/passwd"))
        assertNull(UploadArchiveHelper.sanitizeRelativePath("project/../../evil.txt"))
        assertNull(UploadArchiveHelper.sanitizeRelativePath("__MACOSX/._file.txt"))
        assertNull(UploadArchiveHelper.sanitizeRelativePath("repo/.git/HEAD"))
        assertNull(UploadArchiveHelper.sanitizeRelativePath("folder/.DS_Store"))
    }

    @Test
    fun classifyRelativePath_reportsExpectedSkipReasons() {
        assertEquals(
            "src/App.kt" to null,
            UploadArchiveHelper.classifyRelativePath("src/App.kt")
        )
        assertEquals(
            null to SkipReason.UNSAFE_PATH,
            UploadArchiveHelper.classifyRelativePath("../secret.txt")
        )
        assertEquals(
            null to SkipReason.IGNORED_METADATA,
            UploadArchiveHelper.classifyRelativePath("repo/.git/config")
        )
        assertEquals(
            null to SkipReason.IGNORED_METADATA,
            UploadArchiveHelper.classifyRelativePath("folder/.DS_Store")
        )
    }

    @Test
    fun draftFolderHelper_checksCoverageAndResolvesDirectChildren() {
        assertTrue(DraftFolderHelper.isDraftCoveredByFile("assets/icons", "assets/icons/home.png"))
        assertTrue(DraftFolderHelper.isDraftCoveredByFile("docs", "docs/nested/guide.md"))
        assertFalse(DraftFolderHelper.isDraftCoveredByFile("doc", "docs/guide.md"))
        assertFalse(DraftFolderHelper.isDraftCoveredByFile("assets", "src/Main.kt"))

        val entries = setOf(
            "owner/repo::main::docs",
            "owner/repo::main::assets/icons",
            "owner/repo::main::assets/images",
            "owner/repo::dev::ignored",
            "other/repo::main::ignored"
        )
        assertEquals(
            listOf("assets", "docs"),
            DraftFolderHelper.directChildDraftPaths(entries, "owner/repo", "main", "")
        )
        assertEquals(
            listOf("assets/icons", "assets/images"),
            DraftFolderHelper.directChildDraftPaths(entries, "owner/repo", "main", "assets")
        )
        assertEquals(
            emptyList<String>(),
            DraftFolderHelper.directChildDraftPaths(entries, "owner/repo", "main", "docs")
        )
    }
}
