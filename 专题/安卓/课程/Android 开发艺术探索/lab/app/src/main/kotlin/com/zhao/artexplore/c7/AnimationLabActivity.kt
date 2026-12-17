package com.zhao.artexplore.c7

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.AnimatorSet
import android.animation.ArgbEvaluator
import android.animation.ObjectAnimator
import android.animation.TypeEvaluator
import android.animation.ValueAnimator
import android.content.Intent
import android.graphics.Point
import android.graphics.drawable.AnimationDrawable
import android.os.Bundle
import android.util.Log
import android.view.View
import android.view.animation.AccelerateDecelerateInterpolator
import android.view.animation.AccelerateInterpolator
import android.view.animation.Animation
import android.view.animation.DecelerateInterpolator
import android.view.animation.LinearInterpolator
import android.view.animation.OvershootInterpolator
import android.view.animation.TranslateAnimation
import androidx.annotation.Keep
import com.zhao.artexplore.c1.LifecycleLogActivity
import com.zhao.artexplore.c6.PieDrawable
import com.zhao.artexplore.databinding.C7AnimationLabBinding

/**
 * 第 7 章 · Android 动画实验台（随小节逐步扩充）。
 * - E36：View 动画（补间动画影像陷阱）+ 帧动画（AnimationDrawable）
 * - E37：属性动画（translationX 对照 / 修改 Button.width 三组对照 / AnimatorSet 驱动 PieDrawable）
 * - E38：五种插值器跑同一条 700ms 平移动画（logcat 过滤 InterpLab）
 * - E39：自定义 TypeEvaluator 斜飞 + ArgbEvaluator 变色（logcat 过滤 EvalLab）
 */
class AnimationLabActivity : LifecycleLogActivity() {

  override val sceneName: String = "动画实验"

  private lateinit var binding: C7AnimationLabBinding
  private var tweenClickCount = 0
  private var propClickCount = 0
  private var initialButtonWidthPx = 0
  private val activeAnimators = mutableListOf<Animator>()

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    binding = C7AnimationLabBinding.inflate(layoutInflater)
    setContentView(binding.root)

    setupE36TweenAndFrame()
    setupE37PropertyAnimators()
    setupE38Interpolators()
    setupE39Evaluator()
    setupE40LeakLab()
  }

  override fun onResume() {
    super.onResume()
    refreshLeakSummary(prefix = "返回实验台")
  }

  private fun setupE36TweenAndFrame() {
    // E36-A：View 动画右移 300px，fillAfter=true 保留在终点视觉位置
    binding.btnTweenTarget.setOnClickListener {
      tweenClickCount++
      updateTweenStatus("触发点击！")
      Log.d(TAG, "btnTweenTarget clicked count=$tweenClickCount left=${it.left} x=${it.x} tx=${it.translationX}")
    }

    binding.btnTweenMove.setOnClickListener {
      val anim = TranslateAnimation(0f, 300f, 0f, 0f).apply {
        duration = 600
        fillAfter = true
        setAnimationListener(object : Animation.AnimationListener {
          override fun onAnimationStart(animation: Animation) = Unit
          override fun onAnimationRepeat(animation: Animation) = Unit
          override fun onAnimationEnd(animation: Animation) {
            updateTweenStatus("动画结束（试着点右边按钮 vs 左边虚线框）")
          }
        })
      }
      binding.btnTweenTarget.startAnimation(anim)
    }

    binding.btnTweenReset.setOnClickListener {
      binding.btnTweenTarget.clearAnimation()
      tweenClickCount = 0
      updateTweenStatus("已复位")
    }

    binding.btnTweenTarget.post { updateTweenStatus("初始态") }

    // E36-B：帧动画（本质是 Drawable —— AnimationDrawable）
    val frameDrawable = binding.ivFrameAnim.drawable as? AnimationDrawable
    binding.btnFrameToggle.setOnClickListener {
      if (frameDrawable == null) return@setOnClickListener
      if (frameDrawable.isRunning) {
        frameDrawable.stop()
        binding.btnFrameToggle.text = "开始帧动画"
        binding.tvFrameStatus.text = "已停止"
      } else {
        frameDrawable.start()
        binding.btnFrameToggle.text = "停止帧动画"
        binding.tvFrameStatus.text = "播放中（红→黄→绿轮播）"
      }
    }
  }

  private fun setupE37PropertyAnimators() {
    // E37-A：属性动画右移 300px —— 真正改变 translationX，点击热区同步跟随
    binding.btnPropTarget.setOnClickListener {
      propClickCount++
      updatePropStatus("触发点击！")
      Log.d(TAG, "btnPropTarget clicked count=$propClickCount left=${it.left} x=${it.x} tx=${it.translationX}")
    }

    binding.btnPropMove.setOnClickListener {
      val anim = ObjectAnimator.ofFloat(binding.btnPropTarget, "translationX", 0f, 300f).apply {
        duration = 600
        addListener(object : AnimatorListenerAdapter() {
          override fun onAnimationEnd(animation: Animator) {
            updatePropStatus("动画结束（右边按钮可点，左边虚线框无效）")
          }
        })
      }
      trackAndStart(anim)
    }

    binding.btnPropReset.setOnClickListener {
      binding.btnPropTarget.translationX = 0f
      propClickCount = 0
      updatePropStatus("已复位")
    }

    binding.btnPropTarget.post { updatePropStatus("初始态") }

    // E37-B：修改 Button.width 的 3 组对照（直接反射踩坑 vs ViewWrapper vs ValueAnimator）
    val targetBtn = binding.btnWidthTarget
    targetBtn.post {
      initialButtonWidthPx = targetBtn.width
      updateWidthStatus("初始态")
    }

    binding.btnWidthDirect.setOnClickListener {
      // 踩坑对照：TextView.setWidth 改的是 minWidth/maxWidth，而按钮 layout_width=120dp（EXACTLY）
      val endW = initialButtonWidthPx * 2
      val anim = ObjectAnimator.ofInt(targetBtn, "width", initialButtonWidthPx, endW).apply {
        duration = 600
        addUpdateListener { updateWidthStatus("直接反射(无效)") }
      }
      trackAndStart(anim)
    }

    binding.btnWidthWrapper.setOnClickListener {
      // 方案②：用 ViewWrapper 代理 layoutParams.width + requestLayout()
      val wrapper = ViewWrapper(targetBtn)
      val endW = initialButtonWidthPx * 2
      val anim = ObjectAnimator.ofInt(wrapper, "width", targetBtn.width, endW).apply {
        duration = 600
        addUpdateListener { updateWidthStatus("Wrapper 驱动中") }
      }
      trackAndStart(anim)
    }

    binding.btnWidthValue.setOnClickListener {
      // 方案③：ValueAnimator 自己监听每帧数值并改 layoutParams.width（无反射）
      val endW = initialButtonWidthPx * 2
      val anim = ValueAnimator.ofInt(targetBtn.width, endW).apply {
        duration = 600
        addUpdateListener { va ->
          val curW = va.animatedValue as Int
          targetBtn.layoutParams.width = curW
          targetBtn.requestLayout()
          updateWidthStatus("ValueAnimator 驱动中")
        }
      }
      trackAndStart(anim)
    }

    binding.btnWidthReset.setOnClickListener {
      if (initialButtonWidthPx > 0) {
        targetBtn.layoutParams.width = initialButtonWidthPx
        targetBtn.minWidth = 0
        targetBtn.maxWidth = Int.MAX_VALUE
        targetBtn.requestLayout()
        targetBtn.post { updateWidthStatus("已复位") }
      }
    }

    // E37-C：AnimatorSet 编排 + 驱动第 6 章的任意对象（PieDrawable.level）
    val pieDrawable = PieDrawable(0xFF2B3A55.toInt(), 0xFFE8B04B.toInt())
    binding.viewC7Pie.background = pieDrawable

    binding.btnPieAnimSet.setOnClickListener {
      pieDrawable.level = 0
      binding.viewC7Pie.scaleX = 0.8f
      binding.viewC7Pie.scaleY = 0.8f

      // 1) ObjectAnimator 驱动非 View 对象（PieDrawable 的 level 属性）
      val pieSweep = ObjectAnimator.ofInt(pieDrawable, "level", 0, 10000).setDuration(900)
      // 2) 同时把宿主 View 从 0.8 放大到 1.0，再旋转 360°
      val scaleX = ObjectAnimator.ofFloat(binding.viewC7Pie, "scaleX", 0.8f, 1.0f).setDuration(500)
      val scaleY = ObjectAnimator.ofFloat(binding.viewC7Pie, "scaleY", 0.8f, 1.0f).setDuration(500)
      val rotate = ObjectAnimator.ofFloat(binding.viewC7Pie, "rotation", 0f, 360f).setDuration(500)

      val set = AnimatorSet().apply {
        play(pieSweep).with(scaleX).with(scaleY)
        play(rotate).after(pieSweep)
      }
      trackAndStart(set)
    }
  }

  /** E38：同一个 700ms 平移动画，换五种插值器——节奏差异全在 getInterpolation 里。 */
  private fun setupE38Interpolators() {
    val configs = listOf(
      binding.btnItpLinear to ("线性" to LinearInterpolator()),
      binding.btnItpAccel to ("加速" to AccelerateInterpolator(2f)),
      binding.btnItpDecel to ("减速" to DecelerateInterpolator(2f)),
      binding.btnItpAccdec to ("S形" to AccelerateDecelerateInterpolator()),
      binding.btnItpOver to ("Overshoot" to OvershootInterpolator(2.5f)),
    )
    configs.forEach { (btn, pair) ->
      val (name, interpolator) = pair
      btn.setOnClickListener {
        val playTimes = mutableListOf<Long>()
        var lastBucket = -1L
        ValueAnimator.ofFloat(0f, 1f).apply {
          duration = 700
          this.interpolator = interpolator
          addUpdateListener { anim ->
            val f = anim.animatedValue as Float
            // currentPlayTime 取的是"调用时刻"的时钟（ValueAnimator: currentAnimationTimeMillis() - mStartTime），
            // 实测与该帧的 VSync 时间戳相差不到 1ms。按 100ms 分桶、每桶打印第一帧：采样均匀，
            // 也不依赖 t % 100 这种亚毫秒相位（t=17 会漏、t=16 会中）。
            val t = anim.currentPlayTime
            playTimes += t
            val bucket = t / 100
            if (bucket != lastBucket) {
              lastBucket = bucket
              Log.d("InterpLab", "$name t=${t}ms f=${"%.2f".format(f)}")
            }
            val maxShift = (binding.containerInterp.width - binding.dotInterp.width).toFloat()
            binding.dotInterp.translationX = f * maxShift
          }
          addListener(object : AnimatorListenerAdapter() {
            override fun onAnimationEnd(animation: Animator) {
              Log.d("InterpLab", "$name 共 ${playTimes.size} 帧，逐帧 t=$playTimes")
            }
          })
          trackAndStart(this)
        }
      }
    }
  }

  /** E39：自定义估值器斜飞 + ArgbEvaluator 变色。 */
  private fun setupE39Evaluator() {
    binding.btnEvalRun.setOnClickListener {
      val maxX = (binding.containerEval.width - binding.dotEval.width).toFloat()
      val maxY = (binding.containerEval.height - binding.dotEval.height).toFloat()
      var lastBucket = -1L
      val anim = ValueAnimator.ofObject(PointEvaluator(), Point(0, 0), Point(maxX.toInt(), maxY.toInt())).apply {
        duration = 900
        interpolator = AccelerateDecelerateInterpolator()
        addUpdateListener { va ->
          val p = va.animatedValue as Point
          binding.dotEval.translationX = p.x.toFloat()
          binding.dotEval.translationY = p.y.toFloat()
          val color = ArgbEvaluator().evaluate(
            va.animatedFraction,
            0xFF4A6FA5.toInt(),
            0xFFE8B04B.toInt()
          ) as Int
          binding.dotEval.background.setTint(color)
          val t = va.currentPlayTime
          val bucket = t / 100
          if (bucket != lastBucket) {
            lastBucket = bucket
            Log.d(
              "EvalLab",
              "t=${t}ms fraction=${"%.2f".format(va.animatedFraction)} point=$p color=${"#%06X".format(color and 0xFFFFFF)}"
            )
          }
        }
      }
      trackAndStart(anim)
    }
  }

  /** E40：打开无限循环动画子页，退出后通过 GC + WeakReference 检验 Activity 是否内存泄漏。 */
  private fun setupE40LeakLab() {
    binding.btnOpenLeakSub.setOnClickListener {
      startActivity(Intent(this, InfiniteLeakActivity::class.java))
    }

    binding.btnCheckLeakGc.setOnClickListener {
      binding.tvLeakStatus.text = "正在请求 ART GC 回收不可达对象..."
      Runtime.getRuntime().gc()
      System.runFinalization()
      binding.root.postDelayed({
        Runtime.getRuntime().gc()
        System.runFinalization()
        binding.root.postDelayed({
          refreshLeakSummary(prefix = "GC 检测完毕")
        }, 120)
      }, 120)
    }

    binding.btnCleanGhosts.setOnClickListener {
      val cleaned = InfiniteLeakActivity.forceCleanAllGhostAnimators()
      Runtime.getRuntime().gc()
      System.runFinalization()
      binding.root.postDelayed({
        InfiniteLeakActivity.trackedInstances.removeAll { it.get() == null }
        refreshLeakSummary(prefix = "已强制停掉 $cleaned 个幽灵动画并 GC")
      }, 150)
    }
  }

  private fun refreshLeakSummary(prefix: String) {
    val totalTracked = InfiniteLeakActivity.trackedInstances.size
    if (totalTracked == 0) {
      binding.tvLeakStatus.text = "尚未打开子页 | 已销毁未回收实例=0 | 后台幽灵空转帧=0"
      return
    }
    var leakedCount = 0
    var reclaimedCount = 0
    InfiniteLeakActivity.trackedInstances.forEach { ref ->
      val act = ref.get()
      if (act == null) {
        reclaimedCount++
      } else if (act.isDestroyed || act.isFinishing) {
        leakedCount++
      }
    }
    val badge = if (leakedCount > 0) "⚠️ 存在泄漏!" else "✅ 无泄漏"
    binding.tvLeakStatus.text =
      "$prefix ($badge) | 已回收=$reclaimedCount, 销毁未回收(泄漏)=$leakedCount | 幽灵空转帧=${InfiniteLeakActivity.ghostFrameTicks}"
    Log.d(
      InfiniteLeakActivity.LEAK_TAG,
      "$prefix -> 已回收=$reclaimedCount, 泄漏存活=$leakedCount, 幽灵空转帧=${InfiniteLeakActivity.ghostFrameTicks}"
    )
  }

  private fun trackAndStart(animator: Animator) {
    activeAnimators.add(animator)
    animator.addListener(object : AnimatorListenerAdapter() {
      override fun onAnimationEnd(animation: Animator) {
        activeAnimators.remove(animation)
      }
      override fun onAnimationCancel(animation: Animator) {
        activeAnimators.remove(animation)
      }
    })
    animator.start()
  }

  private fun updateTweenStatus(prefix: String) {
    val v = binding.btnTweenTarget
    binding.tvTweenStatus.text =
      "$prefix | 点击=$tweenClickCount | left=${v.left}, x=${v.x.toInt()}, tx=${v.translationX.toInt()}"
  }

  private fun updatePropStatus(prefix: String) {
    val v = binding.btnPropTarget
    binding.tvPropStatus.text =
      "$prefix | 点击=$propClickCount | left=${v.left}, x=${v.x.toInt()}, tx=${v.translationX.toInt()}"
  }

  private fun updateWidthStatus(prefix: String) {
    val v = binding.btnWidthTarget
    binding.tvWidthStatus.text =
      "$prefix | view.width=${v.width}px | lp.width=${v.layoutParams.width}px"
  }

  override fun onDestroy() {
    (binding.ivFrameAnim.drawable as? AnimationDrawable)?.stop()
    activeAnimators.toList().forEach { it.cancel() }
    activeAnimators.clear()
    super.onDestroy()
  }

  /** E37-B 方案②：通过包装类为任意 View 暴露真正可动画化的 width 属性。 */
  @Keep
  private class ViewWrapper(private val target: View) {
    @Suppress("unused")
    var width: Int
      get() = target.layoutParams.width
      set(value) {
        target.layoutParams.width = value
        target.requestLayout()
      }
  }

  /** E39：自定义 TypeEvaluator——把 fraction 换算成屏幕上的一个点。 */
  class PointEvaluator : TypeEvaluator<Point> {
    override fun evaluate(fraction: Float, startValue: Point, endValue: Point): Point {
      // 线性插值：x、y 各自按 fraction 在起点与终点之间取值。
      // fraction 已经过插值器"扭节奏"，估值器只负责"换算"，不需要知道 eased 与否。
      val x = startValue.x + fraction * (endValue.x - startValue.x)
      val y = startValue.y + fraction * (endValue.y - startValue.y)
      return Point(x.toInt(), y.toInt())
    }
  }

  companion object {
    private const val TAG = "AnimLab"
  }
}
