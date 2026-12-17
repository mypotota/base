package com.zhao.artexplore.c1

import android.os.Bundle
import android.util.Log
import com.zhao.artexplore.databinding.C1ActivityBBinding

/**
 * 实验用 B（standard）：不透明、完全遮挡 A。
 * 点"返回"用代码 finish()，效果与按系统返回键一致，方便在模拟器里一键复现。
 */
class ActivityB : LifecycleLogActivity() {

  override val sceneName: String = "B"

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    val binding = C1ActivityBBinding.inflate(layoutInflater)
    setContentView(binding.root)

    binding.btnBack.setOnClickListener { finish() }

    // E45：打印收到的 Intent 指纹——对比 A 发出的原件，看谁动了它
    Log.d(
      "IntentLab",
      "B 收到: action=${intent.action} component=${intent.component} " +
        "token=${intent.getStringExtra("token")}"
    )
  }
}
