package com.zhao.artexplore.c1

import android.os.Bundle
import com.zhao.artexplore.databinding.C1ActivityCBinding

/**
 * 实验用 C：透明主题（windowIsTranslucent + 透明背景）。
 * 它打开后 A 仍然可见（只是不可交互），用来验证"部分可见只走 onPause，不会 onStop"。
 */
class ActivityC : LifecycleLogActivity() {

  override val sceneName: String = "C"

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    val binding = C1ActivityCBinding.inflate(layoutInflater)
    setContentView(binding.root)

    binding.btnBack.setOnClickListener { finish() }
  }
}
