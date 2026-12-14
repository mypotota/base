# 02 亲手实现 Mini-Handler

交互式学习整理 · 更新于 2026-12-14 · 前置：[01-消息机制全景](01-消息机制全景.md)

本篇是实际动手记录：用纯 Java 写一个能跑的 Mini-Handler，不依赖 Android SDK。核心练习是把 `enqueueMessage` 的排序插入**自己写出来**（下面代码里的实现就是亲手写的版本），再逐个类对照 [03](03-对照-AOSP-源码.md) 里的 AOSP 真源码。

```bash
cd lab && ./run.sh   # 一键编译运行，只需 JDK 17+
```

## 一、五件套总览

| 文件 | 对应 AOSP | 职责 |
| --- | --- | --- |
| `Msg.java` | Message.java | 信封：what / obj / whenMillis / callback / target / next |
| `MessageQueue.java` | MessageQueue.java | 按 when 排序的单链表；enqueueMessage 入队，next() 取件 |
| `MyLooper.java` | Looper.java | ThreadLocal 每线程一份；loop() 死循环派发 |
| `MiniHandler.java` | Handler.java | 寄信窗口 + 派发出口 |
| `Main.java` | ActivityThread.main() | 主线程 prepare + loop，跑三个场景 |

```mermaid
flowchart LR
    subgraph Mini["Mini 实现（本篇）"]
        M1["Msg"] --- M2["MessageQueue"] --- M3["MyLooper"] --- M4["MiniHandler"] --- M5["Main"]
    end
    subgraph AOSP["AOSP 真源码（03 篇对照）"]
        A1["Message"] --- A2["MessageQueue"] --- A3["Looper"] --- A4["Handler"] --- A5["ActivityThread"]
    end
    M1 -.-> A1
    M2 -.-> A2
    M3 -.-> A3
    M4 -.-> A4
    M5 -.-> A5
```

## 二、Msg：一个信封

```java
public class Msg {
    public int what;               // 编号（sendMessage 场景用）
    public Object obj;             // 附件
    public long whenMillis;        // 送达时间（当前毫秒 + delay）
    public Runnable callback;      // post 场景装的"代码"
    public MiniHandler target;     // 回程地址：该由谁处理
    public Msg next;               // 单链表指针

    public boolean isDue(long now) {
        return whenMillis <= now;
    }
}
```

四个字段各就各位：`callback` 装代码（post），`what/obj` 装数据（sendMessage），`target` 决定派发给谁，`next` 把信封串成链。

## 三、MessageQueue：本篇核心练习

### 排序插入的三种情况

新消息按 `whenMillis` 插到"第一个比它晚的节点"前面：

```text
情况① 队列为空 / 比队头还早        情况② 插中间 / 队尾
      head ──┐                    pre ──→ cur
   ┌──▼──┐                        │      ▲
   │ 100 │→ null        100 → 300 ─┘      │
   └─────┘                        msg.next = cur
msg.next = head                          │
head = msg                     pre.next = msg
```

### 最终实现（亲手写的版本）

```java
public boolean enqueueMessage(Msg msg) {
    Msg pre = null;
    Msg cur = head;
    // 找到第一个比 msg.whenMillis 大的节点，插在它前面
    while (cur != null && cur.whenMillis <= msg.whenMillis) {
        pre = cur;
        cur = cur.next;
    }

    // 插入到队列中
    if (pre == null) {
        // 插入到队头
        msg.next = head;
        head = msg;
        return true;    // 队头变了 → Mini 版语义：需要唤醒
    } else {
        // 插入到 pre 和 cur 之间
        pre.next = msg;
        msg.next = cur;
        return false;   // 队头没变 → 不用唤醒
    }
}
```

`<=` 还是 `<`？这里用 `<=`：相同 when 时新消息插到已有消息**后面**，保证同时间消息先来先执行。AOSP 用的 `<` 加独立循环，效果相同，见 [03](03-对照-AOSP-源码.md)。

```mermaid
flowchart TD
    S["enqueueMessage(msg)"] --> I["pre = null, cur = head"]
    I --> W{"cur != null 且<br/>cur.whenMillis <= msg.whenMillis?"}
    W -- 是 --> A["pre = cur, cur = cur.next"] --> W
    W -- 否 --> C{"pre == null?"}
    C -- 是（插队头） --> H["msg.next = head<br/>head = msg<br/>return true"]
    C -- 否（插中间/尾） --> M["pre.next = msg<br/>msg.next = cur<br/>return false"]
```

### 插入过程 trace：往 [100 → 300 → 600] 插入 400

| 轮次 | pre | cur | 判断 `cur.whenMillis <= 400` | 动作 |
| --- | --- | --- | --- | --- |
| 初始 | null | 100 节点 | 100 ≤ 400 ✓ 继续走 | — |
| 1 | 100 节点 | 300 节点 | 300 ≤ 400 ✓ 继续走 | — |
| 2 | 300 节点 | 600 节点 | 600 ≤ 400 ✗ 停下 | — |
| 收尾 | 300 节点 | 600 节点 | — | `pre.next = msg`，`msg.next = cur` |

结果：`100 → 300 → 400 → 600`，指针接了两次线，一次都没断链。

### 踩坑记录（第一次尝试的两个真实 bug）

**bug①：用 `if` 代替 `while`**——只迈一步就回头比较：

```text
插 400 进 [100 → 300 → 600]，if 版：
  只比较 100 ≤ 400 ✓ → pre = 100 节点 就停
  接线：100.next = 400, 400.next = 300
  结果 [100 → 400 → 300 → 600]   ✗ 乱序，600 永远等不到 300 前面的位置
```

`if` 只能处理"插在已知位置"，而插入点要**一路走到头**才知道。凡是从链表头开始找位置，循环条件就是"还没找到位置就继续走"——`while`。

**bug②：else 分支是空的**——找到了插入点，却没把 msg 接进链：

```text
pre.next 和 msg.next 都没赋值
结果：msg 谁也不指向，链上也没人指向 msg
      → 消息凭空消失，且原链因没人改 pre.next 侥幸"看起来正常"
```

链表插入的口诀：**先接自己（`msg.next = cur`），再接别人（`pre.next = msg`）**。两个指针一个都不能少。

## 四、MyLooper：每线程一个取件员

```java
public class MyLooper {
    private static final ThreadLocal<MyLooper> sThreadLocal = new ThreadLocal<>();
    final MessageQueue queue = new MessageQueue();

    public static void prepare() {
        if (sThreadLocal.get() != null) {
            throw new IllegalStateException("Only one Looper may be created per thread");
        }
        sThreadLocal.set(new MyLooper());
    }

    public static MyLooper myLooper() {
        return sThreadLocal.get();
    }

    public static void loop() {
        MyLooper me = myLooper();
        if (me == null) throw new RuntimeException("No Looper; Looper.prepare() wasn't called");
        while (true) {
            Msg msg = me.queue.next();          // 没到点会等
            if (msg == null) return;            // quit 后退出
            msg.target.dispatchMessage(msg);    // 按回程地址派发
        }
    }
}
```

三个要点：重复 `prepare()` 直接抛异常（一线程一 Looper）；`loop()` 是 static 的，内部自己找当前线程的 Looper；取到 `null` 才退出——这是 Mini 版的 quit 协议。

## 五、MiniHandler：寄信 + 收信

```java
public class MiniHandler {
    private final MyLooper looper;

    public MiniHandler() {
        this(MyLooper.myLooper());   // 不传参 = 绑当前线程的 Looper
    }

    public MiniHandler(MyLooper looper) {
        if (looper == null) throw new RuntimeException(
            "Can't create handler inside thread that has not called Looper.prepare()");
        this.looper = looper;
    }

    public void post(Runnable r)              { postDelayed(r, 0); }
    public void postDelayed(Runnable r, long delayMillis) {
        Msg msg = new Msg();
        msg.callback = r;
        msg.whenMillis = System.currentTimeMillis() + delayMillis;
        enqueueMessage(msg);
    }
    public void sendMessage(Msg msg) {
        msg.target = this;                    // 盖回程邮戳
        msg.whenMillis = System.currentTimeMillis();
        enqueueMessage(msg);
    }

    private void enqueueMessage(Msg msg) {
        looper.queue.enqueueMessage(msg);     // 投到绑定 Looper 的队列
    }

    public void dispatchMessage(Msg msg) {
        if (msg.callback != null) msg.callback.run();   // post 的
        else handleMessage(msg);                        // sendMessage 的
    }

    protected void handleMessage(Msg msg) {}  // 子类重写
}
```

构造函数只做一件事：拿到 Looper 绑上。取不到就抛异常——子线程直接 `new MiniHandler()` 炸的就是这里，解法是先 `MyLooper.prepare()`。

## 六、Main：三个场景一次跑完

```java
public class Main {
    public static void main(String[] args) throws Exception {
        MyLooper.prepare();
        MiniHandler mainHandler = new MiniHandler();          // 绑主线程 Looper

        // 场景A：IO 线程干完活，post 回主线程（rx01 图纸导入同款结构）
        new Thread(() -> {
            sleep(300);                                       // 模拟拷贝图纸
            mainHandler.post(() ->
                System.out.println("[main] 拷贝完成 → deliverImportEvent()"));
        }).start();

        // 场景B：三个延时，验证排序
        mainHandler.postDelayed(() ->
            System.out.println("[main] 我是 600ms 的消息"), 600);
        mainHandler.postDelayed(() ->
            System.out.println("[main] 我是 200ms 的消息"), 200);
        mainHandler.post(() ->
            System.out.println("[main] 我是立即消息"));       // 插队到最前

        // 场景C：what=42 数据消息，匿名子类 handleMessage
        new MiniHandler() {
            @Override protected void handleMessage(Msg msg) {
                System.out.println("[main] handleMessage: what=" + msg.what + ", obj=" + msg.obj);
            }
        }.sendMessage(new Msg() {{ what = 42; obj = "hello"; }});

        mainHandler.postDelayed(() -> mainHandler.quitSafely(), 1500);  // 定时 quit
        System.out.println("[main] Looper.loop() 开始转了...");
        MyLooper.loop();
        System.out.println("[main] loop() 退出了");
    }
}
```

## 七、运行输出逐行验收

```text
[IO线程] 开始拷贝图纸...
[main] Looper.loop() 开始转了...
[main] 我是立即消息
[main] handleMessage: what=42, obj=hello
[main] 我是 200ms 的消息
[main] 拷贝完成 → deliverImportEvent()
[main] 我是 600ms 的消息
[main] 全部结束，quit
[main] loop() 退出了
```

| 行 | 验收点 |
| --- | --- |
| 我是立即消息 | 三条场景 B 消息里最先出——立即消息 when 最小，插到了队头 |
| 200ms 早于拷贝完成 | 200 < 300，排序正确：copy 在 t≈0 入队 when≈300，晚于 200 |
| 600ms 最后 | 队列按 when 递增派发 |
| what=42 输出 | callback 为 null 走了 `handleMessage()` 分支 |
| loop() 退出了 | 1500ms 的 quit 消息让 `next()` 返回 null，死循环善终 |

每个"竟然"的顺序，都是排序插入在起作用——这就是为什么它值得亲手写一遍。

## 八、作业

1. 给 `MiniHandler` 加 `removeCallbacks(Runnable r)`：遍历链表摘节点。注意被删的是队头时怎么改 `head`。
2. 把 `enqueueMessage` 的返回值和 `next()` 的等待逻辑串起来：返回 true 时才立刻唤醒取件，否则不惊动（对应 AOSP 的 `needWake`，见 [03](03-对照-AOSP-源码.md)）。
3. 思考：两个线程同时 `enqueueMessage` 会怎样？我们的 Mini 版没加锁——真实版在哪一行补的？（03 篇 `synchronized` 小节）
