/**
 * 演示脚本 —— 完全对照 rx01 MainActivity.kt:566 stageImportUriAsync() 的真实场景
 *
 * main 线程 = 主线程：prepare + loop（系统在 ActivityThread.main() 里替你做的事）
 * 子线程   = stageImportUriAsync 里的 Thread{}
 * handler.post = mainHandler.post { deliverImportEvent(event) }
 */
public class Main {
    public static void main(String[] args) {
        MyLooper.prepare();                            // ① 给"主线程"装上 Looper
        MiniHandler mainHandler = new MiniHandler();   // ② 绑定主线程 Looper

        // 场景 A：跨线程投递 —— rx01 图纸导入的真实模式
        Thread io = new Thread(() -> {
            System.out.println("[IO线程] 开始拷贝图纸...");
            try {
                Thread.sleep(300);                     // 模拟 300ms 的文件拷贝
            } catch (InterruptedException ignored) {
            }
            mainHandler.post(() ->
                    // 注意：这行虽然写在子线程的 lambda 里，
                    // 却会在【main】线程执行 —— 因为消息进了主线程的队列
                    System.out.println("[" + Thread.currentThread().getName() + "] 拷贝完成 → deliverImportEvent()"));
        }, "IO线程");
        io.start();

        // 场景 B：延迟消息 —— 验证"到点才执行"和按到期时间排序
        mainHandler.postDelayed(() -> System.out.println("[main] 我是 600ms 的消息"), 600);
        mainHandler.postDelayed(() -> System.out.println("[main] 我是 200ms 的消息"), 200);
        mainHandler.post(() -> System.out.println("[main] 我是立即消息"));

        // 场景 C：what 风格消息 —— 走 handleMessage 分支
        MiniHandler whatHandler = new MiniHandler() {
            @Override
            public void handleMessage(Msg msg) {
                System.out.println("[main] handleMessage: what=" + msg.what + ", obj=" + msg.obj);
            }
        };
        whatHandler.sendMessage(new Msg(42, "hello", System.currentTimeMillis(),null));

        // 场景 D：同步屏障 —— 普通消息被冻结，异步消息插队
        // t≈800ms 触发：此时 A/B/C 已跑完，队列里只剩收尾的 quit
        mainHandler.postDelayed(() -> {
            System.out.println("[屏障] 插入屏障，再压 3 条普通消息（它们 200ms 后到点）");
            mainHandler.postDelayed(() -> System.out.println("[屏障] 普通 1 号"), 200);
            mainHandler.postDelayed(() -> System.out.println("[屏障] 普通 2 号"), 200);
            mainHandler.postDelayed(() -> System.out.println("[屏障] 普通 3 号"), 200);
            mainHandler.postSyncBarrier(System.currentTimeMillis());   // 屏障立即生效
            // 异步消息 300ms 后到点——比普通消息还晚，看它能不能插队
            mainHandler.postAsyncDelayed(() ->
                    System.out.println("[屏障] 异步消息插队成功（它到点最晚，却最先执行）"), 300);
            // 再来一条异步消息，负责拆除屏障、放行被冻结的普通消息
            mainHandler.postAsyncDelayed(() -> {
                System.out.println("[屏障] 拆除屏障 → 冻结的普通消息按原顺序放行");
                MyLooper.myLooper().queue.removeSyncBarrier();
            }, 600);
        }, 800);

        // 收尾：全部消息跑完后退出循环（真实 app 主线程永不 quit，这里为了实验能结束）
        mainHandler.postDelayed(() -> {
            System.out.println("[main] 全部结束，quit");
            MyLooper.myLooper().queue.quit();
        }, 2200);

        MyLooper.loop();                               // ③ 死循环开始，正常运行时永不返回
        System.out.println("[main] loop() 退出了");    // 只有 quit 之后才能看到这行
    }
}
