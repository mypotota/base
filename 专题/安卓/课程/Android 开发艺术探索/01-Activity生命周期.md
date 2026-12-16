# 01 · Activity 生命周期：正常与异常

《Android 开发艺术探索》第 1 章 · 上 · 更新于 2026-12-15

Activity 在 Android 里有两个身份：**用户视角的页面**，和**系统视角的交互组件**（AMS 通过 IPC 控制它的生死）。生命周期回调是这两个身份之间唯一的接口——系统在合适的时机通知你，你负责保存/释放资源。理解生命周期的本质，就是理解"系统为什么必须在这个时机通知我"。

对应实验：[lab/](lab/) 工程 `ArtExplore`，`com.zhao.artexplore.c1` 包。运行后用 `adb logcat -s LifeCycle` 观察日志，日志格式为 `[场景#实例哈希] 回调名`。

## 1. 正常情况：七个回调

| 层级含义 | 回调 | 职责 | 配对 |
| --- | --- | --- | --- |
| 创建 | onCreate | 初始化视图、绑定数据。含 `savedInstanceState` 参数（重建时非空） | onDestroy |
| 可见 | onStart | 页面即将可见 | onStop |
| 可交互 | onResume | 页面到前台、获得焦点 | onPause |
| 失焦 | onPause | 页面失去焦点但仍部分可见。**必须轻快**（旧页面不 resume，新页面就不显示） | onResume |
| 不可见 | onStop | 页面完全不可见。可做稍重的释放 | onStart |
| 销毁 | onDestroy | 最终清理（EventBus 解绑、广播注销等） | onCreate |

onRestart 不在配对里：它只在"onStop 之后又回到可见"时出现，相当于 `onStart` 的前置提示。

三个必须内化的契约：

1. **super 必须先调**。Framework 在 super 里登记组件状态（Android 源码里 `performCreate` 系列方法），漏调或不先调直接崩溃（`SuperNotCalledException`）。
2. **onPause 与 onStop 的分界是"是否完全被遮挡"**，不是"是否失去焦点"。
3. **旧页面先 onPause，新页面完全显示后旧页面才 onStop**（`A.onPause → B.onCreate → B.onStart → B.onResume → A.onStop`）。因为 onStop 的语义是"完全不可见"，新页面过渡动画完成前 A 还有可能看见。

## 2. 典型场景序列（先预测，再跑实验验证）

实验入口：首页 → 第 1 章 → Activity A。

| # | 场景 | 预期日志序列（A=主实验台，B=普通，C=透明） | 验证要点 |
| --- | --- | --- | --- |
| E1 | 启动 A | A.onCreate → A.onStart → A.onResume | savedInstanceState 为 null |
| E2 | A → B | **A.onPause** → B.onCreate → B.onStart → B.onResume → **A.onStop** | 旧先停出新；B 不透明时 A 走到 onStop |
| E3 | B 按返回 | B.onPause → A.onRestart → A.onStart → A.onResume → B.onStop → B.onDestroy | 走 onRestart 而不是 onCreate |
| E4 | A → C（透明） | A.onPause → C.onCreate → C.onStart → C.onResume | **A 没有 onStop**：透过 C 还看得见 A |
| E5 | C 按返回 | C.onPause → A.onResume → C.onStop → C.onDestroy | A 不走 onRestart（它从未 stop） |
| E6 | Home 键 | A.onPause → A.onStop → A.onSaveInstanceState →（回来）→ A.onRestart → A.onStart → A.onResume | 回来不重建 |
| E7 | 计数后旋转屏幕 | A.onPause → A.onStop → A.onSaveInstanceState → **A.onDestroy** → **A.onCreate** → A.onStart → **A.onRestoreInstanceState** → A.onResume | 实例哈希变了 = 对象被重建；count 取决于你有没有正确保存 |

> [!NOTE] 现代差异（书成书于 Android 5.0 时代）——已用实机验证修正
> targetSdk ≥ 28 时 `onSaveInstanceState` 在 **onStop 之后**调用（官方文档：*for applications targeting platforms starting with Build.VERSION_CODES.P, onSaveInstanceState() is called after onStop()*）；更早的版本才是 onStop 之前。实机日志（2026-12-16，API 36）：`onPause → onStop → onSaveInstanceState → onDestroy`。官方这么改的动机：让序列化状态这种可能较慢的工作发生在页面完全不可见之后，不阻塞新旧页面切换的过渡。

## 3. 异常情况一：配置改变导致的重建

旋转屏幕、切换深色模式、改字体大小等都会让系统**销毁并重建** Activity 以加载新配置的资源。数据要不要跟着重建？这是本章最重要的设计题：

- **View 自带状态**（EditText 文本、ListView 滚动位置、CheckBox 勾选）系统默认帮你保存恢复——onSaveInstanceState 的默认实现就是干这个的。
- **业务瞬时数据**（计数器、输入草稿之外的临时标记）必须你自己存：`onSaveInstanceState(outState)` 里 `putInt/putString...`，重建后在两个入口之一取回。

E7 转屏实验的实机画面就是这套机制的完整标本：

![E7 转屏重建：实例哈希已从 d4bdeca 换成 3095056（对象真的被销毁重建），而横屏画布上的 count=3 是从 Bundle 恢复回来的。看图姿势：新旧实例是两个对象，状态是它们之间唯一的行李](img/e07-转屏重建count保留.png)

盯住三个细节：① 页面已经是**横屏布局**——重建后系统加载了新配置的资源；② `count=3` 不是 View 自带状态，系统不会替你保存，它能活下来全靠手写的保存/恢复两个回调；③ 配套日志里新旧实例哈希不同——"对象会死，状态跨过死亡传给继任者"，说的就是这张图。

两个恢复入口的对比：

| 入口 | 何时可用 | 特点 |
| --- | --- | --- |
| onCreate(savedInstanceState) | 每次创建都回调，但仅重建时 bundle 非空 | 必须 null 检查；适合"有它没它都能初始化"的数据 |
| onRestoreInstanceState(savedInstanceState) | **仅**重建时回调，bundle 必定非空 | 无需判空；时点在 onStart 之后，View 层级已就绪，恢复 UI 数据更顺手 |

什么时候必须在 onCreate 里取？——当这个数据决定 onCreate 阶段的行为（比如重建时要直接跳到某个 tab）。

不建议用 `android:configChanges="orientation"` 糊名（书里明确提醒）：配置变化时系统不再重建、只回调 `onConfigurationChanged`，代价是所有与新配置相关的资源（布局、尺寸、字符串）都不会自动重新加载，你得自己处理，容易留 bug。它真正的用途是特殊场景（视频播放器转屏不重建播放器实例等）。

> [!NOTE] 现代差异
> 书中的 `onRetainNonConfigurationInstance()` 方案今天被 **ViewModel** 取代：配置重建时 ViewModel 跨越重建存活，适合放列表数据等"重"状态；onSaveInstanceState 适合放少量轻量的瞬时状态。两者不是替代关系，是分工关系（ViewModel 不该持有 Activity Context）。

## 4. 异常情况二：资源不足导致进程被杀

内存紧张时系统按优先级杀进程回收资源，之后用户返回时再重建。优先级从高到低：

1. **前台进程**：正在交互的 Activity 所在进程
2. **可见进程**：可见但非前台——被透明 Activity 遮挡（onPause 而未 onStop）就是典型
3. **服务进程**：运行中的前台服务/绑定服务
4. **后台进程**：Activity 已 onStop 的进程（按 LRU 排队，最久不用的先杀）
5. **空进程**：没有任何组件运行，纯为加速下次启动缓存

两个推论，都是面试高频：

- 为什么 E4 里被透明 C 遮挡的 A 停在 onPause？——它让宿主进程保持"可见进程"优先级，不易被杀。
- 后台进程回收按 LRU，所以"后台停留时间越长越可能丢状态"，onSaveInstanceState 是唯一保险。

## 5. 实验操作指南

```bash
# 构建 + 安装（lab 目录下）
./gradlew installDebug
# 启动
adb shell am start -n com.zhao.artexplore/.MainActivity
# 观察生命周期日志（常开一个终端）
adb logcat -s LifeCycle
# 手动旋转屏幕（模拟器也可用工具栏按钮）
adb shell settings put system accelerometer_rotation 0   # 先关自动旋转
adb shell settings put system user_rotation 1            # 1=横屏 0=竖屏
```

实验法：**每次先在本节表格里写出你预测的序列，再运行对照**。预测错了的当场归因，是这套实验的核心价值。

## 6. 面试自查清单

1. `onPause` 和 `onStop` 的区别？——是否完全被遮挡；E4/E5 验证。
2. `onSaveInstanceState` 和 `onRestoreInstanceState` 的调用时机？——前者：任何"可能被回收且可能重建"前（back/finish 不调）；后者：仅重建时、onStart 之后。
3. 为什么在 `onPause` 里不能做重量级操作？——旧不 pause 新不 resume，直接拖慢新页面首帧。
4. `onCreate` 和 `onRestoreInstanceState` 都能恢复数据，用哪个？——见第 3 节对比表；能决定创建行为的必须在 onCreate。
5. 转屏会走哪些回调？Activity 一定会重建吗？——默认重建（E7）；声明 configChanges 后只回调 onConfigurationChanged。
6. 进程被杀的顺序？——第 4 节优先级表；补充：Google 官方建议用 onSaveInstanceState + ViewModel 组合应对。

## 关联

- 《深入理解 Android 卷 I》2.x：Activity 的启动过程（AMS/ActivityThread 侧）解释了"谁在调这些回调"——两个视角互补。
- 下节课（02）：启动模式。日志里的实例哈希将用来判断"是新对象还是复用旧对象"。
