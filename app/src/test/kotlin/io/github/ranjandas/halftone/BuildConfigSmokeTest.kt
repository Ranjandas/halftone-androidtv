package io.github.ranjandas.halftone

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BuildConfigSmokeTest {
    @Test
    fun `build metadata fields are populated`() {
        assertTrue(BuildConfig.VERSION_NAME.isNotBlank())
        assertTrue(BuildConfig.VERSION_CODE >= 1)
        assertTrue(BuildConfig.BUILD_DATE.matches(Regex("""\d{4}-\d{2}-\d{2}""")))
        assertFalse(BuildConfig.GIT_SHA.isBlank())
    }
}
