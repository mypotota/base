package com.zhao.artexplore.c4

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.util.AttributeSet
import android.util.Log
import android.view.View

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

  private val density = resources.displayMetrics.density
  private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    color = Color.WHITE
    textSize = 30f
  }
  private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(210, 60, 60) }

  override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
    // TODO(human): 修复 wrap_content 失效——
    //  父类默认实现（getDefaultSize）对 AT_MOST 也返回 specSize（=父容器大小），
    //  效果等同 match_parent（看红框：wrap 那个现在撑满了整行）。
    //  任务：解码两个 spec 的 mode；mode == EXACTLY 用 specSize，否则用 (DEFAULT_SIZE_DP * density)；
    //  最后 setMeasuredDimension(w, h) 替代 super 那行。合计约 8 行。
    super.onMeasure(widthMeasureSpec, heightMeasureSpec)
    logSpec(widthMeasureSpec, heightMeasureSpec)

    val modeW = MeasureSpec.getMode(widthMeasureSpec)
    val modeH = MeasureSpec.getMode(heightMeasureSpec)

    if(modeW == MeasureSpec.EXACTLY){
      MeasureSpec.getSize(widthMeasureSpec)
    }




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
    canvas.drawText("$probeName ${measuredWidth}x${measuredHeight}", 20f, height / 2f + 10f, textPaint)
  }
}
