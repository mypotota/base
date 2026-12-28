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
- **附加证据 ⑤c 错密文**：`(J)V` 对不上 show 任何重载 → `E/JniNative: GetMethodID(show, (J)V) 返回 null —— 名字对、密文对不上任何重载 → 查无此人`。

> **⚠️ 预期 vs 实测纠正（本课最值钱的错题）**：我最初写的是"C 侧先验空 return，不崩"——首拍当场殉职。crash buffer 验尸：`java.lang.NoSuchMethodError: no non-static method "Lcom/zhao/artexplore/c14/JniLabActivity;.show(J)V"`。真相：JNI 合同里 GetMethodID 失败**不只返回 null，还往 env 塞了一个 pending 异常**；native 帧不调 `ExceptionClear()` 就 return，pending 异常跨过 JNI 边界逃逸，一回到 Java 侧立刻 FATAL。补上 `env->ExceptionClear()` 后重拍（下图）：LOGE 照打、状态栏照更、进程毫发无损。**结论：查号失败两条死法——Java 侧静态查号失败 = ULE（E58 ④ 实拍）；C 侧查号失败 = pending 异常逃逸（⑤c 首拍实裁）。"返回 null" 只是合同的半句话，"抛 pending 异常"是另一半。**

**①同名双胞胎分流**（⑤a/⑤b）：C 用 `(I)V` 与 `(Ljava/lang/String;)V` 两把钥匙开同一把 `show` 锁，各自命中不同重载，同毫秒三行取证（发起 → 命中 → 被调中）。

### 实机截图闭环

![E59 ⑤a 实测：状态栏显示「C 用密文 (I)V 挑中了 show(Int)：v=42——同名两人，密文分流」，logcat 同毫秒三行（发起/命中/被调中）](img/e59a-重载密文分流.png)
拆解：方法名相同、密文不同 → 各回各家；这就是 ④ 炸弹里 `__` 变体存在的原因。

![E59 ⑤c 实测（ExceptionClear 修复版）：错密文 (J)V 按下后状态栏照常更新「错密文 (J)V → logcat：GetMethodID 返回 null 查无此人（先验空，没崩）」，页面完整无任何崩溃迹象](img/e59b-错密文查无此人.png)
拆解：这张是修复后重拍的——首拍同一按钮时 app 直接殉职（pending NoSuchMethodError 逃逸，见上方纠正框）。修与不修，同一按钮、两种人生；crash buffer 里那条 FATAL 就是"不修"的遗照。

![E59 ⑥ 实测：状态栏显示 nativeTruth 四连 1→true · 255→true · 256→false · 257→true——jlong 截成 u8，256 只剩 0](img/e59c-jboolean截断坑.png)
拆解：255 和 257 都 true、唯独 256 false——这是 `& 0xFF` 截断最锋利的证词，背 8 遍不如实拍这一张。

![E59 ⑦ 实测：状态栏显示「jstring 是句柄不是 char*（logcat 看 0x7fe4a27efc）→ C 翻译盖章返回：C 盖章→你好，JNI 句柄」](img/e59d-jstring翻译盖章.png)
拆解：句柄指针与译出的 UTF-8 文字同时出现在 logcat——"钥匙"与"门后的文字"一次看全。

**自动化插曲（升级版：crash buffer 法庭）**：E59/E60 取证共翻车三次，全部靠 `logcat -d -b crash`（崩溃缓冲区不随进程死亡清空）验明死因——① ⑤c 首拍 pending 异常逃逸（上文已裁）；②③ 两次 `UnsatisfiedLinkError: No implementation found for ... nativeStowGlobalRef()`：我在 Kotlin 写 `nativeStowGlobalRef`、C 里却叫 `_stowGlobalRef`，静态注册公式 `Java_类名_方法名` 用的是 **Kotlin 方法名**，差 6 个字符=查无此人——**E58 FindClass 类名错事故的重演**。同款坑翻车两次本身就是教材：静态注册的裁决方是运行时字符串全等，不是编译器，C/Kotlin 各写一遍名字就埋了雷。另：取证脚本第一版 `subprocess.run(["adb", "-s 9813e34c", ...])` 把序列号整个塞进一个 argv，adb 视为未知旗标、stdout 永远空——shell 字符串天然分词，argv 列表必须自己拆。

- **状态**：✅ E59 已实机验收（2026-12-26，含 ⑤c 修复版重拍）；下一小节：JNI 引用类型（LocalRef / GlobalRef / WeakGlobalRef，E52 WeakReference 回指）

## 14.1.3 引用类型与三种寿命（E60，2026-12-26）

**开题裁决（你的猜想 vs 实机真相）**：开节问题——"把 LocalRef 存进全局变量，方法返回后还能用吗？"你的回答是"这是 Java 对象，GC 看到还有人用它就不回收，所以会内存泄漏"。**对了一半，错位一半**：对的那半——引用确实是 GC root，GlobalRef 正是靠"GC 抓着不放"实现跨调用保活（② 组的理论根基，你已经答出了机制）；错位的那半——题目里的雷是 **LocalRef**，它返回后根本不存在"还有人在用"：Java 侧摸不到这个句柄，它只是一把**作废的野钥匙**。真实死法不是慢性泄漏，而是下一次使用时的**瞬间殉职**（① 组实裁：SIGABRT）。泄漏是慢性病，悬空是猝死——普通引用变量存的是"钥匙"不是"对象本身"，这一点贯穿三组实验。

### 三种寿命契约（一张表 + 一张引信图 + 一张验尸图）

| 引用 | 谁发的 | 存活到 | GC root? | 典型死法 |
|---|---|---|---|---|
| LocalRef | 帧内自动发（所有 JNI 返回 jobject 的调用） | 当前 native 方法帧 | 整帧隐式是 | 方法返回整表回收；存全局=悬空雷 |
| GlobalRef | `NewGlobalRef` | 直到 `DeleteGlobalRef` | 显式 ✔ | 忘 Delete = 泄漏（慢性病） |
| WeakGlobalRef | `NewWeakGlobalRef` | 钥匙在手，对象可被收 | 否——不锁 | `IsSameObject(w, null)` 验尸 |

![E60 引用类型三种寿命：左=三兄弟寿命契约表（存活范围/GC root/死法），右上=悬空雷引信时间线（0x7233f7b029 入表→帧表 pop→野钥匙 GetStringUTFChars→SIGABRT），右下=强/弱引用验尸对照（强 alive=true 锁死 vs 弱 alive=false 已回收），底=E60 实测三连证据行](img/16-JNI引用类型三种寿命.svg)
拆解：左表立"三种寿命"的心智模型——同一 jobject 马甲三种契约；右上是 ① 组的引信推演（钥匙 0x7233f7b029 从"入表"到"成野"的全过程）；右下把 E52 的 WeakReference 验尸法原样搬进 JNI。

### 实机截图闭环

![E60 ② 实测：②a 登记 + ②b 跨调用复用，状态栏显示「跨调用复用 GlobalRef 成功：「全局引用登记的字符串」——对象被 root 抓着，没被回收」，logcat 同步 `NewGlobalRef 登记 0x3b2e 为 GC root——本方法返回后依然有效`](img/e60a-全局引用跨调用复用.png)
拆解：两个独立 native 调用，第一个帧早已返回、引用表早已 pop，字符串依然活着——这就是"显式 root"的合同效力，对应上表 GlobalRef 行。

![E60 ③ 实测：③a 强/弱引用分扣两 token + Java 侧双双置空 + gc×2（E52 同款验尸法），③b 状态栏显示「验尸（gc×2 后）：强引用组：活着（root 锁死=泄漏根源）· 弱引用组：已回收✔」，logcat 原句 `强引用组 alive=true（它自己就是 root，锁死）· 弱引用组 alive=false（不锁，任 GC 收割）`](img/e60b-强弱引用验尸.png)
拆解：同一时刻、同一 gc×2，两组 token 生死相反——差别只有一个：强引用把自己登记成 root，弱引用只挂观察。这正是你开题回答里"GC 看到有人用就不回收"的正确版本与错误版本同框。

![E60 ① 实测：①b 引爆约 2 秒后拍摄——JNI 实验台已整个消失，屏幕弹回主目录页（进程殉职现场）；crash buffer 遗照 `JNI DETECTED ERROR IN APPLICATION: jstring is an invalid local reference: 0x7233f7b029 (popped reference at index 10 in a table of size 7)` → `Fatal signal 6 (SIGABRT)`](img/e60c-悬空引用引爆进程死.png)
拆解：画面上没有崩溃弹窗（SIGABRT 直接杀进程，系统只把 task 弹回根 Activity）——实验台的"尸体"不在屏幕上，在 crash buffer 里。悬空引用的死法是猝死不是弹窗。

### 生产避坑清单（14.1 收官）

- **GetStringUTFChars / ReleaseStringUTFChars 必成对**（E59 ⑦）；GetNew 出来的引用与 Delete 也成对——JNI 资源全是手动契约。
- **跨帧持有 jobject 只有 GlobalRef 一条路**；存静态变量前先 `NewGlobalRef`，不再用时 `DeleteGlobalRef`（监听器/回调缓存/单例缓存都是高危区）。
- **GetMethodID/FindClass 失败处理 = 验 null + ExceptionClear 两步都做**——只判 null 不清异常，pending NoSuchMethodError 照样炸（E59 ⑤c 实裁）。
- **C 函数名与 Kotlin 方法名逐字符全等**（静态注册公式 `Java_类名_方法名`），同款坑已翻车两次（E58 FindClass + E60 符号名）——两端各写一遍名字的契约，靠人眼保真是天生的雷。
- **弱引用使用前必验尸**：`IsSameObject(weakRef, nullptr)` 为真就重建/放弃，绝不直接用——E52 的观察者语义在 JNI 完全同构。
- **CheckJNI 是免费的质检员**：debug 构建自动开启，悬空引用当场 SIGABRT 而不是随机内存损坏——"早点死"是恩赐不是折磨。

- **状态**：✅ E60 已实机验收（2026-12-26，四段证据 + 三发事故全裁）

---

## 14.2 交叉编译与 ABI（E61，2026-12-27，走读取证）

### 痛点自答：Mac 产的 .so，凭什么手机认？

E58~E60 我们一直在 Mac 上写 C、`gradlew installDebug` 一按，手机 App 就用上了 `libartexplore_native.so`。停一秒想一件怪事：这台 Mac 是 arm64 芯片，手机也是 arm64 芯片——**这真是"本机编译"吗？**

不是。一份 .so 想在某个平台被加载器接受，编译器必须在产出它的那一刻就焊死**三重平台前提**：

| 前提 | Mac（宿主机） | Android 手机（目标机） |
| --- | --- | --- |
| CPU 指令集 | arm64（Apple Silicon） | arm64-v8a（ARMv8-A） |
| 可执行文件格式 | Mach-O | ELF（SYSV） |
| C 运行库 | libSystem（Darwin） | bionic（Android 自带 libc） |

任何一条错位，`dlopen` 连门都进不去。所以哪怕 CPU 同为 arm64，Mac 上编 .so 给手机用**依然是交叉编译**：编译器跑在 Mac，产物却是给另一个平台的。裁决一句话：**CPU 相同 ≠ ABI 相同**——ABI 是三层契约的总和（指令集 + 文件格式与调用约定 + C 运行库），差任何一层字节就认不出。

NDK 的本职就是把这三层契约打包成工具链：会产出 ELF 的 clang 交叉编译器 + 每 ABI 一套 sysroot（里面装的是 **bionic** 的头文件与库，不是 Mac 的 libSystem）。

### E61 实测：先押赌注，再翻证据（走读型，不出新 UI）

**赌①：build 目录里不止一份 .so，而是"一份源码 × 多份方言"。**

```bash
$ find lab/app/build -name "libartexplore_native.so" | sort
# arm64-v8a / armeabi-v7a / x86 / x86_64 四个 ABI
# × cxx 编译 → merged_native_libs 合并 → stripped_native_libs 剥符号 三道工序
```

**命中且超额**：不是"几份"，是 **12 份**——4 个 ABI × 3 道工序。一份 `artexplore_native.cpp`，出 12 个副本。

**赌②：Mac 磁盘上的产物必须是 ELF 而非 Mach-O，且 CPU 声明随 ABI 走。**

```bash
$ file .../stripped_native_libs/arm64-v8a/libartexplore_native.so
# ELF 64-bit LSB shared object, ARM aarch64, version 1 (SYSV),
# dynamically linked, ... stripped
$ file .../stripped_native_libs/x86_64/libartexplore_native.so
# ELF 64-bit LSB shared object, x86-64, ... stripped
```

**双实锤**：Mac 上躺着的产物是 **ELF(SYSV)** 不是 Mach-O；同一次构建里 arm64 声明 `ARM aarch64`、x86_64 声明 `x86-64`——一个 clang，按 ABI 切方言。

**顺手加验：strip 前后差多少？**

```bash
$ ls -l .../obj/arm64-v8a/libartexplore_native.so            # strip 前
2,593,168  B   （带全部符号表，给调试器看的）
$ ls -l .../stripped_native_libs/arm64-v8a/libartexplore_native.so   # strip 后
  341,824  B   （−87%，只留运行必需）
```

**−87%**。符号表是给人看的不是给 CPU 执行的，release 进 APK 前必剥；线上崩溃还原符号要靠另行保存的 unstripped 符号文件。

**赌③：装机时设备只挑一份 .so。** —— **未裁**（手机中途断线），这一赌还押在桌上，E62 开局先结它。

**APK 终点对账**：`unzip -l app-debug.apk` 四份全在——`lib/arm64-v8a` 341,824 · `lib/armeabi-v7a` 205,920 · `lib/x86` 295,596 · `lib/x86_64` 334,296。Debug 包四 ABI 全带，那装机时装几份、装哪份？

图前的引导：盯住左侧流水线的分叉点在哪一站、右侧三层契约的裁决框说了什么、底部四条证据分别钉死了什么。

![交叉编译与ABI全景：左侧一份 artexplore_native.cpp 过 NDK clang 裂成四路 ABI 方言并经三道工序实测（strip 2,593,168→341,824 B），右侧 ABI 三层契约（指令集/格式与调用约定/bionic）与红色裁决框"CPU 相同 ≠ ABI 相同"，底部为 12 份副本、ELF 实拍、strip −87%、APK 四份全打包四条 E61 实测证据](img/16-交叉编译与ABI全景.svg)

看图拆解：①分叉点在**编译器**——同一份源码过 NDK clang 才裂成四路方言，此后每一路各自走完 编译→合并→strip 三道工序；②右侧三层契约自上而下错一层即报废，这正是"arm64 Mac → arm64 手机仍是交叉编译"的完整含义；③底部证据条把四条实测数字钉进图里，赌①②当场结案、赌③留给设备侧。一句话收拢：**JNI 管名字对得上，ABI 管字节认得出，两层契约缺一不可。**

### E61 要点清单

- **交叉编译的判定标准是"宿主 ≠ 目标"，不是"CPU 不同"**：arm64 Mac → arm64 手机照样是交叉编译，因为文件格式与 C 运行库两层契约仍错位。
- **debug 构建默认四 ABI 全打包**：APK 体积的重要来源；release 收窄用 `abiFilters "arm64-v8a"` 或改用 App Bundle 按 ABI 拆分下发。
- **strip 是工序不是事故**：2,593,168 → 341,824 B（−87%）；线上崩溃符号还原需保留 unstripped 产物。
- **设备侧收尾并入 E62**：装机时挑几份、`ro.product.cpu.abi` 报什么、loadLibrary 之后 .so 落在 `/proc/<pid>/maps` 哪一段——插上手机第一件事抓这三样。

- **状态**：✅ E61 走读取证 Mac 侧闭环（2026-12-27，赌①②结案 + strip −87% + APK 四份对账；赌③设备侧并入 E62）

---

## E62 loadLibrary 物理终点：装机的两个世界（2026-12-28，实机）

### 开局赌注 → 终审

E61 押下的赌③：**"装机时四份 .so 全部搬进手机。"** 上机开箱，终审如下——

**零份提取。"搬"这个动作根本不存在。**

| 证据 | 实测 |
| --- | --- |
| Mac 预审：APK 内 .so 打包方式 | `unzip -v` 四份全是 **Stored 0%**（不压缩）+ merged manifest **`extractNativeLibs="false"`**（现代默认） |
| 设备 ABI | `getprop ro.product.cpu.abi` → **arm64-v8a**（abilist 也只有它） |
| 装机现场 | `pm path` → `/data/app/~~.../base.apk`（**4,997,986 B 整包**）；`lib/` 目录存在但 **`lib/arm64/` 是空壳**（`find` 零文件）——旧世界的骨架，新世界腾空了 |
| 包内验尸 | 拉回 base.apk `unzip -l`：四份 .so 字节数与 E61 的 APK 内数字**逐一吻合**（341,824 / 205,920 / 295,596 / 334,296）——整包原样进了手机，一份没动 |

**裁决展开**：现象对一半（整包含四份确实进了手机），机制全错（没有按 ABI 挑一份的解压步骤；加载时进内存的只有 arm64-v8a 那一份，另外三份随包躺尸从未被打开）。

### 现行：nativeloader 自报 zip 内部路径

点进 JNI 实验台触发 `System.loadLibrary`，logcat 逮到 linker 的自供状：

```
D/nativeloader(20943): Load /data/app/~~.../base.apk!/lib/arm64-v8a/libartexplore_native.so
    using class loader ns clns-9 (caller=.../base.apk!classes14.dex): ok
```

看那个 **`!`** ——`base.apk!/lib/arm64-v8a/...` 是 zip 压缩包**内部路径**写法：linker 开的文件是 APK 本体，从包里按页把那一份 .so mmap 进内存。连 caller 都是同包的 `classes14.dex`——loadLibrary 的调用方和被调的 .so 住在同一个 APK 里。

实验台在案发当场（手机实拍，JNI 实验台 E14 页面前台，loadLibrary 刚返回）：

![E62 实拍：JNI 实验台页面在 JniLabActivity 前台，System.loadLibrary 刚完成——nativeloader 日志同期自报从 base.apk!/lib/arm64-v8a/ 内部直读 libartexplore_native.so](img/e62a-nativeloader从APK内部直读.png)

拆解：截图证明取证时 App 前台、pid 20943 就是这台实验台；真正的物证在 logcat 的 `!` 路径——这就是"零提取"的物理终点。

机制全景（两个世界对照，含赌注终审与"为什么必须 Stored"）：

图前的引导：对比左右两卡的第 3、4 步——提取制"有实体文件可 mmap"，直读制"没有实体，mmap 的对象是 APK 本体"。

![装机的两个世界：左=旧世界 extractNativeLibs=true 提取制（Deflate 压缩→按 abi 挑一份→解压成 lib/arm64 实体文件→dlopen mmap），右=新世界 extractNativeLibs=false 直读制实测（.so 全 Stored 0%→base.apk 4,997,986B 原样落盘→lib/arm64 空壳→nativeloader 实拍 base.apk!/lib/arm64-v8a 直读）；底部左=赌注终审"全部搬进去"零提取裁决，底部右=为什么必须 Stored（压缩字节不能 mmap）](img/16-装机两世界提取与直读.svg)

看图拆解：①左右两卡的分水岭在第 3 步——**有没有"解压成实体文件"这一步**，旧世界有（所以 maps 里是 lib/arm64/...so 路径），新世界没有（maps 里只会是 base.apk 本体）；②底部右栏回答了"为什么 .so 不压缩"：mmap 要字节按页连续、随缺页随读，压缩字节做不到，Stored + 16KB 对齐是直读制的门票；③"背着三份累赘"的最终答案：sideload 通用包一包走天下，Play 用 AAB 按 ABI 拆包只发一份——两种分发策略共用同一个 APK 结构。

### 预期 vs 实测纠正（取证通道换代）

教材（包括我们开题时的计划）让你查 **`/proc/<pid>/maps`** 找 .so 落点——实测 Android 17 上 shell 无权读其他 App 的 maps：`cat /proc/20943/maps → Permission denied`（SELinux/hidepid 挡了，非 root 无解）。改抓 **nativeloader 日志**后证据反而更直白：maps 只给你地址段和文件名，日志直接自报 `!` zip 内部路径。

### E62 要点清单

- **现代默认：装机不拆包、不提取**——base.apk 原样落盘，四份 ABI 库随包躺在手机上。
- **加载 = mmap APK 本体按页读 .so**，进内存的只有与设备 ABI 匹配的那一份；`extractNativeLibs="false"` + .so Stored 不压缩是前提。
- **"为什么背着三份"**：sideload 通用包靠它一包走天下；Play 分发用 AAB 按 ABI 拆包，只给一台设备发一份。
- **取证通道**：非 root 机上 `/proc/<pid>/maps` 被 SELinux 挡，`nativeloader` 日志（自带 `!` 路径）是现代替代。

- **状态**：✅ E62 已实机验收（2026-12-28，赌③结案 + nativeloader 现行 + e62a 实拍 + SVG 过检）

---

## E63 CMake 指挥权 + abiFilters 动刀 + loadLibrary 五级跳（2026-12-28，实机+源码）

### 先还 E61 的债：四份方言是谁决定的？

把指挥现场摊开——`CMakeLists.txt` 全文只有三行干活代码，`build.gradle.kts` 里**连 "ndk" 字样都没有**：

```cmake
add_library(artexplore_native SHARED artexplore_native.cpp)   # 编什么
find_library(log-lib log)                                     # 去哪找 log 库
target_link_libraries(artexplore_native ${log-lib})           # E58 的 __android_log_print 靠它
```

gradle 里一个 ABI 词都没写，四份方言照样出来——**是 AGP 的默认全集 `{armeabi-v7a, arm64-v8a, x86, x86_64}` 在作主**：AGP 对每个入选 ABI 各调一遍 cmake（`-DANDROID_ABI=…` + `-DCMAKE_TOOLCHAIN_FILE=$NDK/build/cmake/android.toolchain.cmake`），CMakeLists 被同一个文件指挥 4 遍。指挥权分层就此分明：

- **CMake 管"编什么"**（一个 SHARED 库、链接 log）——从头到尾只写一遍；
- **AGP 管"编几份、给谁"**（默认全集 × 每 ABI 一遍 cmake × 三道工序）。

### 动刀一行（E63 实测三赌三中）

`defaultConfig` 加一行，动刀位置即指挥权交接处：

```kotlin
ndk { abiFilters += listOf("arm64-v8a") }
```

| 赌点 | 预测 | 实测 |
| --- | --- | --- |
| 副本数 | 12 → 3 | clean 后**恰好 3**：`cxx/obj → merged → stripped` 全 arm64 |
| APK 内容 | `lib/` 只剩 1 份 | ✓ 137 条目（140−3），仅 arm64-v8a 341,824 B |
| 瘦身 | −836 KB | **−1.94 MB**（4,997,986 → 3,054,519 B）——超额部分另有案情，见下 |

### 预期 vs 实测纠正 ①：find 数到 6 份不是流水线变了

动刀后首次 `find` 数出 6 份——3 份现役（arm64 三站）+ **3 份 12-26 的老尸**（v7a/x86/x86_64 停留在 cxx/obj 站，源不变 ninja 不重跑、AGP 不清扫）。增量构建的中间产物会撒谎，数量类证据要么 clean 后再取，要么按时间戳验明正身。

### 意外之财：增量 APK 会藏空气（追凶记）

预测只瘦 836KB，实际瘦 1.94MB——多出的 1.1MB 追凶三步：

1. **内容账对平**：逐条目 diff，只差三份 lib（未压缩合计 Δ=835,812 B 分毫不差），classes.dex 一字节不差；
2. **剩余 1,107,655 B 是 zip 内部垫片**：旧包垫片合计 **1,120,083 B**（占文件 22%！），新包仅 12,864 B；
3. **垫片位置定罪**：538,936 B 垫在 `classes10.dex` 前、356,807 B 垫在 `resources.arsc` 前——不是 zipalign 的手笔（每处 ≤64KB），是 **AGP 增量打包（zipflinger）给老条目留的"复用空洞"**：E58→E60 一路改代码重打包，zip 布局从不压缩，老条目腾出的空间就地留白。

终审对照：clean 重建后 APK **3,054,519 B 纹丝不动**（内容没变，变的只是 zip 布局）、副本恰好 3——全案闭合。**生产教训：增量构建的 APK 体积不可信，发布前量体积先 clean。**

### loadLibrary 五级跳（Java 侧源码行号 × E62 日志逐级对账）

1. `System.loadLibrary("artexplore_native")` — `System.java:1764` → `Runtime.loadLibrary0(Reflection.getCallerClass(), libname)`；
2. `Runtime.loadLibrary0`（`Runtime.java:1010`）：`artexplore_native` → `libartexplore_native.so`；**注释原文 "loader … Used by the underlying linker to determine linker namespace"**；
3. `nativeLoad`（`Runtime.java:914`）下探进 libart → libnativeloader → **实拍日志 `using class loader ns clns-9`**（注释与日志逐字对上）；
4. `dlopen("…/base.apk!/lib/arm64-v8a/libartexplore_native.so")`——linker 见 `!` 开 zip 按页 mmap（E62 铁证）；
5. `dlsym` 找 `JNI_OnLoad` → `RegisterNatives`（E58 挂号）→ `loadLibrary 返回`（E58 日志：两者同毫秒成对）。

图前的引导：左卡盯"指挥权在谁手里换了三次"，右卡盯"五级跳每一级与哪天的实拍证据对上"。

![NDK指挥权与loadLibrary全链：左卡构建期四步（gradle 只指路→AGP 按默认全集逐 ABI 调 cmake→CMakeLists 只写一遍编什么→三站流水线 E61 全集 12 副本 E63 单 ABI 3 副本），右卡运行期五级跳（System.java:1764→Runtime.java:1010 补名+绑 namespace→nativeLoad→dlopen 直读 base.apk!→dlsym/JNI_OnLoad），底部 E63 动刀一行实测三中与 14.2 收官三句话](img/16-NDK指挥权与loadLibrary全链.svg)

看图拆解：①左卡三次指挥权换手（gradle→AGP→CMake→clang）里，**你唯一常碰的是 abiFilters 那一行**，其余全自动——这正是 NDK 体验好的原因；②右卡第 2 级的"loader 决定 namespace"与第 3 级日志 `clns-9` 是同一件事的源码面与日志面——classloader 不仅管类，还管 native 库的可见性边界；③底部左栏三中数字（12→3、−1.94MB、空洞归零）与右栏三句话构成 14.2 的全部结论。

### E63 要点清单

- **指挥权分层**：CMake 管"编什么"，AGP 管"编几份、给谁"；动刀位置 = `defaultConfig.ndk.abiFilters`（或 App Bundle 按 ABI 拆分）。
- **增量构建两宗罪**：中间产物会撒谎（6 份里有 3 份老尸）；APK 会藏空气（1.1MB zipflinger 复用空洞）——数量与体积证据都要 clean 后再取。
- **loadLibrary 五级跳**：System → Runtime（补名+namespace）→ nativeloader（clns-9）→ linker（zip 直读 mmap）→ JNI_OnLoad/RegisterNatives。
- **E58 的日志能力有出处**：`target_link_libraries(… log)`——NDK 的 log 库不是免费自带的。

- **状态**：✅ E63 已实机验收（2026-12-28，三赌三中 + zip 空洞追凶 + 五级跳源码对账 + SVG 过检；**书 14.2 至此全部收官**）

---

## 第 14 章收官盘点（2026-12-28）

### 费曼检验：从 `external fun` 到 C 函数跑起来的六道关卡

| 关卡 | 谁在把守 | 把守什么 | 踩雷实拍 |
| --- | --- | --- | --- |
| ① 交叉编译（Mac） | NDK clang + bionic sysroot | 字节契约：按 ABI 出 ELF 方言（E61） | 格式错位 → dlopen 连门都进不去 |
| ② 打包 | AGP 三道工序 | 名字契约焊死在符号表；.so Stored = mmap 门票（E61/E62） | 线上还原符号要另存 unstripped |
| ③ 装机 | PackageInstaller | 什么都不搬：base.apk 原样落盘（E62） | 老教材"提取"剧情已蒸发 |
| ④ 加载 | loadLibrary 五级跳 → linker | namespace 边界 + mmap APK 本体按页读（E62/E63） | /proc/maps 挡路 → nativeloader 日志 |
| ⑤ 首次调用 | ART 查号台 dlsym | 名字契约：静态公式 / 动态挂号（E58） | 查不到 = ULE，首次调用才炸 |
| ⑥ 运行时纪律 | 你自己的 C 代码 | 类型映射（E59）、引用寿命（E60）、异常清除（E59 ⑤c） | 悬空 = SIGABRT；pending 逃逸 = 炸进程 |

一句话：**名字契约管"找得到"，字节契约管"读得懂"，运行时纪律管"用不死"**。

### 全章生产避坑清单（收拢 E58~E63）

1. **注册**：静态公式用 Kotlin 方法名；动态注册错在 JNI_OnLoad = 加载期即炸（表象=退回上一 App）；FindClass 类名别写短。
2. **类型**：jboolean 只取低 8 位（256→false）；jstring 是句柄，GetStringUTFChars/Release 必配对；签名拿 `javap -s` 对账。
3. **异常**：native 帧返回前 ExceptionCheck，失败路径先 ExceptionClear（E59 三连 FATAL 元凶）。
4. **引用**：LocalRef 不出帧；GlobalRef 用完必 Delete；弱引用验尸 IsSameObject(w, null)。
5. **构建**：release 用 abiFilters/App Bundle 收窄；**量体积先 clean**（增量 APK 藏 22% zipflinger 空气）；保留 unstripped 符号备还原。
6. **取证**：`logcat -b crash` = 验尸法庭；非 root 机 /proc/maps 被 SELinux 挡，nativeloader 日志（自带 `!` 路径）是现代替代。

### 跨章串联（"两端契约"主线第 N 次登场）

Bundle key 配对、Parcelable 字段顺序、Provider Uri 门牌、E47 隐式广播静默死信 → 本章符号公式与 ABI 三层契约——**同一件事换了六件外衣：两端各默写同一份形状标准，中间无人校对，错了全靠实测抓**。这正是本课程坚持"先赌后跑"的方法论根据。

### 本章资产

- 实验台：`c14/JniLabActivity`（13 按钮）+ `cpp/artexplore_native.cpp`（静态/动态注册、C 调 Java、类型映射、引用三寿命）+ CMakeLists
- SVG ×6：《两种注册契约》《类型映射与描述符》《JNI引用类型三种寿命》《交叉编译与ABI全景》《装机两世界提取与直读》《NDK指挥权与loadLibrary全链》
- 实拍图：e58 系 ×5、e59 系 ×5、e60 系 ×3、e62a
- 状态：**✅ 第 14 章全章收官（2026-12-28，E58~E63 全实机验收）**；下一课：第 17 课（书 15 章）
