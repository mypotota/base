package com.zhao.artexplore.c2

import android.content.Intent
import android.os.Bundle
import com.zhao.artexplore.c1.LifecycleLogActivity
import com.zhao.artexplore.databinding.C2MenuBinding

/** 第 2 章（课程 03）IPC 实验入口。 */
class C2MenuActivity : LifecycleLogActivity() {

  override val sceneName: String = "C2菜单"

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    val binding = C2MenuBinding.inflate(layoutInflater)
    setContentView(binding.root)

    binding.btnProcess.setOnClickListener { startActivity(Intent(this, ProcessAActivity::class.java)) }
    binding.btnSerial.setOnClickListener { startActivity(Intent(this, SerializableDemoActivity::class.java)) }
    binding.btnMessenger.setOnClickListener { startActivity(Intent(this, MessengerClientActivity::class.java)) }
    binding.btnBook.setOnClickListener { startActivity(Intent(this, BookManagerClientActivity::class.java)) }
    binding.btnPool.setOnClickListener { startActivity(Intent(this, BinderPoolClientActivity::class.java)) }
  }
}
