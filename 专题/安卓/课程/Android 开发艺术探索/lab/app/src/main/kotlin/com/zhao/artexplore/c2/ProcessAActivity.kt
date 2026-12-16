package com.zhao.artexplore.c2

import android.content.Intent
import android.os.Bundle
import com.zhao.artexplore.c1.LifecycleLogActivity
import com.zhao.artexplore.databinding.C2ProcessLabBinding

/**
 * 进程隔离实验台 A：跑在默认进程（manifest 未指定 process）。
 * 静态计数放在 companion object——单例语义的"全局变量"，跨进程注定失效。
 */
class ProcessAActivity : LifecycleLogActivity() {

  override val sceneName: String = "进程A"

  companion object {
    var staticCounter = 0
  }

  private lateinit var binding: C2ProcessLabBinding

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    binding = C2ProcessLabBinding.inflate(layoutInflater)
    setContentView(binding.root)

    binding.tvTitle.text = "进程 A（默认进程）"
    binding.tvProcess.text = "本页进程：${currentProcessName()}  pid=${android.os.Process.myPid()}"
    binding.tvStatic.text = "静态计数：$staticCounter"
    binding.tvNote.text = "实验：把计数加到 3，然后\"跳转到另一个进程\"——观察 B 页面的计数是多少？日志里 Application onCreate 出现了几次？"
    binding.btnInc.setOnClickListener {
      staticCounter++
      binding.tvStatic.text = "静态计数：$staticCounter"
    }
    binding.btnOpenOther.setOnClickListener { startActivity(Intent(this, ProcessBActivity::class.java)) }
  }

  override fun onNewIntent(intent: Intent?) {
    super.onNewIntent(intent)
    setIntent(intent)
  }
}
