# 03 · IPC 机制：多进程与跨进程通信基础

《Android 开发艺术探索》第 2 章 · 更新于 2026-12-16

Android 默认给每个应用一个进程、一个主线程。但当你在 Manifest 里写下 `android:process`，同一个应用就有了多个进程——每个进程一套独立的虚拟机、独立的内存空间、**独立的静态区**。第 1 课证明过"对象会死，状态要跨越死亡"；这一章更进一步：**对象连见面都做不到，必须靠序列化穿过进程边界**。

对应实验：[lab/](lab/) `c2` 包。日志 tag `IPC`（Application 创建）+ `LifeCycle`（Activity 生命周期，PID 列可区分进程）。

## 1. 多进程模式

Manifest 里给组件加 `android:process` 即可：

| 写法 | 效果 | 完整进程名 |
| --- | --- | --- |
| `:remote`（冒号前缀） | 当前应用的**私有**进程，其他应用不能与它共用 | `com.zhao.artexplore:remote` |
| `com.example.shared`（完整包名） | **全局共享**进程：相同 UID 和签名的应用可以跑在同一个进程里 | 原样 |

实验 E15 的机制：两个 Activity 分别跑在默认进程和 `:remote` 进程，互跳时观察三件事——Application 被创建几次、静态计数器是否延续、日志 PID 是否不同。

## 2. 多进程的代价（书 2.1.2 的四大问题）

多进程不是免费的，本质都是同一个原因：**不同进程运行在不相关的虚拟机里**。

| 问题 | 表现 | 原因 |
| --- | --- | --- |
| 静态成员/单例完全失效 | A 进程写的 static，B 进程读不到 | 两份内存，两份静态区 |
| 线程同步机制失效 | 锁不住 | 锁的是本进程内的对象，两边锁的不是同一把 |
| SharedPreferences 可靠性下降 | 并发写可能丢数据 | 底层是 XML 文件，两个进程各自缓存+写回 |
| Application 多次创建 | 每个进程一个 Application | 组件化初始化逻辑会被执行 N 次 |

实用推论：需要进程间共享的状态，要么走跨进程通信（本章主线），要么放进程外存储（文件/数据库/网络）。判断某个组件该不该开多进程，先问"它要共享多少状态"。

E15 的实机画面就是上表第一行（静态失效）的标本：进程 A 把计数加到 3，跳到 `:remote` 进程的 B 页，计数显示 0。

![E15 进程 B 的实机画面：标题那句"读的是 A 写的吗？"答案是——读不到。两个虚拟机两份静态区，A 的 3 和 B 的 0 各自成立](img/e15-进程B静态计数归零.png)

对照日志更完整：两条 `Application onCreate`（pid=3917 主进程 / pid=4173 `:remote`）各自打着"静态计数=第1次"——四大问题里的"Application 多次创建"同时被这张图和日志证明。

## 3. 序列化：跨进程数据的两种打包方式

**Serializable**（Java 原生）：`ObjectOutputStream` 全自动打包，类标记 `Serializable` 即可。三个细节：
- `serialVersionUID`：类的"版本号"，写进字节流；读回时不一致直接抛 `InvalidClassException`。不写的话由 JVM 按类结构算一个——类一改版本号就变，旧的持久化数据解不开。显式声明 = 自己掌管兼容性。
- `transient`：标记"这个字段不参与序列化"。
- **静态变量不序列化**——它属于类不属于对象。

**Parcelable**（Android 原生）：手写的二进制协议——`writeToParcel` 按顺序写字段，`CREATOR.createFromParcel` 按**完全相同的顺序**读回。没有反射、没有元数据，这就是它快的全部秘密：代价是每个类都要手写两端协议，顺序一旦错位就是垃圾数据。

| | Serializable | Parcelable |
| --- | --- | --- |
| 实现成本 | 极低（标记接口） | 高（手写协议） |
| 内存开销 | 大（携带类元数据） | 小（纯二进制） |
| 适用场景 | 持久化存储、网络传输 | Intent/Bundle 内存传递、AIDL |
| 使用范围 | Java 通用 | Android 专用 |

结论（书 2.2.2 + 实践共识）：**内存传递用 Parcelable，持久化和网络用 Serializable**。E16 会实测两者体积差。

![E16 实机：同一本书两种打包——Serializable 132 字节、Parcelable 116 字节，两次回读均为《深入理解Java虚拟机》/129.0，说明两套协议两端都已对齐](img/e16-序列化对比结果.png)

读图的两个要点：① "回读完整"不是理所当然的——E16 第一版 `writeToParcel` 是空协议，回读是空书，补全协议后才有这张图；② 116 比 132 只小 12%，因为实验走 `writeParcelable` 会额外写类名字符串——若按 AIDL 底层裸协议直写（writeString+writeDouble），这个对象只要约 32 字节，两种方案的差距本质就是"要不要背元数据"。

## 4. 六种 IPC 方式总览（书 2.3 全景，细节随实验展开）

| 方式 | 优点 | 缺点 | 适用场景 |
| --- | --- | --- | --- |
| Bundle | 简单 | 只能传 Bundle 支持的类型 | 四大组件的进程间传值 |
| 文件共享 | 简单、无大小限制 | 不实时、并发读写出错 | 无并发、低实时要求（SP 注意多进程不可靠） |
| Messenger | 支持一对多串行通信 | 串行处理、不能跨进程调方法（只传消息） | 低并发消息传递 |
| AIDL | 功能强、支持并发和回调 | 使用略复杂、需处理线程同步 | 一对多进程通信、定义接口 |
| ContentProvider | 天然跨应用、数据源访问统一 | 大量数据读写慢 | 跨应用数据共享 |
| Socket | 无进程限制、可跨设备 | 实现繁琐 | 网络通信、跨设备 |

Messenger 本质是基于 AIDL 的封装（它的 IMSessenger 就是一个 AIDL 接口），单线程串行是特性不是缺陷——天然线程安全。AIDL 是本章实验重头戏（E18）。

## 5. Binder 一句话

对应用层开发者，Binder 是"系统帮你搭好的中间人"：客户端拿到服务端 Binder 的代理，调用代理方法 → 驱动层（`/dev/binder`）转发 → 服务端执行 → 结果送回。底层 `mmap` 机制把传统 IPC 的"两次拷贝"优化成"一次拷贝"。应用层先会**用**（AIDL），原理留到《深入理解 Android 卷 I》的 Framework 视角补齐。

## 6. 实验清单

| # | 操作 | 预测要点 | 验证 |
| --- | --- | --- | --- |
| E15 | A（默认进程）计数到 3 → 跳转 B（`:remote` 进程） | B 的静态计数归零；Application onCreate 出现两次、PID 不同 | ✅ B 读到 0；IPC 日志两条 onCreate（pid=3917 主进程 / pid=4173 `com.zhao.artexplore:remote`），静态计数各自"第1次"；task32 不变 |
| E16 | 序列化对比页运行 | Parcelable 体积小于 Serializable；回读数据完整 | ✅ 132 字节 vs 116 字节，回读均为"深入理解Java虚拟机 / 129.0"（协议补全后两端对齐） |
| E17 | Messenger 跨进程收发消息 | 消息串行到达，服务端可回信 | ✅ 客户端收到回信；日志 `binder 描述符=android.os.IMessenger`（证明 Messenger 基于 AIDL），服务端 pid=5770（:remote） |
| E18 | AIDL BookManager + 双向回调 | addBook/getBooks 跨进程可用，onNewBookArrived 能回调客户端 | ✅ 注册（监听数=1）、拉书单（深拷贝）、addBook（Binder 线程 7550 执行）、回调到达且 UI 经 Handler.post 刷新；回调线程名 `binder:7187_1/2` 即客户端 Binder 线程池本体 |
| E19 | BinderPool 连接池 | 一个 Service 承载多个业务 Binder | ✅ 一个连接（desc=IBinderPool）按编号承载 ICompute/ISecurityCenter；add=43 运行于 :remote 的 Binder 线程池；加密"艺术探索→艻朰掣紣"，解密回读原文（用户实现凯撒互逆） |

## 7. 面试自查清单

1. `:remote` 和完整包名进程名的区别？——私有 vs 全局共享（同 UID + 同签名）。
2. 开多进程后哪些东西会失效？——第 2 节四件套，根源一句话：独立虚拟机独立内存。
3. Application 会被创建几次？——每个进程一次；初始化逻辑要按进程名分发。
4. serialVersionUID 的作用？不写会怎样？——版本控制；不写则自动生成，类结构一变旧数据失效。
5. Parcelable 和 Serializable 怎么选？——内存传 Parcelable、存储/网络传 Serializable。
6. AIDL 支持哪些数据类型？——基本类型、String/CharSequence、List/Map（元素需支持）、自定义 Parcelable、Binder 引用、文件描述符；非基本类型要标 in/out/inout。
7. Messenger 和 AIDL 的关系？——Messenger 基于 AIDL，串行单线程，天然线程安全。

## 关联

- 《深入理解 Android 卷 I》：Binder 的 native 层（驱动、ServiceManager、mmap）在那边补齐，本课只负责"会用在应用层"。
- 第 1 课的血缘：onSaveInstanceState 的 key 配对 → Parcelable 的字段顺序配对，是同一条"协议两端必须对齐"的铁律。
