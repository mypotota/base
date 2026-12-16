package com.zhao.artexplore.c1

import android.content.Intent
import android.os.Bundle
import com.zhao.artexplore.databinding.C1LaunchModeBinding

/**
 * singleInstance 实验台。
 * 关键规则：独占一个任务栈——它所在的 task 里永远只有它自己。
 * 从它启动的 F 会被系统放到别的任务栈里（日志里 @task 编号不同即为证据）。
 */
class LaunchInstanceActivity : LifecycleLogActivity() {

  override val sceneName: String = "Instance"

  private var reuseCount = 0
  private lateinit var binding: C1LaunchModeBinding

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    binding = C1LaunchModeBinding.inflate(layoutInflater)
    setContentView(binding.root)

    binding.tvTitle.text = "LaunchInstanceActivity（singleInstance）"
    binding.tvHint.text = "实验：1) 点\"再次启动自己\"→ 复用 + onNewIntent；\n2) 打开 F，看日志里 F 的 @task 编号和 Instance 是否相同？"
    binding.btnSelf.setOnClickListener { startActivity(Intent(this, LaunchInstanceActivity::class.java)) }
    binding.btnStandard.setOnClickListener { startActivity(Intent(this, LaunchStandardActivity::class.java)) }
    binding.btnBack.setOnClickListener { finish() }
  }

  override fun onNewIntent(intent: Intent?) {
    super.onNewIntent(intent)
    reuseCount++
    setIntent(intent)
    binding.tvReuse.text = "复用计数：$reuseCount"
  }
}
