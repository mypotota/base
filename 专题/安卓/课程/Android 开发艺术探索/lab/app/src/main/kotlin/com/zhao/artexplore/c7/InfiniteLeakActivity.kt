package com.zhao.artexplore.c7

import android.animation.Animator
import android.animation.ObjectAnimator
import android.animation.ValueAnimator
import android.os.Bundle
import android.util.Log
import android.view.animation.AlphaAnimation
import android.view.animation.Animation
import android.view.animation.LinearInterpolator
import com.zhao.artexplore.c1.LifecycleLogActivity
import com.zhao.artexplore.databinding.C7InfiniteLeakBinding
import java.lang.ref.WeakReference

/**
 * E40 · 无限循环动画内存泄漏复现与修复实验子页（书 7.4 动画注意事项）。
 *
 * - 模式①（复现泄漏坑）：启动无限属性动画 + View 补间动画，退出页面时不调用 cancel()，
 *   观察 AnimationHandler -> ObjectAnimator -> View -> Activity 六环强引用锁死页面，且后台每 16.6ms 持续幽灵刷帧。
 * - 模式②（验证修复 TODO）：退出页面时执行你编写的 [releaseManagedAnimations]，斩断引用链并清除 View 动画。
 */
class InfiniteLeakActivity : LifecycleLogActivity() {

  override val sceneName: String = "无限动画子页"

  private lateinit var binding: C7InfiniteLeakBinding
  private val instanceId: Int = ++instanceSeq

  // 持有约 2MB 模拟页面载荷（如大图缓存），让每次 Activity 泄漏在内存里更直观
  @Suppress("unused")
  private val simulatedPagePayload = ByteArray(2 * 1024 * 1024)

  private var radarAnimator: ObjectAnimator? = null
  private var shouldCleanupOnDestroy: Boolean = false
  private var frameCount: Int = 0

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    binding = C7InfiniteLeakBinding.inflate(layoutInflater)
    setContentView(binding.root)

    trackedInstances.add(WeakReference(this))
    binding.tvLeakTitle.text = "E40 子页 #$instanceId · 无限循环动画泄漏实验"
    binding.tvLeakLive.text = "实例 #$instanceId 已创建 | 请选择模式 ① 或 ② 启动动画"

    binding.btnStartUnmanaged.setOnClickListener {
      startInfiniteAnimations(enableCleanup = false)
    }

    binding.btnStartManaged.setOnClickListener {
      startInfiniteAnimations(enableCleanup = true)
    }

    binding.btnFinishPage.setOnClickListener {
      finish()
    }
  }

  private fun startInfiniteAnimations(enableCleanup: Boolean) {
    // 若当前页面重复点击切换模式，先停掉上一次本页启动的动画
    radarAnimator?.cancel()
    binding.tvLeakBadge.clearAnimation()
    frameCount = 0
    shouldCleanupOnDestroy = enableCleanup

    val modeLabel = if (enableCleanup) "模式②(走修复TODO)" else "模式①(故意不清理·泄漏)"

    // 1) 属性动画：无限循环旋转（repeatCount = INFINITE）
    val anim = ObjectAnimator.ofFloat(binding.viewLeakRadar, "rotation", 0f, 360f).apply {
      duration = 1000
      interpolator = LinearInterpolator()
      repeatCount = ValueAnimator.INFINITE
      addUpdateListener {
        frameCount++
        if (isDestroyed) {
          ghostFrameTicks++
        }
        if (!isFinishing && !isDestroyed) {
          binding.tvLeakLive.text =
            "实例 #$instanceId [$modeLabel] | 刷帧=$frameCount | 点下方【退出子页】检验回收"
        }
        // 每 30 帧（约 0.5 秒）采样打印一次，退出 Activity 后若未 cancel 仍会在后台持续刷出日志！
        if (frameCount % 30 == 1) {
          Log.d(
            LEAK_TAG,
            "[实例#$instanceId $modeLabel] destroyed=$isDestroyed frame=$frameCount totalGhostFrames=$ghostFrameTicks"
          )
        }
      }
    }
    anim.start()
    radarAnimator = anim

    if (!enableCleanup) {
      // 仅用 WeakReference 记下故意泄漏的动画，绝不影响 GC 判定，仅用于父页面"一键兜底清场"按钮
      unmanagedAnimatorsForReset.add(WeakReference(anim))
    }

    // 2) View 补间动画：无限呼吸闪烁（书 7.4：退出/隐藏前也应 clearAnimation）
    val alphaAnim = AlphaAnimation(1.0f, 0.25f).apply {
      duration = 500
      repeatMode = Animation.REVERSE
      repeatCount = Animation.INFINITE
    }
    binding.tvLeakBadge.startAnimation(alphaAnim)
  }

  override fun onDestroy() {
    if (shouldCleanupOnDestroy) {
      releaseManagedAnimations()
    } else {
      Log.w(LEAK_TAG, "实例 #$instanceId onDestroy：模式①故意未调用 cancel()，观察后台幽灵刷帧与内存泄漏！")
    }
    super.onDestroy()
  }

  /**
   * E40 动手实现：在 Activity 销毁时彻底释放无限属性动画与 View 补间动画（书 7.4 核心避坑）。
   *
   * - 输入/上下文：
   *   1. `radarAnimator`（类型 `ObjectAnimator?`）：正在无限旋转并注册在主线程 `AnimationHandler` 中的属性动画；
   *   2. `binding.tvLeakBadge`（类型 `TextView`）：正在运行无限闪烁补间动画（`AlphaAnimation`）的 View。
   * - 思考方向 / 关键 API：
   *   1. 调用属性动画的哪个方法可以将它立即从 `AnimationHandler.mAnimationCallbacks` 列表中摘除？（顺手将 `radarAnimator = null`）
   *   2. 调用 `binding.tvLeakBadge` 的哪个方法可以清除其身上的 View 动画，防止 View 动画持有绘制状态？
   * - 预期效果：
   *   实现后点击按钮 ② 启动动画再退出子页，`logcat -s LeakLab` 立即停止刷帧（无 `destroyed=true` 幽灵日志），
   *   返回父页面点击「触发 GC 并检查泄漏」显示存活泄漏实例为 0。
   */
  private fun releaseManagedAnimations() {
    radarAnimator?.cancel()
    radarAnimator?.removeAllListeners()
    binding.tvLeakBadge.clearAnimation()
    radarAnimator = null
  }

  companion object {
    const val LEAK_TAG = "LeakLab"
    private var instanceSeq = 0

    /** 用 WeakReference 追踪历史打开过的子页实例：若已被 GC 回收，ref.get() 会变为 null。 */
    val trackedInstances = mutableListOf<WeakReference<InfiniteLeakActivity>>()

    /** 后台已销毁页面偷偷空转的总帧数。 */
    var ghostFrameTicks: Long = 0

    private val unmanagedAnimatorsForReset = mutableListOf<WeakReference<Animator>>()

    /** 供父页面"兜底清场"按钮调用：强制停止之前模式①故意留下的幽灵动画，便于干净测试模式②。 */
    fun forceCleanAllGhostAnimators(): Int {
      var cleaned = 0
      unmanagedAnimatorsForReset.forEach { ref ->
        ref.get()?.let { anim ->
          if (anim.isRunning || anim.isStarted) {
            anim.cancel()
            cleaned++
          }
        }
      }
      unmanagedAnimatorsForReset.clear()
      ghostFrameTicks = 0
      return cleaned
    }
  }
}
