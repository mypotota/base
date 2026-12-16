# 04 · View 基础与滑动：坐标体系、五法滑动与弹性滑动

《Android 开发艺术探索》第 3 章 · 上 · 更新于 2026-12-16

前面三章我们一直在"用"系统给的 View；从这一课起进入书的 View 三部曲（3/4/6 章）——先把地基打好：**一切滑动的本质都是坐标计算**。搞不清 left/x/translationX/scrollX 四套值的语义，后面的事件分发和自定义 View 全是空中楼阁。

对应实验：[lab/](lab/) `c3` 包。日志 tag `Coordinate`（触摸坐标）、`Slide`（滑动方式）。

## 1. 两套坐标，六个数值

```
        父容器坐标系                        屏幕绝对坐标
        ┌─────────────────┐
        │←(left,top)      │
        │  ┌───────┐      │      getRawX/getRawY：
        │  │ View  │      │ ←── 触摸点/View 在屏幕中的绝对位置
        │  └───────┘      │
        └─────────────────┘      getX/getY：相对【本 View】
```

| 数值 | 含义 | 谁动它会变 |
| --- | --- | --- |
| left / top | View 左上角在**父容器**里的位置 | layout / offsetLeftAndRight / margins |
| x / y | View 左上角**考虑平移后**的位置：`x = left + translationX` | 上者任一变化 |
| translationX / Y | 相对"原始 layout 位置"的偏移量，默认 0 | 属性动画 / setTranslationX |
| scrollX / Y | **View 内容**的偏移：`子内容左边缘 - View 左边缘` | scrollTo / scrollBy |
| getRawX / Y | 事件在屏幕中的绝对坐标 | 只与触摸点有关 |

三个必考点：

1. **两套 getX**：`MotionEvent.getX()` 是触摸点相对**本 View**；`View.getX()` 是 View 位置属性，完全是两回事。
2. **rawX 与 left+getX 的差值 = 父容器链在屏幕中的偏移**（含状态栏、padding），拖动过程中这个差值**恒定**——所以"用 delta 而不是绝对值"写滑动代码才稳。
3. **translationX 初始为 0**，且不受 layout 影响；动画挪走的是它，所以"动画平移后 left 不变"。

E20 的坐标实验台把这张表做成了实时仪表：手指每动一下，`onDraw` 就把四个坐标系的当前值画在画布上。

![E20 坐标实验台实机画面：四行坐标数据 + 触点红点全部由 View 自绘。最后一行"rawX-(left+getX)=0"是本课第一个恒等式——差值拖动全程恒定（本机父容器屏幕偏移恰为 0），页头 TouchSlop=46px 是系统的手抖过滤阈值](img/e20-坐标实验台.png)

## 2. MotionEvent 与辅助三件套

- **MotionEvent**：`ACTION_DOWN/MOVE/UP/CANCEL` 构成一次完整手势。典型序列：单指 `DOWN → MOVE... → UP`。
- **TouchSlop**：系统能识别的最小滑动距离（本机实验台会打印具体值）。move 距离小于它就不算滑动——手抖过滤器，自定义滑动控件必用。
- **VelocityTracker**：测手指速度。套路固定：obtain → addMovement → `computeCurrentVelocity(1000)` → 读 xVelocity（px/s）→ recycle。
- **GestureDetector**：双击、长按、Fling 的识别器（本课用 VelocityTracker 代替它测速，05 课事件分发时再正面用它）。
- **Scroller**：见第 4 节。

三件套的第一个实战是实验台的"跟手拖动"：DOWN 记下 lastX/lastY，MOVE 里用差值移动 View。跑起来的效果：

![E20 跟随拖动后：View 整体右下偏移，left=33/top=372 在松手后持久保留——offsetLeftAndRight 真正改写了 View 本体位置，这是它与 translationX（left 恒不变）的本质分野](img/e20-跟随拖动后View偏移.png)

差值模式的妙处在 `event.x` 会"自动扣账"：View 右移 10，相对坐标立刻缩回 10，于是每帧 dx 呈"10,0,10,0"交替、净效果严丝合缝贴住手指；若换 `getRawX`，每帧 dx 恒等于手指增量。两种写法净效果一致——这就是面试题"拖动代码该用哪个坐标系"的完整答案。

## 3. 五种滑动方式（书 3.2 全景）

| 方式 | 动的是谁 | 特点 |
| --- | --- | --- |
| ① scrollTo / scrollBy | View 的**内容**（子元素/绘制内容） | ⚠️ **方向相反**：scrollBy(100,100) 内容向左上移；瞬时完成，不可平滑 |
| ② 属性动画 / translationX | View 的平移属性 | 平滑；动画后"真实位置"没变（left 不动），点击区域需注意 |
| ③ 改 LayoutParams（margin） | 布局位置 | 要 requestLayout，触发重布局，较重 |
| ④ offsetLeftAndRight / offsetTopAndBottom | View 本体位置 | 轻量、即时，left/top 真正变化 |
| ⑤ layout() | View 本体位置 | 效果同④，显式重摆 |

**scroll 语义是全章第一坑**：mScrollX = 子内容左边缘 − View 左边缘，所以内容往左滑 scrollX 才是正的，**值的正负与视觉方向相反**。E22 会亲手制造这个"惊悚瞬间"：

![E22 实机：按下 scrollBy(100,100) 后，红 box 已贴到容器左上角——初始 margin 约 105px 被这一下抵消，视觉位移与数值方向恰好相反](img/e22-scrollBy方向陷阱.png)

按下后立刻读数更能说明问题：`container.scrollX=100`，而 `box.left=105` 纹丝没动——scroll 改写的是"内容在容器里的绘制偏移"，box 的任何位置属性都没变。五种方式里，这是唯一动"别人"（内容）而不是"自己"（本体/属性）的。

对比结论（书 3.2.6）：交互型滑动用 ④/②，内容滚动用 ①+⑥，动画跨页用 ②。

## 4. 弹性滑动（书 3.3）

scrollTo 是瞬移，人眼需要渐变。Scroller 的机制很容易被误读，记住一句话：**startScroll 只记账，不滚动**。

```
scroller.startScroll(startX, startY, dx, dy, duration)   ← 只是记录起点/终点/时长
invalidate()                                             ← 触发重绘
  ↓ 每一帧
computeScroll()                                          ← 重绘回调里询问 Scroller 当前进度
  scroller.computeScrollOffset() ? {
      scrollTo(scroller.currX, scroller.currY)            ← 按插值器算出的当前位置真滚
      postInvalidateOnAnimation()                         ← 预约下一帧 → 循环直至终点
  }
```

这是典型的**记账-对账循环**：startScroll 存计划，computeScroll 逐帧执行。属性动画也能做弹性滑动（ValueAnimator 监听更新里 scrollTo），原理相同：把"一次性跳变"拆成一帧帧插值。

给 computeScroll 加一行探针日志，这条循环的每一帧都看得见：

```text
computeScroll: moving=true  curr=(0, 0)
computeScroll: moving=true  curr=(-6, -6)
computeScroll: moving=true  curr=(-61, -61)
computeScroll: moving=true  curr=(-118, -118)
…
computeScroll: moving=true  curr=(-300, -300)
computeScroll: moving=false curr=(-300, -300)   ← 到达终点，循环停机
```

![E23 实机：回滚 300 后的画面——box 相对初始位置向右下偏移（scroll 为负 = 内容向右下绘制），与探针日志的帧序列互为印证](img/e23-Scroller弹性后.png)

## 5. 实验清单

| # | 操作 | 预测要点 | 验证 |
| --- | --- | --- | --- |
| E20 | 坐标台拖动手指 | `rawX − (left+getX)` 的差值在拖动全程**恒定**；移动 View 后 left 与 x 同变、translationX 变 | ✅ 差值实测恒定（本机=0）；跟随拖动后 left=33/top=372 持久保留；`event.x = 手指屏幕位置 − left` 分毫验证（300−33=267） |
| E21 | 快速滑动后松手 | VelocityTracker 读出 xVelocity（px/s）；低于 TouchSlop 的抖动不算滑动 | ✅ 600px/600ms 匀速拖动实测 999px/s（理论 1000）；本机 TouchSlop=46px |
| E22 | 依次点五种滑动 | ①容器 scrollBy 后 box 视觉向**左上**移（方向相反）；②~⑤ box 本体右下移，但只有②的 left 不变 | ✅ ① scrollX=100 而 left=105 不动（方向陷阱实锤）；② translationX=100 时 x=205=105+100（恒等式实测）；③ margin 经 requestLayout 异步生效（读早了会误判没动）；④⑤ offset/layout 累计 left=305/405 |
| E23 | Scroller 弹性回滚 | 日志可见连续多帧 currX 插值（对比 scrollTo 的瞬移） | ✅ 探针日志记录完整帧序列 `(0,0)→(-6,-6)→(-61,-61)→…→(-300,-300)`，终点后 moving=false 停机；⚠️ 状态文本只在按钮点击时刷新，动画期间显示旧值——"UI 是快照不是数据源"第二次现形 |

## 6. 面试自查清单

1. left/x/translationX 关系？——`x = left + translationX`；动画改 translationX 时 left 不变。
2. scrollTo/scrollBy 滑的是谁？方向为什么反？——滑内容；mScrollX = 内容左边缘 − View 左边缘，故值与视觉反向。
3. TouchSlop 是什么，怎么拿？——最小滑动判定距离，`ViewConfiguration.get(context).scaledTouchSlop`。
4. VelocityTracker 使用套路？——obtain/addMovement/computeCurrentVelocity(1000)/recycle，漏 recycle 会内存泄漏。
5. Scroller 为什么能弹性滑动？它自己动了吗？——不动；startScroll 只存计划，computeScroll 在每帧重绘里执行插值。
6. 让 View 跟随手指有几种写法？——layout / offsetLeftAndRight / translationX / scroll（父容器），各自的 left/x/scrollX 语义差异是得分点。

## 关联

- 05 课：事件分发机制——本课的 onTouchEvent 只是链条末端，下一课看事件怎么"流"到这里。
- 第 4 章会解释本课遗留的问题：onDraw 的触发机制、measure/layout 与 left/top 的真正来源。
