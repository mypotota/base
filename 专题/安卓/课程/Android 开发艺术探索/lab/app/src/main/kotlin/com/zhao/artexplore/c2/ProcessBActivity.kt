package com.zhao.artexplore.c2

import android.content.Intent
import android.os.Bundle
import com.zhao.artexplore.c1.LifecycleLogActivity
import com.zhao.artexplore.databinding.C2ProcessLabBinding

/**
 * 进程隔离实验台 B：manifest 里声明 android:process=":remote"。
 * 与 A 同属一个 APK，却运行在独立虚拟机里——它看到的静态计数、单例、锁，全都和 A 无关。
 */
class ProcessBActivity : LifecycleLogActivity() {

  override val sceneName: String = "进程B"

  private lateinit var binding: C2ProcessLabBinding

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    binding = C2ProcessLabBinding.inflate(layoutInflater)
    setContentView(binding.root)

    binding.tvTitle.text = "进程 B（:remote 私有进程）"
    binding.tvProcess.text = "本页进程：${currentProcessName()}  pid=${android.os.Process.myPid()}"
    binding.tvStatic.text = "静态计数（读的是 A 写的吗？）：${ProcessAActivity.staticCounter}"
    binding.tvNote.text = "观察点：①这里的计数和 A 页面加到几无关（静态区独立）；②日志 IPC 里 Application onCreate 又出现了一次，PID 变了。返回 A 再看，计数还在。"
    binding.btnInc.setOnClickListener { /* B 的计数无意义，不给按钮效果：实验重点是读 A 的值 */ }
    binding.btnOpenOther.setOnClickListener { startActivity(Intent(this, ProcessAActivity::class.java)) }
  }
}
