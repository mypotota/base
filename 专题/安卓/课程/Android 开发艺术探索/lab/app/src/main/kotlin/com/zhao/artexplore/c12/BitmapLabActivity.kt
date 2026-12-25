package com.zhao.artexplore.c12

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.os.Bundle
import android.os.SystemClock
import android.util.Log
import com.zhao.artexplore.c1.LifecycleLogActivity
import com.zhao.artexplore.databinding.C12BitmapLabBinding
import android.util.LruCache
import com.jakewharton.disklrucache.DiskLruCache
import java.io.File

/**
 * 第 12 章 · Bitmap 实验台。
 *
 * E55 双连测（书 12.1 高效加载）：
 *   ① 全尺寸 decode——2048×2048 的测试图占多少内存？文件本身多大？（存储 vs 内存的错觉）
 *   ② inJustDecodeBounds 先量后算——bounds 阶段真的没分配像素吗？inSampleSize=4 后省多少？
 * E56 双连测（书 12.2 LruCache）：
 *   ③ 场景A：put 满 3 张再塞第 4 张——谁被逐出？
 *   ④ 场景B：先"摸一下"k1 再塞第 4 张——逐出对象变了吗？（LRU 灵魂：访问顺序改写命运）
 */
class BitmapLabActivity : LifecycleLogActivity() {

  override val sceneName: String = "Bitmap实验台"

  private lateinit var binding: C12BitmapLabBinding
  private val bigFile: File by lazy { File(cacheDir, "big2048.jpg") }
  private var fileReady = false
  private var diskCache: DiskLruCache? = null

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    binding = C12BitmapLabBinding.inflate(layoutInflater)
    setContentView(binding.root)

    generateBigFile()

    // ① 全尺寸 decode：文件大小 ≠ 内存占用
    binding.btnDecodeFull.setOnClickListener {
      if (!fileReady) {
        updateStatus("测试图生成中，稍等…")
        return@setOnClickListener
      }
      val t0 = SystemClock.uptimeMillis()
      val bmp = BitmapFactory.decodeFile(bigFile.absolutePath)
      binding.imgFull.setImageBitmap(bmp)
      Log.d(
        TAG,
        "[①全尺寸] ${bmp.width}x${bmp.height} config=${bmp.config} " +
          "byteCount=${bmp.byteCount}(${fmt(bmp.byteCount)}) " +
          "解码耗时=${SystemClock.uptimeMillis() - t0}ms",
      )
      updateStatus(
        "①全尺寸 decode：${bmp.width}×${bmp.height} 占内存 ${fmt(bmp.byteCount)}——" +
          "而文件本身只有 ${fmt(bigFile.length().toInt())}！",
      )
    }

    // ② inJustDecodeBounds 先量后算 + inSampleSize 采样
    binding.btnDecodeSample.setOnClickListener {
      if (!fileReady) {
        updateStatus("测试图生成中，稍等…")
        return@setOnClickListener
      }
      // 第一步：只量尺寸，不分配像素
      val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
      val probe = BitmapFactory.decodeFile(bigFile.absolutePath, bounds)
      Log.d(
        TAG,
        "[②量尺寸] outWidth=${bounds.outWidth} outHeight=${bounds.outHeight} " +
          "outMimeType=${bounds.outMimeType} 返回值=${probe ?: "null（没分配任何像素！）"}",
      )
      // 第二步：按书 12.1 的经典算法求 2 的整数次幂采样率（目标 400px）——
      // 注意从 height/2 起步判定（官方版）：保证最终尺寸不跌破目标；
      // 若从全尺寸起步判定，会多采一档导致 256×256 跌破 400px（首次实测踩到的坑）
      val req = 400
      val halfH = bounds.outHeight / 2
      val halfW = bounds.outWidth / 2
      var sample = 1
      if (bounds.outHeight > req || bounds.outWidth > req) {
        while (halfH / sample >= req && halfW / sample >= req) {
          sample *= 2
        }
      }
      // 第三步：真解码
      val opts = BitmapFactory.Options().apply { inSampleSize = sample }
      val t0 = SystemClock.uptimeMillis()
      val bmp = BitmapFactory.decodeFile(bigFile.absolutePath, opts)
      binding.imgSample.setImageBitmap(bmp)
      Log.d(
        TAG,
        "[②采样] inSampleSize=$sample → ${bmp.width}x${bmp.height} " +
          "byteCount=${bmp.byteCount}(${fmt(bmp.byteCount)}) 耗时=${SystemClock.uptimeMillis() - t0}ms",
      )
      updateStatus(
        "②先量后算：bounds 阶段返回 null（零像素分配）；inSampleSize=$sample → " +
          "${bmp.width}×${bmp.height}，只占 ${fmt(bmp.byteCount)}（对比①自己看差几倍）",
      )
    }

    // ③ LruCache 场景A：put 满 3 张再塞第 4 张
    binding.btnLruA.setOnClickListener {
      Log.d(TAG, "── 场景A：put k1,k2,k3（1MB/张，容量 3MB）→ 直接 put k4 ──")
      val cache = newCache()
      listOf("k1", "k2", "k3").forEach { cache.put(it, ByteArray(1024 * 1024)) }
      Log.d(TAG, "[场景A] 当前持有 k1,k2,k3，容量 3MB 已满，k1 从未被摸过")
      cache.put("k4", ByteArray(1024 * 1024))
      Log.d(
        TAG,
        "[场景A] put k4 后：get(k1)=${alive(cache, "k1")} get(k4)=${alive(cache, "k4")}",
      )
      Log.d(
        TAG,
        "[统计A] hit=${cache.hitCount()} miss=${cache.missCount()} " +
          "eviction=${cache.evictionCount()} putCount=${cache.putCount()}",
      )
      updateStatus("场景A 完成——谁被逐出？谁还活着？看 logcat（LRU：最久未访问先走）")
    }

    // ④ LruCache 场景B：先"摸一下" k1 再塞第 4 张——命运反转对照
    binding.btnLruB.setOnClickListener {
      Log.d(TAG, "── 场景B：put k1,k2,k3 → get(k1) 摸一下 → put k4 ──")
      val cache = newCache()
      listOf("k1", "k2", "k3").forEach { cache.put(it, ByteArray(1024 * 1024)) }
      cache.get("k1")
      Log.d(TAG, "[场景B] 已摸 k1——新鲜度排序变为 k1(最新) > k3 > k2(最旧)")
      cache.put("k4", ByteArray(1024 * 1024))
      Log.d(
        TAG,
        "[场景B] put k4 后：get(k1)=${alive(cache, "k1")} " +
          "get(k2)=${alive(cache, "k2")} get(k3)=${alive(cache, "k3")}",
      )
      Log.d(
        TAG,
        "[统计B] hit=${cache.hitCount()} miss=${cache.missCount()} " +
          "eviction=${cache.evictionCount()}",
      )
      updateStatus("场景B 完成——这次被逐出的是谁？和场景A比：摸一下就能保命")
    }

    // ⑤ DiskLruCache 写入→读回闭环（书 12.2.2 的原版库）
    binding.btnDiskRoundtrip.setOnClickListener {
      val cache = openDiskCache()
      val payload = ByteArray(100 * 1024) { (it % 251).toByte() } // 100KB 模拟图片
      val editor = cache.edit("img1") ?: run {
        updateStatus("edit(img1) 返回 null——该 key 可能正处于 DIRTY 状态")
        return@setOnClickListener
      }
      editor.newOutputStream(0).use { it.write(payload) }
      editor.commit()
      cache.flush()
      val used = File(cacheDir, "disksample").walk().sumOf { it.length() }
      Log.d(
        TAG,
        "[⑤写入] img1 commit 完成（journal 记 DIRTY→CLEAN）目录占用=${fmt(used.toInt())} / maxSize=512KB",
      )
      val snap = cache.get("img1")
      if (snap == null) {
        Log.d(TAG, "[⑤读回] get(img1) 未命中？")
        updateStatus("⑤ 读回未命中——异常，看 logcat")
      } else {
        val readBack = snap.getInputStream(0).readBytes()
        Log.d(
          TAG,
          "[⑤读回] get(img1) 命中 len=${snap.getLength(0)}B 读回=${readBack.size}B " +
            "逐字节一致=${readBack.contentEquals(payload)}",
        )
        updateStatus("⑤ 100KB 已写入磁盘并原样读回（len 相等 + 逐字节比对通过）——journal 长什么样？点⑥")
        snap.close()
      }
    }

    // ⑥ journal 文件取证：磁盘缓存的心电图
    binding.btnJournalDump.setOnClickListener {
      val journal = File(cacheDir, "disksample/journal")
      if (!journal.exists()) {
        updateStatus("journal 不存在——先点⑤写一次")
        return@setOnClickListener
      }
      Log.d(TAG, "[⑥journal] ===== ${journal.path}（${journal.length()}B）=====")
      journal.readLines().forEachIndexed { i, line -> Log.d(TAG, "[⑥journal] $i: $line") }
      Log.d(TAG, "[⑥journal] ===== 共 ${journal.readLines().size} 行 =====")
      updateStatus(
        "⑥ journal 五段：头 3 行（魔符/版本/值数）+ 空行 + 指令流（DIRTY→CLEAN→READ）——写入一次、读回一次的完整心电图",
      )
    }

    updateStatus("测试图已就绪：2048×2048 JPEG（${fmt(bigFile.length().toInt())}）。先赌：①它 decode 后占多少内存？")
  }

  /** 程序生成 2048×2048 测试图（16 段彩色条+文字，保证 JPEG 压缩率真实）。 */
  private fun generateBigFile() {
    if (bigFile.exists() && bigFile.length() > 0) {
      fileReady = true
      return
    }
    val bmp = Bitmap.createBitmap(2048, 2048, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bmp)
    val paint = Paint().apply { textSize = 96f; color = Color.WHITE }
    val colors =
      intArrayOf(0xFF6750A4.toInt(), 0xFFB3261E.toInt(), 0xFF7D5260.toInt(), 0xFF625B71.toInt())
    var y = 0f
    for (i in 0 until 16) {
      paint.color = colors[i % colors.size]
      canvas.drawRect(0f, y, 2048f, y + 128f, paint)
      canvas.drawText("BIG2048-段$i", 80f, y + 96f, paint)
      y += 128f
    }
    bigFile.outputStream().use { bmp.compress(Bitmap.CompressFormat.JPEG, 90, it) }
    bmp.recycle()
    fileReady = true
    Log.d(
      TAG,
      "[测试图] 生成 2048×2048 JPEG → ${bigFile.name}，文件大小=${fmt(bigFile.length().toInt())}",
    )
  }

  /** 打开（或复用）磁盘缓存：书 12.2.2 建议的 open(directory, appVersion, valueCount, maxSize)。 */
  private fun openDiskCache(): DiskLruCache {
    diskCache?.let { if (!it.isClosed()) return it }
    val dir = File(cacheDir, "disksample")
    return DiskLruCache.open(dir, 1, 1, 512 * 1024L).also { diskCache = it }
  }

  override fun onDestroy() {
    try {
      diskCache?.flush()
      diskCache?.close()
    } catch (_: Exception) {
    }
    super.onDestroy()
  }

  private fun newCache(): LruCache<String, ByteArray> {
    val mb = 1024 * 1024
    return object : LruCache<String, ByteArray>(3 * mb) {
      override fun sizeOf(key: String, value: ByteArray): Int = value.size
      override fun entryRemoved(evicted: Boolean, key: String, oldValue: ByteArray, newValue: ByteArray?) {
        if (evicted) Log.d(TAG, "[逐出] $key 被挤出（最久未访问的先走）")
      }
    }
  }

  private fun alive(cache: LruCache<String, ByteArray>, key: String) =
    if (cache.get(key) != null) "命中(hit)" else "未命中(miss·已不在缓存)"

  private fun fmt(bytes: Int): String =
    if (bytes >= 1024 * 1024) "%.1fMB".format(bytes / 1024f / 1024f) else "${bytes / 1024}KB"

  private fun updateStatus(text: String) {
    binding.tvBitmapStatus.text = text
    Log.d(TAG, "状态栏: $text")
  }

  companion object {
    private const val TAG = "BitmapLab"
  }
}
