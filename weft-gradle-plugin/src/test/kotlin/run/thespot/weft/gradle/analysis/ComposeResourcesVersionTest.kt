package run.thespot.weft.gradle.analysis

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** `ComposeResourcesVersion` judges only versions it can read, and reads them by number. */
class ComposeResourcesVersionTest {
    @Test
    fun readsVersionsByMajorMinorAndPatchNotAsText() {
        // `1.9.9` is older than `1.12` although the text sorts the other way round.
        assertTrue(ComposeResourcesVersion.isOlderThan("1.9.9", ComposeResourcesVersion.MINIMUM))
        assertTrue(ComposeResourcesVersion.isOlderThan("1.10", ComposeResourcesVersion.MINIMUM))
        assertTrue(ComposeResourcesVersion.isOlderThan("1.11.3", ComposeResourcesVersion.MINIMUM))
        assertFalse(ComposeResourcesVersion.isOlderThan("1.12", ComposeResourcesVersion.MINIMUM))
        assertFalse(ComposeResourcesVersion.isOlderThan("1.12.1", ComposeResourcesVersion.MINIMUM))
        assertFalse(ComposeResourcesVersion.isOlderThan("1.13.0", ComposeResourcesVersion.MINIMUM))
        assertFalse(ComposeResourcesVersion.isOlderThan("2.0.0", ComposeResourcesVersion.MINIMUM))
    }

    @Test
    fun aQualifierSuffixDoesNotMakeAVersionOld() {
        assertFalse(ComposeResourcesVersion.isOlderThan("1.12.0-beta01", ComposeResourcesVersion.MINIMUM))
        assertFalse(ComposeResourcesVersion.isOlderThan("1.12.0+build.7", ComposeResourcesVersion.MINIMUM))
    }

    @Test
    fun aVersionThatIsNotNumericIsNotJudged() {
        assertNull(ComposeResourcesVersion.compare("latest.release", ComposeResourcesVersion.MINIMUM))
        assertNull(ComposeResourcesVersion.compare("1.10", "latest.release"))
        assertFalse(ComposeResourcesVersion.isOlderThan("latest.release", ComposeResourcesVersion.MINIMUM))
        assertFalse(ComposeResourcesVersion.isOlderThan("", ComposeResourcesVersion.MINIMUM))
    }
}
