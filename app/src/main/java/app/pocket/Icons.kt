package app.pocket

import android.animation.ValueAnimator
import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.os.SystemClock

/** Thin line icons drawn in code (no image files), in the text color. */
abstract class LineIcon(color: Int, stroke: Float) : Drawable() {
    protected val line = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color; style = Paint.Style.STROKE; strokeWidth = stroke; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND }
    protected val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color; style = Paint.Style.FILL }
    override fun setAlpha(a: Int) { line.alpha = a; fill.alpha = a }
    override fun setColorFilter(f: ColorFilter?) { line.colorFilter = f; fill.colorFilter = f }
    @Deprecated("Deprecated in Java") override fun getOpacity() = PixelFormat.TRANSLUCENT
}

/** Upright battery outline (nub on top), filled from the bottom up to [percent]. */
class BatteryIcon(color: Int, stroke: Float) : LineIcon(color, stroke) {
    var percent = 100
        set(v) { field = v.coerceIn(0, 100); invalidateSelf() }

    /** While true the level is dimmed and a bright fill keeps rising through it. */
    var charging = false
        set(v) { field = v; invalidateSelf() }
    // each drawn frame asks for the next one, so nothing runs while the home screen isn't visible
    private val nextFrame = Runnable { invalidateSelf() }

    override fun draw(c: Canvas) {
        val b = bounds; val s = line.strokeWidth
        val nub = b.height() * 0.09f
        val body = RectF(b.left + s / 2, b.top + nub + s / 2, b.right - s / 2, b.bottom - s / 2)
        val r = b.width() * 0.22f
        c.drawRoundRect(body, r, r, line)
        c.drawRoundRect(RectF(b.exactCenterX() - b.width() * 0.2f, b.top.toFloat(), b.exactCenterX() + b.width() * 0.2f, body.top - s / 2), s, s, fill)
        val gap = s * 1.4f
        val inner = RectF(body.left + gap, body.top + gap, body.right - gap, body.bottom - gap)
        inner.top = inner.bottom - inner.height() * percent / 100f
        unscheduleSelf(nextFrame)
        if (percent <= 0) return
        if (!charging || !ValueAnimator.areAnimatorsEnabled()) { c.drawRoundRect(inner, r / 2, r / 2, fill); return }
        // 2.4 s loop: rise (0-60%), hold (60-75%), fade back to the dimmed level (75-100%)
        val now = SystemClock.uptimeMillis()
        val t = (now % 2400) / 2400f
        val x = (t / 0.6f).coerceAtMost(1f)
        val rise = x * x * (3 - 2 * x)
        val glow = 1f - ((t - 0.75f) / 0.25f).coerceIn(0f, 1f)
        val full = fill.alpha
        fill.alpha = (full * 0.35f).toInt()
        c.drawRoundRect(inner, r / 2, r / 2, fill)
        fill.alpha = (full * glow).toInt()
        c.save()
        c.clipRect(inner.left, inner.bottom - inner.height() * rise, inner.right, inner.bottom)
        c.drawRoundRect(inner, r / 2, r / 2, fill)
        c.restore()
        fill.alpha = full
        scheduleSelf(nextFrame, now + 33)   // about 30 fps
    }
}

/** Rounded box with a check mark. */
class TaskIcon(color: Int, stroke: Float) : LineIcon(color, stroke) {
    override fun draw(c: Canvas) {
        val b = bounds; val s = line.strokeWidth
        val box = RectF(b.left + s / 2, b.top + s / 2, b.right - s / 2, b.bottom - s / 2)
        val r = b.width() * 0.26f
        c.drawRoundRect(box, r, r, line)
        // the mark keeps its shape and stays centered when the box is taller than wide
        val w = box.width(); val top = box.centerY() - w / 2
        c.drawPath(Path().apply {
            moveTo(box.left + w * 0.26f, top + w * 0.51f)
            lineTo(box.left + w * 0.43f, top + w * 0.67f)
            lineTo(box.left + w * 0.74f, top + w * 0.33f)
        }, line)
    }
}

/** Thin pill switch: knob left and outlined when off, right and filled when on; faint [label] in the free half. */
class SwitchIcon(private val offColor: Int, private val onColor: Int, stroke: Float, private val label: String) : LineIcon(offColor, stroke) {
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = Typeface.MONOSPACE; textAlign = Paint.Align.LEFT }
    private val ink = android.graphics.Rect()
    var on = false
        set(v) { field = v; invalidateSelf() }

    override fun draw(c: Canvas) {
        val b = bounds; val s = line.strokeWidth
        val color = if (on) onColor else offColor
        line.color = color; fill.color = color
        val pill = RectF(b.left + s / 2, b.top + s / 2, b.right - s / 2, b.bottom - s / 2)
        val r = pill.height() / 2
        c.drawRoundRect(pill, r, r, line)
        val kr = r - s * 2.2f   // visible knob radius, same on and off
        val cx = if (on) pill.right - r else pill.left + r
        if (on) c.drawCircle(cx, pill.centerY(), kr, fill) else c.drawCircle(cx, pill.centerY(), kr - s / 2, line)
        // label: equal gaps to the knob and to the pill's edge, letters (not the p's tail) centered vertically
        val from = if (on) pill.left + s / 2 else cx + kr
        val to = if (on) cx - kr else pill.right - s / 2
        text.color = color; text.alpha = 90
        text.textSize = 100f
        text.getTextBounds(label, 0, label.length, ink)
        text.textSize = 100f * (to - from) * 0.58f / ink.width()
        text.getTextBounds(label, 0, label.length, ink)
        val x = (from + to) / 2 - ink.exactCenterX()
        text.getTextBounds("v", 0, 1, ink)
        c.drawText(label, x, pill.centerY() - ink.exactCenterY(), text)
    }
}
