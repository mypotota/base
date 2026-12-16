package com.zhao.artexplore.c2

import android.app.Service
import android.content.Intent
import android.os.IBinder
import android.os.Process
import android.os.RemoteCallbackList
import android.util.Log
import java.util.concurrent.CopyOnWriteArrayList

/**
 * E18：AIDL 服务端 BookManagerService，跑在 :remote 进程。
 *
 * 三个书 2.3.5 强调的要点，全在这个类里：
 * 1. 书架用 CopyOnWriteArrayList——服务端方法运行在 Binder 线程池，多客户端并发读写要线程安全；
 * 2. 监听器用 RemoteCallbackList——它内部按 Binder 反注册，客户端死了会自动清理，且遍历要
 *    beginBroadcast/finishBroadcast 配对；
 * 3. 每个方法运行在 Binder 线程池（不是主线程），耗时操作别碰主线程假设。
 */
class BookManagerService : Service() {

  companion object {
    private const val TAG = "BookManager"
  }

  private val _bookList = CopyOnWriteArrayList<BookParcelable>().apply {
    add(BookParcelable("Android开发艺术探索", 79.0))
    add(BookParcelable("深入理解Android卷I", 108.0))
  }

  private val listenerList = RemoteCallbackList<IOnNewBookArrivedListener>()

  private var stopGenerating = false

  private val stub = object : IBookManager.Stub() {

    override fun getBookList(): MutableList<BookParcelable> = _bookList

    override fun addBook(book: BookParcelable?) {
      book ?: return
      _bookList.add(book)
      Log.d(TAG, "addBook：$book @pid=${Process.myPid()}")
    }

    override fun registerListener(listener: IOnNewBookArrivedListener?) {
      listener ?: return
      listenerList.register(listener)
      val n = listenerList.beginBroadcast()
      listenerList.finishBroadcast()
      Log.d(TAG, "registerListener 成功，当前监听数=$n @pid=${Process.myPid()}")
    }

    override fun unregisterListener(listener: IOnNewBookArrivedListener?) {
      listener ?: return
      listenerList.unregister(listener)
      Log.d(TAG, "unregisterListener")
    }
  }

  override fun onCreate() {
    super.onCreate()
    Log.d(TAG, "服务端 onCreate @pid=${Process.myPid()}")
    // 工作线程：每 5 秒上架一本"新书"，通知所有注册过的客户端
    Thread {
      var index = 1
      while (!stopGenerating) {
        try {
          Thread.sleep(5000)
        } catch (e: InterruptedException) {
          break
        }
        if (stopGenerating) break
        val book = BookParcelable("新书第${index}号", index++ * 9.9)
        _bookList.add(book)
        Log.d(TAG, "新书到达：$book，开始通知监听者")
        notifyArrived(book)
      }
    }.start()
  }

  private fun notifyArrived(book: BookParcelable) {
    val count = listenerList.beginBroadcast()
    try {
      for (i in 0 until count) {
        listenerList.getBroadcastItem(i).onNewBookArrived(book)
      }
    } catch (e: Exception) {
      Log.w(TAG, "通知监听者失败", e)
    } finally {
      listenerList.finishBroadcast()
    }
  }

  override fun onBind(intent: Intent?): IBinder = stub

  override fun onDestroy() {
    stopGenerating = true
    listenerList.kill()
    super.onDestroy()
  }
}
