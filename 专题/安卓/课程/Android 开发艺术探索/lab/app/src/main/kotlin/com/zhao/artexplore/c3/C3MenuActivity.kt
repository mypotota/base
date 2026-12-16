package com.zhao.artexplore.c3

import android.content.Intent
import android.os.Bundle
import com.zhao.artexplore.c1.LifecycleLogActivity
import com.zhao.artexplore.databinding.C3MenuBinding

/** 第 3 章·上（课程 04）：View 基础与滑动实验入口。 */
class C3MenuActivity : LifecycleLogActivity() {

  override val sceneName: String = "C3菜单"

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    val binding = C3MenuBinding.inflate(layoutInflater)
    setContentView(binding.root)

    binding.btnBasics.setOnClickListener { startActivity(Intent(this, ViewBasicsActivity::class.java)) }
    binding.btnSlide.setOnClickListener { startActivity(Intent(this, SlideMethodsActivity::class.java)) }
    binding.btnDispatch.setOnClickListener { startActivity(Intent(this, DispatchLabActivity::class.java)) }
  }
}
