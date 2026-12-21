package com.robin.moya.services.bubble

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.view.View
import android.view.animation.LinearInterpolator

/** The small round mic button that floats over other apps. */
class OrbView(context: Context) : View(context) {
    var mode: Int = 0
        set(value) {
            if (field == value) return
            field = value
            if (value == 0) stopAnim() else startAnim()
            invalidate()
        }

    private var t = 0f
    private var anim: ValueAnimator? = null
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val halo = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#7C5CFF") }
    private val glyph = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val glyphFill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
    private val arcPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }

    private fun startAnim() {
        if (anim != null) return
        anim = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 1100
            repeatCount = ValueAnimator.INFINITE
            interpolator = LinearInterpolator()
            addUpdateListener {
                t = it.animatedValue as Float
                invalidate()
            }
            start()
        }
    }

    private fun stopAnim() {
        anim?.cancel()
        anim = null
        t = 0f
    }

    override fun onDetachedFromWindow() {
        stopAnim()
        super.onDetachedFromWindow()
    }

    override fun onDraw(canvas: Canvas) {
        val s = width.toFloat()
        val c = s / 2f
        val core = s * 0.40f
        if (mode == 1 || mode == 2) {
            halo.alpha = (90 * (1f - t)).toInt()
            canvas.drawCircle(c, c, core + (s * 0.1f) * t, halo)
        }
        fill.shader = LinearGradient(0f, 0f, s, s, Color.parseColor("#7C5CFF"), Color.parseColor("#3DD5F3"), Shader.TileMode.CLAMP)
        canvas.drawCircle(c, c, core, fill)

        glyph.strokeWidth = s * 0.035f
        canvas.drawRoundRect(RectF(c - s * 0.075f, c - s * 0.20f, c + s * 0.075f, c + s * 0.03f), s * 0.075f, s * 0.075f, glyphFill)
        canvas.drawArc(RectF(c - s * 0.135f, c - s * 0.13f, c + s * 0.135f, c + s * 0.11f), 0f, 180f, false, glyph)
        canvas.drawLine(c, c + s * 0.11f, c, c + s * 0.18f, glyph)
        canvas.drawLine(c - s * 0.06f, c + s * 0.18f, c + s * 0.06f, c + s * 0.18f, glyph)

        if (mode == 3) {
            arcPaint.strokeWidth = s * 0.04f
            canvas.drawArc(RectF(c - core - 4f, c - core - 4f, c + core + 4f, c + core + 4f), t * 360f, 90f, false, arcPaint)
        }
    }
}
