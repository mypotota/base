package com.zhao.artexplore.c3

import android.os.Bundle
import android.view.View
import android.widget.Toast
import com.zhao.artexplore.c1.LifecycleLogActivity
import com.zhao.artexplore.databinding.C3DispatchLabBinding

/**
 * E24：事件分发日志实验台。
 * 结构：Activity → OuterGroup → InnerGroup → LeafView（XML 布局里三层嵌套）。
 * 开关都在页面上，每个开关只影响下一次触摸序列——改完设置，屏幕上实时生效。
 */
class DispatchLabActivity : LifecycleLogActivity() {

  override val sceneName: String = "分发台"

  private lateinit var binding: C3DispatchLabBinding
  private lateinit var outer: OuterGroup
  private lateinit var inner: InnerGroup
  private lateinit var leaf: DispatchLeafView

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    binding = C3DispatchLabBinding.inflate(layoutInflater)
    setContentView(binding.root)

    outer = binding.outer
    inner = binding.inner
    leaf = binding.leaf

    binding.swInnerIntercept.setOnCheckedChangeListener { _, checked ->
      inner.interceptDown = checked
      toast(if (checked) "内层：将拦截下一次 DOWN（Leaf 收到不到事件）" else "内层：恢复不拦截")
    }
    binding.swOuterIntercept.setOnCheckedChangeListener { _, checked ->
      outer.interceptMove = checked
      toast(if (checked) "外层：将拦截 MOVE（Leaf/Inner 收到 CANCEL，序列归外层）" else "外层：恢复不拦截 MOVE")
    }
    binding.swLeafConsume.setOnCheckedChangeListener { _, checked ->
      leaf.consumeTouch = checked
      toast(if (checked) "叶子：返回 true（消费事件）" else "叶子：返回 false（事件回传父级 onTouch）")
    }
    binding.btnReset.setOnClickListener {
      outer.interceptDown = false; outer.interceptMove = false
      inner.interceptDown = false; inner.interceptMove = false
      leaf.consumeTouch = true
      binding.swInnerIntercept.isChecked = false
      binding.swOuterIntercept.isChecked = false
      binding.swLeafConsume.isChecked = true
      toast("已恢复默认设置")
    }
  }

  private fun toast(msg: String) = Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
}
