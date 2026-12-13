package com.example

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
}
