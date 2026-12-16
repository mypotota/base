package com.zhao.artexplore.c3

import android.os.Bundle
import android.view.ViewConfiguration
import com.zhao.artexplore.c1.LifecycleLogActivity
import com.zhao.artexplore.databinding.C3ViewBasicsBinding

/** E20/E21：坐标体系 + TouchSlop + VelocityTracker 实验台。 */
class ViewBasicsActivity : LifecycleLogActivity() {

  override val sceneName: String = "坐标"

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    val binding = C3ViewBasicsBinding.inflate(layoutInflater)
    setContentView(binding.root)

    val slop = ViewConfiguration.get(this).scaledTouchSlop
    binding.tvHeader.text =
      "系统 TouchSlop = ${slop}px（手指移动超过它才算滑动）\n" +
      "E20：在画布上拖动，验证 rawX-(left+getX) 恒定；\n" +
      "E21：快速甩动后看松手速度（VelocityTracker，px/s）。"
  }
}
