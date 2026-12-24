package com.zhao.artexplore.c9

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Bundle
import android.os.Looper
import android.util.Log
import com.zhao.artexplore.c1.LifecycleLogActivity
import com.zhao.artexplore.databinding.C9BroadcastLabBinding

/**
 * 第 9 章 · 广播实验台。
 *
 * E47：动态注册专线三件套
 *   ① registerReceiver：铺设专线——LoadedApk 此刻自动创建 InnerReceiver（Binder 存根）递给 AMS
 *   ② sendBroadcast：事件逆行——AMS 匹配登记表 → 顺着存根 Binder 回调 → post 主线程
 *   ③ unregisterReceiver：拆专线——再点②还有回音吗？（两端契约的解除）
 */
class BroadcastLabActivity : LifecycleLogActivity() {

  override val sceneName: String = "广播实验"

  private lateinit var binding: C9BroadcastLabBinding
  private var registered = false

  private val receiver = object : BroadcastReceiver() {
    override fun onReceive(context: Context?, intent: Intent?) {
      // ① 取指纹：发送方塞进 Intent 的 action 与 token
      val action = intent?.action
      val token = intent?.getStringExtra("token")
      // ② 线程证据：onReceive 到底在哪个线程被回调（格式照抄 E46 LoggedService.ping()）
      val thread = Thread.currentThread().name
      val onMain = Looper.myLooper() == Looper.getMainLooper()
      // ③ 彩蛋：context 不是你的 Activity——打印真身看看
      val ctx = context?.javaClass?.name
      Log.d(TAG, "[onReceive] action=$action token=$token thread=$thread 主线程=$onMain context=$ctx")
      updateStatus(
        "[onReceive] action=${action?.substringAfterLast("action.")} token=$token\n" +
          "thread=$thread 主线程=$onMain\n" +
          "context=$ctx"
      )
    }
  }

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    binding = C9BroadcastLabBinding.inflate(layoutInflater)
    setContentView(binding.root)

    binding.btnRegisterReceiver.setOnClickListener {
      if (registered) {
        updateStatus("已注册过（专线已在 AMS 登记簿上）")
        return@setOnClickListener
      }
      // 门禁⑤（Android 13 / targetSdk 33+ 强制）：动态接收器必须声明 EXPORTED 与否，
      // 否则 AMS 端裁决 SecurityException（异常经 Binder 回包搬回本进程抛出）。
      // RECEIVER_NOT_EXPORTED = 只有本 App + 系统广播能按这只铃——内部实验正确选型。
      registerReceiver(receiver, IntentFilter(ACTION_PING), Context.RECEIVER_NOT_EXPORTED)
      registered = true
      updateStatus("已注册：InnerReceiver 存根已递给 AMS（专线铺设完毕）")
    }

    binding.btnSendBroadcast.setOnClickListener {
      // 坑对照：只有 action 的隐式广播。Android 14+ 上对 NOT_EXPORTED 动态接收器是"死信"——
      // AMS 匹配得到却静默跳过投递，无异常、无日志（实机 Android 17 首跑实测）。
      sendBroadcast(Intent(ACTION_PING).putExtra("token", "E47"))
      updateStatus("已发【隐式】广播（logcat：onReceive 来了吗？）")
    }

    binding.btnSendExplicit.setOnClickListener {
      // 正解：setPackage 把广播限定到本 App——NOT_EXPORTED 接收器要求的"看得见发件人"。
      sendBroadcast(Intent(ACTION_PING).setPackage(packageName).putExtra("token", "E47"))
      updateStatus("已发【显式包名】广播（logcat：onReceive 来了吗？）")
    }

    binding.btnUnregisterReceiver.setOnClickListener {
      if (!registered) {
        updateStatus("还没注册，不用注销")
        return@setOnClickListener
      }
      unregisterReceiver(receiver)
      registered = false
      updateStatus("已注销（专线已拆）——再点②试试，还有回音吗？")
    }

    updateStatus("先赌再点：\n· ②发出后 onReceive 在哪个线程？\n· ③注销后再②，还有回音吗？\n· onReceive 的 context 参数是谁？")
  }

  override fun onDestroy() {
    // 生命周期资源释放：Activity 死了专线必须拆，否则 AMS 还握着存根 → 泄漏 + 崩溃风险
    if (registered) {
      unregisterReceiver(receiver)
      Log.d(TAG, "onDestroy: 顺手注销残留接收器")
    }
    super.onDestroy()
  }

  private fun updateStatus(text: String) {
    binding.tvBroadcastStatus.text = text
    Log.d(TAG, "状态栏: $text")
  }

  companion object {
    const val ACTION_PING = "com.zhao.artexplore.action.BROADCAST_PING"
    const val TAG = "BroadcastLab"
  }
}
