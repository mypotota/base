package com.zhao.artexplore.c8

import android.app.Dialog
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
    binding.btnChallengeStatusBar.setOnClickListener { challengeStatusBarMount() }
    setupE43DialogToken()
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
        val ballView = ball ?: return true
        val params = ballParams ?: return true
        // delta 模式（绝对快照式）：位移差 = 当前 raw − 按下时的 raw
        // 快照 downRawX/Y 整次拖动【不重置】——它是这次手势的全局参照物
        val deltaX = (event.rawX - downRawX).toInt()
        val deltaY = (event.rawY - downRawY).toInt()
        // 新位置 = 按下时的窗口位置快照 + 位移差（缺了 downParamX/Y 就是"把位移当位置"）
        params.x = downParamX + deltaX
        params.y = downParamY + deltaY
        // 跨进程提交：把新 x/y 交给 WMS 重新裁决（只改内存不提交 = 自嗨，球不会动）
        (window.windowManager as WindowManager).updateViewLayout(ballView, params)
        updateCount++
        updateStatus("第 $updateCount 次裁决请求：params=(${params.x}, ${params.y})  delta=($deltaX, $deltaY)")
        Log.d(TAG, "MOVE count=$updateCount x=${params.x} y=${params.y}")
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

  /**
   * E42：把同一个球换成 TYPE_STATUS_BAR(2000) 再挂载——token 照旧、身份升级，
   * 观察 WMS 是放行还是拒绝、以什么方式拒绝。别提前 try 具体异常类型，让原文现身。
   */
  private fun challengeStatusBarMount() {
    val challengeBall = TextView(this).apply {
      text = "2000?"
      gravity = Gravity.CENTER
      setTextColor(0xFFFFFFFF.toInt())
      textSize = 16f
      background = GradientDrawable().apply {
        shape = GradientDrawable.OVAL
        setColor(0xFFC0504D.toInt())          // 红球：挑战者
        setStroke(dp(3), 0xFFE8B04B.toInt())
      }
    }
    val params = WindowManager.LayoutParams(
      dp(96),
      dp(96),
      WindowManager.LayoutParams.TYPE_STATUS_BAR,   // ★ 挑战点：从 2 升级到 2000
      WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
      PixelFormat.TRANSLUCENT,
    ).apply {
      gravity = Gravity.TOP or Gravity.START
      x = dp(260)
      y = dp(400)
      token = window.attributes.token               // token 不变——赌的是"权限"而非"身份"
      title = "E42挑战球"
    }
    try {
      (window.windowManager as WindowManager).addView(challengeBall, params)
      // 能走到这里说明 WMS 竟然放行了——立刻撤下并如实记录，这在三方应用上不该发生
      (window.windowManager as WindowManager).removeView(challengeBall)
      updateStatus("挑战结果：TYPE_STATUS_BAR 竟然挂载成功？！（反常，需查证）")
      Log.w(TAG, "TYPE_STATUS_BAR 挂载成功？！")
    } catch (e: Exception) {
      updateStatus("挑战被拒 ✅\n异常类型：${e.javaClass.name}\n原文：${e.message}")
      Log.e(TAG, "TYPE_STATUS_BAR 挑战被拒", e)
    }
  }

  /**
   * E43：Dialog 的 token 从哪来？
   * ⑤ 对照组：Dialog(Activity) —— token 应该被塞进去，正常弹出；
   * ⑥ 挑战组：Dialog(applicationContext) —— 经典结论是 BadTokenException，
   *    但一切以实机为准：插桩打印 token、try/catch 捕获 show() 的真实结局。
   */
  private fun setupE43DialogToken() {
    binding.btnDialogActivity.setOnClickListener {
      val d = Dialog(this)
      updateStatus("⑤ 构造完成：window.token=${d.window?.attributes?.token}\n正在 show()…")
      d.show()
      updateStatus("⑤ Dialog(Activity) 弹出成功 ✅\nwindow.token=${d.window?.attributes?.token}\n（按返回键关闭）")
      Log.d(TAG, "E43⑤ show成功 token=${d.window?.attributes?.token}")
    }
    binding.btnDialogAppContext.setOnClickListener {
      val d = Dialog(applicationContext)
      updateStatus("⑥ 构造完成：window.token=${d.window?.attributes?.token}\n正在 show()…")
      try {
        d.show()
        updateStatus("⑥ show() 竟然返回了（没崩！）\ntoken=${d.window?.attributes?.token}\n反常！需 dumpsys 查证窗口是否真的存在")
        Log.w(TAG, "E43⑥ appContext show成功 token=${d.window?.attributes?.token}")
      } catch (t: Throwable) {
        updateStatus("⑥ show() 抛异常（先对照你的赌局）：\n${t.javaClass.name}\n${t.message}")
        Log.e(TAG, "E43⑥ appContext show失败", t)
      }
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
