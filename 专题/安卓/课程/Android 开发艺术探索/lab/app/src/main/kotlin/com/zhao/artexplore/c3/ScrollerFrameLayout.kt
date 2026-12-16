package com.zhao.artexplore.c3

import android.content.Context
import android.util.AttributeSet
import android.util.Log
import android.widget.FrameLayout
import android.widget.OverScroller

/**
 * E23 容器：带 Scroller 的 FrameLayout。
 * computeScroll 是"记账-对账"循环的对账环节：每帧重绘时询问 Scroller 当前进度并真滚。
 */
class ScrollerFrameLayout(context: Context, attrs: AttributeSet?) : FrameLayout(context, attrs) {

  val scroller = OverScroller(context)

  override fun computeScroll() {
    val moving = scroller.computeScrollOffset()
    Log.d("Scroller", "computeScroll: moving=$moving curr=(${scroller.currX}, ${scroller.currY})")
    if (moving) {
      scrollTo(scroller.currX, scroller.currY)
      postInvalidateOnAnimation() // 预约下一帧，形成连续滚动
    }
  }
}
