package com.zhao.artexplore

import android.app.Activity
import android.app.Dialog
import android.content.Intent
import android.os.Bundle
import com.zhao.artexplore.c1.ActivityA
import com.zhao.artexplore.c1.LaunchModeMenuActivity
import com.zhao.artexplore.c2.C2MenuActivity
import com.zhao.artexplore.c3.C3MenuActivity
import com.zhao.artexplore.c4.MeasureLabActivity
import com.zhao.artexplore.c5.RemoteViewsLabActivity
import com.zhao.artexplore.c6.DrawableGalleryActivity
import com.zhao.artexplore.c7.AnimationLabActivity
import com.zhao.artexplore.c8.WindowLabActivity
import com.zhao.artexplore.c10.MessageLoopLabActivity
import com.zhao.artexplore.c11.ThreadLabActivity
import com.zhao.artexplore.c12.BitmapLabActivity
import com.zhao.artexplore.c14.JniLabActivity
import com.zhao.artexplore.c15.PerformanceLabActivity
import com.zhao.artexplore.c9.BroadcastLabActivity
import com.zhao.artexplore.c9.ContentProviderLabActivity
import com.zhao.artexplore.c9.ServiceLabActivity
import com.zhao.artexplore.databinding.ActivityMainBinding

/**
 * 课程实验目录（首页）。随课程进度逐步加入各章入口。
 *
 * 本课程刻意使用 android.app.Activity 而非 AppCompatActivity：
 * 减少封装层，让生命周期回调与 View 行为尽可能贴近 Framework 本来的样子。
 */
class MainActivity : Activity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    val binding = ActivityMainBinding.inflate(layoutInflater)
    setContentView(binding.root)

    binding.btnC1.setOnClickListener {
      startActivity(Intent(this, ActivityA::class.java))
    }
    binding.btnC1Modes.setOnClickListener {
      startActivity(Intent(this, LaunchModeMenuActivity::class.java))
    }
    binding.btnC2.setOnClickListener {
      startActivity(Intent(this, C2MenuActivity::class.java))
    }
    binding.btnC3.setOnClickListener {
      startActivity(Intent(this, C3MenuActivity::class.java))
    }
    binding.btnC4.setOnClickListener {
      startActivity(Intent(this, MeasureLabActivity::class.java))
    }
    binding.btnC5.setOnClickListener {
      startActivity(Intent(this, RemoteViewsLabActivity::class.java))
    }
    binding.btnC6.setOnClickListener {
      startActivity(Intent(this, DrawableGalleryActivity::class.java))
    }
    binding.btnC7.setOnClickListener {
      startActivity(Intent(this, AnimationLabActivity::class.java))
    }
    binding.btnC8.setOnClickListener {
      startActivity(Intent(this, WindowLabActivity::class.java))
    }
    binding.btnC9.setOnClickListener {
      startActivity(Intent(this, ServiceLabActivity::class.java))
    }
    binding.btnC9b.setOnClickListener {
      startActivity(Intent(this, BroadcastLabActivity::class.java))
    }
    binding.btnC9c.setOnClickListener {
      startActivity(Intent(this, ContentProviderLabActivity::class.java))
    }
    binding.btnC10.setOnClickListener {
      startActivity(Intent(this, MessageLoopLabActivity::class.java))
    }
    binding.btnC11.setOnClickListener {
      startActivity(Intent(this, ThreadLabActivity::class.java))
    }
    binding.btnC12.setOnClickListener {
      startActivity(Intent(this, BitmapLabActivity::class.java))
    }
    binding.btnC14.setOnClickListener {
      startActivity(Intent(this, JniLabActivity::class.java))
    }
    binding.btnC15.setOnClickListener {
      startActivity(Intent(this, PerformanceLabActivity::class.java))
    }
  }
}
