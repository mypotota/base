package com.zhao.artexplore.c2

import android.app.Service
import android.content.Intent
import android.os.IBinder
import android.os.Process
import android.util.Log

/**
 * E19：全应用唯一的跨进程 Service——BinderPool 连接池的宿主，跑在 :remote。
 * 以后再加业务 IPC 只需：定义 aidl → 实现一个 Stub → 在 PoolBinder 的 when 里登记一个编号。
 * 不再为每个业务开一个 Service、bind 一次。
 */
class BinderPoolService : Service() {

  override fun onBind(intent: Intent?): IBinder = PoolBinder()

  /** 连接池本体：只按编号分发业务 Binder，自己不承载任何业务逻辑。 */
  private class PoolBinder : IBinderPool.Stub() {
    override fun queryBinder(binderCode: Int): IBinder? = when (binderCode) {
      BinderPool.BINDER_COMPUTE -> ComputeImpl()
      BinderPool.BINDER_SECURITY -> SecurityCenterImpl()
      else -> null
    }
  }
}

/** 业务 Binder 一：加法计算（书里的 ICompute 示例）。 */
class ComputeImpl : ICompute.Stub() {
  override fun add(a: Int, b: Int): Int {
    Log.d("BinderPool", "add($a, $b) 运行在 :remote @pid=${Process.myPid()}，线程=${Thread.currentThread().name}")
    return a + b
  }
}

/** 业务 Binder 二：文本加解密（书里的 ISecurityCenter 示例）。 */
class SecurityCenterImpl : ISecurityCenter.Stub() {
  // TODO(human): 凯撒位移加解密——encrypt 把每个字符的码值 +1（content?.map { it + 1 }?.joinToString("")），
  //  decrypt 必须是它的逆运算。合计 2 行改动；想清楚为什么两端必须互为逆。
  override fun encrypt(content: String?): String? {
    return content // 占位：未实现
  }

  override fun decrypt(content: String?): String? {
    return content // 占位：未实现
  }
}
