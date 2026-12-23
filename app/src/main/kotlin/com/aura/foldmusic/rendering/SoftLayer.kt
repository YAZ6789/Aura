package com.aura.foldmusic.rendering

import android.graphics.BlendMode
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RenderNode
import kotlin.math.ceil

/**
 * Draws a shader on a smaller canvas and stretches the result smoothly. Light and soft color look the same that way, for
 * a fraction of the work: shrunk 3 times, the graphics chip works out 9 times fewer points.
 */
internal class SoftLayer {
    private val node = RenderNode("soft").apply { setUseCompositingLayer(true, null) }

    /** Works the picture out anew, only inside [parts] of a [width] by [height] screen. */
    fun record(width: Int, height: Int, shrink: Float, parts: List<Rect>, paint: Paint) {
        node.setPosition(0, 0, ceil(width / shrink).toInt(), ceil(height / shrink).toInt())
        val c = node.beginRecording()
        try {
            c.scale(1f / shrink, 1f / shrink)
            // A little over the border, so stretching finds the same light on both sides of it; replaced rather than
            // added where two parts meet
            paint.blendMode = BlendMode.SRC
            parts.forEach { c.drawRect(it.left - shrink * 2, it.top - shrink * 2, it.right + shrink * 2, it.bottom + shrink * 2, paint) }
        } finally { paint.blendMode = null; node.endRecording() }
    }

    fun draw(canvas: Canvas, shrink: Float, parts: List<Rect>) = parts.forEach {
        val saved = canvas.save()
        canvas.clipRect(it)
        canvas.scale(shrink, shrink)
        canvas.drawRenderNode(node)
        canvas.restoreToCount(saved)
    }

    fun forget() = node.discardDisplayList()
}
