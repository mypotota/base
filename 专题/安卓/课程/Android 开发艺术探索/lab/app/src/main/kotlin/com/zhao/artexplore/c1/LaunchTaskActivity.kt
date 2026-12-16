package com.zhao.artexplore.c1

import android.content.Intent
import android.os.Bundle
import com.zhao.artexplore.databinding.C1LaunchModeBinding

/**
 * singleTask 实验台。
 * 关键规则：任务栈内全局唯一。只要栈里已有实例，再启动必然复用（onNewIntent），
 * 并且压在它上面的 Activity 全部出栈销毁——不管它当时在不在栈顶。
 */
class LaunchTaskActivity : LifecycleLogActivity() {

  override val sceneName: String = "Task"

  private var reuseCount = 0
  private lateinit var binding: C1LaunchModeBinding

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    binding = C1LaunchModeBinding.inflate(layoutInflater)
    setContentView(binding.root)

    binding.tvTitle.text = "LaunchTaskActivity（singleTask）"
    binding.tvHint.text = "实验：1) 点\"再次启动自己\"→ 复用 + onNewIntent；\n2) 打开 F 压在上面，再从 F 点\"再次启动 Task\"→ F 被销毁，Task 复用。"
    binding.btnSelf.setOnClickListener { startActivity(Intent(this, LaunchTaskActivity::class.java)) }
    binding.btnStandard.setOnClickListener { startActivity(Intent(this, LaunchStandardActivity::class.java)) }
    binding.btnBack.setOnClickListener { finish() }
  }

  /** singleTask 复用时的入口：不重建实例，改走这里。写法参考 LaunchTopActivity。 */
  override fun onNewIntent(intent: Intent?) {
    super.onNewIntent(intent)
    // TODO(human): 参考上方 LaunchTopActivity 的写法补全：
    //  reuseCount +1、setIntent(intent)、刷新 binding.tvReuse——共 3 行。
    //  想清楚：为什么少了 setIntent 这行就是 bug？
  }
}
