package com.zhao.artexplore.c4

import android.content.Context
import android.graphics.Canvas
import android.util.AttributeSet
import android.util.Log
import android.widget.FrameLayout

/**
 * E28 流程示踪容器：把 measure → layout → draw 的调用顺序打出来。
 * XML 里给了 background，所以 willNotDraw 自动翻回 false，onDraw 会被调用。
 */
class ProbeGroup(context: Context, attrs: AttributeSet?) : FrameLayout(context, attrs) {

  companion object {
    private const val TAG = "ViewProbe"
  }

  override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
    Log.d(TAG, "[Group] onMeasure 开始（先量孩子，再定自己）")
    super.onMeasure(widthMeasureSpec, heightMeasureSpec)
    Log.d(TAG, "[Group] onMeasure 结束 → 测得 ${measuredWidth}x${measuredHeight}")
  }

  override fun onLayout(changed: Boolean, left: Int, top: Int, right: Int, bottom: Int) {
    Log.d(TAG, "[Group] onLayout changed=$changed")
    super.onLayout(changed, left, top, right, bottom)
  }

  override fun onDraw(canvas: Canvas) {
    super.onDraw(canvas)
    Log.d(TAG, "[Group] onDraw（自己有背景才会走到这，否则 willNotDraw=true 跳过）")
  }

  override fun dispatchDraw(canvas: Canvas) {
    Log.d(TAG, "[Group] dispatchDraw（开始画孩子们）")
    super.dispatchDraw(canvas)
  }
}
