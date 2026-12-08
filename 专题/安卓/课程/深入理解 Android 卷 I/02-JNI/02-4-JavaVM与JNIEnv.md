# 2.4 JavaVM 与 JNIEnv

**讲解完成 · 课堂练习待完成 · Android 设备实测待补录**

沿用 [2.3 的动态注册版 JNIPlayer](02-3-JNI注册.md)。`JNI_OnLoad` 的参数 `JavaVM* vm` 和函数体第一行的 `JNIEnv* env` 是本课主角：前者进程唯一，后者线程私有。原书在 2.2.2「JNIEnv 介绍」给出同一结论，并强调「跨线程不能传递 JNIEnv」。播放器的解码线程、FFmpeg 回调线程都是纯 native 线程，能否正确接入 VM 决定它们能否调用任何 JNI 函数。本课只做最小接入，回调与线程状态转换的细节留到 2.6。

## 1. 一个进程一个 JavaVM，一个线程一个 JNIEnv

| 对象 | 数量 | 谁发放 | 跨线程 |
| --- | --- | --- | --- |
| `JavaVM*` | 每进程一个（同一进程加载多个 so 也是同一个） | ART 创建 VM 时产生，`JNI_OnLoad` 收到 | 可以，本身就是进程级句柄 |
| `JNIEnv*` | 每线程一份 | VM 按线程发放：已接入线程用 `GetEnv`，未接入线程用 `AttachCurrentThread` | 不可以 |

两个方向互通：在 `env` 上调 `GetJavaVM` 随时可拿回 vm；在 `vm` 上按线程发放 env。缓存策略随之确定：全局只缓存 `JavaVM*`，`JNIEnv*` 只在本线程作用域内使用，不做全局缓存。

`JNIEnv` 本质是一张函数表。原书特意对比两种语法：

```c
/* C：JNIEnv 是 JNINativeInterface* 的别名，二级指针 */
(*env)->FindClass(env, "java/lang/String");

/* C++：JNIEnv 是包装结构体，方法转发到函数表 */
env->FindClass("java/lang/String");
```

本工程全部是 `.cpp`，统一用 C++ 写法；读 AOSP 中纯 C 文件时要能认出 C 写法。`JavaVM` 同理，对应函数表 `JNIInvokeInterface`，只有十几个函数；`JNINativeInterface` 有两百多个函数指针。

## 2. GetEnv 的真实语义

2.3 的 `JNI_OnLoad` 第一行就调用了 `vm->GetEnv`。它不「创建」env，只查询当前线程的接入状态：

| `GetEnv` 返回值 | 含义 |
| --- | --- |
| `JNI_OK`（0） | 当前线程已接入，`env` 可用 |
| `JNI_EDETACHED`（-2） | 当前线程未接入——纯 native 线程的正常状态 |
| `JNI_EVERSION`（-3） | 请求的版本高于 VM 支持的能力 |

`JNI_EDETACHED` 不是错误，而是探测结果。`JNI_OnLoad` 运行在加载库的 Java 线程上，该线程天然已接入，所以 2.3 里它必然返回 `JNI_OK`；同一个调用挪到 native 工作线程里就会得到 `JNI_EDETACHED`。

Android 应用的主线程随 VM 启动已经接入，对它调用 `DetachCurrentThread` 会失败——「主线程不可分离」是 JNI 规范的固定条款。

## 3. 纯 native 线程的接入与归还

```mermaid
flowchart TD
    A["进程内唯一的 JavaVM"] --> B["加载库时传入 JNI_OnLoad"]
    A --> C["Java 线程 GetEnv → 已接入，返回 env"]
    A --> D["纯 native 线程 GetEnv → JNI_EDETACHED"]
    D --> E["AttachCurrentThread → 发放该线程自己的 env"]
    E --> F["线程退出前 DetachCurrentThread 归还"]
```

`AttachCurrentThread(&env, &args)` 的第二个参数是 `JavaVMAttachArgs{version, name, group}`。`name` 是 native 线程在 ART 里登记的名字，会出现在 ANR trace 与线程转储里——给解码线程、回调线程起可识别的名字，是排查播放器卡顿时的关键线索。

## 4. 课堂练习：给播放器加一个 native 日志线程

Kotlin 侧在 `NativePlayer` 中新增：

```kotlin
external fun nativeStartLogThread(): Boolean
```

C++ 侧用下面的代码替换实验版 JNI 文件（沿用 2.3 的注册结构，新增全局 vm、日志线程及其注册项；若仍保留 `nativePrintThread`，维持原导出或一并注册均可）：

```cpp
#include <jni.h>
#include <android/log.h>
#include <thread>
#include <unistd.h>

#define TAG "JNIPlayer"

namespace {

JavaVM* gVm = nullptr;  // 进程唯一，由 JNI_OnLoad 保存

jlong JNICALL getDuration(JNIEnv*, jobject) {
    return 180000;
}

void logThreadMain() {
    JNIEnv* env = nullptr;
    // TODO(human): 将本线程接入 gVm，取得该线程自己的 env。
    //   1) 接入失败时提前返回，不执行函数末尾的日志；
    //   2) 用 __android_log_print 输出本线程 TID 与 env 的指针值，证明 env 可用；
    //   3) 退出前归还接入时占用的资源。

    __android_log_print(ANDROID_LOG_INFO, TAG, "logThread exits");
}

jboolean JNICALL startLogThread(JNIEnv*, jobject) {
    std::thread worker(logThreadMain);
    worker.detach();
    return JNI_TRUE;
}

const JNINativeMethod kMethods[] = {
    {"nativeGetDuration", "()J", reinterpret_cast<void*>(getDuration)},
    {"nativeStartLogThread", "()Z", reinterpret_cast<void*>(startLogThread)},
};

}  // namespace

extern "C" JNIEXPORT jint JNICALL JNI_OnLoad(JavaVM* vm, void*) {
    JNIEnv* env = nullptr;
    if (vm->GetEnv(reinterpret_cast<void**>(&env), JNI_VERSION_1_6) != JNI_OK) {
        return JNI_ERR;
    }
    gVm = vm;  // 本课新增：保存进程唯一的 JavaVM

    jclass playerClass = env->FindClass("com/example/player/NativePlayer");
    if (playerClass == nullptr) {
        return JNI_ERR;
    }

    const jint result = env->RegisterNatives(
        playerClass, kMethods, sizeof(kMethods) / sizeof(kMethods[0]));
    env->DeleteLocalRef(playerClass);
    return result == JNI_OK ? JNI_VERSION_1_6 : JNI_ERR;
}
```

在 `MainActivity` 的 `onCreate()` 中调用一次 `player.nativeStartLogThread()`。

## 5. AOSP 源码对照

在 ART 里核对三件事：`JavaVMExt::AttachCurrentThread` 如何为调用线程建立 `JniEnv`；`Thread::Attach` 如何把 `args.name` 登记成 ART 线程名；NDK `jni.h` 中 `JNIInvokeInterface` 与 `JNINativeInterface` 两张函数表的规模差距。

- [ART JavaVMExt 与 AttachCurrentThread](https://android.googlesource.com/platform/art/+/refs/heads/main/runtime/java_vm_ext.cc)
- [ART Thread::Attach 与线程状态](https://android.googlesource.com/platform/art/+/refs/heads/main/runtime/thread.cc)
- [NDK JNI 指南：Threads 一节](https://developer.android.com/ndk/guides/jni-tips#threads)

## 6. 实验与故障定位

每次改动后重新构建并冷启动 App。先在 `JNI_OnLoad` 里加一条日志输出 vm 与 env 的指针值，再启动日志线程对照。以下是预期。

| 实验 | 改动 | 预期 |
| --- | --- | --- |
| A | 练习代码按提示实现 | `AttachCurrentThread` 返回 `JNI_OK`；日志输出 TID 与 env 指针；与 `JNI_OnLoad` 日志对照：vm 相同、env 不同 |
| B | `logThreadMain` 开头先调一次 `GetEnv` | 未接入线程返回 `JNI_EDETACHED`（-2），随后 Attach 成功 |
| C | 不调用 `DetachCurrentThread` | 预测题：现代 ART 经 pthread 析构在线程退出时自动分离，通常不崩溃；但显式 Detach 才符合规范，并保证挂起异常与 Monitor 及时清理 |
| D | 把主线程的 env 存全局，在 `logThreadMain` 直接使用 | 违反 JNI 规范的未定义行为：轻则 ART 检查报错，重则崩溃或数据损坏。这是跨线程使用 JNIEnv 的反面教材 |

排查接入失败时，先确认 `gVm` 已在 `JNI_OnLoad` 中赋值——若 `loadLibrary` 之前就调用了 `nativeStartLogThread` 之外任何依赖 gVm 的路径，指针仍是空。

## 7. 作业

补完并提交课堂练习 `logThreadMain`。然后让 `MainActivity` 连续启动两个日志线程，提交 Logcat：证明两个 worker 各自拿到互不相同的 env 指针、且都与 `JNI_OnLoad` 的 env 不同，而 vm 指针一致。思考题：为什么 `JavaVM` 可以作为全局变量跨线程使用，而 `JNIEnv` 不行？用「发放／归还」的说法各写一句。

提交时若已有设备，附日期、设备/API、ABI、构建版本与完整 Logcat；若暂无设备，先提交代码和对实验 A–D 的预测。

本课课堂练习与日志待提交。练习完成后，2.5 将讨论局部引用、全局引用与弱全局引用——`logThreadMain` 里如果调 `FindClass`，得到的 `jclass` 正是下一个课题的引子。
