# 06 · View 工作原理：MeasureSpec 与三大流程

《Android 开发艺术探索》第 4 章 · 上 · 更新于 2026-12-16

前两课我们在"事件"的世界里；这一课回到 View 的出生过程：**一个 View 的宽高是谁定的？`wrap_content` 为什么经常失效？** 答案全部藏在 measure 流程与 MeasureSpec 里。这是自定义 View 的理论地基——书 4.1 的精华。

对应实验：[lab/](lab/) `c4` 包的"测量台"。日志 tag `ViewProbe`，格式 `[名字] 阶段 数据`。

## 1. MeasureSpec：父母填的一张"限量通知单"

measure 过程中，系统把"父容器对我的约束 + 我自己的 LayoutParams"打包成一个 **32 位 int**：

```text
高 2 位 = SpecMode（模式）      低 30 位 = SpecSize（参考值）
  EXACTLY     精确模式：就用这个尺寸（固定 dp / match_parent）
  AT_MOST     最大模式：你最大可以用这么大（wrap_content）
  UNSPECIFIED 不限：要多大给多大（系统内部用，ScrollView 对孩子的测量等）
```

解码用静态方法：`MeasureSpec.getMode(spec)` / `getSize(spec)`。

**关键规则（书 4.1.4 的组合表）**：子 View 的 MeasureSpec = 父容器 MeasureSpec ⊕ 子 View LayoutParams：

| 子的 width/height | 父是 EXACTLY | 父是 AT_MOST |
| --- | --- | --- |
| 固定 dp | EXACTLY(size=dp) | EXACTLY(size=dp) |
| match_parent | EXACTLY(size=父size) | EXACTLY(size=父size)* |
| wrap_content | AT_MOST(size=父size) | AT_MOST(size=父size) |

*match_parent 在父 AT_MOST 下也退化成 EXACTLY(父size)——"跟父一样大"是精确值。

一句话记忆：**固定值最强势；match_parent 全听父的；wrap_content 只能拿到"上限"**。

## 2. 三大流程：measure → layout → draw

`ViewRootImpl.performTraversals()` 是总指挥，三步依次调用：

| 流程 | 职责 | 关键回调 | 干什么别干错 |
| --- | --- | --- | --- |
| measure | 确定 View 的测量宽高 | `onMeasure` | **必须调用 setMeasuredDimension**，否则抛异常 |
| layout | 确定四点位置 left/top/right/bottom | `onLayout`（ViewGroup 必须重写摆孩子） | 此后才能拿 left/width |
| draw | 画出来 | `onDraw` | 背景→onDraw→dispatchDraw(孩子们)→装饰 |

顺序铁律：**先 measure 后 layout 再 draw**；`getWidth() = right - left`，而 `getMeasuredWidth()` 是测量值，两者可能不同（layout 阶段父容器可能改判）。

ViewGroup 的特殊点：它默认 `willNotDraw = true`——不重写 onDraw 就不给你画的机会（设了 background 会自动翻回 false）。

E28 探针日志实录（节选，流程顺序一目了然）：

```text
[Group] onMeasure 开始（先量孩子，再定自己）
[match_parent] onMeasure 宽=EXACTLY(1038) 高=EXACTLY(168) → 测得 1038x168
[wrap_content] onMeasure 宽=AT_MOST(1038) 高=EXACTLY(168) → 测得 1038x168
[100dp] onMeasure 宽=EXACTLY(263) 高=EXACTLY(168) → 测得 263x168
[Group] onMeasure 结束 → 测得 1080x588        ← 注意：这已是 onMeasure 整轮的第 3 次执行
[Group] onLayout changed=true
[match_parent] onSizeChanged 0x0 → 1038x168
[match_parent] onLayout left=21 top=21
…
[Group] onDraw（自己有背景才会走到这）
[Group] dispatchDraw（开始画孩子们）
```

两个读日志的收获：① measure→layout→draw 的顺序与"Group 先量孩子再定自己"的层级顺序，全部与理论一致；② **onMeasure 整轮跑了 3 次**——书上"measure 可能执行多次"是实锤，onMeasure 必须幂等、轻快。

## 3. wrap_content 失效的根源（书 4.1.3 的隐藏考点）

View 默认的 `onMeasure` → `getDefaultSize(measureSpec)`，其逻辑是：

```text
EXACTLY     → specSize
AT_MOST     → specSize   ← 问题在这：返回的是"父容器大小"！
UNSPECIFIED → 建议160px?（sUseZeroUnspecifiedMeasureSpec 决定，一般 0）
```

所以：**不重写 onMeasure 的自定义 View，wrap_content 表现得和 match_parent 一模一样**——AT_MOST 模式下它拿走了全部上限。这不是 bug，是默认实现的语义："我不管内容多大，你给了上限我就用满"。修复方法：在 onMeasure 里对 AT_MOST 给出自己内容驱动的尺寸。

E27 的实机截图就是案发现场——三个同款 View 只差布局参数：

![E27 实机：wrap_content 的红框（中）与 match_parent（上）一样宽——默认 onMeasure 把 AT_MOST 的上限吃满了；只有固定 100dp 的（下）拿到精确值 263px](img/e27-wrap陷阱-三个红框.png)

修复后（onMeasure 对 AT_MOST 返回自己的默认尺寸 150dp）：

![E29 实机：中间红框缩到 393px（150dp×密度 2.625），日志同步显示"AT_MOST(1038) → 测得 393x168"——测量权回到内容手里](img/e29-wrap修复后.png)

E30 再进一步：AT_MOST 分支改成真正的内容驱动——量文字（`measureText`）+ padding + 上限截断，同时绘制端与测量端共用同一个显示字符串、用 fontMetrics 计算垂直居中基线：

![E30 实机：wrap_content 红框（中）刚好包住完整一行字，文字不再裁剪——"量的"和"画的"终于成了同一个字符串](img/e30-内容驱动尺寸.png)

第一版内容驱动实现曾把文字裁掉了：测量量的是 `probeName`，绘制画的却是 `"$probeName ${measuredWidth}x${measuredHeight}"`，绘制坐标里还有写死的 `20f` 偏移——量的和画的各说各话，右侧被剪掉。修复的关键不是某个 API，而是确立"**measure 量什么，draw 就画什么**"的契约：两端共用 `displayText()`，坐标全部来自 padding/fontMetrics 这类双端共享的值，魔法数清零。

## 4. 自定义 View 的四类姿势与三条纪律（书 4.3）

| 姿势 | 适用 | 本课实验 |
| --- | --- | --- |
| 继承 View 重写 onDraw | 不规则图形、自绘仪表 | E20 的坐标台 |
| 继承 ViewGroup 派生布局 | 自定义排版（瀑布流） | E28 的 ProbeGroup |
| 继承特定 View（TextView 等） | 在现成控件上扩展 | 后续章节 |
| 继承特定 ViewGroup（LinearLayout 等） | 组合控件 | 后续章节 |

三条纪律：① **wrap_content 要自己处理**（见第 3 节）；② **padding 要在 onDraw/onMeasure 里自己算**（直接继承 View 时，padding 不会自动作用于 draw 内容）；③ **别在 onDraw 里建对象/做耗时**——它可能每帧被调。

## 5. 实验清单

| # | 操作 | 预测要点 | 验证 |
| --- | --- | --- | --- |
| E27 | 三个同款 ProbeView（match/wrap/100dp）的 onMeasure 实测 | match→EXACTLY(父size)；wrap→AT_MOST(父size) 但**测量结果撑满**（陷阱）；100dp→EXACTLY(275) | ✅ EXACTLY(1038) / AT_MOST(1038)→测得 1038 / EXACTLY(263)（100dp×密度 2.625，本机父内容宽 1038） |
| E28 | ProbeGroup 的流程日志 | 顺序：Group.onMeasure（量自己+量孩子）→ 孩子们 onMeasure → Group.onSizeChanged/onLayout → Group.onDraw/dispatchDraw → 孩子们 onDraw | ✅ 顺序全部一致；额外实锤：onMeasure 整轮跑了 **3 次** |
| E29 | 修复 wrap_content | ProbeView 的 onMeasure 处理 AT_MOST → wrap 的测量宽度变成默认 150dp | ✅ 用户实现 + 审阅整理（去掉 super 双调用、logSpec 移到 setMeasuredDimension 之后），实测 wrap → 393x168 |
| E30 | AT_MOST 返回内容驱动尺寸（量文字+padding+上限截断），修复文字裁剪 | wrap 红框恰好包住文字；match/100dp 不受影响 | ✅ 量画同源（`displayText()` 共用）+ padding 双端生效 + fontMetrics 垂直居中基线 |

## 6. 面试自查清单

1. MeasureSpec 是什么、怎么组成？——32 位 int，高 2 位 mode + 低 30 位 size；getMode/getSize 解码。
2. 子 View 的 MeasureSpec 由什么决定？——父容器 MeasureSpec + 子 LayoutParams，组合规则见第 1 节表。
3. 为什么自定义 View 不处理 wrap_content 会撑满父容器？——默认 getDefaultSize 对 AT_MOST 返回 specSize（=父大小）。
4. measure/layout/draw 各自确定什么？——测量宽高 / left-top-right-bottom / 绘制内容；getWidth 是 layout 的产物。
5. onMeasure 里必须调什么？——setMeasuredDimension，否则 IllegalStateException。
6. ViewGroup 默认会执行 onDraw 吗？——不会，willNotDraw=true；设 background 后自动恢复。
7. requestLayout 与 invalidate 的区别？——前者重走 measure/layout（+draw），后者只重走 draw。

## 关联

- 04/05 课：onTouch 里的 offsetLeftAndRight 改的是 layout 产物；事件分发发生在 draw 之前的每次帧里。
- 下一课预告：书 4 章下半 + 综合实践——把本课理论落成一个完整的自定义 View。

