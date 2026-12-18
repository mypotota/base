package com.zhao.artexplore.c9

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.os.Bundle
import android.os.IBinder
import android.util.Log
import com.zhao.artexplore.c1.LifecycleLogActivity
import com.zhao.artexplore.databinding.C9ServiceLabBinding

/**
 * 第 9 章 · Service 实验台（随小节逐步扩充）。
 *
 * E46：Service 双链路四件套
 *   ① startService：预期 onCreate → onStartCommand 各一次（先赌再点）
 *   ② 再点一次 startService：预期只有 onStartCommand？（Service 是单例吗？）
 *   ③ bindService：onCreate(若未起) → onBind → onServiceConnected（TODO 留白：调 ping 验证主线程）
 *   ④ stopService + unbindService：观察 onDestroy 的时机（两条链全断才销毁？）
 */
class ServiceLabActivity : LifecycleLogActivity() {

  override val sceneName: String = "Service实验"

  private lateinit var binding: C9ServiceLabBinding
  private var bound = false

  private val connection = object : ServiceConnection {
    override fun onServiceConnected(name: ComponentName?, binder: IBinder?) {
      // ════════════════════════ TODO() 位置留白 ════════════════════════
      // 【输入/上下文】
      //   · binder：服务端 onBind() 返回的那个 IBinder——两端契约的 app 侧实体
      //   · 本实验是同进程 bind：拿到的就是 LoggedService.LocalBinder 本体（不是代理）
      //   · 名字参数 name 的 component 就是 .c9.LoggedService
      //
      // 【思考方向 / 关键 API】
      //   ① binder 实际类型是 LoggedService.LocalBinder → 强转
      //   ② .getService() 拿到服务实例 → 调 svc.ping("来自 Activity")
      //   ③ 把回执写进状态栏（updateStatus）——重点观察回执里的"主线程=true?"
      //
      // 【预期效果】
      //   · 点③后状态栏显示 Service 在主线程收到 ping；logcat -s ServiceLifeCycle 多一行 ping
      //
      // TODO("实现 onServiceConnected：强转 LocalBinder → getService → ping → updateStatus 回显")
      val localBinder = binder as LoggedService.LocalBinder
      val ping = localBinder.getService().ping("MainActivity")
      updateStatus(ping)
    }

    override fun onServiceDisconnected(name: ComponentName?) {
      updateStatus("服务端进程被杀（onServiceDisconnected）——同进程实验一般看不到")
      Log.w("ServiceLifeCycle", "onServiceDisconnected")
    }
  }

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    binding = C9ServiceLabBinding.inflate(layoutInflater)
    setContentView(binding.root)

    binding.btnStartService.setOnClickListener {
      val intent = Intent(this, LoggedService::class.java)
      startService(intent)
      updateStatus("已发 startService（第 N 次？看 logcat：onCreate 会不会再走？）")
    }
    binding.btnStopService.setOnClickListener {
      stopService(Intent(this, LoggedService::class.java))
      updateStatus("已发 stopService（注意 logcat：onDestroy 立刻执行吗？bind 链还在吗？）")
    }
    binding.btnBindService.setOnClickListener {
      if (bound) {
        updateStatus("已 bind 过，先 ④ unbind")
        return@setOnClickListener
      }
      bound = bindService(
        Intent(this, LoggedService::class.java),
        connection,
        Context.BIND_AUTO_CREATE,
      )
      updateStatus("bindService 返回 $bound（观察 onCreate/onBind 与 onServiceConnected 的顺序）")
    }
    binding.btnUnbindService.setOnClickListener {
      if (!bound) {
        updateStatus("还没有 bind")
        return@setOnClickListener
      }
      unbindService(connection)
      bound = false
      updateStatus("已 unbind（观察：onUnbind → onDestroy？还是先不销毁？）")
    }

    updateStatus("先赌四件事再动手：\n· 连点两次①，onCreate 走几次？\n· ③ 的链路顺序是 onCreate→onBind→onServiceConnected 吗？\n· Service 的 ping 回执在哪个线程？\n· start+bind 都有时，stop ②后 onDestroy 立刻来吗？")
  }

  private fun updateStatus(text: String) {
    binding.tvServiceStatus.text = text
    Log.d("ServiceLifeCycle", "状态栏: $text")
  }
}
