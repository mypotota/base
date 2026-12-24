package com.zhao.artexplore.c9

import android.content.ContentValues
import android.os.Bundle
import android.util.Log
import com.zhao.artexplore.c1.LifecycleLogActivity
import com.zhao.artexplore.databinding.C9ContentProviderLabBinding

/**
 * 第 9 章 · E48：ContentProvider 四件套实验台（书 9.4）。
 *
 * 四个按钮走完整 CRUD；每一步都配合 logcat -s BookProvider 看：
 * ① BookProvider 类加载 / onCreate 的时机与线程
 * ② CRUD 回调的线程证据（调用方线程 vs Binder 线程池，实测裁决）
 * ③ URI 门牌号契约（content://authority/book[/id]）与 ContentUris 返回
 */
class ContentProviderLabActivity : LifecycleLogActivity() {

  override val sceneName: String = "内容提供器实验"

  private lateinit var binding: C9ContentProviderLabBinding

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    binding = C9ContentProviderLabBinding.inflate(layoutInflater)
    setContentView(binding.root)

    // ①插入：insert ×3，状态栏展示最后一次返回的"新门牌号"（ContentUris.withAppendedId）
    binding.btnCpInsert.setOnClickListener {
      var last: android.net.Uri? = null
      listOf("第一行代码", "Android 艺术探索", "深入理解Android").forEach { name ->
        last = contentResolver.insert(
          BookProvider.BOOK_URI,
          ContentValues().apply { put("name", name) }
        )
      }
      updateStatus("已插入 3 本，最后门牌号=$last")
    }

    // ②查询：_id 倒序（后插的先出），use{} 自动关 Cursor——LeakedQueryBuilder 之类泄漏不沾身
    binding.btnCpQuery.setOnClickListener {
      contentResolver.query(BookProvider.BOOK_URI, null, null, null, "_id DESC")?.use { c ->
        val names = buildString {
          while (c.moveToNext()) append(c.getString(c.getColumnIndexOrThrow("name"))).append(" / ")
        }
        updateStatus("查询 ${c.count} 行（_id 倒序）：$names")
      }
    }

    // ③更新：把书名改掉，看返回的"影响行数"
    binding.btnCpUpdate.setOnClickListener {
      val rows = contentResolver.update(
        BookProvider.BOOK_URI,
        ContentValues().apply { put("name", "Android 开发艺术探索") },
        "name=?", arrayOf("Android 艺术探索")
      )
      updateStatus("update 影响行数=$rows")
    }

    // ④删除：删最早插入的一本，看返回行数
    binding.btnCpDelete.setOnClickListener {
      val rows = contentResolver.delete(
        BookProvider.BOOK_URI, "name=?", arrayOf("第一行代码")
      )
      updateStatus("delete 影响行数=$rows")
    }

    updateStatus(
      "先赌再点：\n· BookProvider.onCreate 在哪个线程、比谁先执行？（logcat 时间轴）\n" +
        "· 四个 CRUD 回调跑在主线程还是 Binder 线程池？（书里说 Binder 池——那是跨进程视角）"
    )
  }

  private fun updateStatus(text: String) {
    binding.tvCpStatus.text = text
    Log.d(TAG, "状态栏: $text")
  }

  companion object {
    private const val TAG = "ContentProviderLab"
  }
}
