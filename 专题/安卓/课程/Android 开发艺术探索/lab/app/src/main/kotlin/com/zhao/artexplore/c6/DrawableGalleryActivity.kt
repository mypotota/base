package com.zhao.artexplore.c6

import android.os.Bundle
import android.util.Log
import android.widget.SeekBar
import com.zhao.artexplore.c1.LifecycleLogActivity
import com.zhao.artexplore.databinding.C6GalleryBinding

/**
 * E33~E35：Drawable 画廊。
 * XML 家族（shape/layer/selector/clip）+ 代码自定义（PieDrawable），
 * 两条 SeekBar 分别驱动 level 家族的 clip 揭示与自定义扇形张角。
 */
class DrawableGalleryActivity : LifecycleLogActivity() {

  override val sceneName: String = "画廊"

  private lateinit var binding: C6GalleryBinding

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    binding = C6GalleryBinding.inflate(layoutInflater)
    setContentView(binding.root)

    binding.viewPie.background = PieDrawable(0xFF2B3A55.toInt(), 0xFFE8B04B.toInt())
    binding.ivClip.drawable?.level = binding.sbClip.progress * 100
    binding.viewPie.background?.level = 7000

    binding.sbClip.setOnSeekBarChangeListener(simpleLevel("clip") { level ->
      binding.ivClip.drawable?.level = level
    })
    binding.sbPie.setOnSeekBarChangeListener(simpleLevel("pie") { level ->
      binding.viewPie.background?.level = level
    })
  }

  /** SeekBar 的 progress(0~100) 换算成 Drawable level(0~10000)。探针日志用于自测接线。 */
  private inline fun simpleLevel(tag: String, crossinline onLevel: (Int) -> Unit): SeekBar.OnSeekBarChangeListener =
    object : SeekBar.OnSeekBarChangeListener {
      override fun onProgressChanged(sb: SeekBar, progress: Int, fromUser: Boolean) {
        Log.d("Gallery", "$tag onProgressChanged progress=$progress fromUser=$fromUser")
        onLevel(progress * 100)
      }
      override fun onStartTrackingTouch(sb: SeekBar) {
        Log.d("Gallery", "$tag onStartTrackingTouch")
      }
      override fun onStopTrackingTouch(sb: SeekBar) {
        Log.d("Gallery", "$tag onStopTrackingTouch")
      }
    }
}
