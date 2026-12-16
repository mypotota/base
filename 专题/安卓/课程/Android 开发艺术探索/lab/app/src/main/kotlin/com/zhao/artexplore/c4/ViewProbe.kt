package com.zhao.artexplore.c4

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.util.AttributeSet
import android.util.Log
import android.view.View
import kotlin.math.min

/**
 * E27/E29 探针 View：把 onMeasure 收到的 MeasureSpec 解码打出来，同时画红框显示"测得宽度"。
 * 初始状态是"陷阱版"——不处理 wrap_content，红框会撑满父容器；TODO(human) 修复后再对比。
 */
class ProbeView(context: Context, attrs: AttributeSet?) : View(context, attrs) {

  companion object {
    private const val TAG = "ViewProbe"
    private const val DEFAULT_SIZE_DP = 150
  }

  var probeName: String = "Probe"

  fun displayText() = "$probeName ${measuredWidth}x${measuredHeight}"

  private val density = resources.displayMetrics.density
  private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    color = Color.WHITE
    textSize = 30f
  }
  private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(210, 60, 60) }

  override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
    // E29 修复（用户实现，审阅后整理）：mode 判断完全接管测量，不再调默认实现。
    // 进阶 TODO：AT_MOST 应返回 min(内容需要的大小, specSize)——固定值版对内容超出上限的场景会溢出。
    val modeW = MeasureSpec.getMode(widthMeasureSpec)
    val modeH = MeasureSpec.getMode(heightMeasureSpec)
    val spaceWidth = MeasureSpec.getSize(widthMeasureSpec)
    val spaceHeight = MeasureSpec.getSize(heightMeasureSpec)

    val textWidth = textPaint.measureText(displayText())
    val fontMetrics = textPaint.fontMetrics
    val textHeight = fontMetrics.bottom - fontMetrics.top



    val w: Int = when(modeW){
      MeasureSpec.EXACTLY->MeasureSpec.getSize(widthMeasureSpec)
      MeasureSpec.AT_MOST -> {
        min(textWidth.toInt()+paddingLeft+paddingRight,spaceWidth)
      }
      else->(DEFAULT_SIZE_DP * density).toInt()
    }
    val h: Int = when(modeH){
      MeasureSpec.EXACTLY->MeasureSpec.getSize(heightMeasureSpec)
      MeasureSpec.AT_MOST -> {
        min(textHeight.toInt()+paddingTop+paddingBottom,spaceHeight)
      }
      else->(DEFAULT_SIZE_DP * density).toInt()
    }

    setMeasuredDimension(w, h)
    logSpec(widthMeasureSpec, heightMeasureSpec) // 移到最后：日志必须反映最终测量值
  }

  private fun logSpec(wSpec: Int, hSpec: Int) {
    Log.d(TAG, "[$probeName] onMeasure 宽=${describe(wSpec)} 高=${describe(hSpec)} → 测得 ${measuredWidth}x${measuredHeight}")
  }

  private fun describe(spec: Int): String {
    val mode = when (MeasureSpec.getMode(spec)) {
      MeasureSpec.EXACTLY -> "EXACTLY"
      MeasureSpec.AT_MOST -> "AT_MOST"
      else -> "UNSPECIFIED"
    }
    return "$mode(${MeasureSpec.getSize(spec)})"
  }

  override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
    super.onSizeChanged(w, h, oldw, oldh)
    Log.d(TAG, "[$probeName] onSizeChanged ${oldw}x${oldh} → ${w}x${h}")
  }

  override fun onLayout(changed: Boolean, left: Int, top: Int, right: Int, bottom: Int) {
    super.onLayout(changed, left, top, right, bottom)
    Log.d(TAG, "[$probeName] onLayout left=$left top=$top")
  }

  override fun onDraw(canvas: Canvas) {
    super.onDraw(canvas)
    canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), bgPaint)
    val fm = textPaint.fontMetrics
    // 在可用高度里垂直居中，再从“居中位置”换算回基线（- fm.ascent 是因为 ascent 是负数、基线在文字顶部之上）。
    val baseline = paddingTop + (height - paddingTop - paddingBottom - (fm.descent - fm.ascent)) / 2 - fm.ascent
    canvas.drawText(displayText(), paddingLeft.toFloat(), baseline, textPaint)
  }
}
