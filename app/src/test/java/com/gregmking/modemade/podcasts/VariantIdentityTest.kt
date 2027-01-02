package com.gregmking.modemade.podcasts

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class VariantIdentityTest {
    @Test
    fun applicationIdMatchesBuildFlavorAndType() {
        val base = "com.gregmking.modemade.podcasts"
        assertTrue(BuildConfig.FLAVOR in setOf("material", "nothing", "oneui"))
        val expected = if (BuildConfig.DEBUG) "$base.${BuildConfig.FLAVOR}.debug" else base
        assertEquals(expected, BuildConfig.APPLICATION_ID)
    }
}
