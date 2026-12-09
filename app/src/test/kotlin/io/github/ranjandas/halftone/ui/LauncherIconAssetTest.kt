package io.github.ranjandas.halftone.ui

import android.content.Context
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.drawable.AdaptiveIconDrawable
import androidx.core.content.ContextCompat
import androidx.test.core.app.ApplicationProvider
import io.github.ranjandas.halftone.R
import java.io.File
import kotlin.math.hypot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Verifies the adaptive launcher icon (`ic_launcher` & `ic_launcher_round`) and its
 * foreground artwork stay cleanly inside Android's 66dp circular safe zone (radius
 * 33/108 of the 108dp canvas) with no baked-in outer square border that gets clipped
 * on circular launchers like Google TV.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class LauncherIconAssetTest {

    @Test
    fun launcherAndRoundIconsResolveAsAdaptiveIconDrawables() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val launcher = ContextCompat.getDrawable(context, R.mipmap.ic_launcher)
        val roundLauncher = ContextCompat.getDrawable(context, R.mipmap.ic_launcher_round)

        assertNotNull("Expected ic_launcher drawable", launcher)
        assertNotNull("Expected ic_launcher_round drawable", roundLauncher)
        assertTrue(
            "Expected ic_launcher to be AdaptiveIconDrawable",
            launcher is AdaptiveIconDrawable,
        )
        assertTrue(
            "Expected ic_launcher_round to be AdaptiveIconDrawable",
            roundLauncher is AdaptiveIconDrawable,
        )
    }

    @Test
    fun launcherForegroundFitsInsideCircularSafeZoneWithoutOuterBorder() {
        val foregroundFile = File("src/main/res/drawable/ic_launcher_foreground.png")
        assertTrue(
            "Expected ic_launcher_foreground.png at ${foregroundFile.absolutePath}",
            foregroundFile.exists(),
        )

        val bitmap = BitmapFactory.decodeFile(foregroundFile.absolutePath)
        assertNotNull("Failed to decode ic_launcher_foreground.png", bitmap)
        assertEquals(512, bitmap.width)
        assertEquals(512, bitmap.height)

        val cx = bitmap.width / 2.0
        val cy = bitmap.height / 2.0
        val safeZoneRadius = bitmap.width * (33.0 / 108.0)

        var insideOpaquePixels = 0
        var outsideOpaquePixels = 0

        for (y in 0 until bitmap.height) {
            for (x in 0 until bitmap.width) {
                val pixel = bitmap.getPixel(x, y)
                if (Color.alpha(pixel) <= 16) continue

                val dist = hypot(x - cx, y - cy)
                if (dist <= safeZoneRadius) {
                    insideOpaquePixels++
                } else {
                    outsideOpaquePixels++
                }
            }
        }

        assertTrue(
            "Expected halftone dot artwork inside safe zone, found $insideOpaquePixels pixels",
            insideOpaquePixels > 5_000,
        )
        assertEquals(
            "Expected zero opaque pixels outside the 66dp adaptive safe zone",
            0,
            outsideOpaquePixels,
        )
    }
}
