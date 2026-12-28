package com.zhao.artexplore.c15

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.util.AttributeSet
import android.view.View

/**
 * E65 过度绘制演示（书 15.1 绘制优化）。
 *
 * layers=4（过绘现场）：红→绿→蓝→黄 逐层整幅画上去——GPU 不问"谁被盖住"，
 *   照单全收 4 次满幅填充，屏幕上你却只能看见最上层（黄色）。
 * layers=1（整改后）：只画用户看得见的最后一层——画面一模一样，填充税 1/4。
 *
 * 开着开发者选项"调试 GPU 过度绘制"对照：现场=深红（≥4×），整改=蓝（1×）。
 */
class OverdrawDemoView @JvmOverloads constructor(
  context: Context, attrs: AttributeSet? = null
) : View(context, attrs) {

  /** 叠几层（整改时把 4 改成 1，只画可见层） */
  var layers: Int = 4
    set(value) {
      field = value
      invalidate()
    }

  private val paint = Paint().apply { style = Paint.Style.FILL }

  /** 自底向上的叠层颜色：最后画的最上层 = 黄色 */
  private val colors = intArrayOf(
    Color.parseColor("#E53935"), // 红
    Color.parseColor("#43A047"), // 绿
    Color.parseColor("#1E88E5"), // 蓝
    Color.parseColor("#FDD835"), // 黄（可见层）
  )

  override fun onDraw(canvas: Canvas) {
    // 过绘现场：每一层都老老实实画一遍（谁盖住谁是 GPU 之后的事）
    // 整改后：只画可见层——同样的像素产出，1/4 的填充工时
    for (i in 0 until layers) {
      paint.color = colors[i.coerceAtMost(colors.lastIndex)]
      canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), paint)
    }
  }
}
