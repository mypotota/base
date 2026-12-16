package com.zhao.artexplore.c1

import android.content.Intent
import android.os.Bundle
import com.zhao.artexplore.c1.LaunchTopActivity
import com.zhao.artexplore.c1.LaunchTaskActivity
import com.zhao.artexplore.databinding.C1LaunchFBinding

/**
 * standard 压栈/出栈实验用的 F。
 * 它身上挂了一个 artexplore:// 的隐式启动 filter，用于验证 intent-filter 匹配规则：
 * adb shell am start -a android.intent.action.VIEW -d "artexplore://lesson2"
 */
class LaunchStandardActivity : LifecycleLogActivity() {

  override val sceneName: String = "F"

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    val binding = C1LaunchFBinding.inflate(layoutInflater)
    setContentView(binding.root)

    binding.tvIntentData.text = "intent.data = ${intent?.dataString ?: "null"}"
    binding.btnGoTop.setOnClickListener { startActivity(Intent(this, LaunchTopActivity::class.java)) }
    binding.btnGoTask.setOnClickListener { startActivity(Intent(this, LaunchTaskActivity::class.java)) }
    binding.btnBack.setOnClickListener { finish() }
  }
}
