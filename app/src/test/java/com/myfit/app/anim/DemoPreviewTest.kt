package com.myfit.app.anim

import com.myfit.app.domain.Exercises
import org.junit.Assert.assertTrue
import org.junit.Test
import java.awt.BasicStroke
import java.awt.Color
import java.awt.LinearGradientPaint
import java.awt.MultipleGradientPaint
import java.awt.RadialGradientPaint
import java.awt.RenderingHints
import java.awt.geom.Ellipse2D
import java.awt.geom.Line2D
import java.awt.geom.Path2D
import java.awt.geom.Point2D
import java.awt.image.BufferedImage
import java.io.File
import javax.imageio.ImageIO

/**
 * Every exercise has its own demo, and the demos can be previewed off the phone:
 * this writes a contact sheet per exercise (5 frames) to app/build/demo-previews.
 */
class DemoPreviewTest {

    private val palette = Palette(
        body = 0xFFC9CFD6.toInt(), primary = 0xFFEF4444.toInt(), secondary = 0xFFF59E8B.toInt(), pad = 0xFF3B4450.toInt(), frame = 0xFF6B7682.toInt(), metal = 0xFFB8C0C8.toInt(),
        plate = 0xFF2A3038.toInt(), cable = 0xFF9AA4AE.toInt(), floor = 0x14FFFFFF, shadow = 0x55000000,
    )

    @Test
    fun everyExerciseHasItsOwnDemo() {
        val missing = Exercises.all.map { it.id }.filter { it !in Demos.ids }
        assertTrue("No demo for: $missing", missing.isEmpty())
    }

    /** Poses blend angle by angle, so a pair like 275 → 6 would swing a limb the long way round, through the body. */
    @Test
    fun limbsNeverSwingTheLongWayRoundOrBendKneesBackwards() {
        for (id in Demos.ids) {
            val d = Demos.forId(id)
            for ((a, b) in listOf(d.a.legL to d.b.legL, d.a.legR to d.b.legR)) {
                for ((x, y) in listOf(a.thigh to b.thigh, a.shin to b.shin, a.foot to b.foot)) {
                    assertTrue("$id: leg turns $x → $y", kotlin.math.abs(x - y) <= 180f)
                }
            }
            for (i in 0..20) {
                val p = mix(d.a, d.b, i / 20f)
                for (l in listOf(p.legL, p.legR)) if (l.tx == null) {
                    // Heel toward the buttock is a positive bend for a person facing +x.
                    val bend = ((l.thigh - l.shin) % 360f + 540f) % 360f - 180f
                    assertTrue("$id at ${i / 20f}: knee bent backwards by ${-bend}°", bend >= -1f)
                }
            }
        }
    }

    @Test
    fun writePreviews() {
        val dir = File("build/demo-previews").apply { mkdirs() }
        val size = 260
        val frames = floatArrayOf(0f, 0.25f, 0.5f, 0.75f, 1f)
        for (id in Demos.ids) {
            val ex = Exercises.all.firstOrNull { it.id == id }
            val hi = if (ex != null) Demos.highlight(ex) else emptyMap()
            val img = BufferedImage(size * frames.size, size, BufferedImage.TYPE_INT_ARGB)
            val g = img.createGraphics()
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
            g.color = Color(0x20262B)
            g.fillRect(0, 0, img.width, img.height)
            frames.forEachIndexed { i, t ->
                val sub = g.create(i * size, 0, size, size) as java.awt.Graphics2D
                sub.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
                for (p in render(Demos.forId(id), t, size.toFloat(), size.toFloat(), palette, hi)) draw(sub, p)
                sub.dispose()
            }
            g.color = Color.WHITE
            g.drawString(id, 6, 14)
            g.dispose()
            ImageIO.write(img, "png", File(dir, "$id.png"))
        }
    }

    private fun paint(p: Paint2): java.awt.Paint {
        val cols = p.colors.map { Color(it, true) }.toTypedArray()
        return when (p.kind) {
            Paint2.LINEAR -> if (p.x0 == p.x1 && p.y0 == p.y1) cols[1] else LinearGradientPaint(
                Point2D.Float(p.x0, p.y0), Point2D.Float(p.x1, p.y1), floatArrayOf(0f, 0.5f, 1f), cols,
                MultipleGradientPaint.CycleMethod.NO_CYCLE,
            )
            Paint2.RADIAL -> RadialGradientPaint(Point2D.Float(p.x0, p.y0), p.r.coerceAtLeast(0.5f), floatArrayOf(0f, 0.5f, 1f), cols)
            else -> cols[0]
        }
    }

    private fun draw(g: java.awt.Graphics2D, p: Prim) {
        when (p) {
            is PolyPrim -> {
                val path = Path2D.Float().apply {
                    moveTo(p.xs[0], p.ys[0])
                    for (i in 1 until p.xs.size) lineTo(p.xs[i], p.ys[i])
                    closePath()
                }
                g.paint = paint(p.paint)
                g.fill(path)
                if (p.stroke != null) {
                    g.paint = Color(p.stroke, true)
                    g.stroke = BasicStroke(p.strokeW)
                    g.draw(path)
                }
            }
            is CirclePrim -> {
                g.paint = paint(p.paint)
                g.fill(Ellipse2D.Float(p.cx - p.r, p.cy - p.r, 2 * p.r, 2 * p.r))
            }
            is LinePrim -> {
                g.paint = Color(p.color, true)
                g.stroke = BasicStroke(p.w, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND)
                g.draw(Line2D.Float(p.x0, p.y0, p.x1, p.y1))
            }
        }
    }
}
