# 03 对照 AOSP 源码

交互式学习整理 · 更新于 2026-12-14 · 前置：[01 全景](01-消息机制全景.md)、[02 Mini 实现](02-亲手实现-Mini-Handler.md)

Mini 版写完跑通后，逐段对照 AOSP 真源码。四个源文件已在 [lab/aosp/](lab/aosp/)（main 分支，2026-12 拉取，Apache-2.0），本文所有行号以 `lab/aosp/` 里的文件为准，可直接打开跟读。

## 〇、对照总表

| Mini | AOSP | 位置 |
| --- | --- | --- |
| `MyLooper.prepare()` | `Looper.prepare()` | Looper.java:122-127 |
| `MyLooper.loop()` | `Looper.loop()` → `loopOnce()` | Looper.java:304-332 |
| `MiniHandler()` 构造器 | `Handler` 构造器 | Handler.java:218-238 |
| `post / postDelayed` | `post()` / `sendMessageDelayed()` | Handler.java:438-440 / 705-710 |
| `sendMessage()` 盖 target 邮戳 | `enqueueMessage()` | Handler.java:782-791 |
| `dispatchMessage` | `dispatchMessage()` | Handler.java:101-112 |
| `queue.enqueueMessage()` | `MessageQueue.enqueueMessage()` | MessageQueue.java:633-704 |
| `queue.next()` | `MessageQueue.next()` | MessageQueue.java:371-452 |
| `new Msg()` | `Message.obtain()` 对象池 | Message.java:162-174 |

```mermaid
flowchart LR
    subgraph Mini["Mini 五件套"]
        direction LR
        mH["MiniHandler"]
        mL["MyLooper"]
        mQ["MessageQueue"]
        mMsg["Msg"]
    end
    subgraph AOSP["AOSP 四件（lab/aosp/）"]
        direction LR
        aH["Handler.java<br/>1060 行"]
        aL["Looper.java<br/>601 行"]
        aQ["MessageQueue.java<br/>1377 行"]
        aMsg["Message.java<br/>675 行"]
    end
    mH -.->|dispatchMessage 三级优先| aH
    mL -.->|prepare / loop / ThreadLocal| aL
    mQ -.->|排序插入 + needWake + nativePoll| aQ
    mMsg -.->|信封字段 + obtain 对象池| aMsg
```

## 一、Looper：prepare 与 loop

**prepare（Looper.java:122-127）**——和 Mini 版逐句对应：

```java
public static void prepare() {
    prepare(true);                        // → 内部:
    // sThreadLocal.set(new Looper(quitAllowed));
}   // Mini: sThreadLocal.set(new MyLooper())
```

重复 prepare 的防线也一模一样（`:105` `throw new RuntimeException("Only one Looper may be created per thread")`）。主线程的 `prepareMainLooper()`（`:137-145`）多做了两件事：prepare + `sMainLooper` 缓存 + 禁止再 quit，然后 `ActivityThread.main()` 才敢调 `loop()`。

**loop（Looper.java:304-332）**——现代版把单轮循环抽成了 `loopOnce()`：

```java
public static void loop() {
    final Looper me = myLooper();                     // Mini: MyLooper me = myLooper()
    if (me == null) throw new RuntimeException("No Looper; Looper.prepare() wasn't called");
    ...
    for (;;) {
        if (!loopOnce(me, ident, thresholdOverride)) {
            return;                                   // Mini: if (msg == null) return
        }
    }
}
```

`loopOnce()` 里核心三步与 Mini 完全同构：`queue.next()` 取件 → `msg.target.dispatchMessage(msg)` 派发 → `msg.recycleUnchecked()` 回收（Mini 没做的，见第六节对象池）。

## 二、Handler：构造、寄信、派发

**构造器（Handler.java:218-238）**：

```java
public Handler(@Nullable Callback callback, boolean async) {
    ...
    mLooper = myLooper();                          // Mini: this(MyLooper.myLooper())
    if (mLooper == null) {                         // :229-233
        throw new RuntimeException(
            "Can't create handler inside thread " +
            "that has not called Looper.prepare()");
    }
    mQueue = mLooper.mQueue;
    mCallback = callback;
    mAsynchronous = async;
}
```

那句著名异常的原文出处就在 `:229-233`——Mini 版只是把它抄短了。

**post 的真相（Handler.java:438-440、980-984、994-996）**：

```java
public final boolean post(Runnable r) {
    return sendMessageDelayed(getPostMessage(r), 0);
}
// getPostMessage (:980-984):
private static Message getPostMessage(Runnable r) {
    Message m = Message.obtain();
    m.callback = r;              // Runnable 装进 callback 字段
    return m;
}
// handleCallback (:994-996):
private static void handleCallback(Message message) {
    message.callback.run();
}
```

**时间基准（Handler.java:705-710）**——一个 Mini 版没暴露的坑：

```java
public final boolean sendMessageDelayed(Message msg, long delayMillis) {
    ...
    return sendMessageAtTime(msg, SystemClock.uptimeMillis() + delayMillis);
}
```

见下方洞察①。

**enqueueMessage（Handler.java:782-791）**——盖邮戳的地方：

```java
private boolean enqueueMessage(@NonNull MessageQueue queue, Message msg, long uptimeMillis) {
    msg.target = this;                 // 回程地址 = 我
    msg.workSourceUid = ThreadLocalWorkSource.getUid();
    if (mAsynchronous) msg.setAsynchronous(true);
    return queue.enqueueMessage(msg, uptimeMillis);
}
```

**dispatchMessage（Handler.java:101-112）**——三级优先，一字未改的教科书：

```java
public void dispatchMessage(@NonNull Message msg) {
    if (msg.callback != null) {                    // ① post 的 Runnable
        handleCallback(msg);
    } else {
        if (mCallback != null) {                   // ② 构造时传的 Callback
            if (mCallback.handleMessage(msg)) return;
        }
        handleMessage(msg);                        // ③ 子类重写的
    }
}
```

```mermaid
flowchart TD
    S["dispatchMessage(msg)<br/>Handler.java:101"] --> C1{"msg.callback != null?"}
    C1 -- 是 --> R1["handleCallback<br/>msg.callback.run()  :994"]
    C1 -- 否 --> C2{"mCallback != null?  :105"}
    C2 -- 是且返回true --> R2["mCallback.handleMessage(msg)"]
    C2 -- 否或false --> R3["handleMessage(msg)  :110<br/>(空实现，子类重写)"]
```

## 三、MessageQueue：排序插入的工业版

**enqueueMessage（MessageQueue.java:633-704）**。核心骨架，重点行加了注释：

```java
boolean enqueueMessage(Message msg, long when) {
    if (msg.target == null) throw new IllegalArgumentException("Message must have a target.");
    synchronized (this) {                          // ← Mini 版没补的锁!
        if (msg.isInUse()) throw ...;
        if (mQuitting) { ... return false; }

        msg.markInUse();
        msg.when = when;
        Message p = mMessages;                     // ← Mini: cur = head
        boolean needWake;
        if (p == null || when == 0 || when < p.when) {
            msg.next = p;
            mMessages = msg;                       // ← Mini: msg.next = head; head = msg
            needWake = mBlocked;                   // ← Mini: return true
        } else {
            needWake = mBlocked && p.target == null && msg.isAsynchronous();
            Message prev;
            for (;;) {                             // ← Mini: while (cur != null && cur.whenMillis <= msg.whenMillis)
                prev = p;
                p = p.next;
                if (p == null || when < p.when) break;   // 严格 < = 同时间先来后到
            }
            msg.next = p;
            prev.next = msg;                       // ← Mini: pre.next = msg; msg.next = cur
        }
        if (needWake) nativeWake(mPtr);            // 唤醒沉睡的取件线程
    }
    return true;
}
```

与你写的版本对照——**五行核心完全同构**：

| 你的实现 | AOSP | 语义 |
| --- | --- | --- |
| `cur = head` 起步 | `p = mMessages` | 从队头扫 |
| `cur.whenMillis <= msg.whenMillis` 走 | `p == null \|\| when < p.when` 停 | 找第一个更晚的节点（同为同时间让路） |
| `msg.next = head; head = msg` | `msg.next = p; mMessages = msg` | 插队头 |
| `pre.next = msg; msg.next = cur` | `msg.next = p; prev.next = msg` | 插中间（先接自己，再接别人） |
| `return true / false` | `needWake` + `nativeWake` | 队头变了才唤醒（见洞察②） |

**next()（MessageQueue.java:371-452）**——Mini 版只是"没到点就等"，真版在 native 层睡觉：

```java
Message next() {
    ...
    for (;;) {
        nativePollOnce(mPtr, nextPollTimeoutMillis);   // :387 核心：睡觉/等唤醒
        synchronized (this) {
            final long now = SystemClock.uptimeMillis();
            Message prevMsg = null;
            Message msg = mMessages;
            if (msg != null && msg.target == null) {   // :394 同步屏障，跳过找异步消息
                ...
            }
            if (msg != null) {
                if (now < msg.when) {                  // :402 队头没到点
                    nextPollTimeoutMillis =
                        (int) Math.min(msg.when - now, Integer.MAX_VALUE);
                } else {
                    ... return msg;                    // 到期，取走
                }
            }
            if (mQuitting) {                           // :436 dispose + return null
                return null;                           // Mini: queue.next() 返回 null 退出
            }
            ... IdleHandler ...                        // :444 队列空时的"闲活"
        }
    }
}
```

`nativePollOnce` 的第二个参数就是"睡多久"：

| 值 | 含义 |
| --- | --- |
| `0` | 立刻检查，别睡 |
| `> 0` | 睡到队头消息的 when（最多 Integer.MAX_VALUE） |
| `-1` | 无限期睡，直到有人 `nativeWake` |

```mermaid
flowchart TD
    N["next() 循环一轮"] --> P["nativePollOnce(timeout)<br/>0: 立即 / 正数: 定时 / -1: 无限"]
    P --> C{"队头到点了?"}
    C -- 是 --> R["返回队头消息"]
    C -- 否 --> T["timeout = 队头.when - now<br/>继续睡"]
    N2["enqueueMessage 入队<br/>且队头被更换"] --> W["nativeWake<br/>提前叫醒"]
    Q["quit()"] --> X["next() 返回 null<br/>loop() 退出"]
```

## 四、Message：obtain 对象池

Mini 版 `new Msg()` 每次新造对象；真 App 每秒成百上千条消息，GC 会受不了。AOSP 的 `Message.obtain()`（Message.java:162-174）维护一个全局回收链：

```java
public static Message obtain() {
    synchronized (sPoolSync) {
        if (sPool != null) {              // 池里有存货
            Message m = sPool;
            sPool = m.next;               // 摘链头
            m.next = null;
            m.flags = 0;                  // 清"使用中"标志
            sPoolSize--;
            return m;
        }
    }
    return new Message();                 // 池空才 new
}
```

消息处理完后 `recycleUnchecked()`（`:333`）清空字段、挂回池头，池上限 `MAX_POOL_SIZE = 50`。整条链就是一个"以 next 指针串联的空闲栈"：

```text
obtain() 取走链头              recycle() 挂回链头
sPool: [B]→[A]→null            sPool: [C]→[B]→[A]→null
  ↓ 取出 B                        ↑ C 用完回池
```

## 五、三个深度洞察

**① `uptimeMillis`，不是 `currentTimeMillis`**（Handler.java:705）。`currentTimeMillis` 是墙上时钟——用户手动改时间、NTP 校时都会跳变，`postDelayed(600)` 可能瞬间"过期"或"永不到期"。`uptimeMillis` 只算开机以来的毫秒数（不含深睡），单调递增，永不回拨。凡"延时多久"的计时都用单调时钟，这是通用工程原则（Java 的 `System.nanoTime()`、Go 的 `time.Monotonic` 同理）。Mini 版用 `currentTimeMillis` 是简化，但这个坑要记住。

**② `needWake` 的语义 = 你写的 `return true/false`**。Mini 版返回值没有消费者，但语义已经在那里：**只有队头被更换才需要唤醒取件线程**。插中间/队尾时，取件线程本来就要睡到旧队头的 when——更晚的新消息不影响它的闹钟，硬唤醒只会浪费一次 CPU。AOSP 用 `needWake = mBlocked` 表达同一件事，最后统一 `nativeWake(mPtr)`。你的直觉版就是它的雏形。

**③ 经典 MessageQueue 正在被重写**。main 分支已把原文件移入 `LegacyMessageQueue/`，同目录并列着 `ConcurrentMessageQueue/`、`LockedMessageQueue/`、`CombinedMessageQueue/`、`SemiConcurrentMessageQueue/` 等并发重构实验。排序链表 + 单锁的老设计语义不变，但"怎么在多核下更高效地等/醒"是框架组正在攻的问题。学经典实现依然是对的入口——所有新变体都还在用同一套 `when` 排序 + 消息派发协议。

## 六、Mini 版刻意省掉的东西

| 真版机制 | 作用 | 建议了解时机 |
| --- | --- | --- |
| `synchronized (this)` | 多线程入队/出队互斥 | 并发入门后回头圈 :636 |
| 同步屏障（target==null 的消息） | 绘制消息插队，VSync 前置 | 已亲手实现，见 [04](04-同步屏障与异步消息.md) |
| 异步消息 + `setAsynchronous` | 屏障期间仍可执行的消息 | 同上 |
| IdleHandler | 队列空时干杂活（如 GC 触发） | 性能优化时 |
| `Message.obtain` 池 | 免 GC | 写高频消息时 |
| 消息分发日志/观测 | trace 调试 | 排 ANR 时 |

## 七、排查与实测记录

- 拉源码时 `curl android.googlesource.com` 多次 exit 56（连接中断）；refs/heads/main 的旧路径 404 后发现 main 分支已重构目录，`MessageQueue.java` 实际位于 `core/java/android/os/LegacyMessageQueue/`，`format=TEXT + base64 -d` 成功。教训：AOSP 路径会重构，先抓目录列表再定文件路径。
- Mini 与 AOSP 的执行顺序完全一致（02 篇验收表），说明排序插入语义没写歪；差异集中在"等待策略"（Mini 忙等 vs 真版 epoll 休眠）与"线程安全"（无锁 vs synchronized）两处工业化补齐。

## 进阶方向

同步屏障 → Choreographer/VSync → IdleHandler → HandlerThread 与 IntentService 的取舍 → Handler 内存泄漏（匿名内部类持有外部 Activity）。这些在 01 篇的四角色模型上都能推导，不用重学。
