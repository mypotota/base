# 09 · Android 动画：从视觉幻影到属性驱动

《Android 开发艺术探索》第 7 章 · 开始于 2026-12-16（随学习小节持续完善）

对应实验：[lab/](lab/) `c7` 包的动画实验台（`AnimationLabActivity`）。

---

## 1. 三种动画全景与 View 动画的"影像陷阱"（书 7.1 ~ 7.2）

Android 动画分为三大家族：

| 类型 | 代表类 / XML | 底层机制 | 核心特点 / 局限 |
| --- | --- | --- | --- |
| **View 动画**（补间动画） | `Translate/Scale/Rotate/AlphaAnimation`、`AnimationSet` | 绘制时在父容器 `ViewGroup.drawChild()` 对 `Canvas` 应用 `Transformation` 矩阵 | 只改变**视觉影像**，不改 View 真实布局坐标与 `translationX/Y`；仅作用于 `View` |
| **帧动画** | `AnimationDrawable`（`<animation-list>`） | 本质是第 6 章的 `Drawable`，按时长逐帧切换内部图片 | 写法简单，但大尺寸位图多帧连播极易触发 **OOM** |
| **属性动画**（API 11+） | `ValueAnimator`、`ObjectAnimator`、`AnimatorSet` | 每帧计算新值并真实修改目标对象属性 | 可作用于**任意对象的任意属性**，改变 View 坐标后点击热区同步跟随 |

### View 动画的本质与两个保留场景

- **影像陷阱**：对 View 执行 `TranslateAnimation(0 → 300px)` 并设 `fillAfter = true` 后，虽然画面停在右侧 300px 处，但 `left`、`x`、`translationX` 全未变化；事件分发（05 课）命中检测看的是真实坐标，因此**点击新位置无响应，点击原位置反而能触发 `OnClickListener`**。
- **至今仍在使用的两个 View 动画场景（书 7.1.3）**：
  1. `LayoutAnimation`：作用于 `ViewGroup`，让所有子 View 按延迟依次进场；
  2. Activity 切换动画：`overridePendingTransition(enterAnim, exitAnim)`（Android 14+ 推荐 `overrideActivityTransition`），需紧跟 `startActivity()` 或 `finish()` 调用。

### E36 · View 动画热区陷阱 + 帧动画（实验台第 1 节）

- **实验代码**：[AnimationLabActivity.kt](lab/app/src/main/kotlin/com/zhao/artexplore/c7/AnimationLabActivity.kt)、[c7_animation_lab.xml](lab/app/src/main/res/layout/c7_animation_lab.xml)、[c7_frame_anim.xml](lab/app/src/main/res/drawable/c7_frame_anim.xml)
- **验证步骤**：
  1. **E36-A**：点击「View 动画右移 300px」，观察状态栏 `left / x / tx` 数值是否变化；再分别点击**右边停住的蓝色按钮**与**左边灰色虚线原位置**，观察计数变化。
  2. **E36-B**：点击「开始帧动画 / 停止帧动画」，观察 `<animation-list>` 驱动的红→黄→绿轮播（`onDestroy` 中记得 `stop()`）。
- **实验状态**：✅ 已实机验证（顺手明确：`AnimationDrawable` 挂 `android:src` 用 `imageView.drawable` 取、挂 `android:background` 用 `view.background` 取，两者都支持帧动画）

---

## 2. 属性动画核心与改任意属性的 3 种套路（书 7.3.1 ~ 7.3.5）

### 核心三剑客

- **`ValueAnimator`**：数值发动机，不绑定目标对象，只按时长从起点算到终点，在 `addUpdateListener` 里把每帧数值交给你自己处理。
- **`ObjectAnimator`**：继承自 `ValueAnimator`，每帧算完新值后**自动反射调用 `target.setXxx(value)`** 修改目标属性（如 `translationX`、`alpha`，甚至自定义 `PieDrawable` 的 `level`）。
- **`AnimatorSet`**：组合编排器，支持 `playTogether` / `playSequentially` / `play(a).with(b).before(c).after(d)`。

### `ObjectAnimator` 生效的 2 个硬性前提（面试必考）

执行 `ObjectAnimator.ofInt(obj, "abc", ...)` 必须同时满足：
1. `obj` 必须有 **`setAbc()`** 方法；若**只传终点值未传起点值**（如 `ofInt(obj, "abc", 500)`），还必须有 **`getAbc()`** 读取初始值，否则直接 **Crash**。
2. `setAbc()` 内部的修改必须真正反映到 UI 上（触发 `invalidate()` 或 `requestLayout()`），否则内存值变了屏幕却不动。

### 经典难题：为什么直接给 `Button` 的 `width` 做 `ObjectAnimator` 会失效？

- `Button` 继承自 `TextView`，`View.getWidth()` 返回的是当前布局宽度（`right - left`），而 `TextView.setWidth(int)` 改的其实是 **`minWidth` / `maxWidth`**，并不是 `LayoutParams.width`！当按钮布局宽为固定值（`EXACTLY`）时，`setWidth` 根本拉不动按钮。
- **书 7.3.5 给出的 3 种解法**：
  1. **给类加 getter/setter**（前提：拥有源码，如自定义 View）；
  2. **包装类（`ViewWrapper`）代理**：提供 `getWidth()` / `setWidth()` 间接读写 `target.layoutParams.width` 并调用 `target.requestLayout()`；
  3. **`ValueAnimator` + `AnimatorUpdateListener`**：无反射开销，每帧回调里手动更新 `layoutParams.width` 并 `requestLayout()`。

### E37 · 属性动画三联实验（实验台第 2 节）

- **实验代码**：[AnimationLabActivity.kt](lab/app/src/main/kotlin/com/zhao/artexplore/c7/AnimationLabActivity.kt)（`setupE37PropertyAnimators` + `ViewWrapper`）
- **验证步骤**：
  1. **E37-A**：点击「属性动画右移 300px」，观察 `left` 不变而 `tx=300 / x=300`；实测右边按钮可点击、左边虚线框无效，与 E36-A 上下对比。
  2. **E37-B**：依次点击「直接反射(坑)」→「Wrapper」→「ValueAnim」，亲眼对比直接反射拉不动按钮、后两种丝滑拉宽至 2 倍（观察 `view.width` 与 `lp.width`）。
  3. **E37-C**：点击「播放 AnimatorSet」，观察 `ObjectAnimator` 直接驱动第 6 章的 `PieDrawable.level` 展开扇形 + 并行缩放 + 结束后接旋转 360°。
- **实验状态**：✅ 已实机验证（2026-12-17）

E37-A 实机留影——属性动画结束后 `tx=300`、`left=0`，且**新位置**的点击命中（点击=1）：

![E37A 实机：蓝色按钮停在右侧 300px 处，状态栏 tx=300 / left=0、点击=1——与 E36-A 的影像陷阱形成上下对照](img/e37a-新位置可点击.png)

E37-B 三组对照实机留影——直接反射后按钮纹丝不动，Wrapper 后真实翻倍：

![E37B 实机：直接反射(无效)——view.width 与 lp.width 都停在 328，按钮宽度不变（TextView.setWidth 改的是 min/maxWidth）](img/e37b-直接反射坑.png)

![E37B 实机：Wrapper 驱动后按钮真实变宽——view.width=656 与 lp.width=656 同步翻倍，requestLayout 生效](img/e37b-Wrapper生效.png)

E37-C 实机留影——AnimatorSet 播完：`PieDrawable.level` 从 0 推到 10000（金圆张满）+ 宿主 View 放大回 1.0 + 旋转 360°：

![E37C 实机：AnimatorSet 编排完成后金圆张满、宿主恢复原尺寸——ObjectAnimator 直接驱动了非 View 对象的 level 属性（你给 PieDrawable 加的 onLevelChange 在这里生效）](img/e37c-AnimatorSet编排.png)

## 3. 插值器与估值器：时间到数值的两级流水线

分工一句话：**TimeInterpolator 把"时间进度"扭曲成"动画进度"，TypeEvaluator 把"动画进度"换算成"具体的值"**。

![09 属性动画两级流水线：Choreographer 借 VSync 驱动每帧计算时间进度 t，经 TimeInterpolator 扭曲为动画进度 fraction，再由 TypeEvaluator 换算成具体属性值，最后反射调 setter 或回调 updateListener](img/09-属性动画两级流水线.svg)

```text
当前时间 → linear fraction (0~1)
        → TimeInterpolator.getInterpolation(f)    ← 只管"节奏"，输出仍是 0~1（可超界）
        → TypeEvaluator.evaluate(f, start, end)   ← 只管"换算"，输出最终值
        → updateListener / setter → 界面
```

常用插值器的曲线家族（E38 会实测）：

![09 插值器曲线族：横轴时间进度 t、纵轴动画进度 f——Linear 匀速，Accelerate 抛物加速，Decelerate 先快后慢，AccDec S 形，Overshoot 冲过 f=1 再回落](img/09-插值器曲线.svg)

| 插值器 | 曲线特征 |
| --- | --- |
| LinearInterpolator | 匀速（f = t） |
| AccelerateInterpolator | 越来越快（默认 2 次幂，可调幂次） |
| DecelerateInterpolator | 先快后慢 |
| AccelerateDecelerateInterpolator | S 形 |
| OvershootInterpolator | 冲过目标再弹回（fraction 会 > 1） |
| AnticipateInterpolator | 先反向蓄力再出发 |
| BounceInterpolator | 落地弹跳 |

估值器：`ofFloat/ofInt` 自动配 Float/IntEvaluator；颜色渐变用 `ArgbEvaluator`；自定义类型实现 `evaluate(fraction, startValue, endValue)` 即可。

源码工作原理（伪代码，书 7.3 的幕后）：

```text
ValueAnimator.start()
  → 注册到 AnimationHandler（所有动画共享一个 Choreographer 帧回调）
  → 每帧 doAnimationFrame(now):
       linearFraction = (now - startTime) / duration   ← 先算"时间进度"
       fraction = interpolator.getInterpolation(linearFraction)   ← 插值器扭节奏
       value = evaluator.evaluate(fraction, start, end)           ← 估值器换算
       通知 updateListeners；若是 ObjectAnimator 再反射调 setter
```

结论句：**插值器决定"什么时候到哪"，估值器决定"到了表示什么"**。二者都超脱于 View 之外——这正是属性动画"可作用于任意对象"的原因。

### E38 · 五种插值器跑同一条 700ms 平移动画（实验台第 3 节）

- **实验代码**：[AnimationLabActivity.kt](lab/app/src/main/kotlin/com/zhao/artexplore/c7/AnimationLabActivity.kt)（`setupE38Interpolators`）、[c7_animation_lab.xml](lab/app/src/main/res/layout/c7_animation_lab.xml)
- **验证步骤**：依次点 5 个按钮，观察小圆点的移动节奏差异；`adb logcat -s InterpLab` 按 100ms 分桶记录 `(t, fraction)` 轨迹；`OvershootInterpolator(2.5f)` 会冲过深色终点线再弹回。
- **实验状态**：✅ 已实机验证（2026-12-17）

下面重点看 `Overshoot` 冲过深色终点线瞬间的抓拍画面——注意橙色方块整体越过了轨道右缘终点线却未被裁剪：

![E38 实机：OvershootInterpolator(2.5f) 运行至约 300~400ms 峰值瞬间，fraction 达 1.18，橙色方块整块越过深色终点线冲入右侧留白区](img/e38-Overshoot越界瞬间.png)

结合实机 `InterpLab` 采样日志拆解曲线全过程：

```text
D/InterpLab: Overshoot t=0ms   f=0.00
D/InterpLab: Overshoot t=100ms f=0.63
D/InterpLab: Overshoot t=200ms f=1.00   ← 仅用 2/7 时间就已撞上终点线！
D/InterpLab: Overshoot t=300ms f=1.16
D/InterpLab: Overshoot t=400ms f=1.18   ← 越界峰值（超出全程约 18%~19%）
D/InterpLab: Overshoot t=500ms f=1.12
D/InterpLab: Overshoot t=600ms f=1.04
D/InterpLab: Overshoot t=700ms f=1.00   ← 平滑回弹并停在终点线（全程 40 帧，约 16.6ms/帧）
```

- **实机踩坑沉淀（为什么只给轨道设 `clipChildren="false"` 还会被切半边？）**：`ViewGroup.clipChildren` 的真实语义是**"我绘制直接子 View 时，是否把子 View 裁剪在它自己的 bounds 内"**。橙点越出的是轨道 `container_interp` 的边界，而负责裁剪 `container_interp` 边界的是它的父容器（外层根 `LinearLayout`）。因此必须**轨道 + 外层根 `LinearLayout` 两级同时设 `android:clipChildren="false"`**，越界部分才能完整露出来。
- **预期 vs 实测纠正①（Accelerate 的幂次）**：实验传的是 `AccelerateInterpolator(2f)`——直觉以为"factor=2 → t²"，但源码把 factor **翻倍当作指数**（`getInterpolation` 返回 `pow(input, 2 * mFactor)`），实际是 **t⁴**。逐帧像素测量（60fps，逐帧位置误差 <1px）：`t=100ms` 时 f≈0.00（0.143⁴≈0.0004，若 t² 应为 0.02）；`t=350ms` 时五球同刻位置 = **46 / 367 / 368 / 688 / 872 px**（加速/线性/S形/减速/Overshoot 峰值，理论值 46.1/367/368/687.9/872.7 全部吻合）。默认无参构造（factor=1）才是书里说的 2 次幂。另：逐帧 `currentPlayTime` 序列 `0,17,33,50,66,83…` 几乎精确落在 16.67ms 的 VSync 网格上——动画时间轴就是按帧驱动的。

### E39 · 自定义 TypeEvaluator（PointEvaluator 斜飞 + ArgbEvaluator 变色）

- **实验代码**：[AnimationLabActivity.kt](lab/app/src/main/kotlin/com/zhao/artexplore/c7/AnimationLabActivity.kt)（`setupE39Evaluator` + `PointEvaluator`）
- **验证步骤**：点「自定义估值器：斜飞 + 变色」，小方块沿对角线飞到右下角，同时颜色由深蓝 `#4A6FA5` 渐变至金黄 `#E8B04B`。
- **实验状态**：✅ 已实机验证（2026-12-17）

观察 `E39` 动画结束时的实机画面——上方 `E38` 橙点回弹对齐深色终点线，下方 `E39` 方块精准抵达容器右下角并完成蓝→金色彩过渡：

![E39 实机：900ms 动画结束时 fraction=1.00，PointEvaluator 输出终点 Point(1017, 226)，ArgbEvaluator 将方块着色为金色 #E8B04B](img/e39-斜飞变色终点.png)

实机 `EvalLab` 日志清楚印证了**「插值器管快慢节奏，估值器管空间轨迹」**的正交分工：

```text
D/EvalLab: t=0ms   fraction=0.00 point=Point(0, 0)      color=#4A6FA5
D/EvalLab: t=200ms fraction=0.12 point=Point(118, 26)   color=#6D799E   (x/y ≈ 4.54)
D/EvalLab: t=400ms fraction=0.41 point=Point(420, 93)   color=#A38E89   (x/y ≈ 4.52)
D/EvalLab: t=500ms fraction=0.59 point=Point(596, 132)  color=#BB997A   (x/y ≈ 4.52)
D/EvalLab: t=700ms fraction=0.88 point=Point(898, 199)  color=#DCAA5B   (x/y ≈ 4.51)
D/EvalLab: t=800ms fraction=0.97 point=Point(986, 219)  color=#E5AE50   (x/y ≈ 4.50)
D/EvalLab: t=900ms fraction=1.00 point=Point(1017, 226) color=#E8B04B   (x/y ≈ 4.50)
```

- **认知误区澄清**：虽然配了 S 形曲线的 `AccelerateDecelerateInterpolator`（首尾 100ms 仅推进 `0.03`，中间 100ms 推进 `0.18`），但由于 `PointEvaluator` 对 `x`、`y` 用同一个 `fraction` 做线性插值（$x = f \cdot X_{\max},\ y = f \cdot Y_{\max}$），任意时刻比值 `x / y ≈ 4.50` 恒定，因此**空间轨迹依然是笔直的对角线**，只是沿直线的飞行速度"先慢→中快→后慢"。若想飞出抛物线弧线，应修改**估值器**（例如令 $x$ 取 $f$、$y$ 取 $f^2$），而非换插值器。
- **预期 vs 实测纠正②（颜色插值不在 sRGB！）**：按"逐通道 sRGB 直线插值"算 `fraction=0.41` 时的 R 通道应约为 `74 + 0.41×(232−74) ≈ 139`，实测却是 **163**（`#A38E89`），且三通道各自反推出的 fraction 不一致。翻源码（本机 `~/Library/Android/sdk/sources/android-36/android/animation/ArgbEvaluator.java:70–89`）真相大白：`ArgbEvaluator` 先把 sRGB 各通道 `pow(x, 2.2)` **解码到线性光空间**、在那里做直线插值、再 `pow(x, 1/2.2)` 编码回 sRGB——这样混色在视觉亮度上才均匀（sRGB 空间直插会让中间色偏暗）。有意思的是它的方法注释至今还写着 "Each channel is separately linearly interpolated"，指的是**线性光空间**而非 sRGB。动画之外，`GradientDrawable` 颜色过渡、Compose 的色彩插值也都是这个套路。

---

## 4. 属性动画 AOSP 源码主干与生产避坑清单（书 7.3.7 & 7.4）

### 认知误区澄清：单线程 `Looper` 怎么"同时"跑 50 个动画？必须靠 `AnimatorSet` 吗？

- **常见直觉误区**：主线程 `Handler / MessageQueue` 是单线程串行队列，没法并发跑 50 个动画；想要 50 个动画同时动，必须把它们塞进 `AnimatorSet`。
- **底层真相**：
  1. **UI 动画的"同时运行"不是开 50 个线程**，而是在**同一个 `16.6ms` 的 VSync 帧**里，用**同一个帧时间戳 `frameTime`** 把 50 个动画的新属性值一口气算完改完，随后由渲染管线一次性绘制上屏——人眼看到的就是 50 个 View 齐刷刷同帧变化。
  2. **不用 `AnimatorSet` 也能同帧并发**：直接连写 50 行 `anim.start()`，它们都会注册进主线程唯一的 **`AnimationHandler`** 列表中；`AnimatorSet.playTogether()` 只是一个编排器（帮你管理先后依赖并统一调用子动画的 `start()`），真正实现多动画同帧调度的幕后总管是 `AnimationHandler`。

对比一下"每个动画各自 `postDelayed(16ms)`"与"AOSP `AnimationHandler` 单帧多路复用"的架构差异：

![09 AnimationHandler 帧多路复用：反例各自 postDelayed(16ms) 造成 50 条消息拥堵、时间戳错位且无同步屏障易被 40ms 普通消息卡死；正解通过 ThreadLocal 单例 AnimationHandler 汇聚所有活跃动画，每帧仅借 Choreographer 回调 1 次并以同一时间戳 t=1016ms 循环驱动全部动画后统一重绘](img/09-AnimationHandler帧多路复用.svg)

从上图可以看出，AOSP 用一个线程级总管一次性解决了**消息风暴**、**多动画相位撕裂**和**VSync 同步屏障优先调度**三大难题。

### AOSP 源码主干抓大放小（基于 `android-36` 真实源码）

追踪 `ObjectAnimator.start()` 到属性刷新的四步核心链路：

```text
1. ValueAnimator.start(playBackwards)                  [ValueAnimator.java:1117]
   ├─ 校验 Looper.myLooper() != null（无 Looper 的子线程调 start 直接抛 AndroidRuntimeException！）
   └─ addAnimationCallback(0)
        └─ AnimationHandler.getInstance()              [AnimationHandler.java:117, ThreadLocal 单例]
             └─ addAnimationFrameCallback(this)        [AnimationHandler.java:312]
                  ├─ 若 mAnimationCallbacks 为空，才向 Choreographer 注册 1 次 mFrameCallback
                  └─ mAnimationCallbacks.add(this)     ← 把当前 Animator 登记进总管列表

2. 硬件 VSync 到来 → Choreographer 唤醒 mFrameCallback.doFrame(frameTimeNanos)
   └─ AnimationHandler.doAnimationFrame(frameTime)     [AnimationHandler.java:395]
        ├─ 遍历 mAnimationCallbacks，对每个动画调用 callback.doAnimationFrame(frameTime)
        └─ 若 mAnimationCallbacks.size() > 0，继续注册下一帧 VSync（列表空了自动停表省电！）

3. ValueAnimator.doAnimationFrame(frameTime)           [ValueAnimator.java:1532]
   └─ animateBasedOnTime(currentTime)                  [ValueAnimator.java:1404]
        ├─ 计算线性时间进度 fraction = (currentTime - mStartTime) / scaledDuration
        └─ animateValue(currentIterationFraction)
             ├─ fraction = mInterpolator.getInterpolation(fraction)   ← 插值器扭节奏
             ├─ PropertyValuesHolder.calculateValue(fraction)         ← 估值器算新值
             └─ 回调所有 mUpdateListeners

4. ObjectAnimator.animateValue(fraction)               [ObjectAnimator.java:972]
   ├─ super.animateValue(fraction)                     ← 先走上面第 3 步算好新值
   └─ PropertyValuesHolder.setAnimatedValue(target)    ← 把新值写进 target 属性
```

**工业级源码比我们的 Mini 伪代码多防了哪 4 个坑？**
1. **遍历中安全删除（防 `ConcurrentModificationException`）**：动画在 `onAnimationEnd` 里可能立刻 `cancel` 或启动新动画，所以 `AnimationHandler.removeCallback()`（`:351`）并不直接 `ArrayList.remove`，而是先 `mAnimationCallbacks.set(id, null)` 标脏（`mListDirty = true`），等整帧循环跑完再统一调用 `cleanUpList()` 倒序清理。
2. **`int` / `float` 的 JNI 快车道（绕过 Java 反射装箱开销）**：`PropertyValuesHolder.java:1276, 1423` 对返回 `void`、单参为 `int` 或 `float` 的 setter（如 `setTranslationX(float)`），启动时通过 `nGetFloatMethod` 拿到 Native 层 `jmethodID`，每帧直接走 JNI `nCallFloatMethod`（`:1387`），避免了每帧 `Float.valueOf()` 装箱与 Java 反射安全检查！
3. **首帧重绘卡顿补偿（`CALLBACK_COMMIT`）**：若启动动画那一帧刚好撞上沉重的布局测量（耗时 40ms），`AnimationHandler`（`:326, :406`）会在该帧 `traversal` 绘制提交后修正 `mStartTime`，防止动画第一帧刚露面就突兀跳掉一大截。
4. **开发者选项全局时长缩放（`sDurationScale`）**：`ValueAnimator.java:96, 696` 会乘以系统动画缩放系数；当用户在系统设置中"关闭动画（`0x`）"时，动画单帧直跳终点并正常回调 `onAnimationEnd`，保证依赖动画结束回调的业务流程不会卡死。

---

### 头号杀手：无限循环属性动画的六环强引用泄漏链

顺着上面的 `AnimationHandler` 源码往回看，当启动 `repeatCount = ValueAnimator.INFINITE` 的属性动画却在退出 `Activity` 时忘了 `cancel()`，一条**无任何弱引用缓冲的六环强引用锁链**就形成了：

![09 无限循环动画内存泄漏引用链：主线程 Thread → ThreadLocal sAnimatorHandler → AnimationHandler.mAnimationCallbacks → 永不结束的 ObjectAnimator → mTarget(ObjectAnimator.java:74 强引用)/mUpdateListeners → View.mContext → 已销毁的 Activity；唯有在 onDestroy 调用 animator.cancel() 才能从第 3 环与第 4 环之间一刀斩断](img/09-无限循环动画内存泄漏引用链.svg)

> **源码实证（`ObjectAnimator.java:74`）**：早期部分 Android 版本曾尝试把 `mTarget` 设为 `WeakReference`，但那会导致 `ObjectAnimator.ofInt(new ViewWrapper(btn), ...)` 这类无外部变量持有的包装对象在半途被 GC 回收、动画突然暴毙；因此在当前 AOSP（`android-36`）中，**`private Object mTarget;` 是实打实的强引用**！哪怕一行 `UpdateListener` 都不写，只要 `ObjectAnimator` 绑了 `View` 且无限循环未 `cancel()`，`View.mContext` 就会把整个已销毁的 `Activity`、整棵 `DecorView` 视图树永久钉死在内存里，同时后台每 `16.6ms` 持续空转消耗 CPU 与电量。

- **易混错题辨析：如果是 `600ms` 的普通单次属性动画，退出 `Activity` 时忘了 `cancel()`，也会永久泄漏吗？**
  - **直觉误区**：没调 `cancel()` 就没有手动调 `removeCallback`，引用链一直挂着，所以也会永久泄漏。
  - **源码真相（只是延迟最多 `600ms` 回收，不会永久泄漏）**：看 `ValueAnimator.doAnimationFrame()`（`ValueAnimator.java:1584-1588`）：
    ```java
    boolean finished = animateBasedOnTime(currentTime);
    if (finished) {
        endAnimation(true); // 内部自动调用 removeAnimationCallback() 从总管列表摘除！
    }
    ```
    单次动画在后台跑满剩下的 `600ms` 后，`finished` 变为 `true`，**系统会自动把它踢出 `AnimationHandler.mAnimationCallbacks`**，引用链随即断开，下次 GC 即可正常回收 `Activity`。只有 **`repeatCount = INFINITE`** 永远达不到 `finished == true`，才会赖在列表里造成**永久泄漏**。（注：生产代码中单次动画同样推荐在 `onDestroy` 统一 `cancel()`，避免这 `600ms` 窗口期内回调去访问已释放资源引发崩溃。）

---

### 生产实践与面试高频避坑清单（书 7.4 全景提炼）

| 避坑项 | 踩坑现象与根因 | 生产标准解法 |
| --- | --- | --- |
| **1. 无限循环属性动画泄漏** | `repeatCount = INFINITE` 的动画常驻 `AnimationHandler.mAnimationCallbacks`，强引用链锁死 `View` 与 `Activity`，且后台每帧持续空转 | 在 `Activity.onDestroy()` 或自定义 `View.onDetachedFromWindow()` 中**必须调用 `animator.cancel()`** |
| **2. 帧动画 OOM** | `AnimationDrawable` 一次性加载多张高分辨率大图，帧数一多直接撑爆堆内存触发 `OutOfMemoryError` | 帧数多/尺寸大时改用属性动画、Lottie/PAG 或 SurfaceView 逐帧解码复用 `inBitmap`，严禁几十张大图塞 `<animation-list>` |
| **3. View 动画状态残留** | 对 View 播完补间动画（尤其 `fillAfter = true` 或循环动画）后调用 `view.setVisibility(GONE)` 失效，或移除 View 时画面残影锁死 | 隐藏或移除 View 前先调用 **`view.clearAnimation()`** 清除父容器记录的 `Transformation` |
| **4. 动画坐标不要硬编码 `px`** | 代码里写死 `300f`（px）在不同 `density` 手机上位移天差地别 | 统一使用 `dp` 换算：`TypedValue.applyDimension(COMPLEX_UNIT_DIP, dp, resources.displayMetrics)` |
| **5. 复杂动画开启硬件加速离屏缓存** | 动画每帧触发复杂自定义 View 重绘（`onDraw`）导致掉帧卡顿 | 动画期间临时开启 `view.setLayerType(LAYER_TYPE_HARDWARE, null)`（或 `ViewPropertyAnimator.withLayer()`），把 View 缓存为 GPU 纹理，**动画结束后务必切回 `LAYER_TYPE_NONE`** 释放显存 |

---

### E40 · 无限循环动画内存泄漏现场与 `TODO()` 修复（实验台第 4 节）

- **实验代码**：[InfiniteLeakActivity.kt](lab/app/src/main/kotlin/com/zhao/artexplore/c7/InfiniteLeakActivity.kt)（`releaseManagedAnimations`）、[c7_infinite_leak.xml](lab/app/src/main/res/layout/c7_infinite_leak.xml)、[AnimationLabActivity.kt](lab/app/src/main/kotlin/com/zhao/artexplore/c7/AnimationLabActivity.kt)（`setupE40LeakLab`）
- **验证步骤**：
  1. **复现泄漏现场**：打开无限动画子页 → 点「① 启动无限动画（不清理 · 复现泄漏坑）」→ 退出子页 → 点父页面「触发 GC 检查泄漏」。
  2. **清场并验证 `TODO()` 修复**：点「清场复位」→ 再次进入子页点「② 启动无限动画（走你的 onDestroy 修复 TODO）」→ 退出子页 → 点「触发 GC 检查泄漏」。
- **实验状态**：✅ 已实机验证（2026-12-17）

先看模式①未调用 `cancel()` 退出子页后的实机抓拍——即使连续两次请求 ART GC，底部状态栏依然报警 `销毁未回收(泄漏)=1`，且后台幽灵空转帧一路飙升至 `607+`：

![E40A 实机：模式①故意未在 onDestroy 调用 cancel()，退出子页并触发 GC 后状态栏显示「⚠️ 存在泄漏! | 已回收=0, 销毁未回收(泄漏)=1 | 幽灵空转帧=607」](img/e40a-无限动画泄漏现场.png)

再看模式②走完你编写的 `releaseManagedAnimations()`（`radarAnimator?.cancel()` + `clearAnimation()`）后的前后对比实机图——`onDestroy` 一执行动画立即停表，GC 后 `已回收=1, 销毁未回收(泄漏)=0`：

![E40B 实机：模式②在 onDestroy 执行 cancel() + clearAnimation() 后退出子页，触发 GC 后状态栏显示「✅ 无泄漏 | 已回收=1, 销毁未回收(泄漏)=0」](img/e40b-TODO修复后零泄漏.png)

实机 `LeakLab` + `LifeCycle` 双标签日志对比实锤：

```text
# 模式①（未 cancel）：onDestroy 后每 0.5 秒（30 帧）仍在后台持续空转刷屏！
D/LifeCycle: [无限动画子页#6a99a5a@task112] onDestroy
D/LeakLab  : [实例#1 模式①(故意不清理·泄漏)] destroyed=true frame=61  totalGhostFrames=59
...
D/LeakLab  : [实例#1 模式①(故意不清理·泄漏)] destroyed=true frame=571 totalGhostFrames=569
D/LeakLab  : GC 检测完毕 -> 已回收=0, 泄漏存活=1, 幽灵空转帧=607

# 模式②（走 onDestroy 修复逻辑）：onDestroy 后幽灵日志彻底清零，实例被 GC 顺利回收！
D/LeakLab  : [实例#2 模式②(走修复TODO)] destroyed=false frame=31   ← 退出转场动画期间最后 30 帧（跨章印证 01 课：finish 后先让父页 onResume，约 500ms 后子页才 onDestroy）
D/LifeCycle: [无限动画子页#f80b83d@task112] onDestroy              ← 执行 cancel() + clearAnimation() 斩断锁链！
D/LeakLab  : GC 检测完毕 -> 已回收=1, 泄漏存活=0
```

- **代码细节补充**：清理监听器时注意区分两个 API——`animator.removeAllListeners()` 清的是生命周期监听器（`onAnimationStart/End`），而清理每帧数值回调要用 **`animator.removeAllUpdateListeners()`**（在 `ValueAnimator` 上）。只要调了 `cancel()` 并将成员变量置 `null`，`Animator` 从总管列表摘除后就会连同内部监听器列表一起被 GC 回收；若该 `Animator` 还可能被外部复用或持有，把 `removeAllListeners()` 与 `removeAllUpdateListeners()` 一并调上最稳妥。
