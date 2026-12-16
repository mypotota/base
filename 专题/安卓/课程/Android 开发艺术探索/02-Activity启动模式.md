# 02 · Activity 启动模式与 Intent Flags

《Android 开发艺术探索》第 1 章 · 下 · 更新于 2026-12-16

上一课验证过：standard 模式每次启动都 `new` 一个新实例（C 的哈希每次都变）。但有些页面不能这样——来电页不能叠十个，主页回退不该穿越十层历史。启动模式回答的就是一个问题：**系统在什么条件下复用已有实例，复用时状态如何交棒**。

对应实验：[lab/](lab/) `c1` 包的"启动模式实验室"。日志格式升级为 `[场景#实例哈希@task任务号]`：**哈希变 = 新实例；task 变 = 换了任务栈**。

## 1. 前置概念：任务栈（Back Stack）

每个任务是一个 Activity 栈（TaskRecord），按返回顺序压栈出栈；按 Home 退后台的是整个任务。`adb shell dumpsys activity activities | grep -E "Task #|Hist #0"` 可实时查看任务与栈内 Activity（Hist 行）。

## 2. 四种启动模式

| 模式 | 复用规则 | 复用时回调 | 典型用途 |
| --- | --- | --- | --- |
| standard（默认） | 每次新建 | — | 普通页面 |
| singleTop | **仅当恰好位于栈顶** | onNewIntent | 避免连续重复页：通知栏跳转、搜索结果页 |
| singleTask | **任务栈内全局唯一**；复用时其上所有 Activity 出栈销毁 | onNewIntent | 应用主入口、内容详情页 |
| singleInstance | 独占整个任务栈（task 里永远只有它） | onNewIntent | 系统级共享入口，实际业务中很少用 |

"复用发生了"在实验台上是**可见的**——Top 再启动自己一次后，页面上的复用计数 +1：

![E8 实机：singleTop 的 Top 再次启动自己后，复用计数 +1、实例哈希不变。这个数字就是"复用发生"的实机证据，E9 里它会变成 0 且出现第二个实例](img/e08-Top自启复用计数.png)

复用时的回调序列（重点，**已实机纠正**）：不重建、不走 onCreate，最终都会走 onNewIntent，但它到达的位置取决于实例当时的状态：

- 实例只是被 pause（如自启，E8/E10/E12 实测）：`onPause → onNewIntent → onResume`
- 实例已被 stop（如 E11 从 F 拉回）：`onRestart → onStart → onNewIntent → onResume`

统一规则：**onNewIntent 一定在 onResume 之前送达**（API 36 实测）。通过 Intent 传的新数据要靠 onNewIntent 接住。

> [!WARNING] onNewIntent 的经典坑（书 1.2.4）
> 系统不会自动更新 Activity 内的 intent 引用。不调 `setIntent(intent)` 的话，`getIntent()` 永远返回**第一次创建时**的旧意图。实验台的三个模式 Activity 都示范/练习了这一点。

## 3. 用 Flags 替代/叠加启动模式

| Flag | 效果 | 备注 |
| --- | --- | --- |
| FLAG_ACTIVITY_NEW_TASK | 按目标 affinity 寻找/新建任务再放入 | **从 Application Context 启动 Activity 必须加**（否则抛异常），因为非 Activity 环境没有"当前任务" |
| FLAG_ACTIVITY_SINGLE_TOP | 本次启动按 singleTop 行为 | 与 launchMode 独立 |
| FLAG_ACTIVITY_CLEAR_TOP | 目标若已在栈中：清掉其上所有 Activity | **单独使用：目标销毁重建**；配合 SINGLE_TOP：目标复用走 onNewIntent——"回主页但不重建"的标准姿势 |
| FLAG_ACTIVITY_CLEAR_TASK / EXCLUDE_FROM_RECENTS | 清空目标任务 / 不进最近任务列表 | 登录态切换、一次性页面 |

taskAffinity（任务亲和性）与 singleTask 配合可决定它"想住哪个任务"，allowTaskReparenting 可让 Activity 运行期换任务；业务开发极少用到，面试知道概念即可。

## 4. 隐式启动与 intent-filter 匹配

显式 Intent（`Intent(this, F::class.java)`）直达目标；隐式 Intent 靠系统匹配 filter，三条规则：

1. **action**：Intent 的 action 必须命中 filter 的其中一项；
2. **category**：Intent 携带的每个 category 都必须在 filter 里能找到（`startActivity` 会自动给 Intent 补 `CATEGORY_DEFAULT`，**所以 filter 必须显式声明 DEFAULT category**，否则匹配不上——最高频的坑）；
3. **data**：scheme/host/path/mimeType 逐段比对，Intent 带了 data 而 filter 没声明则不匹配。

匹配失败直接抛 `ActivityNotFoundException`。实验入口（F 挂了 `artexplore://lesson2` 的 filter）：

```bash
adb shell am start -a android.intent.action.VIEW -d "artexplore://lesson2"   # 命中
adb shell am start -a android.intent.action.VIEW -d "artexplore://other"     # host 不匹配 → 异常
```

命中的实机画面（F 页面原样显示收到的 data）：

![E14 实机：artexplore://lesson2 隐式命中 F，页面 intent.data 完整显示——action/category/data 三段匹配全部通过](img/e14-隐式启动F的data.png)

## 5. 实验清单（先预测，再跑）

| # | 操作 | 预测要点 | 验证（2026-12-16 实机） |
| --- | --- | --- | --- |
| E8 | Top → 再次启动自己 | 复用：onNewIntent，哈希不变 | ✅ `8d05f48` 不变 |
| E9 | Top → 打开 F → 从 F 再启动 Top | **新实例**！singleTop 只认"恰在栈顶" | ✅ `9140e3f` 走 onCreate，两 Top 共存 |
| E10 | Task → 再次启动自己 | 复用：onNewIntent，哈希不变 | ✅ `3d1e6e4` 不变 |
| E11 | Task → 打开 F → 再启动 Task | **F 被销毁出栈**，Task 复用 | ✅ `onRestart→onStart→onNewIntent→onResume`，F onDestroy |
| E12 | Instance → 再次启动自己 | 复用：onNewIntent | ✅ `ff37f7d` 不变 |
| E13 | Instance → 打开 F | F 的 @task 编号 ≠ Instance 的（独占任务栈） | ✅ F 进 task30（应用默认 affinity 任务），Instance 独守 task31 |
| E14 | adb 隐式启动 artexplore://lesson2 | 匹配到 F，tv_intent_data 显示 data；换 host 失败 | ✅ 成功送达 data；`artexplore://other` unable to resolve |

实验期间的两个额外实机发现：

1. **exported 语义**：给 Activity 挂了 intent-filter 但 `exported="false"` 时，外部调用方（adb shell、浏览器）的隐式启动**根本不会进入匹配流程**，直接报 unable to resolve。对外入口必须 `exported="true"`（Android 12 起带 filter 的组件必须显式声明该属性）。
2. **调用方决定任务归属**：同一个 F，从 Task 页内启动 → 与 Task 同栈（@task23）；shell 用 `am start` 启动 → 报错行里可见 `flg=0x10000000`（即 `FLAG_ACTIVITY_NEW_TASK`），F 被放进应用默认任务（@task25）。"Application Context / shell 没有当前任务，必须 NEW_TASK"这条面试题的现场证据。
3. **back 弹空一个任务 → 前台移交给下一个任务**（用户作业实测）：E13 之后栈内为 task30=[Menu,F]、task31=[Instance]。连按 back 弹掉 F、Menu 后 task30 消亡，系统没有回桌面，而是把 task31 切到前台——躺了三分钟、从未 onDestroy 的 Instance 直接 `onRestart→onStart→onResume`。两个结论：① "复活"实为任务级前台移交，实例从未死亡；② F 盖住的是整个 task31，不只是 Instance 这个 Activity。另注意全程进程号不变：任务是组织单元，不是进程。

> [!NOTE] 现代差异
> 书成书时代任务栈模型简单，Android 12 起系统对任务/窗口管理重构（trunk-stable），后台启动 Activity（BAL）也加了严格限制。四种模式的基础语义不变，但"task 什么时候新建/合并"这类边角行为**以实机 dumpsys 输出为准**——这课的实验法就是为此设计的。

## 6. 面试自查清单

1. singleTop 和 singleTask 的区别？——栈顶复用 vs 全栈唯一 + 清栈；E9 是分水岭。
2. singleTask 复用时，压在上面的 Activity 怎么样？——全部 onDestroy 出栈，目标走 onNewIntent（E11）。
3. FLAG_ACTIVITY_CLEAR_TOP 单用和配合 SINGLE_TOP 的区别？——销毁重建 vs 复用。
4. 为什么从 Application Context startActivity 要加 NEW_TASK？——没有"当前任务"可供压栈。
5. 隐式 Intent 匹配规则？为什么 filter 要加 DEFAULT category？——第 4 节三条 + startActivity 自动补 DEFAULT。
6. onNewIntent 之后要做什么？——setIntent 更新意图引用；新数据在此处理，别指望 onCreate。

## 关联

- 第 1 课：standard 每次新建的哈希证据（C 反复启动六次）；onSaveInstanceState 时机与进程回收。
- 《深入理解 Android 卷 I》：AMS 侧 TaskRecord/ActivityRecord 的数据结构是任务栈的真身，学完 2.x 回来看 dumpsys 输出会更有感觉。
