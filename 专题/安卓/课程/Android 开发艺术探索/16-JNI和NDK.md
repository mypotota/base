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

**E58 计划（待实测）**：①静态注册 hello（名字撞上）②动态注册 add（RegisterNatives）③C 调 Java 回调 ④故意名字错配 → 实测 UnsatisfiedLinkError 爆炸时机。
