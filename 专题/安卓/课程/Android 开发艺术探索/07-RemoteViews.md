# 07 · RemoteViews：通知栏与小部件里的反射世界

《Android 开发艺术探索》第 5 章 · 更新于 2026-12-16

通知栏和桌面小部件有一个共同点：**它们的界面最终画在别人（系统/桌面）的进程里**。你在自己进程里 new 的 TextView，另一个进程根本摸不到。RemoteViews 就是 Google 给出的答案：一个"UI 遥控器"——你提交的是**对界面的一串描述（Action 列表）**，跨进程传过去后由对方按序"回放"出来。

对应实验：[lab/](lab/) `c5` 包。普通/自定义通知（E31）+ 桌面小部件（E32）。

## 1. 硬限制：RemoteViews 的白名单

RemoteViews 支持的布局有严格白名单，构造后 set 不支持的控件直接抛异常：

- **容器**：FrameLayout、LinearLayout、RelativeLayout、GridLayout（及它们的子类 RemoteViewsStub? 不行——只有这几个）
- **控件**：AnalogClock、Button、Chronometer、ImageButton、ImageView、ProgressBar、TextView、ViewFlipper、ListView、GridView、StackView、AdapterViewFlipper、ViewStub

两条铁律由此而来：**不支持自定义 View 和它们的子类**；不支持 MVP 里那些"描述不了"的操作（比如直接拿 Canvas 画）。你能做的只有"set 一组属性"——每个 set 方法对应一个可跨进程序列化的 Action 描述。

## 2. 工作原理：mActions 的"回放"机制（书 5.3）

```text
RemoteViews 内部:
    val mLayoutId: Int
    val mActions: MutableList<Action>      ← 所有 set* 方法都只是往这塞一条记录

remoteViews.setTextViewText(id, "标题")
  = mActions.add(ReflectionAction(id, "setText", STRING, "标题"))

跨进程传输（RemoteViews 是 Parcelable）→ 对端进程调用 apply/reApply:
    加载 mLayoutId 布局 → 按 mActions 顺序逐条执行
    ReflectionAction 用反射调用控件的同名方法
```

三个由此而来的推论：

1. **set 多少次就回放多少次**——同一个 id set 十次文字，对面就反射调用十次（先 set 后改无意义）。
2. **能跨进程的就是"方法名 + 参数"**，所以方法必须命中白名单控件的真实方法。
3. `setOnClickPendingIntent` 是特殊 Action：点击时**发送一个 PendingIntent**——跨进程的"响应"也只能通过它。

## 3. PendingIntent：交出去的"点火授权"

PendingIntent 不是"延迟的 Intent"，而是**交由系统代持的执行授权**——对方进程（通知栏、小部件宿主）在合适的时机以你的身份触发它。它的四个 flag 控制"同一个 Intent 再次获取授权时怎么办"：

| flag | 语义 |
| --- | --- |
| FLAG_UPDATE_CURRENT | 已存在则更新 extras 后复用（**最常用**） |
| FLAG_CANCEL_CURRENT | 已存在则先取消旧的再新建 |
| FLAG_NO_CREATE | 已存在则返回旧的，不存在返回 null（用于"探测"） |
| FLAG_ONE_SHOT | 只能触发一次，之后作废 |

匹配规则：两个 PendingIntent 是否"同一个"由 `Intent.filterEquals` 判断（action/data/type/component/categories，**extras 不参与**）——所以同一按钮的两次 PendingIntent 只差 extras 时，必须配 UPDATE_CURRENT 才能拿到新 extras。

> [!NOTE] 现代差异（重要）
> 书成书时代没有 mutability 概念。**targetSdk ≥ 31（Android 12）起，创建 PendingIntent 必须显式声明 `FLAG_IMMUTABLE` 或 `FLAG_MUTABLE`**，缺了直接抛 IllegalArgumentException——这是现代 Android 面试的新增考点，也是老项目升级的头号崩溃源。

## 4. 实验清单

| # | 操作 | 预测要点 | 验证 |
| --- | --- | --- | --- |
| E31 | 发"普通通知"与"自定义 RemoteViews 通知" | 自定义通知显示我们的布局（白名单控件）；布局里的 setText/进度条设置经 mActions 跨进程回放生效 | ✅ 通知栏按我们的布局渲染：深蓝底 + 图标 + 标题 + 内容 + 进度条（60%） |
| E32 | 添加桌面小部件并点击按钮 | 点击按钮 → 发 PendingIntent 广播（跨进程）→ 我们进程 onUpdate/自处理 → 构造新 RemoteViews → 桌面上的小部件文字更新 | ✅ 用户实现 onUpdate（含 flag 补课：FLAG_MUTABLE 缺 UPDATE_CURRENT 被审阅揪出）+ 手动放置小部件；客观证据：点击后 dumpsys 里 RemoteViews 对象指纹 @1ba46e → @fbb70df（唯一推送路径就是点击链路） |

![E31 实机：通知栏中的自定义 RemoteViews 通知——深蓝背景、图标、标题、内容、进度条全部来自 c5_notification_remote.xml，由系统进程回放渲染](img/e31-自定义RemoteViews通知.png)

![E32 实机：点击后的桌面小部件（局部放大）——文字已变为"已在 NNN 秒收到点击"。客观证据配套：dumpsys appwidget 里该 widget 挂载的 RemoteViews 对象指纹由 @1ba46e 变为 @fbb70df，而唯一能推送新描述的路径就是这次点击触发的广播链路](img/e32-小部件点击后.png)

## 5. 面试自查清单

1. RemoteViews 为什么存在？——通知栏/小部件的 UI 在别的进程渲染，无法直接共享 View 对象，只能传"操作描述"。
2. 它的工作原理？——mActions 列表 + apply 回放；ReflectionAction 反射调用白名单控件方法。
3. 支持哪些控件？——第 1 节白名单；自定义 View 及其子类一律不支持。
4. PendingIntent 四个 flag 的语义？——第 3 节表；filterEquals 判同（extras 不参与）。
5. targetSdk 31+ 创建 PendingIntent 要注意什么？——必须显式 FLAG_IMMUTABLE/FLAG_MUTABLE。
6. 通知栏点击"跳转 Activity"该用什么？——PendingIntent.getActivity 包裹跳转 Intent（RemoteViews 场景没有 Context 可用）。

## 关联

- 第 6 课：RemoteViews 的"描述式 UI"与 Compose 的声明式 UI 在哲学上同源——都是"描述 + 回放/重建"。
- 下一课预告：书第 6 章 Drawable——比 RemoteViews 轻得多的另一个主题。

