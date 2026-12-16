package com.zhao.artexplore.c1

import android.content.Intent
import android.os.Bundle
import com.zhao.artexplore.databinding.C1LaunchMenuBinding

/** 第 2 课实验入口：三种非 standard 启动模式的实验台。 */
class LaunchModeMenuActivity : LifecycleLogActivity() {

  override val sceneName: String = "Menu"

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    val binding = C1LaunchMenuBinding.inflate(layoutInflater)
    setContentView(binding.root)

    binding.btnTop.setOnClickListener { startActivity(Intent(this, LaunchTopActivity::class.java)) }
    binding.btnTask.setOnClickListener { startActivity(Intent(this, LaunchTaskActivity::class.java)) }
    binding.btnInstance.setOnClickListener { startActivity(Intent(this, LaunchInstanceActivity::class.java)) }
  }
}
