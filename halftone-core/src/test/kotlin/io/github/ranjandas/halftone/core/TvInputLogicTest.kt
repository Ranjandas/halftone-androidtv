package io.github.ranjandas.halftone.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TvInputLogicTest {

    @Test
    fun `returns empty list when no hardware passthrough inputs exist`() {
        val streamBoxOnly = listOf(
            RawTvInput(
                id = "com.google.android.videos/.TvInput",
                type = TvInputType.TUNER,
                isPassthrough = false,
                label = "Channels",
            ),
        )
        assertTrue(TvInputLogic.buildInputList(emptyList()).isEmpty())
        assertTrue(TvInputLogic.buildInputList(streamBoxOnly).isEmpty())
    }

    @Test
    fun `excludes tuners, non-passthrough and hidden sources and orders HDMI ports with details`() {
        val raw = listOf(
            RawTvInput("tuner/0", TvInputType.TUNER, isPassthrough = true, label = "Live TV"),
            RawTvInput("virtual/0", TvInputType.HDMI, isPassthrough = false, label = "Virtual"),
            RawTvInput("hidden/0", TvInputType.HDMI, isPassthrough = true, label = "HDMI 4", isHidden = true),
            RawTvInput("av/1", TvInputType.COMPOSITE, isPassthrough = true, label = "AV", isConnected = false),
            RawTvInput("hdmi/3", TvInputType.HDMI, isPassthrough = true, label = "HDMI 3", customLabel = "PlayStation 5", hdmiPortId = 3, isConnected = true),
            RawTvInput("hdmi/1", TvInputType.HDMI, isPassthrough = true, label = "HDMI 1", hdmiPortId = 1, isConnected = false),
            RawTvInput("hdmi/2", TvInputType.HDMI, isPassthrough = true, label = "Apple TV", customLabel = "HDMI 2", hdmiPortId = 2, isConnected = true),
        )

        val result = TvInputLogic.buildInputList(raw)
        assertEquals(4, result.size)

        assertEquals("HDMI 1", result[0].label)
        assertEquals("No signal", result[0].detail)
        assertEquals("HDMI:1", result[0].key)

        assertEquals("HDMI 2", result[1].label)
        assertEquals("Apple TV", result[1].detail)

        assertEquals("HDMI 3", result[2].label)
        assertEquals("PlayStation 5", result[2].detail)

        assertEquals("AV 1", result[3].label)
        assertEquals("AV", result[3].detail)
    }
}
