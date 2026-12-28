package com.zhao.artexplore.c15

import android.os.Bundle
import android.util.Log
import android.view.View
import android.view.ViewGroup
import android.view.ViewStub
import com.zhao.artexplore.R
import com.zhao.artexplore.c1.LifecycleLogActivity
import com.zhao.artexplore.databinding.ActivityPerformanceLabBinding

/**
 * E64：性能优化实验台（书 15.1 布局优化）
 *
 * ① 嵌套 vs 扁平：同一批 10 个 TextView，深嵌套 10 层 vs 平铺 1 层，
 *    各 inflate+measure 100 次（先预热 10 次，把 JIT/资源缓存归零）。
 * ② ViewStub 按需加载：加载前后视图树节点数对比——stub 是 GONE 的
 *    1 节点占位（不绘制但占坑），inflate() 后 1 坑换 4 节点子树，
 *    且只能调一次（第二次点击亲测抛 IllegalStateException）。
 * ③ 过度绘制：A/B 双窗对照（叠 4 层 vs 只画 1 层，画面相同工时不同），
 *    配合开发者选项"调试 GPU 过度绘制"染色 + 整改按钮（窗口背景清零）。
 *
 * 取证：logcat tag=PerfLab + 界面状态栏同步回显（截图用）。
 */
class PerformanceLabActivity : LifecycleLogActivity() {

  override val sceneName: String = "c15 性能优化实验台"

  private lateinit var binding: ActivityPerformanceLabBinding

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    binding = ActivityPerformanceLabBinding.inflate(layoutInflater)
    setContentView(binding.root)

    Log.i(TAG, "实验台就绪 thread=${Thread.currentThread().name}")

    binding.btnNestFlat.setOnClickListener { benchNestVsFlat() }
    binding.btnViewstub.setOnClickListener { loadViewStub() }
    binding.btnOverdraw.setOnClickListener { rectifyOverdraw() }

    // E65 对照窗初始态：B 窗只画 1 层（可见层），A 窗默认叠 4 层（现场）
    binding.overdrawB.layers = 1
    Log.i(TAG, "过绘现场就绪：窗口背景 1 次 + A 满 4 次 + B 1 次 = 每帧 6 次满幅填充")
  }

  /** ③ 过度绘制整改：同一画面，把满幅填充从 6 次压到 2 次（配合过绘染色截图对照） */
  private fun rectifyOverdraw() {
    // 罪犯一：窗口背景——整屏糊一层，几乎永远被界面盖住，纯白工
    window.setBackgroundDrawable(null)
    // 罪犯二：叠 4 层只画 1 层——用户看得见的只有最上层（黄色）
    binding.overdrawA.layers = 1
    val text = "③ 整改完成：窗口背景 1→0 次，A 叠 4 层→只画可见 1 层\n每帧满幅填充 6 次 → 2 次（画面不变，填充税 −67%）\n过绘染色对照：A 窗深红应退成蓝（1×）"
    binding.tvStatus.text = text
    Log.i(TAG, text.replace("\n", " "))
  }

  /** ① 嵌套 vs 扁平：三样本（只差深度 / 只差节点数），inflate 与 measure 分账计时 */
  private fun benchNestVsFlat() {
    val dm = resources.displayMetrics
    val wSpec = View.MeasureSpec.makeMeasureSpec(dm.widthPixels, View.MeasureSpec.EXACTLY)
    val hSpec = View.MeasureSpec.makeMeasureSpec(dm.heightPixels, View.MeasureSpec.AT_MOST)
    val inflater = layoutInflater
    val samples = listOf(
      "深嵌套10层(20节点)" to R.layout.c15_deep_nest,
      "浅嵌套2层(19节点)" to R.layout.c15_nest2,
      "扁平1层(11节点)" to R.layout.c15_flat,
    )
    val lines = mutableListOf("① 各 100 次（预热 10 次后），inflate / measure 分账：")
    for ((name, resId) in samples) {
      repeat(10) { inflater.inflate(resId, null).measure(wSpec, hSpec) } // 预热
      val runs = 100
      var inflateNs = 0L
      var measureNs = 0L
      var nodes = 0
      repeat(runs) {
        val t0 = System.nanoTime()
        val v = inflater.inflate(resId, null)
        val t1 = System.nanoTime()
        v.measure(wSpec, hSpec)
        val t2 = System.nanoTime()
        inflateNs += t1 - t0
        measureNs += t2 - t1
        nodes = countNodes(v)
      }
      val iUs = inflateNs / runs / 1000
      val mUs = measureNs / runs / 1000
      val line = "$name: 实测 $nodes 节点 · inflate ${iUs}μs + measure ${mUs}μs = ${iUs + mUs}μs"
      lines.add(line)
      Log.i(TAG, line)
    }
    binding.tvStatus.text = lines.joinToString("\n")
  }

  /** ② ViewStub 按需加载：加载前 stub 不在树上；inflate 后整树替换且只能一次 */
  private fun loadViewStub() {
    val before = countNodes(binding.labRoot)
    val stub: ViewStub = binding.stubHeavy
    val inflated: View = try {
      stub.inflate()
    } catch (e: IllegalStateException) {
      val msg = "② ViewStub.inflate 只能调一次——第二次直接抛 IllegalStateException（按需 + 一次性）"
      binding.tvStatus.text = msg
      Log.w(TAG, msg)
      return
    }
    val after = countNodes(binding.labRoot)
    val text = "② 加载前 $before 节点 → stub.inflate()\n" +
      "替换为 ${inflated.javaClass.simpleName}，子树 ${countNodes(inflated)} 节点\n" +
      "加载后 $after 节点（Δ${after - before} = +${countNodes(inflated)} 子树 − 1 个 stub 坑位）"
    binding.tvStatus.text = text
    // 不禁用按钮：留着第二次点击走进 catch，亲眼看"只能调一次"的 IllegalStateException
    Log.i(TAG, text.replace("\n", " "))
    Log.i(TAG, text.replace("\n", " "))
  }

  /** 递归数整棵视图树的节点数（含根） */
  private fun countNodes(view: View): Int {
    if (view !is ViewGroup) return 1
    var n = 1
    for (i in 0 until view.childCount) n += countNodes(view.getChildAt(i))
    return n
  }

  private companion object {
    const val TAG = "PerfLab"
  }
}
