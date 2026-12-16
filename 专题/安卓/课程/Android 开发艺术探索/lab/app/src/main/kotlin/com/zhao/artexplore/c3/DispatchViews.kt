package com.zhao.artexplore.c3

import android.content.Context
import android.util.AttributeSet
import android.util.Log
import android.view.MotionEvent
import android.widget.FrameLayout

/** 把事件 action 翻译成可读文本，三层共用。 */
internal fun dispatchActionName(action: Int): String = when (action) {
  MotionEvent.ACTION_DOWN -> "DOWN"
  MotionEvent.ACTION_MOVE -> "MOVE"
  MotionEvent.ACTION_UP -> "UP"
  MotionEvent.ACTION_CANCEL -> "CANCEL"
  else -> "OTHER($action)"
}

/**
 * 可开关拦截的容器（ViewGroup）：把 dispatch → onIntercept → onTouch 三剑客全部打日志。
 * 开关由 DispatchLabActivity 控制：
 * - interceptDown：连 DOWN 也拦截（拦截层自己消费整个事件序列）
 * - interceptMove：放 DOWN 进去、到 MOVE 才拦截（子 View 收到 CANCEL 的经典现场）
 *
 * 教学约定：每个回调都先调 super 再打日志——super 里的分发逻辑必须最先执行。
 */
open class DispatchGroup(
  context: Context,
  attrs: AttributeSet?,
  private val sceneName: String,
) : FrameLayout(context, attrs) {

  var interceptDown = false
  var interceptMove = false

  private fun log(method: String, detail: String = "") {
    val suffix = if (detail.isEmpty()) "" else " $detail"
    Log.d("Dispatch", "[$sceneName] $method$suffix")
  }

  override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
    log("dispatch", dispatchActionName(ev.actionMasked))
    return super.dispatchTouchEvent(ev)
  }

  override fun onInterceptTouchEvent(ev: MotionEvent): Boolean {
    val should = when (ev.actionMasked) {
      MotionEvent.ACTION_DOWN -> interceptDown
      MotionEvent.ACTION_MOVE -> interceptMove
      else -> false
    }
    if (should) log("onIntercept", "→ 拦截 ${dispatchActionName(ev.actionMasked)}")
    return should
  }

  override fun onTouchEvent(event: MotionEvent): Boolean {
    log("onTouch", dispatchActionName(event.actionMasked))
    return true
  }
}

/** 外层容器：默认不拦截。 */
class OuterGroup(context: Context, attrs: AttributeSet?) : DispatchGroup(context, attrs, "外层Outer")

/** 内层容器：默认不拦截。 */
class InnerGroup(context: Context, attrs: AttributeSet?) : DispatchGroup(context, attrs, "内层Inner")

/**
 * 叶子 View：没有 onInterceptTouchEvent（那是 ViewGroup 专属）。
 * consumeTouch 可切换——用来验证"叶子 onTouchEvent 返回 false 时事件回传父级"。
 */
class DispatchLeafView(context: Context, attrs: AttributeSet?) : FrameLayout(context, attrs) {

  var consumeTouch = true

  override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
    Log.d("Dispatch", "[叶子Leaf] dispatch ${dispatchActionName(ev.actionMasked)}")
    return super.dispatchTouchEvent(ev)
  }

  override fun onTouchEvent(event: MotionEvent): Boolean {
    Log.d("Dispatch", "[叶子Leaf] onTouch ${dispatchActionName(event.actionMasked)}${if (consumeTouch) " → 返回 true（消费）" else " → 返回 false（不消费）"}")
    return consumeTouch
  }
}
