/**
 * Mini Looper —— 对应 android.os.Looper
 *
 * 关键机制：每个线程最多一个 Looper，靠 ThreadLocal 存取。
 * prepare() 把 Looper 放进"当前线程"的格子，myLooper() 从"当前线程"的格子取。
 * 主线程天生有 Looper，是因为系统启动时（ActivityThread.main()）替它 prepare 过了。
 */
public class MyLooper {
    /** 每个线程一个独立格子，互不可见 —— 这是"线程私有存储"的本质 */
    private static final ThreadLocal<MyLooper> sThreadLocal = new ThreadLocal<>();

    /** 本线程的消息队列 */
    public final MessageQueue queue = new MessageQueue();

    private MyLooper() {
    }

    /** 给当前线程装上 Looper；重复调用直接抛异常 —— 对应真实实现的行为 */
    public static void prepare() {
        if (sThreadLocal.get() != null) {
            throw new IllegalStateException("每个线程只能调用一次 Looper.prepare()");
        }
        sThreadLocal.set(new MyLooper());
    }

    /** 取"当前线程"的 Looper；没 prepare 过返回 null */
    public static MyLooper myLooper() {
        return sThreadLocal.get();
    }

    /**
     * 死循环：取消息 → 分发，直到 quit。静态方法，对应真实的 Looper.loop()。
     * 注意"取消息"这一步没消息时会等待 —— 所以这个循环不烧 CPU。
     */
    public static void loop() {
        MyLooper me = myLooper();                 // 真实源码第一行就是这句
        if (me == null) {
            throw new IllegalStateException("loop() 之前必须先在当前线程 prepare()");
        }
        System.out.println("[" + Thread.currentThread().getName() + "] Looper.loop() 开始转了...");
        while (true) {   
            Msg msg = me.queue.next();            // 队列空/没到点 → 在这里"睡着"
            if (msg == null) return;              // quit 后退出 —— 真实 Looper 也是这么退出的
            msg.target.dispatchMessage(msg);      // 消息在【本线程】被执行！
        }
    }
}
