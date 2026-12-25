package com.zhao.artexplore.c14

import android.os.Bundle
import android.util.Log
import com.zhao.artexplore.c1.LifecycleLogActivity
import com.zhao.artexplore.databinding.C14JniLabBinding

/**
 * 第 14 章 · JNI 实验台。
 *
 * E58 四连测（书 14.1/14.2 JNI 基础与注册方式）：
 *   ① 静态注册 helloFromCpp——C 函数名按公式撞上，ART 查号台按名字找；
 *   ② 动态注册 nativeAdd——JNI_OnLoad 里 RegisterNatives 挂号（加载期！早于任何点击）；
 *   ③ C 调 Java——env 总开关 + CallVoidMethod 回调 onNativeCallback；
 *   ④ 故意错配 sayHiVsCpp——实测 UnsatisfiedLinkError 爆炸时机（赌点：C，首次调用）。
 */
class JniLabActivity : LifecycleLogActivity() {

  override val sceneName: String = "JNI实验台"

  private lateinit var binding: C14JniLabBinding

  private fun updateStatus(text: String) {
    binding.tvJniStatus.text = text
    Log.d(TAG, "状态栏: $text")
  }

  companion object {
    private const val TAG = "JniLab"

    init {
      // lib 前缀 + .so 后缀是 Linux 约定，参数里只写中间名。
      // 这行执行的瞬间：.so 装载 + JNI_OnLoad 回调（动态注册挂号就在那一刻，先于 onCreate）
      System.loadLibrary("artexplore_native")
      Log.i("JniLab", "loadLibrary 返回——JNI_OnLoad 应已在此前执行（看 logcat JniNative）")
    }
  }

  // ① 静态注册：公式 = Java_com_zhao_artexplore_c14_JniLab_helloFromCpp
  private external fun helloFromCpp(): String

  // ② 动态注册：external 声明照旧，但 C 侧函数名不叫公式名，靠登记表
  private external fun nativeAdd(a: Int, b: Int): Int

  // ③ 动态注册：C 侧回头调下面的 onNativeCallback
  private external fun nativeCallJava()

  // ④ 故意错配：.so 里不存在 Java_com_zhao_artexplore_c14_JniLab_sayHiVsCpp
  private external fun sayHiVsCpp(): String

  /** 专供 C 通过 env->CallVoidMethod 调用；线程 = 调 nativeCallJava 的那个线程 */
  fun onNativeCallback(msg: String) {
    val thread = Thread.currentThread().name
    Log.i(TAG, "[C→Java] onNativeCallback 收到回电：「$msg」 thread=$thread")
    runOnUiThread {
      updateStatus("C 的回电：「$msg」（thread=$thread——C 就跑在调用者线程上）")
    }
  }

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    binding = C14JniLabBinding.inflate(layoutInflater)
    setContentView(binding.root)

    // ① 静态注册：名字撞上公式才能通
    binding.btnStaticHello.setOnClickListener {
      updateStatus("已调 helloFromCpp()——logcat 同时看 JniNative（C 侧）与 JniLab（Java 侧）")
      Log.i(TAG, "[Java→C] 调用 helloFromCpp() thread=${Thread.currentThread().name}")
      val reply = helloFromCpp()
      Log.i(TAG, "[Java→C] 收到 C 的返回：$reply")
      updateStatus("C 返回：「$reply」")
    }

    // ② 动态注册：表挂号 → C 函数叫什么无所谓
    binding.btnDynamicAdd.setOnClickListener {
      val r = nativeAdd(17, 25)
      Log.i(TAG, "[动态注册] nativeAdd(17,25)=$r")
      updateStatus("nativeAdd(17,25) = $r —— C 函数名根本不叫公式名，照样调到（挂号生效）")
    }

    // ③ C 调 Java：env 总开关 + CallVoidMethod
    binding.btnCallJava.setOnClickListener {
      Log.i(TAG, "[C→Java] 发起 nativeCallJava()，等 C 回头")
      updateStatus("已调 nativeCallJava()——等 C 的回电…")
      nativeCallJava()
    }

    // ④ 错配炸弹：编译期 / loadLibrary 都不拦，就在首次调用当场炸（catch 住给 UI 看）
    binding.btnMismatch.setOnClickListener {
      updateStatus("已调 sayHiVsCpp()（无实现）——盯住爆炸时机")
      Log.i(TAG, "[错配] 即将调用无实现的 sayHiVsCpp()……")
      try {
        sayHiVsCpp()
        Log.w(TAG, "[错配] 居然没炸？!")
      } catch (e: UnsatisfiedLinkError) {
        Log.w(
          TAG,
          "[错配] 首次调用当场爆炸 → ${e.javaClass.simpleName}: ${e.message?.take(90)}",
        )
        updateStatus("💥 ${e.javaClass.simpleName}：编译期和 loadLibrary 都没拦，首次调用当场炸（契约最弱处）")
      }
    }
  }
}
