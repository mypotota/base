package com.zhao.artexplore.c2

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.util.Log
import com.zhao.artexplore.c1.LifecycleLogActivity
import com.zhao.artexplore.databinding.C2BookManagerBinding

/**
 * E18：AIDL 客户端（默认进程），onCreate 自动 bind :remote 的 BookManagerService。
 * IBookManager.Stub.asInterface(binder) 返回的其实是 Proxy（跨进程时）——
 * 所有方法调用都会被打包成 transact 发往 :remote 进程的 Stub 实现。
 */
class BookManagerClientActivity : LifecycleLogActivity() {

  override val sceneName: String = "BookClient"

  private val mHandler = Handler(Looper.getMainLooper())
  private var bookManager: IBookManager? = null
  private var bound = false
  private lateinit var binding: C2BookManagerBinding

  /** 注册给服务端的监听器。注意：onNewBookArrived 由客户端的 Binder 线程池执行，不在主线程！ */
  private val arrivedListener = object : IOnNewBookArrivedListener.Stub() {
    override fun onNewBookArrived(book: BookParcelable?) {
      Log.d("BookManager", "客户端收到新书通知：${book?.name}（回调线程=${Thread.currentThread().name}）")
      // TODO(human): 把通知安全地刷到 UI 上——binding.tvArrived 追加一行"新书到达：《xx》 ¥xx"。
      //  3~4 行。约束：这里运行在 Binder 线程池，直接改 View 不允许；
      //  用 runOnUiThread { }（Activity 自带）或 Handler.post 都行，选一个并说明理由。
      mHandler.post {  }
    }
  }

  private val connection = object : ServiceConnection {
    override fun onServiceConnected(name: ComponentName, service: IBinder) {
      bookManager = IBookManager.Stub.asInterface(service)
      Log.d("BookManager", "连接成功，binder 描述符=${service.interfaceDescriptor}")
      binding.tvArrived.text = "已连接 :remote 进程的 BookManagerService"
    }

    override fun onServiceDisconnected(name: ComponentName) {
      bookManager = null
    }
  }

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    binding = C2BookManagerBinding.inflate(layoutInflater)
    setContentView(binding.root)

    bindService(Intent(this, BookManagerService::class.java), connection, Context.BIND_AUTO_CREATE)
    bound = true

    binding.btnGet.setOnClickListener {
      // 注意：getBookList 返回的是跨进程深拷贝，客户端改这份列表不影响服务端书架
      val books = bookManager?.getBookList().orEmpty()
      binding.tvBooks.text = if (books.isEmpty()) "（书架空）" else {
        books.joinToString("\n") { "《${it.name}》 ¥${it.price}" }
      }
    }

    binding.btnAdd.setOnClickListener {
      bookManager?.addBook(BookParcelable("客户端手工上架", 66.6))
      binding.tvArrived.append("\n已调用 addBook，重新拉取书单可见")
    }

    binding.btnRegister.setOnClickListener {
      bookManager?.registerListener(arrivedListener)
      binding.tvArrived.append("\n已注册新书监听，服务端每 5 秒上架一本…")
    }

    binding.btnUnregister.setOnClickListener {
      bookManager?.unregisterListener(arrivedListener)
      binding.tvArrived.append("\n已取消监听")
    }
  }

  override fun onDestroy() {
    if (bound) unbindService(connection)
    super.onDestroy()
  }
}
