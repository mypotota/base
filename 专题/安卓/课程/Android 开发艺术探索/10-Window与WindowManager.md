# 10 · Window 与 WindowManager：没有爹的 View 是怎么上屏的

《Android 开发艺术探索》第 8 章 · 开始于 2026-12-17（随学习小节持续完善）

对应实验：[lab/](lab/) `c8` 包的 Window 实验台（`WindowLabActivity`）。

---

## 1. 三权分立：谁画、谁裁、谁合成（书 8.1 ~ 8.2）

### 开局矛盾：Toast 凭什么显示在屏幕上？

Toast、状态栏、软键盘、Dialog——它们都不是某个 Activity 布局树里的子 View，**凭什么能显示在屏幕上？** 如果让你来设计"添加一个顶层显示单元"的能力，你会放在哪？Android 的答案是：**Window 系统**，而且拆成一横一纵两层：

| 角色 | 进程 | 职责 | 类比 |
| --- | --- | --- | --- |
| **WMS**（WindowManagerService） | system_server | 裁决：每个窗口的 z 序、位置、大小、输入路由 | **法官** |
| **你的 app** | app 进程 | 每帧把 View 树**画进分配给自己的 Surface** | **画师** |
| **SurfaceFlinger** | 独立系统进程 | 每个 VSync 把所有窗口的画布**合成叠放上屏** | **装裱工** |

**赌局裁决："系统帮我绘制"——半对**。把"画"字拆成两级：

1. **View 的内容绘制 100% 在 app 进程**：WMS 和 app 隔着 Binder 墙，它连你的 View 树长什么样都不可见（回指 E32：RemoteViews 内容对工具不可见——进程边界就是认知边界）。归谬法两连：① WMS 拿不到你自定义 View（如 `PieDrawable`）的任何像素信息，拿什么画？② Toast 显示中 `force-stop` app 进程，Toast **立刻消失**而 WMS 活得好好的——像素随进程陪葬，证明像素的主人就是 app 进程。
2. **系统只负责"合成上屏"**：app 每帧往 Surface（**共享内存缓冲区**）里画，画完交出缓冲区；SurfaceFlinger 按 WMS 给的层级顺序叠起来推给屏幕。

Window 体系全景（`ViewRootImpl` 是 app 端真正的幕后总管，`WindowManager` 只是个代理壳子）：

![10 Window体系全景：app进程侧 Activity→PhoneWindow→WindowManager代理→WindowManagerGlobal三表→ViewRootImpl伪父容器；经Binder双通道(IWindowSession去程/IWindow回程)连到system_server的WMS裁决台(token校验/z序表/分配Surface)，SurfaceFlinger独立进程只认buffer合成上屏；底部标注绘制线与触摸线两条契约](img/10-Window体系全景.svg)

从上图可以看出三条旧线的汇合：第 4 章 measure/layout/draw 的 `draw()` 终点就是往 Surface 写像素；第 7 章 E38 的 VSync 帧驱动就是往 Surface 交画的**节拍器**；05 课事件分发三剑客的入口正是 WMS 转下来的触摸线。

### Window = 屏幕显示单元的"所有权凭证"（两端契约系列）

**Window 不是"一个 View"**，而是"屏幕上一块显示单元的所有权凭证"。`WindowManager.LayoutParams` 三大契约条款：

- **`type`**（我是谁）：`TYPE_APPLICATION`=2 等应用窗口 / 状态栏 / Toast / 悬浮窗各有层级编号，**z 序由 type 的层级表裁决**——Toast 能盖在别的应用上、悬浮窗要特殊权限，全是按 type 裁的；
- **`flags`**（我能干什么）：`FLAG_NOT_FOCUSABLE` 不抢焦点、`FLAG_NOT_TOUCH_MODAL` 点击穿透等；
- **`token`**（谁给我作保）：Activity 的 app token 就是身份凭证，**没有 token 或 token 不对 → WMS 直接拒之门外**，连匹配机会都没有——第 1 章"Manifest 组件登记"教训的跨章变体。

### `addView` 三部曲：一行代码背后的进程内 + 跨进程两幕

![10 addView三部曲：①进程内建岗 new ViewRootImpl并登记mViews/mRoots/mParams三表(x=100,y=240,type=2,token=0xabcd)；②跨进程报到 ViewRootImpl.setView→IWindowSession.addToDisplay，WMS先验token；③系统放行建WindowState入z序表、回传Surface、ViewRootImpl启动Choreographer帧循环——悬浮球此刻才真正出现在屏幕](img/10-addView三部曲.svg)

注意第①步的真相：**`wm.addView()` 返回时屏幕上还没有任何东西**——它只是在你的进程里建了 `ViewRootImpl` 并登记了三张表；真正"上屏"发生在②③跨进程握手完成后、`ViewRootImpl` 的第一次 `performTraversals()` 把 View 画进 Surface 时。

### `ViewRootImpl`：伪父容器（E41 的第一铁证）

Window 持有 View 的方式**不是普通 ViewGroup 父子关系**：`addView` 后 `view.parent` 是 **`ViewRootImpl`**——它根本不是 View，而是一个 `ViewParent` 接口的实现。这解释了两件旧事：

- 第 10 章预告伏笔：`checkThread()` 检查的不是"你会不会画"，而是"你是不是**创建这棵 View 树所有权**的线程"——检查就写在 `ViewRootImpl` 里；
- 第 4 章"UI 是快照不是数据源"系列新证据：布局树（`binding.root`）里找不到悬浮球，`binding.root.indexOfChild(ball) = -1`。

### E41 · 挂载一个"没有爹"的悬浮球（实验台第 1 节）

- **实验代码**：[WindowLabActivity.kt](lab/app/src/main/kotlin/com/zhao/artexplore/c8/WindowLabActivity.kt)（`mountBall` / `handleBallTouch` 拖动跟手 / `removeBall`）、[c8_window_lab.xml](lab/app/src/main/res/layout/c8_window_lab.xml)
- **先赌三件事再动手**：
  1. 悬浮球的 `parent` 会打印出谁？（普通 ViewGroup？DecorView？还是别的什么？）
  2. 拖动跟手时，光改 `params.x/y` 内存值球会动吗？必须调用哪个 API 才是"重新求裁"？
  3. ③重复移除会抛什么异常？（先写下来，跑完对照异常原文）
- **验证步骤**：
  1. 点「① 挂载悬浮球」→ 读状态栏 `parent` 打印与 `params: x/y/type`；
  2. 完成 TODO 后用手指拖球 → 观察状态栏"第 N 次裁决请求"与 `adb logcat -s WindowLab` 每帧 x/y；
  3. 点「② 移除」再点「③ 重复移除」→ 对照你赌的异常类型与真实异常原文。
- **实验状态**：✅ 已实机验证（2026-12-17，TODO 拖动跟手由用户实现——第一版把"位移差"当"新位置"填、且把 down 快照逐帧重置导致两种 delta 模式打架，球瞬移左上角，已逐行拆解修正）

挂载瞬间的铁证三连（实机 `WindowLab` 日志）：

```text
D/WindowLab: parent=android.view.ViewRootImpl        ← 伪父容器现身：不是 DecorView，也不是任何 ViewGroup
D/WindowLab: 是 DecorView 的子 View 吗？false         ← 球是 DecorView 的兄弟窗口，不在布局树里
D/WindowLab: params: x=262 y=630 type=2              ← dp(100)/dp(240) × 2.625 密度，与推演表分毫不差
```

WMS 侧同屏对账（`dumpsys window windows`）：`Window #7 Window{... u0 E41悬浮球}` 挂着自己的 `Surface ... HAS_DRAWN`——**画师进程和法官台账各执一份记录**，三权分立看得见摸得着。

下面看拖动结束的实机抓拍——蓝球已被拖到轨道右下方，状态栏记录整次拖动发起了 **42 次 `updateViewLayout` 裁决请求**（`x=262→634`、`y=630→1061` 逐帧递增，每帧一次跨进程求裁）：

![E41 实机：悬浮球拖动跟手后停在右下方，状态栏显示抬起时共发起 42 次 updateViewLayout 裁决请求，params 从 (262,630) 递增至 (634,1061)](img/e41a-悬浮球跟手42次裁决.png)

从上图可以确认"位置 vs 路程"的分工：`params` 列是球的**新位置**（快照 + 位移差），`delta` 列是手指**本帧路程**——delta 模式的绝对快照式一整次拖动共用一个 `downRaw` 参照物。

再看③重复移除爆出的真实异常原文——`IllegalArgumentException` 而非 NPE，且消息里带着 View 的"指纹串"：

![E41 实机：球移除后点③重复移除，状态栏爆出 java.lang.IllegalArgumentException: View=android.widget.TextView{4928998 V.ED..... ......I. 0,0-252,252} not attached to window manager](img/e41b-重复移除异常原文.png)

异常消息逐段拆解（`WindowManagerGlobal.findViewLocked` 找不到这个 View 时抛出）：

| 片段 | 含义 |
| --- | --- |
| `TextView{4928998 ...}` | 实例哈希指纹——你实机那颗球是 `fff0a77`，自动化复现这颗是 `4928998`，同一颗球两次人生（回指 E32 的 RemoteViews 指纹对比法） |
| `0,0-252,252` | 球在**自己窗口内**的 bounds：252px = 96dp × 2.625 密度，又一条与推演对账的实锤 |
| `not attached to window manager` | 它的 `ViewRootImpl` 已从 `WindowManagerGlobal` 三表摘除——移除时三表一起清，再移一次就找不到 |

### 认知误区沉淀：三种"状态栏"与"伪父容器"名字辨析（E41 批改）

用户第一版预测把三个角色混在一起了（"系统状态栏应该是 DecorView 或者 ViewGroupImpl，App 里的状态栏应该是 ViewGroup"），实机对账后澄清：

| 名称 | 是什么 | parent 是谁 |
| --- | --- | --- |
| **系统状态栏** | SystemUI 进程的**独立窗口**（`TYPE_STATUS_BAR=2000`，最高层级之一） | 它压根没有 DecorView，也不在你的布局树里——第 8 章后文 Window 类型表的主角 |
| 实验页的"状态栏"（`tvWindowStatus`） | 普通布局树里的 TextView | `LinearLayout`（普通 ViewGroup 父子） |
| **悬浮球**（窗口根 View） | 一个窗口的 View 树根 | **`ViewRootImpl`**——实现 `ViewParent` 接口但**不是 View**，故称"伪父容器" |

顺手沉淀两个自动化观察：① 窗口 `frame=[262,693][514,945]` 比 `params y=630` 多出的 **63px 是系统状态栏 inset**——`x/y` 是相对窗口区域的逻辑值，`dumpsys` 的 frame 才是屏幕绝对值；② `uiautomator dump` **看不到悬浮球**（只 dump 活动窗口）——再次印证"进程/窗口边界就是认知边界"（E32 同款教训）。

---

## 2. Window 类型与权限：层级表与三道门禁（书 8.2）

`addView` 能否进门，不是单一检查，而是 WMS 手里的**三道门禁**依次过闸：

| 门禁 | 检查什么 | 不过的后果 |
| --- | --- | --- |
| ① type 合法性 | 窗口类型是否存在于层级表（应用窗口 1~99 / 子窗口 1000~1999 / 系统窗口 2000+） | 直接拒绝 |
| ② token 对账 | `params.token` 是否是 WMS 台账上的有效凭证（Activity 的 app token / 窗口 token） | `BadTokenException: token null is not valid...` |
| ③ 权限裁决 | 该 type 需要的权限（如系统窗口需 `INTERNAL_SYSTEM_WINDOW`，仅系统 uid 持有） | `BadTokenException: permission denied for window type 2000` |

**z 序由 type 的层级表决定**：`TYPE_APPLICATION(2)` < `TYPE_STATUS_BAR(2000)` < 弹窗类等——悬浮窗能盖普通应用、状态栏永远压顶，全是查这张表，app 自己说了不算。

### E42 · 挑战系统级窗口：`TYPE_STATUS_BAR(2000)` 被拒现场（实验台第 2 节）

- **实验代码**：[WindowLabActivity.kt](lab/app/src/main/kotlin/com/zhao/artexplore/c8/WindowLabActivity.kt)（`challengeStatusBarMount`）
- **实验设计**：同一颗球、同一个 token，只把 `type` 从 `TYPE_APPLICATION(2)` 升级到 `TYPE_STATUS_BAR(2000)`——单变量挑战，赌"放行霸屏"还是"拒之门外"。
- **实验状态**：✅ 已实机验证（2026-12-17）：**拒绝**（用户赌对）。异常原文：

```text
E/WindowLab: android.view.WindowManager$BadTokenException:
    Unable to add window android.view.ViewRootImpl$W@d6e777b -- permission denied for window type 2000
```

实机抓拍——红球从未出现在屏幕上（`addView` 在跨进程握手阶段就被弹回，根本没有机会走进帧循环）：

![E42 实机：点④挑战 TYPE_STATUS_BAR 后状态栏显示「挑战被拒 ✅ 异常类型 android.view.WindowManager$BadTokenException 原文 Unable to add window -- permission denied for window type 2000」，红球未出现](img/e42a-挑战2000被拒.png)

- **异常消息逐段拆解**：
  - **`BadTokenException` 却不是 token 的错**：token 全程合法（E41 刚用它成功挂过球）——它其实是"**门禁失败家族**"的总异常名，②token 失败和③权限失败都抛它，靠 message 区分。面试只答"token 错"会丢分；
  - **`ViewRootImpl$W@d6e777b`**：报错对象是 `ViewRootImpl` 的内部类 `W` 实例——这就是**回程通道 `IWindow` 的 Binder 桩**！全景图里"WMS→app 的回调"通道，实体就是它；
  - **`permission denied for window type 2000`**：第③道门禁——`TYPE_STATUS_BAR` 需要 `INTERNAL_SYSTEM_WINDOW` 权限，只有系统 uid（1000）持有，三方应用（本例 uid=10206）在 `addWindow` 阶段直接被弹回。
