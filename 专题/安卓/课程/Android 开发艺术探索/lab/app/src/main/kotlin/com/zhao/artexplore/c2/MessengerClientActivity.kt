package com.zhao.artexplore.c2

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.Message
import android.os.Messenger
import android.util.Log
import com.zhao.artexplore.c1.LifecycleLogActivity
import com.zhao.artexplore.databinding.C2MessengerBinding

/**
 * E17：Messenger 客户端（默认进程），onCreate 自动 bind。
 * 跨进程传数据的注意点：Message.obj 跨进程基本不可用（仅系统预支持的类型例外），
 * 业务数据一律放 msg.data(Bundle)——书 2.3.4 的明确建议。
 */
class MessengerClientActivity : LifecycleLogActivity() {

  override val sceneName: String = "MsgClient"

  companion object {
    const val MSG_FROM_CLIENT = 1
    const val MSG_FROM_SERVICE = 2
  }

  private var serviceMessenger: Messenger? = null
  private var bound = false
  private lateinit var binding: C2MessengerBinding

  /** 客户端信箱：服务端通过 msg.replyTo 拿到它，把回信投递进来。 */
  private val clientMessenger = Messenger(object : Handler(Looper.getMainLooper()) {
    override fun handleMessage(msg: Message) {
      if (msg.what == MSG_FROM_SERVICE) {
        binding.tvStatus.text = "收到 :remote 回信：${msg.data.getString("content")}"
      }
    }
  })

  private val connection = object : ServiceConnection {
    override fun onServiceConnected(name: ComponentName, service: IBinder) {
      // service 是 :remote 进程里 IMessenger.Stub 的代理对象，包一层就是客户端的"邮筒"
      serviceMessenger = Messenger(service)
      bound = true
      binding.tvStatus.text = "已连接服务端（自动 bind）"
      Log.d("Messenger", "onServiceConnected，binder 描述符=${service.interfaceDescriptor}")
    }

    override fun onServiceDisconnected(name: ComponentName) {
      serviceMessenger = null
    }
  }

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    binding = C2MessengerBinding.inflate(layoutInflater)
    setContentView(binding.root)

    bindService(Intent(this, MessengerService::class.java), connection, Context.BIND_AUTO_CREATE)

    binding.btnSend.setOnClickListener {
      val msg = Message.obtain(null, MSG_FROM_CLIENT)
      msg.data = Bundle().apply { putString("content", "请问新书到货了吗？") }
      msg.replyTo = clientMessenger // 关键：带上回信地址，才有双向通信
      serviceMessenger?.send(msg)
      binding.tvStatus.text = "已发送，等待 :remote 进程回信…"
    }
  }

  override fun onDestroy() {
    if (bound) unbindService(connection)
    super.onDestroy()
  }
}
