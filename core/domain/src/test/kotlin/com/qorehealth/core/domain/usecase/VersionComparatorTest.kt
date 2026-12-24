package com.qorehealth.core.domain.usecase

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VersionComparatorTest {
    @Test
    fun detectsNewerReleaseAcrossVersionsAndTags() {
        assertTrue(VersionComparator.isNewer("0.1.0-alpha", "v0.1.0"))
        assertTrue(VersionComparator.isNewer("0.1.0-alpha", "v0.2.0"))
        assertTrue(VersionComparator.isNewer("0.1.0", "v0.1.1"))
        assertTrue(VersionComparator.isNewer("0.9.5", "1.0.0"))
    }

    @Test
    fun returnsFalseForSameOrOlderVersions() {
        assertFalse(VersionComparator.isNewer("0.1.0", "v0.1.0"))
        assertFalse(VersionComparator.isNewer("0.2.0", "v0.1.9"))
        assertFalse(VersionComparator.isNewer("0.1.0", "0.1.0-alpha"))
        assertFalse(VersionComparator.isNewer("0.1.0", "invalid-tag"))
    }
}
