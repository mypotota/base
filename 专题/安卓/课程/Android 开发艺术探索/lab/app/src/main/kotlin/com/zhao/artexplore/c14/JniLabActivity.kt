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

  // ── E59 ⑤：C 将按密文回头调下面这对同名重载 ──
  private external fun callShowAsInt()
  private external fun callShowAsString()
  private external fun callShowWrongSig()

  // ── E59 ⑥⑦：类型翻译两个陷阱 ──
  private external fun nativeTruth(value: Long): Boolean
  private external fun nativeEcho(msg: String): String

  // ── E60 引用类型：埋雷 / 正解 / 强弱对照 ──
  private external fun nativeStowLocalRef()
  private external fun nativeUseStaleLocal(): String
  private external fun nativeStowGlobalRef()
  private external fun nativeUseGlobalRef(): String
  private external fun nativeStowStrongAndWeak(strongToken: Any, weakToken: Any)
  private external fun nativeCheckStrongAndWeak(): String

  /** ③ 的两个 token：分别给强引用和弱引用扣住，Java 侧不再持有 */
  private var tokenStrong: Any? = null
  private var tokenWeak: Any? = null

  /** 同名双胞胎之一：C 用密文 (I)V 挑中的那个 */
  fun show(value: Int) {
    Log.i(TAG, "[密文分流] show(Int) 被调中：v=$value")
    runOnUiThread { updateStatus("C 用密文 (I)V 挑中了 show(Int)：v=$value —— 同名两人，密文分流") }
  }

  /** 同名双胞胎之二：C 用密文 (Ljava/lang/String;)V 挑中的那个 */
  fun show(value: String) {
    Log.i(TAG, "[密文分流] show(String) 被调中：s=$value")
    runOnUiThread { updateStatus("C 用密文 (Ljava/lang/String;)V 挑中了 show(String)：s=$value") }
  }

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

    // ⑤ 同名双胞胎：方法名相同 → 密文决定调谁
    binding.btnOverloadInt.setOnClickListener {
      Log.i(TAG, "[密文分流] 发起 callShowAsInt()：C 将用密文 (I)V 查号")
      callShowAsInt()
    }
    binding.btnOverloadStr.setOnClickListener {
      Log.i(TAG, "[密文分流] 发起 callShowAsString()：C 将用密文 (Ljava/lang/String;)V 查号")
      callShowAsString()
    }
    // ⑤′ 错密文：名字对、密文 (J)V 对不上任何重载 → GetMethodID 返回 null（C 侧验空不崩）
    binding.btnOverloadWrong.setOnClickListener {
      Log.i(TAG, "[错密文] 发起 callShowWrongSig()：密文 (J)V 对不上 show 的任何重载")
      callShowWrongSig()
      updateStatus("错密文 (J)V → logcat：GetMethodID 返回 null 查无此人（先验空，没崩）")
    }
    // ⑥ jboolean 截断坑：jlong 256 强转 u8 只剩 0 = false
    binding.btnBoolTrap.setOnClickListener {
      val r1 = nativeTruth(1L); val r255 = nativeTruth(255L)
      val r256 = nativeTruth(256L); val r257 = nativeTruth(257L)
      Log.i(TAG, "[jboolean] 1→$r1 · 255→$r255 · 256→$r256 · 257→$r257")
      updateStatus("nativeTruth: 1→$r1 · 255→$r255 · 256→$r256 · 257→$r257 —— jlong 截成 u8，256 只剩 0=false！")
    }
    // ⑦ jstring 翻译：句柄 → GetStringUTFChars → 盖章回传
    binding.btnStringEcho.setOnClickListener {
      Log.i(TAG, "[jstring] 发起 nativeEcho(\"你好，JNI 句柄\")")
      val back = nativeEcho("你好，JNI 句柄")
      updateStatus("jstring 是句柄不是 char*（logcat 看 %p）→ C 翻译盖章返回：「$back」")
    }

    // ── E60 引用类型 ──
    // ① 埋雷：LocalRef 存全局变量（方法返回后引用表销毁，句柄悬空）
    binding.btnLocalStow.setOnClickListener {
      nativeStowLocalRef()
      updateStatus("雷已埋：LocalRef 已存全局变量（该方法已返回）——现在点 ①b 引爆")
    }
    // ① 引爆：复用已失效句柄 → debug 包 CheckJNI 当场抓包（SIGABRT，进程死，不可 catch）
    binding.btnLocalBoom.setOnClickListener {
      Log.i(TAG, "[悬空] 即将复用已失效的 LocalRef……（进程可能当场死，看 logcat）")
      val back = nativeUseStaleLocal()
      updateStatus("居然活着？返回：$back（CheckJNI 没开？看 logcat 取证）")
    }
    // ② 正解：GlobalRef 登记 GC root，跨调用随便用
    binding.btnGlobalStow.setOnClickListener {
      nativeStowGlobalRef()
      updateStatus("GlobalRef 已登记为 GC root——跨方法返回依然有效，点 ②b 复用")
    }
    binding.btnGlobalUse.setOnClickListener {
      val back = nativeUseGlobalRef()
      updateStatus("跨调用复用 GlobalRef 成功：「$back」——对象被 root 抓着，没被回收")
    }
    // ③ 强/弱对照（E52 验尸法 JNI 版）：两个 token 分别被强/弱引用扣住，Java 侧全置空
    binding.btnRefStow.setOnClickListener {
      val a = Any(); val b = Any()
      tokenStrong = a; tokenWeak = b
      nativeStowStrongAndWeak(a, b)
      tokenStrong = null; tokenWeak = null
      updateStatus("强引用扣 tokenA、弱引用挂 tokenB，Java 侧已全部置空——点验尸（先 gc 再查）")
    }
    binding.btnRefCheck.setOnClickListener {
      Runtime.getRuntime().gc(); Runtime.getRuntime().gc() // E52 同款双重 gc
      val verdict = nativeCheckStrongAndWeak()
      updateStatus("验尸（gc×2 后）：$verdict")
    }
  }
}
