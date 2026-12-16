package com.zhao.artexplore.c4

import android.os.Bundle
import android.view.View
import com.zhao.artexplore.c1.LifecycleLogActivity
import com.zhao.artexplore.databinding.C4MeasureLabBinding

/**
 * E27~E29：MeasureSpec 观察台。
 * 三个同款 ProbeView 只差布局参数（match_parent / wrap_content / 100dp），
 * onMeasure 收到的 SpecMode/SpecSize 差异就是书 4.1.4 组合表的实机版。
 */
class MeasureLabActivity : LifecycleLogActivity() {

  override val sceneName: String = "测量台"

  private lateinit var binding: C4MeasureLabBinding

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    binding = C4MeasureLabBinding.inflate(layoutInflater)
    setContentView(binding.root)

    binding.probeMatch.probeName = "match_parent"
    binding.probeWrap.probeName = "wrap_content"
    binding.probeFixed.probeName = "100dp"

    binding.btnRemeasure.setOnClickListener {
      // 显隐切换触发重布局 → 三个 Probe 重新走 measure→layout→draw
      binding.tvHeader.visibility =
        if (binding.tvHeader.visibility == View.VISIBLE) View.GONE else View.VISIBLE
    }
  }
}
