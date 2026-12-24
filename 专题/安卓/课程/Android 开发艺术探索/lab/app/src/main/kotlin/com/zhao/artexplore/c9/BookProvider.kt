package com.zhao.artexplore.c9

import android.content.ContentProvider
import android.content.ContentUris
import android.content.ContentValues
import android.content.UriMatcher
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import android.net.Uri
import android.os.Looper
import android.util.Log

/**
 * 第 9 章 · E48：自定义 ContentProvider——把自己公开成"带门牌号的服务"。
 *
 * 调用链：contentResolver.xxx(BOOK_URI)
 *   → ContentResolver → ActivityThread.acquireProvider →（同进程：直接拿本地 Transport 引用）
 *   → BookProvider.query / insert / update / delete
 *
 * 每个回调都打印线程证据——赌点：CRUD 到底跑在"调用方线程"还是"Binder 线程池"？
 * （教材说 Binder 线程池，那是跨进程调用者的视角；同进程实测见 logcat。）
 */
class BookProvider : ContentProvider() {

  companion object {
    const val AUTHORITY = "com.zhao.artexplore.provider"

    /** 门牌号：content://authority/path——URI 是跨进程契约，不是对象引用。 */
    val BOOK_URI: Uri = Uri.parse("content://$AUTHORITY/book")

    private const val CODE_BOOK = 1
    private val uriMatcher = UriMatcher(UriMatcher.NO_MATCH).apply {
      addURI(AUTHORITY, "book", CODE_BOOK)
    }
    private const val TAG = "BookProvider"

    init {
      // Provider 类加载时机观察：四大组件里唯一"类加载早于进程内一切组件"的成员，
      // AMS 装配阶段（handleBindApplication.installContentProviders）就会加载它——看 logcat 时间轴。
      Log.d(TAG, "static init：BookProvider 类加载")
    }
  }

  private lateinit var db: SQLiteDatabase

  /** 进程启动时装配；注意它与 Application.onCreate 的先后顺序（教材面试点，logcat 时间轴裁决）。 */
  override fun onCreate(): Boolean {
    Log.d(
      TAG,
      "[onCreate] thread=${Thread.currentThread().name} 主线程=${Looper.myLooper() == Looper.getMainLooper()}"
    )
    db = object : SQLiteOpenHelper(getContext()!!, "books.db", null, 1) {
      override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("CREATE TABLE book(_id INTEGER PRIMARY KEY AUTOINCREMENT, name TEXT NOT NULL)")
        Log.d(TAG, "[SQLite onCreate] 建表 book")
      }

      override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
    }.writableDatabase
    return true
  }

  override fun query(
    uri: Uri,
    projection: Array<out String>?,
    selection: String?,
    selectionArgs: Array<out String>?,
    sortOrder: String?
  ): Cursor? {
    logCall("query", "sortOrder=$sortOrder")
    return db.query("book", null, selection, selectionArgs, null, null, sortOrder)
  }

  override fun insert(uri: Uri, values: ContentValues?): Uri? {
    logCall("insert", "name=${values?.getAsString("name")}")
    val id = db.insert("book", null, values)
    // 返回追加 id 的 URI：content://authority/book/<id>——"新住户的门牌号"
    return ContentUris.withAppendedId(BOOK_URI, id)
  }

  override fun update(
    uri: Uri,
    values: ContentValues?,
    selection: String?,
    selectionArgs: Array<out String>?
  ): Int {
    logCall("update", "selection=$selection args=${selectionArgs?.joinToString()}")
    return db.update("book", values, selection, selectionArgs)
  }

  override fun delete(
    uri: Uri,
    selection: String?,
    selectionArgs: Array<out String>?
  ): Int {
    logCall("delete", "selection=$selection args=${selectionArgs?.joinToString()}")
    return db.delete("book", selection, selectionArgs)
  }

  /** MIME 契约：集合型 cursor.dir / 单条 item——外部调用方据此判断返回形态。 */
  override fun getType(uri: Uri): String? =
    if (uriMatcher.match(uri) == CODE_BOOK) {
      "vnd.android.cursor.dir/vnd.com.zhao.artexplore.book"
    } else {
      null
    }

  private fun logCall(method: String, detail: String) {
    val main = Looper.myLooper() == Looper.getMainLooper()
    Log.d(TAG, "[$method] thread=${Thread.currentThread().name} 主线程=$main $detail")
  }
}
