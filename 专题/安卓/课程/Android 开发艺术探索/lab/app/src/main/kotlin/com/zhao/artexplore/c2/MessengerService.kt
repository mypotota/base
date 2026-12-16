package com.zhao.artexplore.c2

import android.app.Service
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.Message
import android.os.Messenger
import android.os.Process
import android.util.Log

/**
 * E17：Messenger 服务端，跑在 :remote 进程。
 *
 * Messenger 的本质：把一个 Handler 包成 Binder（messenger.binder 返回的是 AIDL 生成的
 * IMessenger.Stub）。所有消息都进 :remote 进程这一个 Handler 的消息队列串行消费——
 * 这正是 Messenger 天然线程安全、但吞吐量有限的原因。
 */
class MessengerService : Service() {

  companion object {
    const val MSG_FROM_CLIENT = 1
    const val MSG_FROM_SERVICE = 2
    private const val TAG = "Messenger"
  }

  private val handler = object : Handler(Looper.getMainLooper()) {
    override fun handleMessage(msg: Message) {
      when (msg.what) {
        MSG_FROM_CLIENT -> {
          Log.d(TAG, "收到客户端消息：\"${msg.data.getString("content")}\"，服务端进程 pid=${Process.myPid()}")
          val reply = Message.obtain(null, MSG_FROM_SERVICE)
          reply.data = Bundle().apply { putString("content", "到货了：《Android开发艺术探索》") }
          msg.replyTo?.send(reply) // 通过客户端留下的"信箱"回信，实现双向通信
        }
        else -> super.handleMessage(msg)
      }
    }
  }

  private val messenger = Messenger(handler)

  override fun onBind(intent: Intent?): IBinder = messenger.binder
}
