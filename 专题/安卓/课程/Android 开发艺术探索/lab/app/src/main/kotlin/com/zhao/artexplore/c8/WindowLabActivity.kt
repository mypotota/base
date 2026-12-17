package com.zhao.artexplore.c8

import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.util.Log
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.TextView
import com.zhao.artexplore.c1.LifecycleLogActivity
import com.zhao.artexplore.databinding.C8WindowLabBinding

/**
 * 第 8 章 · Window 与 WindowManager 实验台（随小节逐步扩充）。
 *
 * E41：addView 挂载「没有爹」的悬浮球
 *   - 挂载后状态栏打印 parent 的真实类名（预期看到一个不是 View 的「伪父容器」）
 *   - 拖动跟手：ACTION_MOVE 里由你完成 delta 模式 + updateViewLayout（TODO 留白）
 *   - ②③正反例：正常 removeView vs 重复 removeView 的真实异常原文
 */
class WindowLabActivity : LifecycleLogActivity() {

  override val sceneName: String = "Window实验"

  private lateinit var binding: C8WindowLabBinding

  private var ball: TextView? = null          // 悬浮球本体（移除后保留引用，方便观察「重复移除」坑）
  private var ballParams: WindowManager.LayoutParams? = null
  private var mounted = false

  // 拖动 delta 模式的基准记录（回想 E20 跟随手指：down 时先拍快照，move 时算差值）
  private var downRawX = 0f
  private var downRawY = 0f
  private var downParamX = 0
  private var downParamY = 0
  private var updateCount = 0

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    binding = C8WindowLabBinding.inflate(layoutInflater)
    setContentView(binding.root)

    binding.btnMountBall.setOnClickListener { mountBall() }
    binding.btnRemoveBall.setOnClickListener { removeBall("正常移除") }
    binding.btnRemoveTwice.setOnClickListener { removeBall("重复移除(坑)") }
    updateStatus("未挂载。先赌三件事再点①：\n· 球的位置（x/y）最终谁说了算？\n· parent 会打印出谁？\n· ③重复移除会抛什么异常？")
  }

  private fun mountBall() {
    if (mounted) {
      updateStatus("已挂载过，先点②移除再实验")
      return
    }
    val newBall = TextView(this).apply {
      text = "拖我"
      gravity = Gravity.CENTER
      setTextColor(0xFFFFFFFF.toInt())
      textSize = 16f
      background = GradientDrawable().apply {
        shape = GradientDrawable.OVAL
        setColor(0xFF4A6FA5.toInt())
        setStroke(dp(3), 0xFFE8B04B.toInt())
      }
    }

    // Activity 端的 WindowManager 只是代理壳子；真正干活的链路：
    // WindowManagerImpl → WindowManagerGlobal → ViewRootImpl → IWindowSession(Binder) → WMS
    val wm = window.windowManager
    val params = WindowManager.LayoutParams(
      dp(96),
      dp(96),
      WindowManager.LayoutParams.TYPE_APPLICATION,          // 应用子层级：凭 token 挂在 Activity 名下
      WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,        // 不抢焦点：按键仍由 Activity 处理，触摸照常收
      PixelFormat.TRANSLUCENT,
    ).apply {
      gravity = Gravity.TOP or Gravity.START                // x/y 从屏幕左上角起算
      x = dp(100)
      y = dp(240)
      token = window.attributes.token                       // ★ 身份凭证：Activity 的 app token（两端契约）
      title = "E41悬浮球"
    }

    newBall.setOnTouchListener { _, event -> handleBallTouch(event) }

    wm.addView(newBall, params)   // ★ addView 三部曲现场：建 ViewRootImpl → 存三表 → 跨进程 addToDisplay
    ball = newBall
    ballParams = params
    mounted = true
    updateCount = 0

    // 伪父容器实证：Window 持有 View 的方式不是普通 ViewGroup 父子关系
    val parentDesc = newBall.parent?.javaClass?.name ?: "null"
    val isDecorChild = newBall.parent === window.decorView
    updateStatus(
      "已挂载 ✅\n" +
      "parent = $parentDesc\n" +
      "是 DecorView 的子 View 吗？$isDecorChild\n" +
      "params: x=${params.x} y=${params.y} type=${params.type}"
    )
    Log.d(
      TAG,
      "addView 完成 parent=$parentDesc isDecorChild=$isDecorChild " +
      "x=${params.x} y=${params.y} attached=${newBall.isAttachedToWindow}"
    )
  }

  private fun handleBallTouch(event: MotionEvent): Boolean {
    when (event.actionMasked) {
      MotionEvent.ACTION_DOWN -> {
        downRawX = event.rawX
        downRawY = event.rawY
        downParamX = ballParams!!.x
        downParamY = ballParams!!.y
        updateStatus("按下 raw=(${downRawX.toInt()}, ${downRawY.toInt()}) params=($downParamX, $downParamY)")
      }

      MotionEvent.ACTION_MOVE -> {
        ball?.let {
          val rawX = event.rawX
          val rawY = event.rawY
          val deltaX = rawX - downRawX
          val deltaY = rawY - downRawY
          ballParams?.x = deltaX.toInt()
          ballParams?.y = deltaY.toInt()
          (window.windowManager as WindowManager).updateViewLayout(it,ballParams)
          updateStatus("移动 raw=(${event.rawX.toInt()}, ${event.rawY.toInt()}) params=($downParamX, $downParamY) delta=($deltaX, $deltaY)")
          downRawX = rawX
          downRawY = rawY
        }
        // ════════════════════════ TODO() 位置留白 ════════════════════════
        // 【输入/上下文】
        //   · event.rawX/rawY：手指在【整个屏幕坐标系】里的实时位置（不是相对球的，也不是相对本页布局的）
        //   · downRawX/downRawY：按下瞬间的屏幕坐标快照（已帮你记好）
        //   · downParamX/downParamY：按下瞬间窗口的 x/y 快照（窗口在屏幕里的位置，WMS 裁决用）
        //   · 记住层级差：手指坐标是「屏幕系」，窗口 x/y 也是「屏幕系」，但点击事件的 x/y 才是「窗口内系」
        //
        // 【思考方向 / 关键 API】
        //   ① delta 模式（E20 老朋友）：位移差 = 当前 raw - down 时的 raw
        //   ② 新位置 = down 时的 params + 位移差 → 写回 ballParams!!.x / .y
        //   ③ 关键一步：只改 x/y 是「内存自嗨」，必须调用
        //      (window.windowManager as WindowManager).updateViewLayout(ball!!, ballParams!!)
        //      把新参数跨进程提交给 WMS 重新裁决——这正是本课「画在你、裁在 WMS」的契约现场
        //
        // 【预期效果】
        //   · 球实时跟手；状态栏每次提交都刷新「第 N 次裁决请求：x=? y=?」
        //   · logcat -s WindowLab 里每帧打印新的 x/y；实现错误时球会跳变或纹丝不动
        //
        // TODO("实现 ACTION_MOVE 的拖动跟手：算 delta → 更新 params.x/y → updateViewLayout 提交 WMS 重裁决")
      }

      MotionEvent.ACTION_UP -> {
        updateStatus("抬起。本次拖动共发起 $updateCount 次 updateViewLayout 裁决请求")
        Log.d(TAG, "ACTION_UP totalUpdates=$updateCount params=(${ballParams?.x}, ${ballParams?.y})")
      }
    }
    return true   // 消费全部事件：窗口层的 View 没有父容器替你兜底分发
  }

  private fun removeBall(label: String) {
    val b = ball ?: run {
      updateStatus("$label：球还没挂载过，无物可移")
      return
    }
    try {
      // 球已移除但引用还在时，removeView 会炸出真实异常——别提前防御，让异常原文现身抄进笔记
      (window.windowManager as WindowManager).removeView(b)
      mounted = false
      ballParams = null
      updateStatus("$label 成功 ✅ 球已退场（引用保留，可点③试试重复移除）")
      Log.d(TAG, "$label 成功 attached=${b.isAttachedToWindow}")
    } catch (e: Exception) {
      updateStatus("$label 爆出异常（先对照你赌的类型）：\n${e.javaClass.name}\n${e.message}")
      Log.e(TAG, "$label 异常", e)
    }
  }

  private fun updateStatus(text: String) {
    binding.tvWindowStatus.text = text
    Log.i(TAG, "updateStatus: $text")
  }

  private fun dp(v: Int): Int =
    TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v.toFloat(), resources.displayMetrics).toInt()

  companion object {
    private const val TAG = "WindowLab"
  }
}
