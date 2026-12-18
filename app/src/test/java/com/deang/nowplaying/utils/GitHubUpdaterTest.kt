package com.deang.nowplaying.utils

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GitHubUpdaterTest {

    @Test
    fun sameVersionWithAndWithoutVPrefix_isNotNewer() {
        assertFalse(GitHubUpdater.isVersionNewer("v2.5.3-oneui9", "2.5.3-oneui9"))
        assertFalse(GitHubUpdater.isVersionNewer("2.5.3-oneui9", "2.5.3-oneui9"))
        assertFalse(GitHubUpdater.isVersionNewer("V2.5.3-oneui9", "2.5.3-oneui9"))
        assertFalse(GitHubUpdater.isVersionNewer("1.3.5", "1.3.5"))
    }

    @Test
    fun olderUpstreamOrPreviousRelease_isNotNewer() {
        assertFalse(GitHubUpdater.isVersionNewer("2.4", "2.5.3-oneui9"))
        assertFalse(GitHubUpdater.isVersionNewer("v2.5.3-oneui9", "2.5.4-oneui9"))
        assertFalse(GitHubUpdater.isVersionNewer("1.3.4", "1.3.5"))
    }

    @Test
    fun newerRemoteVersion_isNewer() {
        assertTrue(GitHubUpdater.isVersionNewer("v2.5.4-oneui9", "2.5.3-oneui9"))
        assertTrue(GitHubUpdater.isVersionNewer("v2.6.0-oneui9", "2.5.3-oneui9"))
        assertTrue(GitHubUpdater.isVersionNewer("v3.0.0-oneui9", "2.5.3-oneui9"))
        assertTrue(GitHubUpdater.isVersionNewer("1.3.6", "1.3.5"))
    }

    @Test
    fun blankRemote_isNotNewer() {
        assertFalse(GitHubUpdater.isVersionNewer("", "2.5.3-oneui9"))
        assertFalse(GitHubUpdater.isVersionNewer("   ", "2.5.3-oneui9"))
    }
}
