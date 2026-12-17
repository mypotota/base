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

- **实验代码**：[WindowLabActivity.kt](lab/app/src/main/kotlin/com/zhao/artexplore/c8/WindowLabActivity.kt)（`mountBall` / `handleBallTouch` 的 TODO / `removeBall`）、[c8_window_lab.xml](lab/app/src/main/res/layout/c8_window_lab.xml)
- **先赌三件事再动手**：
  1. 悬浮球的 `parent` 会打印出谁？（普通 ViewGroup？DecorView？还是别的什么？）
  2. 拖动跟手时，光改 `params.x/y` 内存值球会动吗？必须调用哪个 API 才是"重新求裁"？
  3. ③重复移除会抛什么异常？（先写下来，跑完对照异常原文）
- **验证步骤**：
  1. 点「① 挂载悬浮球」→ 读状态栏 `parent` 打印与 `params: x/y/type`；
  2. 完成 TODO 后用手指拖球 → 观察状态栏"第 N 次裁决请求"与 `adb logcat -s WindowLab` 每帧 x/y；
  3. 点「② 移除」再点「③ 重复移除」→ 对照你赌的异常类型与真实异常原文。
- **实验状态**：⏳ 待实机验证（TODO 拖动跟手由用户实现）
