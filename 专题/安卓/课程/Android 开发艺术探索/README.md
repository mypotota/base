# Android 开发艺术探索 学习笔记

任玉刚《Android 开发艺术探索》精读课程 · 开始于 2026-12-15

按书的章节顺序逐章精讲，每章配套可运行的 Android Demo（[lab/](lab/)），边学边写、动手验证书中的每一个关键结论。中级起步，侧重原理推导与面试高频考点。学习方法是：先讲原理 → 预测实验结果 → 跑 Demo 验证 → 读关键源码。

| 课次 | 章节 | 笔记 | 内容 | 状态 |
| --- | --- | --- | --- | --- |
| 01 | 第1章·上 | [Activity 生命周期](01-Activity生命周期.md) | 正常情况七回调、典型场景逐一验证、异常情况（配置重建/进程回收）与数据恢复 | 已完成（E1~E7 实验全通过，含 onSaveInstanceState 实机纠错） |
| 02 | 第1章·下 | [Activity 启动模式](02-Activity启动模式.md) | 四种 launchMode、onNewIntent、常用 flags、隐式启动与 intent-filter 匹配 | 已完成（E8~E14 实测全通过，onNewIntent 时机实机纠正） |
| 03 | 第2章 | [IPC 机制](03-IPC机制.md) | Serializable/Parcelable、Binder 原理、AIDL、Messenger、Binder 连接池 | 已完成（E15~E19 全实测通过；ContentProvider/Socket/文件共享按概念掌握未建实验） |
| 04 | 第3章·上 | [View 基础与滑动](04-View基础与滑动.md) | 坐标体系、MotionEvent、TouchSlop、VelocityTracker、五种滑动方式 | 已完成（E20~E23 实测通过：坐标恒等式/999px/五种滑动对照/Scroller 帧序列） |
| 05 | 第3章·下 | [事件分发机制](05-事件分发与滑动冲突.md) | 分发三剑客、事件传递规则、常见滑动冲突场景与解法 | 已完成（E24~E26 + R4 实测通过，CANCEL 现场完整入镜） |
| 06 | 第4章 | [View 工作原理](06-View工作原理.md) | measure/layout/draw 三流程、MeasureSpec、自定义 View 四类实践 | 已完成（E27~E30 实测通过：组合表/流程顺序/wrap_content 修复/内容驱动尺寸+文字裁剪修复） |
| 07 | 第5章 | [RemoteViews](07-RemoteViews.md) | 通知栏/桌面小部件、RemoteViews 的构造与反射机制 | 已完成（E31 通知回放实拍 + E32 小部件全链路，RemoteViews 指纹前后对比实锤） |
| 08 | 第6章 | [Drawable](08-Drawable.md) | 各类 Drawable 分类解析、自定义 Drawable | 已完成（E33~E35 实测通过：XML 家族渲染/selector 状态机/level 驱动/自定义 PieDrawable 契约） |
| 09 | 第7章 | [Android 动画](09-Android动画.md) | View 动画、帧动画、属性动画、插值器与估值器、动画实践建议 | 已完成（E36~E40 全实测通过：热区陷阱/属性动画三套路/插值估值流水线/AOSP源码与无限动画泄漏修复闭环） |
| 10 | 第8章 | [Window 与 WindowManager](10-Window与WindowManager.md) | Window 体系、WindowManager 添加 View、Window 类型与权限 | 已完成（E41~E43 实测通过：三权分立/类型门禁/token 出生证明；子窗口 Panel 等按概念掌握未建实验） |
| 11 | 第9章 | [四大组件工作过程](11-四大组件工作过程.md) | Activity/Service/BroadcastReceiver/ContentProvider 的工作原理 | ✅ 已完成（E44~E48 全实机验收：四箭头时序 / Intent 指纹+门禁走读 / Service 双链 / 广播专线三件套（隐式死信+context 真身双纠正）/ Provider CRUD（同进程主线程直调纠正）——2026-12-24 收官） |
| 12 | 第10章 | 消息机制 | 与已完成的 [Handler 消息机制专题](../Handler%20消息机制/README.md) 互相印证 | ✅ 已完成（E49 串行性+死循环≠ANR+死线程投递、E50 IdleHandler「空闲」定义+保活轰炸、E51 裸Thread抢跑 vs HandlerThread 串行 vs IntentService 自动退役、E52 延迟消息泄漏链+对照组污染事故，2026-12-24 收官） |
| 13 | 第11章 | 线程和线程池 | AsyncTask、HandlerThread、IntentService、ThreadPoolExecutor 参数详解 | ✅ 已完成（E53 串/并行对照：进程级串行且换线程+池参数 1/20/3s 版本纠正；E54 七字诀逐字应验：queue 数值实锤+Abort/CallerRuns 拒绝对照+串行=队列属性三连应验；含 11 章避坑清单，2026-12-24 收官） |
| 14 | 第12章 | Bitmap 加载和 Cache | Bitmap 高效加载、LruCache/DiskLruCache、图片三级缓存 | ✅ 已完成（E55 16MB vs 26KB 六百倍落差+采样算法 height/2 起步纠正；E56 LRU 场景A/B 命运反转；E57 DiskLruCache journal 心电图+五段头 vs 书四段纠正；含 12 章避坑清单，2026-12-25 收官） |
| 15 | 第13章 | [综合技术](15-综合技术.md) | 典型开源库选型思路（图片/网络/异步/依赖注入） | ✅ 已完成（走读课无实验：Glide 骨架 7 层对号入座（自有 4/7 零件 + 3 防御件）/OkHttp 七环洋葱 + 两个插桩点差异 + Retrofit 定位/协程三对三填平 AsyncTask 硬伤 + 时间线陷阱裁决/DI 单例账单 → Hilt + 事件总线三代演进；含 13 章避坑清单，2026-12-25 收官） |
| 16 | 第14章 | [JNI 和 NDK](16-JNI和NDK.md) | JNI 基础、NDK 开发、Native 方法注册方式 | **已完成**（E58 ✅ 静态/动态注册+C调Java+错配 ULE 首调才炸；E59 ✅ 密文三处对账+jboolean 截断+jstring 句柄翻译+pending 异常纠正；E60 ✅ 引用类型三寿命——GlobalRef 跨调用保活、强/弱验尸 gc×2 生死对照、悬空 LocalRef CheckJNI 抓包 SIGABRT，2026-12-26；E61 ✅ 交叉编译与 ABI 走读——12 份方言副本、Mac 上 ELF 实拍、strip −87%、APK 四 ABI 全打包（设备侧赌③并入 E62），2026-12-27；E62 ✅ loadLibrary 物理终点实机终审——零提取裁决（lib/arm64 空壳 + nativeloader 自报 base.apk! zip 内部路径）、/proc/maps 被 SELinux 挡改走日志取证，2026-12-28；E63 ✅ CMake 指挥权+abiFilters 动刀三赌三中（12→3 副本、APK −1.94MB=836KB lib+1.11MB zipflinger 增量空洞 clean 归零）+loadLibrary 五级跳源码对账，书 14.2 收官，2026-12-28；2026-12-28 全章收官：E58~E63 全实机验收 + 费曼检验（六道关卡：名字契约找得到/字节契约读得懂/运行纪律用不死）+ 全章避坑清单 6 条） |
| 17 | 第15章 | [性能优化](17-性能优化.md) | 布局/绘制/内存/响应速度优化、ANR、OOM、MAT 分析 | 进行中（2026-12-28 开课：E64 ✅ 布局优化三样本实测——深嵌套 1636μs/浅嵌套 1420μs/扁平 1155μs，裁决"主犯=inflate 节点税 84%、深度税仅 measure 段 +31%"；ViewStub 节点账 7→10 纠正"零开销"误解 + 二次点击 IllegalStateException 实锤；SVG《17-布局开销三样本与深度税》；E65 过度绘制待开） |

## 实验

- [lab/](lab/)：贯穿全书的 Android Demo 工程 `ArtExplore`（Kotlin），随课程进度持续扩充。运行方式见 [lab/README.md](lab/README.md)。
- [img/](img/)：讲义插图图床——实机截图（`e编号-描述.png`，400px 宽）与手绘 SVG 图解（如 05 课分发链路时序图），图片"随文走"嵌在各课讲解段落中。

学习路径：原理讲解 → 预测结果 → 动手实验 → 源码印证。相关专题：[Handler 消息机制](../Handler%20消息机制/README.md)（对应第10章）、[深入理解 Android 卷 I](../深入理解%20Android%20卷%20I/README.md)（Framework 侧视角）。
