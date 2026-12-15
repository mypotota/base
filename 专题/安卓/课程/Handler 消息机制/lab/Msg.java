/**
 * Mini 消息信封 —— 对应 AOSP 的 android.os.Message
 *
 * 真实 Message 还有 arg1/arg2 字段和对象池复用（Message.obtain()/recycle()），
 * 这里保留教学所需的最小字段。
 */
public class Msg {
    /** 消息标识（what 风格消息用） */
    public final int what;
    /** 携带的数据 */
    public final Object obj;
    /** 预定执行时刻（System.currentTimeMillis()），延迟消息 = 发送时刻 + delay */
    public final long whenMillis;
    /** post 风格：要执行的代码块。真实 Message.callback 就是 Runnable 类型 */
    public final Runnable callback;

    /** 是否为异步消息：同步屏障期间唯一会被放行的类型。对应 msg.setAsynchronous(true) */
    public boolean isAsync;

    /** 发送时由 MiniHandler 填上：这条消息该回到哪个 Handler 分发（回程地址） */
    public MiniHandler target;

    /** 队列内部是单链表，指向下一条消息 */
    public Msg next;

    public Msg(int what, Object obj, long whenMillis, Runnable callback) {
        this.what = what;
        this.obj = obj;
        this.whenMillis = whenMillis;
        this.callback = callback;
    }
}
