package com.zhao.artexplore.c3

import android.os.Bundle
import android.util.Log
import android.view.View
import android.widget.FrameLayout
import com.zhao.artexplore.c1.LifecycleLogActivity
import com.zhao.artexplore.databinding.C3SlideMethodsBinding

/**
 * E22/E23：五种滑动方式 + Scroller 弹性滑动。
 * 每个按钮移动 +100，然后读 tv_state 里的对照数据：
 * 谁动了 View 本体（left 变）？谁只动了内容（container.scrollX 变）？谁动的是平移属性（translationX 变）？
 */
class SlideMethodsActivity : LifecycleLogActivity() {

  override val sceneName: String = "Slide"

  private lateinit var container: ScrollerFrameLayout
  private lateinit var box: View
  private lateinit var binding: C3SlideMethodsBinding

  private var boxInitLeft = 0
  private var boxInitTop = 0
  private var initMargin = 0

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    binding = C3SlideMethodsBinding.inflate(layoutInflater)
    setContentView(binding.root)

    container = binding.container
    box = binding.box
    box.post {
      boxInitLeft = box.left
      boxInitTop = box.top
      initMargin = (box.layoutParams as FrameLayout.LayoutParams).leftMargin
      refresh()
    }

    // ① scroll：动的是容器的内容，且方向与数值相反
    binding.btnScroll.setOnClickListener {
      container.scrollBy(100, 100)
      Log.d("Slide", "scrollBy(100,100) 后 container.scrollX=${container.scrollX}（box 的 left 没变=${box.left}，视觉上 box 向左上移）")
      refresh()
    }

    // ② 平移属性：动画挪的就是它，left 不变
    binding.btnTranslation.setOnClickListener {
      box.translationX += 100f
      box.translationY += 100f
      Log.d("Slide", "translationX/Y += 100 后 box.left=${box.left}（没变！）x=${box.x.toInt()}（变了）")
      refresh()
    }

    // ③ 布局参数：触发重布局，较重
    binding.btnLayoutParams.setOnClickListener {
      (box.layoutParams as FrameLayout.LayoutParams).let {
        it.leftMargin += 100
        it.topMargin += 100
      }
      container.requestLayout()
      Log.d("Slide", "layoutParams.margin += 100 后 box.left=${box.left}（margin 生效需重布局）")
      refresh()
    }

    // ④ 直接挪本体：轻量即时
    binding.btnOffset.setOnClickListener {
      box.offsetLeftAndRight(100)
      box.offsetTopAndBottom(100)
      Log.d("Slide", "offsetLeftAndRight(100) 后 box.left=${box.left}（累计叠加）")
      refresh()
    }

    // ⑤ 显式重摆
    binding.btnLayout.setOnClickListener {
      box.layout(box.left + 100, box.top + 100, box.right + 100, box.bottom + 100)
      Log.d("Slide", "layout(+100) 后 box.left=${box.left}")
      refresh()
    }

    // ⑥ Scroller 弹性：startScroll 只记账，computeScroll 逐帧执行
    binding.btnScroller.setOnClickListener {
      container.scroller.startScroll(container.scrollX, container.scrollY, -300, -300, 800)
      container.invalidate()
      Log.d("Slide", "startScroll(-300,-300,800ms)：看日志连续多帧插值（对比 scrollTo 的瞬移）")
    }

    binding.btnReset.setOnClickListener {
      container.scrollTo(0, 0)
      container.scroller.abortAnimation()
      box.translationX = 0f
      box.translationY = 0f
      (box.layoutParams as FrameLayout.LayoutParams).let {
        it.leftMargin = initMargin
        it.topMargin = initMargin
      }
      container.requestLayout()
      Log.d("Slide", "已重置")
      refresh()
    }
  }

  private fun refresh() {
    binding.tvState.text = buildString {
      appendLine("box（View 本体）: left=${box.left} top=${box.top} x=${box.x.toInt()} translationX=${box.translationX.toInt()}")
      append("container（容器）: scrollX=${container.scrollX} scrollY=${container.scrollY}")
    }
  }
}
