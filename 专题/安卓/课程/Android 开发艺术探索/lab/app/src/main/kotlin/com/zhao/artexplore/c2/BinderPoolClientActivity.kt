package com.zhao.artexplore.c2

import android.os.Bundle
import com.zhao.artexplore.c1.LifecycleLogActivity
import com.zhao.artexplore.databinding.C2BinderPoolBinding

/**
 * E19：BinderPool 客户端演示。
 * 对比 E18：那里每个业务一个 Service 一个连接；这里一个连接服务所有业务。
 */
class BinderPoolClientActivity : LifecycleLogActivity() {

  override val sceneName: String = "Pool"

  private var lastEncrypted: String? = null
  private lateinit var binding: C2BinderPoolBinding

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    binding = C2BinderPoolBinding.inflate(layoutInflater)
    setContentView(binding.root)

    val pool = BinderPool.getInstance(applicationContext)

    binding.btnCompute.setOnClickListener {
      val compute = ICompute.Stub.asInterface(pool.queryBinder(BinderPool.BINDER_COMPUTE))
      val result = compute?.add(17, 26)
      binding.tvResult.text = "ICompute.add(17, 26) = $result\n（一次 bind，业务接口按编号取用）"
    }

    binding.btnEncrypt.setOnClickListener {
      val security = ISecurityCenter.Stub.asInterface(pool.queryBinder(BinderPool.BINDER_SECURITY))
      lastEncrypted = security?.encrypt("艺术探索")
      binding.tvResult.text = "加密结果：$lastEncrypted"
    }

    binding.btnDecrypt.setOnClickListener {
      val security = ISecurityCenter.Stub.asInterface(pool.queryBinder(BinderPool.BINDER_SECURITY))
      val plain = security?.decrypt(lastEncrypted)
      binding.tvResult.text = "解密回读：$plain\n（与原文一致 ⇔ encrypt/decrypt 互为逆运算）"
    }
  }
}
