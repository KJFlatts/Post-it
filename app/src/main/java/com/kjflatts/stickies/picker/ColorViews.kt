package com.kjflatts.stickies.picker

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ComposeShader
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.SweepGradient
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View
import kotlin.math.min

private fun View.dp(v: Float) = v * resources.displayMetrics.density

private fun thumbPaints(view: View) = Pair(
    Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = view.dp(3f); color = Color.WHITE },
    Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = view.dp(1f); color = 0x99000000.toInt() },
)

/** Square where x is saturation and y is brightness, for the current hue. */
class SatValView @JvmOverloads constructor(context: Context, attrs: AttributeSet? = null) : View(context, attrs) {

    var hue = 0f
        set(value) { field = value; shader = null; invalidate() }
    var saturation = 1f
        private set
    var value = 1f
        private set

    /** Called while dragging with (saturation, value). */
    var onChange: ((Float, Float) -> Unit)? = null

    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val rect = RectF()
    private var shader: Shader? = null
    private val thumb = thumbPaints(this)

    fun set(saturation: Float, value: Float) {
        this.saturation = saturation.coerceIn(0f, 1f)
        this.value = value.coerceIn(0f, 1f)
        invalidate()
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) { shader = null }

    override fun onDraw(canvas: Canvas) {
        rect.set(0f, 0f, width.toFloat(), height.toFloat())
        if (shader == null) {
            val brightness = LinearGradient(0f, 0f, 0f, rect.bottom, Color.WHITE, Color.BLACK, Shader.TileMode.CLAMP)
            val pure = Color.HSVToColor(floatArrayOf(hue, 1f, 1f))
            val sat = LinearGradient(0f, 0f, rect.right, 0f, Color.WHITE, pure, Shader.TileMode.CLAMP)
            shader = ComposeShader(brightness, sat, PorterDuff.Mode.MULTIPLY)
        }
        fill.shader = shader
        canvas.drawRoundRect(rect, dp(8f), dp(8f), fill)
        val x = saturation * width
        val y = (1f - value) * height
        canvas.drawCircle(x, y, dp(9f), thumb.first)
        canvas.drawCircle(x, y, dp(10.5f), thumb.second)
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        parent?.requestDisallowInterceptTouchEvent(true)
        set(event.x / width, 1f - event.y / height)
        onChange?.invoke(saturation, value)
        return true
    }
}

/** Horizontal rainbow bar for picking a hue (0..360). */
class HueView @JvmOverloads constructor(context: Context, attrs: AttributeSet? = null) : View(context, attrs) {

    var hue = 0f
        set(value) { field = value.coerceIn(0f, 360f); invalidate() }

    var onChange: ((Float) -> Unit)? = null

    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val rect = RectF()
    private val thumb = thumbPaints(this)

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        val colors = IntArray(7) { Color.HSVToColor(floatArrayOf(it * 60f, 1f, 1f)) }
        fill.shader = LinearGradient(0f, 0f, w.toFloat(), 0f, colors, null, Shader.TileMode.CLAMP)
    }

    override fun onDraw(canvas: Canvas) {
        rect.set(0f, 0f, width.toFloat(), height.toFloat())
        canvas.drawRoundRect(rect, height / 2f, height / 2f, fill)
        val x = (hue / 360f * width).coerceIn(height / 2f, width - height / 2f)
        canvas.drawCircle(x, height / 2f, height / 2f - dp(2f), thumb.first)
        canvas.drawCircle(x, height / 2f, height / 2f - dp(0.5f), thumb.second)
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        parent?.requestDisallowInterceptTouchEvent(true)
        hue = event.x / width * 360f
        onChange?.invoke(hue)
        return true
    }
}

/** A round color swatch. A null [color] draws a rainbow for "custom". */
@SuppressLint("ViewConstructor") // only created in code
class SwatchView(context: Context, val color: Int?, ringColor: Int) : View(context) {

    var picked = false
        set(value) { field = value; invalidate() }

    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val outline = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeWidth = dp(1f); color = (ringColor and 0xFFFFFF) or 0x66000000
    }
    private val ring = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeWidth = dp(2.5f); color = ringColor
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        if (color == null) {
            val hues = IntArray(7) { Color.HSVToColor(floatArrayOf(it * 60f, 0.55f, 1f)) }
            fill.shader = SweepGradient(w / 2f, h / 2f, hues, null)
        } else {
            fill.color = color
        }
    }

    override fun onDraw(canvas: Canvas) {
        val cx = width / 2f
        val cy = height / 2f
        val r = min(cx, cy) - dp(5f)
        canvas.drawCircle(cx, cy, r, fill)
        canvas.drawCircle(cx, cy, r, outline)
        if (picked) canvas.drawCircle(cx, cy, r + dp(3.5f), ring)
    }
}
