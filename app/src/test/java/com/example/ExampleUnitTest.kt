package com.example

import com.example.data.repository.UploadArchiveHelper
import com.example.ui.GitForgeViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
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
}
