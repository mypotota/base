/**
 * Mini Handler —— 对应 android.os.Handler
 *
 * 核心：Handler 绑定【某个线程的 Looper】。
 * 发消息 = 往"绑定 Looper 的队列"投递；消息由那个 Looper 所在线程执行。
 * 所以"在哪里执行"由绑定的 Looper 决定，跟你在哪个线程调用 post 无关。
 */
public class MiniHandler {
    private final MyLooper looper;

    /** 对应无参构造 Handler()：取当前线程的 Looper，没 prepare 过就抛异常 */
    public MiniHandler() {
        MyLooper l = MyLooper.myLooper();
        if (l == null) {
            throw new IllegalStateException(
                    "Can't create handler inside thread that has not called Looper.prepare()");
        }
        this.looper = l;
    }

    /** 对应 Handler(Looper looper)：显式指定绑定谁 —— 跨线程通信的正式写法 */
    public MiniHandler(MyLooper looper) {
        this.looper = looper;
    }

    /** 对应 handler.post(Runnable) */
    public void post(Runnable callback) {
        postDelayed(callback, 0);
    }

    /** 对应 handler.postDelayed(Runnable, delayMillis)：when = 现在 + 延迟 */
    public void postDelayed(Runnable callback, long delayMillis) {
        Msg msg = new Msg(0, null, System.currentTimeMillis() + delayMillis, callback);
        sendMessage(msg);
    }

    /** 对应 handler.sendMessage(msg)：投递到绑定 Looper 的队列 */
    public void sendMessage(Msg msg) {
        msg.target = this;                    // 记住回程地址：该回到哪个 Handler
        looper.queue.enqueueMessage(msg);
    }

    /**
     * 对应 dispatchMessage：post 消息直接跑 callback（优先级最高），
     * 否则回调 handleMessage。真实实现还有第三种：Handler(callback) 构造的 mCallback。
     */
    public void dispatchMessage(Msg msg) {
        if (msg.callback != null) {
            msg.callback.run();               // post 风格
        } else {
            handleMessage(msg);               // what 风格
        }
    }

    /** 对应 handleMessage：子类重写它来处理 what 风格消息 */
    public void handleMessage(Msg msg) {
    }
}
