# 08 · Drawable：不占布局的"可绘制物"

《Android 开发艺术探索》第 6 章 · 更新于 2026-12-17

Drawable 是一个抽象类：**"我可以画到你给我的 Canvas 上，但我不是 View"**——没有事件、没有 measure/layout，只有一个 bounds（setBounds 设定的矩形）和一个 draw。它最常以 XML 的形式躺在 drawable/ 目录里，充当 View 的背景、ImageView 的内容。这一章轻，但 selector 的状态顺序、clip/level 的数值协议、自定义契约这几处细节全是实战雷区。

对应实验：[lab/](lab/) `c6` 包的 Drawable 画廊。

## 1. 家族速查表（书 6.2 全景）

| 类型 | XML 根标签 | 语义 | 典型用途 |
| --- | --- | --- | --- |
| BitmapDrawable | `<bitmap>` | 包一张位图，可平铺/抗锯齿 | 图片展示 |
| NinePatchDrawable | `<nine-patch>` | 点九图，可拉伸保圆角 | 聊天气泡 |
| GradientDrawable | `<shape>` | 纯几何：oval/rectangle/line/ring（注意不是 ShapeDrawable） | 按钮/分隔线/圆环 |
| StateListDrawable | `<selector>` | **按状态切换**不同 Drawable | 按钮按压态 |
| LayerDrawable | `<layer-list>` | 多层叠放，可逐层偏移（后项盖前项） | 卡片阴影、进度条底 |
| InsetDrawable | `<inset>` | 给内部 Drawable 四周加内边距 | 背景比 View 小一圈 |
| LevelListDrawable | `<level-list>` | 按 level(0~10000) 切换 | 信号强度/电量格 |
| TransitionDrawable | `<transition>` | 两层之间淡入淡出切换 | 亮暗背景过渡 |
| ScaleDrawable | `<scale>` | 按 level 缩放（level=0 不可见） | 少用，clip 替代 |
| ClipDrawable | `<clip>` | 按 level **裁剪显示**（level=0 全裁不可见） | 进度揭示、相册翻页 |

> 几个高频坑点：
> - **类名误区**：XML 的 `<shape>` 实际解析为 **`GradientDrawable`**；`ShapeDrawable` 是纯代码包装 `Shape` 对象的类（书 6.2.3 节标题容易让人混淆）。
> - **`ring` 默认不显示**：`<shape android:shape="ring">` 的 `android:useLevel` 默认为 `true`，作为普通背景时必须显式写 `android:useLevel="false"`，否则默认 `level=0` 画不出来。
> - **`level=0` 空白坑**：后四个属于 **level 驱动家族**（统一吃 `setLevel(0~10000)`）。新建 Drawable 默认 `level=0`，`ClipDrawable`/`ScaleDrawable` 不手动设初值就是全透明/空白。

## 2. selector 的状态机与顺序坑

selector 从上往下**逐项匹配**，命中即停——所以"最具体的条件写最前面，无条件兜底项放最后"：

```xml
<selector>
    <item android:state_pressed="true"  … />  ← 按下时命中这里
    <item                               … />  ← 兜底：不匹配任何状态才算它
</selector>
```

坑：把无条件项写在最前面，后面的 pressed 分支**永远不会命中**（XML 不报错，只是按钮"按了没反应"）。另外 View 的状态不止 pressed：focused/selected/checked/activated 都能驱动 selector。

## 3. level 驱动家族与 Clip 实战

`Drawable.setLevel(0~10000)` 是 clip/scale/levelList/transition 的统一驱动协议：

- ClipDrawable：`clipOrientation`（水平/垂直）+ `gravity`（从哪边保留），level=0 全裁、10000 全显——**图片渐显/进度揭示**的标准解法（书 6.4.2 相册翻页例子）；
- TransitionDrawable：`startTransition(ms)` 在两层间渐变，`reverseTransition()` 反向。

注意 View 上拿到的要真的"是"那个 Drawable：ImageView 用 src 引入 clip 后，通过 `imageView.drawable.level = …` 驱动。

## 4. 自定义 Drawable 的最小契约（书 6.3）

继承 Drawable 必须实现 4 个方法 + 2 个建议：

```text
必须:  draw(Canvas)                ← 内容全在这画，bounds 从 getBounds 拿
必须:  setAlpha / setColorFilter / getOpacity
建议:  getIntrinsicWidth/Height    ← 有自然尺寸时返回（ImageView wrap_content 会用）
注意:  bounds 为空矩形时 draw 也会被调——先判 isEmpty
注意:  改变了外观要调用 invalidateSelf()（内部回调 Callback 重画宿主）
```

它的轻在于：不进 View 树、无 measure/layout，随用随挂（`view.background = …` / `imageView.setImageDrawable`）。

## 5. 实验清单与实机留影

### E33 · XML 家族渲染 ✅

oval 蓝圆带描边、ring 绿环、layer-list 蓝底金内衬——三种 XML 描述即插即用：

![E33 实机：画廊默认态。上三行依次 oval/ring/layer-list；selector 按钮此时绿色（默认态）；clip 图标按 level=40% 只露出左半段；最下方 PieDrawable 还是纯底色（draw 待实现，E35 验收）](img/e33-gallery.png)

### E34 · selector 状态机 ✅

按住按钮的瞬间截屏（注入 motionevent DOWN）——绿变红，命中 selector 第一条 pressed 分支：

![E34 实机：按住瞬间按钮红底——自上而下首个命中项生效](img/e34-selector-按下.png)

松手回绿（回落到无条件的兜底分支）：

![E34 实机：松手后回绿——兜底分支生效，顺序就是状态机的优先级](img/e34-selector-松开.png)

### E35 · level 驱动 ✅ 全部通过（clip 渐显 + PieDrawable 扇形）

clip 滑杆拖到 ~95% 后，安卓图标几乎完整渐显：

![E35 前半实机：ClipDrawable 随 level(0~10000) 水平揭示图标——数值协议驱动裁剪](img/e35-clip渐显.png)

`draw()` 实现后（E35 后半 ✅）——level 0 → 空底、level 100 → 满圆，中间任意张角连续可调：

![E35 后半实机：level=100 时金色扇形张满 360°（自正上方顺时针），深蓝底做衬——自定义 Drawable 的最小契约验收通过](img/e35-pie满圆.png)

（对照：`img/e35-pie空底.png` 是 level=0 的样子——只剩深蓝底矩形。三张截图的滑杆位置与扇形张角一一对应，level→角度的换算协议实锤。）

## 6. 面试自查清单

1. Drawable 和 View 的区别？——无事件/无布局流程，只有 bounds + draw；轻、可跨 View 复用。
2. selector 匹配规则？——自上而下首个命中项；兜底项必须放最后。
3. ClipDrawable 的 level 协议？——0~10000；0 全裁 10000 全显，配合 clipOrientation/gravity。
4. 自定义 Drawable 必须实现哪些方法？——draw + setAlpha/setColorFilter/getOpacity；有自然尺寸再给 getIntrinsic。
5. 两个 View 共享同一个 Drawable 会怎样？——① 若传**同一实例**，会共享 `bounds`/`level`（互相覆盖尺寸）且后绑定的 View 会顶掉前者的 **`Callback`**（前者收不到重绘通知）；② 若在 XML 中引用**同一资源**，虽各自 inflate 出新实例，但底层共享 **`ConstantState`**，直接改 `alpha` 等属性会互相波及，独立修改前需先调 **`mutate()`**。
6. 大图用 BitmapDrawable 要注意什么？——inSampleSize/抗锯齿/平铺属性；大图内存见第 12 章预习。

## 关联

- 06 课：onDraw 的画笔颜料很多就来自 Drawable（view.background）。
- 第 12 章 Bitmap 加载时会回头补 BitmapDrawable 的内存视角。

