package com.zhao.artexplore.c1

import android.content.Intent
import android.os.Bundle
import android.util.Log
import com.zhao.artexplore.databinding.C1ActivityABinding

/**
 * 第 1 章主实验台：A（standard）。
 * 实验链：A --跳转--> B（普通）/ C（透明）；A 上有个计数器用于验证异常重建的数据恢复。
 */
class ActivityA : LifecycleLogActivity() {

  override val sceneName: String = "A"

  private var count = 0
  private lateinit var binding: C1ActivityABinding

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    binding = C1ActivityABinding.inflate(layoutInflater)
    setContentView(binding.root)

    binding.btnCount.setOnClickListener {
      count++
      binding.tvCount.text = "count = $count"
    }
    binding.btnGoB.setOnClickListener { startActivity(Intent(this, ActivityB::class.java)) }
    binding.btnGoC.setOnClickListener { startActivity(Intent(this, ActivityC::class.java)) }

    // E45：隐式启动——不指定 component，只报 action，解析权交给 AMS
    binding.btnGoBImplicit.setOnClickListener {
      val intent = Intent("com.zhao.artexplore.action.OPEN_B").apply {
        addCategory(Intent.CATEGORY_DEFAULT)
        putExtra("token", "A-runtime")
      }
      Log.d("IntentLab", "A 发出: action=${intent.action} component=${intent.component} token=${intent.getStringExtra("token")}")
      startActivity(intent)
    }
  }

  /** 转屏 / 进程回收前系统会回调这里让我们保存瞬时状态。默认实现只保存 View 自己的状态（如 EditText 文本）。 */
  override fun onSaveInstanceState(outState: Bundle) {
    super.onSaveInstanceState(outState)
    outState.putInt("count", count)
  }

  /** 只在"异常重建"时回调（正常按 back / finish 不会），且此时 savedInstanceState 必定非空。 */
  override fun onRestoreInstanceState(savedInstanceState: Bundle) {
    super.onRestoreInstanceState(savedInstanceState)
    // 在这里完成恢复：取出 count，写回成员变量并刷新 binding.tvCount
    val count = savedInstanceState.getInt("count")
    this.count = count
    binding.tvCount.text = "count = $count"
  }
}
