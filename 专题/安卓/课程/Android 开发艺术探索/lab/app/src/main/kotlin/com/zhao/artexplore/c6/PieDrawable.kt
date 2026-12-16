package com.zhao.artexplore.c6

import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.RectF
import android.graphics.drawable.Drawable
import android.util.Log

/**
 * E35：自定义 Drawable 最小契约样本——按 level 画扇形进度。
 * level 协议与 ClipDrawable 一致：0~10000。
 */
class PieDrawable(private val bgColor: Int, private val arcColor: Int): Drawable() {

  private val paint = Paint(Paint.ANTI_ALIAS_FLAG)

  private var mLevel = 0

  override fun onLevelChange(level: Int): Boolean {
    mLevel = level
    invalidateSelf()
    Log.i("PieDrawable", "onLevelChange: $level")
    return true
  }

  override fun draw(canvas: Canvas) {
    val b = bounds
    if (b.isEmpty) return

    paint.style = Paint.Style.FILL
    paint.color = bgColor
    canvas.drawRect(b, paint)

    // E35（用户实现）：mLevel(0~10000) 换算成张角，从正上方顺时针画扇形
    val sweep = mLevel / 10000f * 360f
    val oval = RectF(b.left + 24f, b.top + 24f, b.right - 24f, b.bottom - 24f)
    paint.color = arcColor
    canvas.drawArc(oval, -90f, sweep, true, paint)
  }

  override fun setAlpha(alpha: Int) {
    paint.alpha = alpha
  }

  override fun setColorFilter(colorFilter: ColorFilter?) {
    paint.colorFilter = colorFilter
  }

  @Deprecated("Deprecated in Java")
  override fun getOpacity(): Int = PixelFormat.TRANSLUCENT

  override fun getIntrinsicWidth(): Int = 200
  override fun getIntrinsicHeight(): Int = 200
}
