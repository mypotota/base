package com.zhao.artexplore.c1

import android.content.Intent
import android.os.Bundle
import com.zhao.artexplore.databinding.C1LaunchModeBinding

/**
 * singleTop 实验台。
 * 关键规则：只有当它"恰好位于栈顶"时再被启动才复用（onNewIntent）；
 * 若它上面压着 F，再启动它会照样新建实例——singleTop 最经典的坑。
 */
class LaunchTopActivity : LifecycleLogActivity() {

  override val sceneName: String = "Top"

  private var reuseCount = 0
  private lateinit var binding: C1LaunchModeBinding

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    binding = C1LaunchModeBinding.inflate(layoutInflater)
    setContentView(binding.root)

    binding.tvTitle.text = "LaunchTopActivity（singleTop）"
    binding.tvHint.text = "实验：1) 点\"再次启动自己\"→ 复用 + onNewIntent；\n2) 先打开 F，再点这里回不来，从 F 点\"再次启动 Top\"→ 新实例！"
    binding.btnSelf.setOnClickListener { startActivity(Intent(this, LaunchTopActivity::class.java)) }
    binding.btnStandard.setOnClickListener { startActivity(Intent(this, LaunchStandardActivity::class.java)) }
    binding.btnBack.setOnClickListener { finish() }
  }

  override fun onNewIntent(intent: Intent?) {
    super.onNewIntent(intent)
    reuseCount++
    setIntent(intent) // 关键：更新 Activity 内的 intent，否则 getIntent() 拿到的是第一次启动的旧意图
    binding.tvReuse.text = "复用计数：$reuseCount"
  }
}
