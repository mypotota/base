package com.zhao.artexplore.c2

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.os.IBinder
import android.util.Log
import java.util.concurrent.CountDownLatch

/**
 * E19：BinderPool 客户端单例（书 2.4 的 Kotlin 实现）。
 *
 * 全应用只 bind 一次 BinderPoolService，业务 Binder 用 queryBinder(code) 按编号取回。
 * bind 是异步的——书里用 CountDownLatch 把它"伪同步"：queryBinder 在连接就绪前挂起等待。
 * 注意这招在主线程调用会阻塞主线程，生产环境应换成回调/协程，教学演示这样最直白。
 */
class BinderPool private constructor(private val appContext: Context) {

  companion object {
    const val BINDER_NONE: Int = -1
    const val BINDER_COMPUTE: Int = 0
    const val BINDER_SECURITY: Int = 1

    @Volatile
    private var instance: BinderPool? = null

    fun getInstance(context: Context): BinderPool =
      instance ?: synchronized(this) {
        instance ?: BinderPool(context.applicationContext).also {
          instance = it
          it.connect()
        }
      }
  }

  private var binderPool: IBinderPool? = null

  /** 连接就绪前 queryBinder 会在这里等待；onServiceConnected 里 countDown 放行。 */
  private val connectedLatch = CountDownLatch(1)

  private val connection = object : ServiceConnection {
    override fun onServiceConnected(name: ComponentName, service: IBinder) {
      binderPool = IBinderPool.Stub.asInterface(service)
      service.linkToDeath(deathRecipient, 0) // 服务端进程死亡时收到讣告
      Log.d("BinderPool", "BinderPool 连接成功，desc=${service.interfaceDescriptor}")
      connectedLatch.countDown()
    }

    override fun onServiceDisconnected(name: ComponentName) {
      binderPool = null
      Log.d("BinderPool", "连接断开，重连中…")
      rebind()
    }
  }

  private val deathRecipient = IBinder.DeathRecipient {
    Log.d("BinderPool", "服务端 Binder 死亡，主动重连")
    rebind()
  }

  private fun connect() {
    appContext.bindService(Intent(appContext, BinderPoolService::class.java), connection, Context.BIND_AUTO_CREATE)
  }

  private fun rebind() {
    appContext.bindService(Intent(appContext, BinderPoolService::class.java), connection, Context.BIND_AUTO_CREATE)
  }

  fun queryBinder(binderCode: Int): IBinder? {
    if (binderPool == null) {
      try {
        connectedLatch.await()
      } catch (e: InterruptedException) {
        Log.w("BinderPool", "等待连接被中断", e)
      }
    }
    return binderPool?.queryBinder(binderCode)
  }
}
