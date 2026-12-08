package io.github.ranjandas.halftone.ui.components

import androidx.compose.ui.graphics.vector.PathNode
import androidx.compose.ui.graphics.vector.VectorGroup
import androidx.compose.ui.graphics.vector.VectorPath
import org.junit.Assert.assertTrue
import org.junit.Test

class HalftoneIconsTest {

    private fun collectPaths(group: VectorGroup, out: MutableList<VectorPath>) {
        for (i in 0 until group.size) {
            when (val child = group[i]) {
                is VectorPath -> out += child
                is VectorGroup -> collectPaths(child, out)
            }
        }
    }

    @Test
    fun `all 20 vector icons parse with valid bounded coordinates and arc segments`() {
        val arcCounts = mutableMapOf<String, Int>()

        for (key in HalftoneIcons.ALL_KEYS + "timer") {
            val icon = HalftoneIcons.byKey(key)
            assertTrue("Missing vector icon $key", icon != null)
            val paths = mutableListOf<VectorPath>()
            collectPaths(icon!!.root, paths)
            assertTrue("Icon $key should have paths", paths.isNotEmpty())

            var arcs = 0
            for (path in paths) {
                assertTrue("Icon $key has empty path data", path.pathData.isNotEmpty())
                for (node in path.pathData) {
                    when (node) {
                        is PathNode.MoveTo -> {
                            assertTrue("$key MoveTo x=${node.x}", node.x in -2f..26f)
                            assertTrue("$key MoveTo y=${node.y}", node.y in -2f..26f)
                        }
                        is PathNode.LineTo -> {
                            assertTrue("$key LineTo x=${node.x}", node.x in -2f..26f)
                            assertTrue("$key LineTo y=${node.y}", node.y in -2f..26f)
                        }
                        is PathNode.ArcTo -> {
                            arcs++
                            assertTrue("$key ArcTo rx=${node.horizontalEllipseRadius}", node.horizontalEllipseRadius in 0.5f..15f)
                            assertTrue("$key ArcTo ry=${node.verticalEllipseRadius}", node.verticalEllipseRadius in 0.5f..15f)
                            assertTrue("$key ArcTo x=${node.arcStartX}", node.arcStartX in -2f..26f)
                            assertTrue("$key ArcTo y=${node.arcStartY}", node.arcStartY in -2f..26f)
                        }
                        is PathNode.RelativeArcTo -> {
                            arcs++
                            assertTrue("$key RelArcTo rx=${node.horizontalEllipseRadius}", node.horizontalEllipseRadius in 0.5f..15f)
                            assertTrue("$key RelArcTo ry=${node.verticalEllipseRadius}", node.verticalEllipseRadius in 0.5f..15f)
                            assertTrue("$key RelArcTo dx=${node.arcStartDx}", node.arcStartDx in -24f..24f)
                            assertTrue("$key RelArcTo dy=${node.arcStartDy}", node.arcStartDy in -24f..24f)
                        }
                        else -> Unit
                    }
                }
            }
            arcCounts[key] = arcs
        }

        assertTrue("cloud arcs=${arcCounts["cloud"]}", (arcCounts["cloud"] ?: 0) >= 3)
        assertTrue("rain arcs=${arcCounts["rain"]}", (arcCounts["rain"] ?: 0) >= 3)
        assertTrue("fog arcs=${arcCounts["fog"]}", (arcCounts["fog"] ?: 0) >= 3)
        assertTrue("snow arcs=${arcCounts["snow"]}", (arcCounts["snow"] ?: 0) >= 3)
        assertTrue("storm arcs=${arcCounts["storm"]}", (arcCounts["storm"] ?: 0) >= 3)
        assertTrue("pc arcs=${arcCounts["pc"]}", (arcCounts["pc"] ?: 0) >= 4)
        assertTrue("gear arcs=${arcCounts["gear"]}", (arcCounts["gear"] ?: 0) >= 16)
        assertTrue("pin arcs=${arcCounts["pin"]}", (arcCounts["pin"] ?: 0) >= 3)
    }
}
