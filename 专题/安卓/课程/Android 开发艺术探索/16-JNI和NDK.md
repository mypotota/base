# 第 16 课 · JNI 和 NDK（书第 14 章）

> 进度：开课（2026-12-25）。课型回归**实验课**——要写 C 代码、看 JNI 日志。
> 全新领地，但回指密集：Java↔Native 的握手协议是课程"两端契约"主线的又一次登场；用户另有 AOSP 8.1/H16 移植实战背景可对照。

## 0. 双源对照地图

| 书 14 章主题 | 已掌握来源 | 本课方式 |
|---|---|---|
| 14.1 JNI 基础（native 声明、加载、注册） | E49 实拍过 MessageQueue 的 `nativePollOnce`（native 方法就在最核心的 Java 类里）；AOSP 实战见过的 native 调用 | 实测 E58：静态注册 vs 动态注册 |
| 14.2 NDK 开发（CMake、.so 构建） | 全新（Gradle 外部原生构建） | 实验台脚手架 + 关键配置走读 |
| 数据类型映射与描述符 | 全新 | 实测对照表（Java 类型 ↔ JNI 签名） |
| 引用类型与异常 | E52 的 WeakReference 验尸手法 | JNI 版引用对照（LocalRef/GlobalRef） |

### 开课痛点（苏格拉底提问 · 2026-12-25）

**摆矛盾**：Java 方法跑在 ART 虚拟机上执行**字节码**；C/C++ 编译成**机器码**、CPU 直接执行——ART 不认识 C 函数，CPU 不认识字节码，两个执行世界隔着虚拟机。但你早就见过它们握手的证据：E49 的 `nativePollOnce` 是 Java 类 MessageQueue 里的 native 方法；E55 解码 2048×2048 大图，真正干像素活的其实是 native 层的 skia——**Java 是怎么"按到"那行 C 代码的？**

**提问**：Java 侧 `native fun hello(): String` 这一行声明，和 .so 文件里某个 C 函数，靠什么**契约**对上号？（支点：本课程"两端契约"主线——Bundle key 配对、Parcelable 顺序配对、Manifest 组件登记——这次又是两端，猜猜契约长什么样？）

**用户卡壳（"我不知道"）→ 已讲透（2026-12-25）**。卡点：'设计协议'太抽象、无抓手。

### 静态注册：全系列最弱的两端契约（靠名字约定）

**公式：`Java_ + 完整类名(点→下划线) + _ + 方法名`**——双方各自默写同一份"形状标准"，谁也没登记谁（类比插头插座）。

三个关键角色：
1. `System.loadLibrary("xxx")` → 装载 `libxxx.so` 进程（lib 前缀/.so 后缀是 Linux 约定），时机放 companion `init{}`；
2. ART 查号台：首次执行到 external 调用点 → 按公式拼符号 → .so 里 `dlsym` 查找；
3. 隐藏参数 `(JNIEnv* env, jobject thiz)`——`env` 是 C 碰 Java 的一切能力入口（建字符串/调方法/抛异常全走它），`thiz`≈Java 的 `this`（静态方法为 `jclass`）。

**数据翻译也是契约的一半**：返回 `jstring` 必须 `env->NewStringUTF(...)` 构造，不能直接 return C 字符串。

坑：包名含 `_` 要转义成 `_1`（本课程包名幸运避开）。

**弱契约的代价**：改 Kotlin 方法名忘改 C 函数名 → 编译期无事、运行时首次调用炸 `UnsatisfiedLinkError`——错误推迟到用户手上。

### 由此引出 14.2 工业正解：动态注册

.so 加载时 ART 回调 `JNI_OnLoad` → `RegisterNatives` 把「Java 方法 ↔ C 函数指针」显式登记进表（方法名+签名+函数指针三元组）——**"两端契约"主线从"靠名字撞"升级为"启动时主动挂号"**，与 Manifest 组件登记同构，错误从运行时提前到加载期。

**E58 实测收官（2026-12-26 真机 Android 17 / API 37）**。开跑前赌点：错配什么时候炸？用户赌 **C（首次调用）**——应验。

### E58 四连实测

| 实验 | 结果 | 证据（logcat 同 pid 过滤） |
|---|---|---|
| ① 静态注册 | helloFromCpp 名字撞上公式，C 返回「Hi from C++」；**tid=调用者线程**（C 不新开线程） | `[Java→C] 调用 helloFromCpp() thread=main` → `JniNative: helloFromCpp 被调到了！tid=7137` → `收到 C 的返回`（16:24:06.560 同毫秒三行） |
| ② 动态注册 | C 函数名 `native_add` ≠ 公式照样命中，17+25=42——**挂号表不看名字** | `JniNative: native_add(17, 25) = 42 —— 函数名不按公式照样被调到`（16:23:03.161） |
| ③ C 调 Java | `env->CallVoidMethod` 回电 `onNativeCallback`——Java→C→Java 完整闭环，同线程往返 | `JniNative: C 侧：我准备回头调 Java 的 onNativeCallback 了（tid=602）` → `onNativeCallback 收到回电 thread=main`（16:23:18.420 同毫秒） |
| ④ 错配炸弹 | **首次调用才炸**（编译期 ✗ 拦、loadLibrary ✗ 拦）；ART 错误信息自己报出尝试过的两个公式名（基础形 + `__` 重载变体形） | `E/zhao.artexplore: No implementation found for ...JniLabActivity.sayHiVsCpp() (tried Java_com_zhao_artexplore_c14_JniLabActivity_sayHiVsCpp and ...sayHiVsCpp__)`（16:23:32.166） |

类加载瞬间（e58 开屏页）：`JNI_OnLoad：动态注册完成，nativeAdd / nativeCallJava 已挂号（此刻还没人点过按钮！）`与 `loadLibrary 返回` **同毫秒成对**（16:24:02.240）——动态契约的挂号时机=加载期，比任何点击都早。

![JNI 两种注册契约对比：左静态注册三段时间线（编译期C不参与错名无感/loadLibrary不核对方法名/首次调用才查号炸ULE），右动态注册（JNI_OnLoad挂号先于任何点击/查表命中名字随意/契约错误加载期暴露），底部实测四连与FindClass事故教材](img/16-JNI两种注册契约.svg)
拆解：左右两条时间线的**错误暴露时机**是本图灵魂——静态版的三道关卡（编译/load/调用）前两道全是哑巴，弱契约把错误推迟给用户；动态版在加载期就把契约验完。

### 实机截图闭环

**①静态注册**——状态栏显示 C 的返回串，公式一字不差撞上：
![静态注册实测：状态栏显示 C 返回「Hi from C++（静态注册：名字撞上了）」，logcat 三行同毫秒（Java 调用/C 应答/Java 收到），tid=7137 证明 C 跑在调用者主线程](img/e58a-静态注册名字撞上.png)
拆解：`tid=7137` 是本张图的隐藏考点——JNI 调用不切线程，C 就在调用者身上跑。

**②动态注册**——C 函数名根本不叫公式名：
![动态注册实测：状态栏显示 nativeAdd(17,25)=42——C 侧函数名 native_add 与公式无关，RegisterNatives 登记表生效](img/e58b-动态注册表挂号.png)
拆解：静态契约要求 C 改名配合 Java；动态契约反过来——表里写谁就调谁，Java 侧声明完全不动。

**③C 调 Java**——回电闭环：
![C 调 Java 实测：状态栏显示「C 的回电：我是 C，回过头调用了你的 Java 方法（thread=main）」，GetMethodID 签名 (Ljava/lang/String;)V 命中](img/e58c-C调Java回电.png)
拆解：C 拿到 `jobject thiz` 后经 `GetObjectClass→GetMethodID→CallVoidMethod` 三步回电——env 总开关第一次实战。

**④错配炸弹**——赌点 C 的判决书：
![错配实测：状态栏显示 💥UnsatisfiedLinkError，logcat 原文报出 ART 尝试过的两个公式名（sayHiVsCpp 与 sayHiVsCpp__），编译期与 loadLibrary 均未拦截](img/e58d-错配UnsatisfiedLinkError.png)
拆解：ART 的报错原文把查号公式念了一遍——这就是"公式"存在的最硬证据；`__` 后缀变体是 ART 给重载方法留的后门。

### 事故教材：两端契约当天翻车实录

第一版 C 代码把类名写成 `JniLab`（实际类名 `JniLabActivity`）：`FindClass` 拿到 null → 返回 `JNI_ERR` → `System.loadLibrary` 抛异常 → 类初始化失败 → **点进实验台页面进程就崩**（表象：一进页面就回到桌面，且退到的是"上一个 App"——闲鱼/B 站，一度误诊为手势条吞 tap）。这正是**动态契约"错误在加载期暴露"的活教材**：修好类名前，页面永远打不开——错误被开发期逮住；对照静态版同款错误（改类名忘改 C 函数名），要等用户点下才炸。

**自动化排障误诊三连**（同样值得沉淀）：① tap 落在底部手势条区域被系统吞成"回主屏"（dropbox 零崩溃实锤没崩）；② logcat 流式捕获通道在 Oplus 高刷屏日志下集体卡死（backlog 吐完即死水），换 `logcat -d --pid=<pid>` 按进程快照才打通；③ uiautomator dump 失败时旧文件残留（必须 grep "dumped to" 校验）。

- **状态**：✅ E58 已实机验收（2026-12-26）

## 14.1.2 数据类型映射与描述符（E59，2026-12-26）

**开题卡点**：`GetMethodID` 明明传了方法名，为什么还要传一串密文？答案=**同名重载**——`show(Int)`/`show(String)` 同名共存，名字查号命中两份，ART 无法裁决；方法名是第一把钥匙，**描述符密文是第二把**。E58 ④ 报错里 ART 试的 `sayHiVsCpp__` 变体就是找这把钥匙的痕迹。

### 密文的真身：class 文件的母语

JNI 没有发明方言——JVM 规范里方法在 class 文件中**本来就存成** `(参数描述符)返回值描述符`。查号 = 你传的密文与 class 文件里的密文做**字符串全等比对**。用 `javap -s -p` 拆我们自己的编译产物对账：

| Kotlin 声明 | class 文件 descriptor | E59 实测 |
|---|---|---|
| `fun show(value: Int)` | `(I)V` | GetMethodID 命中 → v=42（e59a） |
| `fun show(value: String)` | `(Ljava/lang/String;)V` | 命中另一人（⑤b） |
| `nativeTruth(long)` | `(J)Z` | 传 `(J)V` 错密文 → null（e59b） |
| `nativeEcho(String)` | `(Ljava/lang/String;)Ljava/lang/String;` | 句柄→翻译→盖章（e59d） |

字母表速记：基本型取首字母（Z B C S I J F D V）；**long 不让 L**（L 是对象专用，long 顶 J 上）；对象=`L全名;`（斜杠分隔）；数组打头 `[`（`[I`=int[]）。

### Java → C 类型映射合同

| Java | 密文 | C 侧 | 关键点 |
|---|---|---|---|
| boolean | `Z` | jboolean | **u8**——陷阱① |
| char | `C` | jchar | **u16 UTF-16 码元**，≠ C 的 char |
| int / long | `I` / `J` | jint / jlong | **固定 s32/s64**——C 的 int 宽度平台相关，j\* 是翻译合同的保底承诺 |
| 对象/数组 | `L…;` / `[` | jobject | **句柄≠指针**——陷阱③ |

### 三陷阱实测（E59 四连）

![E59 数据类型映射与描述符：左=密文三处现身对账（注册表/GetMethodID/javap class 文件）裁决字符串全等比对，右=Java→C 类型映射合同（jboolean u8 截断坑/jobject 句柄），底=实测四连证据（256→false 等）](img/16-JNI类型映射与描述符.svg)
拆解：本图主线是"同一语言的三处对账"——JNI 密文、GetMethodID 参数、class 文件 descriptor 三者一字不差；右下角句柄视角为下一节引用类型铺地基。

- **陷阱① jboolean 截断**（⑥ 按钮，`native_truth`）：C 里 `jboolean raw = (jboolean) value;` 直接强转——实测 `1→true · 255→true · 256→false(!) · 257→true`：256 & 0xFF = 0。jlong 悄悄塞进 u8 只剩低 8 位，生产级暗雷。
- **陷阱② jstring ≠ char\***（⑦ 按钮，`native_echo`）：logcat 拿到句柄本体 `0x7fe4a27efc`——它是引用表的钥匙不是文字；`GetStringUTFChars` 译出 19 字节「你好，JNI 句柄」，盖章回传。**纪律：GetString 与 Release 成对出现**。
- **陷阱③ 引用类型全是 jobject 马甲**：GC 搬家对象、句柄纹丝不动——下一节 LocalRef/GlobalRef 的地基。
- **附加证据 ⑤c 错密文**：`(J)V` 对不上 show 任何重载 → `E/JniNative: GetMethodID(show, (J)V) 返回 null —— 名字对、密文对不上任何重载 → 查无此人`（C 侧先验空，不崩——对比 E58 ④ 的 Java 侧炸 ULE，查号失败的两条死法都实拍过了）。

**①同名双胞胎分流**（⑤a/⑤b）：C 用 `(I)V` 与 `(Ljava/lang/String;)V` 两把钥匙开同一把 `show` 锁，各自命中不同重载，同毫秒三行取证（发起 → 命中 → 被调中）。

### 实机截图闭环

![E59 ⑤a 实测：状态栏显示「C 用密文 (I)V 挑中了 show(Int)：v=42——同名两人，密文分流」，logcat 同毫秒三行（发起/命中/被调中）](img/e59a-重载密文分流.png)
拆解：方法名相同、密文不同 → 各回各家；这就是 ④ 炸弹里 `__` 变体存在的原因。

![E59 ⑤c 实测：错密文 (J)V 按下后状态栏提示查 logcat——GetMethodID 返回 null，C 侧先验空没有崩溃](img/e59b-错密文查无此人.png)
拆解：查号失败在 C 侧表现为 null（返回 nullptr 的返回值），在 Java 侧查静态方法失败才炸 ULE——同一个契约两种死法。

![E59 ⑥ 实测：状态栏显示 nativeTruth 四连 1→true · 255→true · 256→false · 257→true——jlong 截成 u8，256 只剩 0](img/e59c-jboolean截断坑.png)
拆解：255 和 257 都 true、唯独 256 false——这是 `& 0xFF` 截断最锋利的证词，背 8 遍不如实拍这一张。

![E59 ⑦ 实测：状态栏显示「jstring 是句柄不是 char*（logcat 看 0x7fe4a27efc）→ C 翻译盖章返回：C 盖章→你好，JNI 句柄」](img/e59d-jstring翻译盖章.png)
拆解：句柄指针与译出的 UTF-8 文字同时出现在 logcat——"钥匙"与"门后的文字"一次看全。

**自动化插曲**：中途用户切到第 8 课页面（焦点被抢）+ 进程重启 pid 换新（30163→30861），⑥⑦ 首轮点按证据落空——PID 过滤是把双刃剑：查错 pid 等于查无此人。重验焦点 + 换 pid 后全部拿到。

- **状态**：✅ E59 已实机验收（2026-12-26）；下一小节：JNI 引用类型（LocalRef / GlobalRef / WeakGlobalRef，E52 WeakReference 回指）
