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

---

## 3. token 的出生证明与 Dialog 的双 context 分叉（书 8.2.4）

**经典实验**：`Dialog(this).show()` 正常弹出；`Dialog(applicationContext).show()` 崩溃。实测（API 36）与书一致，异常原文：

```text
E/WindowLab: android.view.WindowManager$BadTokenException:
    Unable to add window -- token null is not valid; is your activity running?
```

### token 的出生证明链（源码实证，android-36）

1. **AMS 颁证**：第 1 章启动流程里，`ActivityThread.handleLaunchActivity` → `Activity.attach(appToken, ...)`——AMS 把本 Activity 的 `ActivityRecord` token（Binder 对象）递进来；
2. **存证**：[Activity.java:9083](lab/../) `mWindow.setWindowManager((WindowManager)context.getSystemService(...), mAppToken, ...)` → `Window.setWindowManager` 把它写进 `mAppToken` 与 `mWindowAttributes.token`（E41 里我们手动填的 `window.attributes.token` 就是它）；
3. **出示**：WMS 门禁②对账的就是这个 token。

### Dialog 的双 context 分叉（为什么只有一个能过闸）

分叉点不在 Dialog 本身，而在**拿 WindowManager 的方式**：

| 环节 | ⑤ `Dialog(this)` | ⑥ `Dialog(applicationContext)` |
| --- | --- | --- |
| `getSystemService(WINDOW_SERVICE)` | **Activity 重写了它**（`Activity.java:7890-7891`：`if (WINDOW_SERVICE.equals(name)) return mWindowManager`）——返回**绑定 Activity PhoneWindow 的 WindowManager**（`parentWindow != null`） | Application → ContextWrapper → `SystemServiceRegistry:852` `new WindowManagerImpl(ctx)`——**`parentWindow = null`** |
| `show()` → `WindowManagerGlobal.addView` | `:400` `parentWindow.adjustLayoutParamsForSubWindow(wparams)` **执行** | `:400` 跳过（无 parent） |
| token 补齐（`Window.java:931-932`） | `wp.token = mContainer == null ? mAppToken : mContainer.mAppToken`——从 **Activity PhoneWindow 继承 `mAppToken`** | 没人补 → **token 保持 null**（`Dialog.java:217` 构造时传的就是 null） |
| WMS 门禁② | token 有效 → **通过**，弹出 ✅ | `ADD_BAD_APP_TOKEN` → `ViewRootImpl:1687-1691` 抛 **BadTokenException** 💥 |

⑤ 对照组实机留影——空 Dialog 正常弹出，且插桩日志显示 `window.token=android.os.BinderProxy@1a4758d`（**非空！**token 在 addView 路径上被 `adjustLayoutParamsForSubWindow` 从 Activity 继承）：

![E43⑤ 实机：Dialog(Activity) 弹出小空窗，状态栏显示 show 成功且 window.token=android.os.BinderProxy@1a4758d 非 null](img/e43a-Dialog-Activity对照组正常弹出.png)

⑥ 挑战组实机留影——token 全程 null，`show()` 被自家 try/catch 拦下，异常原文与经典消息一字不差：

![E43⑥ 实机：Dialog(applicationContext) 弹窗被拒，状态栏显示 BadTokenException: Unable to add window -- token null is not valid; is your activity running?](img/e43b-Dialog-appContext-token-null异常.png)

- **书的解法（8.2.4）**：非 Activity context 创建 Dialog，需改 `TYPE_APPLICATION_OVERLAY(2038)` 并申请 `SYSTEM_ALERT_WINDOW` 权限——本质是绕开门禁②，改走"系统级悬浮窗"的门禁③；绝大多数场景**直接传 Activity** 才是正解。
- **与 E42 汇合成一线**：同一个 `BadTokenException`，E42 是"权限分支"（`permission denied for window type 2000`），E43 是"token 分支"（`token null is not valid`）——异常名相同，门禁不同，看 message 区分。

### 三大契约条款的分工（费曼检验沉淀）

> **token 管你从哪来（身份证/来源担保）· type 管你在哪一层（门牌号/z 序层级）· flags 管你自己的开关（房间规矩）。**

易混点：**"防止第三方盖住系统组件"是 type 层级表 + 门禁③权限的职责，不是 flags**——flags 全家（`FLAG_NOT_FOCUSABLE`/`NOT_TOUCH_MODAL`…）都只开关**这一个窗口自身**的行为，管不了跨应用的层级压制。

---

## 4. 生产实践与面试高频避坑清单（书第 8 章全景提炼）

| 避坑项 | 踩坑现象与根因 | 生产标准解法 |
| --- | --- | --- |
| **1. `BadTokenException` 两大分支** | ②token 分支：applicationContext 建 Dialog（E43）/ **Activity 已 finish 后才 `show()` Dialog**（token 对应的 app 已退出）；③权限分支：三方应用用系统窗口 type（E42） | Dialog 一律传 Activity context；show 前判 `isFinishing()/isDestroyed()`；真悬浮窗走 `TYPE_APPLICATION_OVERLAY` + `SYSTEM_ALERT_WINDOW` |
| **2. 重复 `removeView`** | 同一 View 移除两次 → `IllegalArgumentException: not attached to window manager`（三表已清，E41 实锤） | 封装悬浮窗时判 `view.isAttachedToWindow` 或持有 mounted 标志位 |
| **3. 跨线程更新窗口** | 子线程调 `view.setLayoutParams` / `updateViewLayout` → `CalledFromWrongThreadException`——**`checkThread()` 检查的是"ViewRootImpl 的所有权线程"，不是画图能力**（本章伏笔回收） | 窗口操作统一切回创建线程（`post` / Handler 主线程） |
| **4. 坐标系陷阱** | `params.x/y` 是相对显示区的**逻辑坐标**，`dumpsys` frame 含状态栏 inset（E41 实测差 63px）；直接拿 `getRawX()` 当窗口内坐标会跳变 | 拖拽用"raw − down 快照"delta 模式（E41 TODO）；判断落点用 `getLocationOnScreen` 对齐坐标系 |
| **5. `updateViewLayout` 不调 = 内存自嗨** | 只改 `params.x/y` 屏幕纹丝不动（E41 反例实测） | 每次改 LayoutParams 后必须跨进程提交 WMS 重裁决 |
| **6. View 动画 vs 窗口位置** | E36 影像陷阱的窗口层版本：窗口的屏幕位置由 WMS 裁决，View 动画的 `Transformation` 矩阵骗不过它 | 想挪窗口本体：改 `LayoutParams.x/y` + `updateViewLayout`，而非给根 View 播动画 |
