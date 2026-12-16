package com.zhao.artexplore.c2

import android.os.Process
import java.io.File

/** 读取当前进程名（兼容 API 24；API 28+ 也可用 Application.getProcessName()）。 */
fun currentProcessName(): String = try {
  File("/proc/${Process.myPid()}/cmdline").readText().split('\u0000').first()
} catch (e: Exception) {
  "unknown(${Process.myPid()})"
}
