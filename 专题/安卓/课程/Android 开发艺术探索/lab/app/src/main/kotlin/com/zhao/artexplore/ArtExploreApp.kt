package com.zhao.artexplore

import android.app.Application
import android.os.Process
import android.util.Log
import java.io.File

/**
 * 自定义 Application：第 2 章（课程 03）多进程实验的核心道具。
 *
 * 每个进程都会创建自己的 Application 实例——打开 :remote 进程的页面，
 * 这里的 onCreate 会再执行一次，Log 里出现两个不同的 PID。
 * 同时用静态计数器验证"静态成员跨进程失效"：每个进程各算各的，永远到不了 2。
 */
class ArtExploreApp : Application() {

  override fun onCreate() {
    super.onCreate()
    instantiationCount += 1
    val processName = try {
      File("/proc/${Process.myPid()}/cmdline").readText().split('\u0000').first()
    } catch (e: Exception) {
      "unknown(${Process.myPid()})"
    }
    Log.d("IPC", "Application onCreate：process=$processName, pid=${Process.myPid()}, " +
      "静态计数=第${instantiationCount}次（注：该计数是本进程私有的，跨进程永远为 1）")
  }

  companion object {
    private var instantiationCount = 0
  }
}
