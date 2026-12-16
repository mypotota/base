package com.zhao.artexplore.c3

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.util.AttributeSet
import android.util.Log
import android.view.MotionEvent
import android.view.VelocityTracker
import android.view.View

/**
 * E20/E21 实验台：自绘 + 自摸的 View——课程第一个自定义 View。
 * 手指触摸时把两套坐标实时画在自己身上，拖动全程验证"rawX 与 left+getX 的差值恒定"。
 */
class CoordinateView(context: Context, attrs: AttributeSet?) : View(context, attrs) {

  companion object {
    private const val TAG = "Coordinate"
  }

  private val density = resources.displayMetrics.density
  private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    color = Color.rgb(35, 35, 35)
    textSize = 13f * density
  }
  private val touchPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    color = Color.rgb(210, 60, 60)
    style = Paint.Style.FILL
  }

  private var info = "按住我拖动，实时观察两套坐标"
  private var touchX = -1f
  private var touchY = -1f
  private var lastX = 0f
  private var lastY = 0f
  private var velocityTracker: VelocityTracker? = null

  override fun onTouchEvent(event: MotionEvent): Boolean {
    val tracker = velocityTracker ?: VelocityTracker.obtain().also { velocityTracker = it }
    tracker.addMovement(event)

    when (event.actionMasked) {
      MotionEvent.ACTION_DOWN -> {
        lastX = event.x
        lastY = event.y
        Log.d(TAG, "DOWN getX=${event.x.toInt()} rawX=${event.rawX.toInt()} left=$left top=$top")
      }
      MotionEvent.ACTION_MOVE -> {
        // TODO(human): 让 View 跟随手指——
        //  ① dx = event.x - lastX，dy = event.y - lastY（本次位移量，用 delta 别用绝对值）；
        //  ② 选一种方式移动自己：offsetLeftAndRight(dx) + offsetTopAndBottom(dy)（最直觉），
        //     或 translationX += dx / translationY += dy，或 layout() 平移；
        //  ③ lastX = event.x; lastY = event.y。
        //  3~5 行。写完拖动时，看画布上 left/x/translationX 三者怎么联动。
//        var dx = event.x - lastX
//        var dy = event.y - lastY
//        offsetLeftAndRight(dx.toInt())
//        offsetTopAndBottom(dy.toInt())
//        lastX = event.x
//        lastY = event.y

      }
      MotionEvent.ACTION_UP -> {
        tracker.computeCurrentVelocity(1000) // 单位：1000ms 内的像素数（px/s）
        Log.d(TAG, "UP xVelocity=${tracker.xVelocity.toInt()}px/s yVelocity=${tracker.yVelocity.toInt()}px/s")
        info = infoLines(event) + "\n松手速度：x=${tracker.xVelocity.toInt()}px/s y=${tracker.yVelocity.toInt()}px/s\nTouchSlop 判定：快速甩动速度远大于慢拖"
        velocityTracker?.recycle()
        velocityTracker = null
      }
    }

    if (event.actionMasked != MotionEvent.ACTION_UP) {
      touchX = event.x
      touchY = event.y
      info = infoLines(event)
    }
    invalidate()
    return true
  }

  private fun infoLines(event: MotionEvent): String = buildString {
    appendLine("action=${actionName(event.actionMasked)}")
    appendLine("事件系: getX=${event.x.toInt()} getY=${event.y.toInt()} | rawX=${event.rawX.toInt()} rawY=${event.rawY.toInt()}")
    appendLine("位置系: left=$left top=$top")
    appendLine("属性系: x=${x.toInt()} y=${y.toInt()} translationX=${translationX.toInt()} translationY=${translationY.toInt()}")
    appendLine("内容系: scrollX=$scrollX scrollY=$scrollY")
    appendLine("rawX-(left+getX)=${(event.rawX - left - event.x).toInt()}（拖动全程应恒定=父容器屏幕偏移）")
  }

  private fun actionName(action: Int): String = when (action) {
    MotionEvent.ACTION_DOWN -> "DOWN"
    MotionEvent.ACTION_MOVE -> "MOVE"
    MotionEvent.ACTION_UP -> "UP"
    MotionEvent.ACTION_CANCEL -> "CANCEL"
    else -> "OTHER"
  }

  override fun onDraw(canvas: Canvas) {
    super.onDraw(canvas)
    canvas.drawColor(Color.rgb(250, 246, 240))
    var lineY = textPaint.textSize * 1.8f
    for (line in info.lines()) {
      canvas.drawText(line, 14f * density, lineY, textPaint)
      lineY += textPaint.textSize * 1.75f
    }
    if (touchX >= 0) {
      canvas.drawCircle(touchX, touchY, 9f * density, touchPaint)
    }
  }
}
