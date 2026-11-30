# 2.2 System.loadLibrary 动态库加载原理

**已讲解。作业待提交。设备实测待补录。**

```mermaid
sequenceDiagram
  participant App as Kotlin / Java
  participant ART as Runtime / ART
  participant Loader as NativeLoader
  participant Linker as Bionic linker
  App->>ART: System.loadLibrary("native-player")
  ART->>Loader: 按 ClassLoader 定位并加载
  Loader->>Linker: 选择命名空间并请求加载
  Linker->>Linker: 映射段、解析依赖与符号、重定位、执行构造器
  Linker-->>ART: 返回库句柄
  ART->>ART: 查找并调用 JNI_OnLoad（若存在）
  ART-->>App: 加载返回或抛出异常
```

## 从库名到可执行代码

- `System.loadLibrary("avcodec")` 使用逻辑库名，常映射为 `libavcodec.so`。查找涉及调用者类与 ClassLoader。`System.load(path)` 接收实际存在的绝对路径。符合条件的 APK 可以直接提供库映射，查看 `nativeLibraryDir` 时要考虑这个路径。
- ELF 的 section 用于链接与分析，例如 `.text`、`.data`、`.rodata`、`.bss`、`.dynsym`。动态加载主要看 program header 的 `PT_LOAD` 段，通过虚拟内存映射建立代码和数据区域。`DT_NEEDED` 描述依赖，重定位把调用方的地址引用与当前进程内解析出的符号地址关联起来。
- 假设 `libnative-player.so` 调用 `avformat_open_input`，链接器在可见库中解析 `libavformat.so` 提供的符号，然后应用对应重定位。依赖链可能继续经过 `avcodec`、`avutil` 或 `swresample`，实际依赖以每个产物的 `DT_NEEDED` 为准。依赖齐备、ABI 和名称正确且对命名空间可见时，可只显式调用 `System.loadLibrary("native-player")`。
- 首次普通加载时，Bionic 通常先执行 ELF 构造器，ART 随后执行其找到的 `JNI_OnLoad`。`DT_NEEDED` 加载依赖不会逐个触发依赖库的 JNI 初始化。返回 `JNI_ERR` 会让 ART 报加载失败，先前执行的初始化没有自动回滚保证。

## AOSP 源码入口

- [System.loadLibrary](https://android.googlesource.com/platform/libcore/+/refs/heads/main/ojluni/src/main/java/java/lang/System.java)
- [Runtime.loadLibrary0、nativeLoad](https://android.googlesource.com/platform/libcore/+/refs/heads/main/ojluni/src/main/java/java/lang/Runtime.java)
- [ART 的 JVM_NativeLoad 入口](https://android.googlesource.com/platform/art/+/refs/heads/main/openjdkjvm/OpenjdkJvm.cc)
- [ART LoadNativeLibrary](https://android.googlesource.com/platform/art/+/refs/heads/main/runtime/jni/java_vm_ext.cc)
- [NativeLoader OpenNativeLibrary](https://android.googlesource.com/platform/art/+/refs/heads/main/libnativeloader/native_loader.cpp)
- [Bionic do_dlopen、find_libraries、do_dlsym](https://android.googlesource.com/platform/bionic/+/refs/heads/main/linker/linker.cpp)

## 七、实战：观察真实的动态库加载顺序

继续使用上一节的 JNIPlayer 工程，不需要重新创建项目。

### 7.1 修改 NativePlayer.kt

```kotlin
package com.example.player

import android.util.Log

class NativePlayer {

    companion object {
        init {
            Log.d("JNIPlayer", "1. 开始加载动态库")

            System.loadLibrary("native-player")

            Log.d("JNIPlayer", "4. 动态库加载完成")
        }
    }

    external fun nativeGetDuration(): Long
}
```

### 7.2 修改 native_player_jni.cpp

```cpp
#include <jni.h>
#include <android/log.h>

#define TAG "JNIPlayer"

__attribute__((constructor))
static void onLibraryLoaded() {
    __android_log_print(
        ANDROID_LOG_DEBUG,
        TAG,
        "2. constructor 执行"
    );
}

extern "C"
JNIEXPORT jint JNICALL
JNI_OnLoad(JavaVM* vm, void* reserved) {

    __android_log_print(
        ANDROID_LOG_DEBUG,
        TAG,
        "3. JNI_OnLoad 执行"
    );

    return JNI_VERSION_1_6;
}

extern "C"
JNIEXPORT jlong JNICALL
Java_com_example_player_NativePlayer_nativeGetDuration(
    JNIEnv* env,
    jobject thiz
) {
    __android_log_print(
        ANDROID_LOG_DEBUG,
        TAG,
        "5. nativeGetDuration 执行"
    );

    return 180000;
}
```

### 7.3 在 MainActivity 中调用

```kotlin
val player = NativePlayer()

val duration = player.nativeGetDuration()

Log.d("JNIPlayer", "6. duration = $duration")
```

首次正常加载的预期输出：

Android Studio Logcat 教学示例

1\. 开始加载动态库

2\. constructor 执行

3\. JNI_OnLoad 执行

4\. 动态库加载完成

5\. nativeGetDuration 执行

6\. duration = 180000

#### 7.4 验证动态库是否重复加载

尝试修改代码：

```kotlin
val player1 = NativePlayer()
val player2 = NativePlayer()
val player3 = NativePlayer()

player1.nativeGetDuration()
player2.nativeGetDuration()
player3.nativeGetDuration()
```

观察以下函数分别执行了多少次：

| 函数 | 你需要观察的结果 |
|--------|--------|
| Kotlin companion object 的 init | 执行次数 |
| constructor | 执行次数 |
| JNI_OnLoad | 执行次数 |
| nativeGetDuration | 执行次数 |

暂时不给出这一项实验的答案，你可以通过 Logcat 自己验证。

---

## 八、工程实战：分析 FFmpeg 的 so 文件

你目前使用 macOS 开发 Android，也可以直接利用 Android NDK 提供的 LLVM 工具进行分析，不需要切换到 Ubuntu。

假设你已经准备好 `libnative-player.so`。

在 Android Studio 的 SDK Manager 确认安装的 NDK 目录。将该版本下 `toolchains/llvm/prebuilt/<host-tag>/bin` 加入 PATH，或直接使用其中的 LLVM 工具。

### 8.1 查看动态库 CPU 架构

```bash
llvm-readelf -h libnative-player.so
```

可能得到：

ELF Header · 示例

Class:     ELF64
Type:      DYN (Shared object file)
Machine:   AArch64

这些信息能够帮助你判断 so 是否与目标 Android 进程架构匹配。

| Android ABI | CPU 架构 | 位数 |
|--------|--------|--------|
| arm64-v8a | AArch64 | 64 |
| armeabi-v7a | ARM | 32 |
| x86 | x86 | 32 |
| x86_64 | x86-64 | 64 |

不同 ABI 的 Native 库需要按照对应目录进行打包。

### 8.2 查看动态依赖

```bash
llvm-readelf -d libnative-player.so
```

仅查看必要依赖：

```bash
llvm-readelf -d libnative-player.so | grep NEEDED
```

示例：

NEEDED  \[libavformat.so\]
NEEDED  \[libavcodec.so\]
NEEDED  \[libavutil.so\]
NEEDED  \[libswresample.so\]

NEEDED  \[liblog.so\]
NEEDED  \[libc.so\]
NEEDED  \[libc++_shared.so\]

有了这个命令，以后遇到 FFmpeg 动态库找不到的问题，就不需要盲目修改加载顺序了。

你可以直接查看它究竟依赖什么文件。

### 8.3 查看 JNI 导出符号

```bash
llvm-nm -D --defined-only libnative-player.so
```

过滤 JNI 相关符号：

```bash
llvm-nm -D --defined-only libnative-player.so \
    | grep -E 'Java_|JNI_OnLoad'
```

示例：

```text
0000000000001240 T JNI_OnLoad
0000000000001300 T Java_com_example_player_NativePlayer_nativeGetDuration
```

这可以用于排查 JNI 方法无法找到的问题。

### 8.4 查看 APK 中实际打包的动态库

```bash
unzip -l app-debug.apk | grep '\.so$'
```

### 8.5 查看设备支持的 ABI

```bash
adb shell getprop ro.product.cpu.abilist
```

### 8.6 查看动态库是否已经映射到进程

在可调试的应用、具有相应访问权限的设备上，可以使用：

```bash
adb shell pidof com.example.player
```

获取进程 PID 后：

```bash
adb shell run-as com.example.player \
    cat /proc/8200/maps
```

将 `8200` 替换成实际 PID，并查找 `libnative-player.so` 或对应的 APK 映射区域。

普通量产设备可能因为 SELinux、procfs 或其他权限限制无法读取相关信息，这并不代表动态库没有加载。

---

## 九、UnsatisfiedLinkError 故障排查手册

以后遇到 JNI 加载异常，可以按照下面的方向排查。

| 日志线索 | 优先检查 |
| --- | --- |
| `library … not found` | APK 或对应 ABI split 是否含准确名称，逐层查看 `DT_NEEDED`，核对命名空间可见性 |
| `wrong ELF class` 或架构不符 | `llvm-readelf -h` 对照进程位数和目标 ABI |
| `cannot locate symbol` | 从实际 APK 取出提供库，用 `llvm-nm -D --defined-only` 查导出，再核对依赖版本 |
| `JNI_ERR returned from JNI_OnLoad` | 确认入口日志与返回版本，检查注册或初始化失败点 |
| `No implementation found` | 按 2.1 排查 JNI 方法绑定，检查实际导出或注册结果 |

---

## 十、本节实战考核

本次仍然减少纯理论题，主要训练你作为 Android Native 开发工程师的故障定位能力。

### 实战题 1：FFmpeg 依赖缺失

APK 内部包含：

```text
lib/arm64-v8a/
├── libnative-player.so
├── libavformat.so
├── libavcodec.so
└── libavutil.so
```

Logcat 报错：

```text
java.lang.UnsatisfiedLinkError:
dlopen failed: library "libswresample.so"
not found: needed by libavcodec.so
```

请说明原因、修复方式，以及如何使用命令验证依赖关系。

### 实战题 2：动态库版本冲突

假设你编译播放器时使用 FFmpeg 7.1 的头文件和动态库，但是打包时误将其中的 `libavcodec.so` 替换成另一个不兼容版本。

运行时报错：

```text
dlopen failed: cannot locate symbol
"avcodec_send_packet"
referenced by "libnative-player.so"
```

请分析可能的原因，以及应该如何确认该函数是否存在于当前打包的 `libavcodec.so` 中。

### 实战题 3：判断加载次数

假设以下代码运行在同一个进程、同一个 ClassLoader 中，所有加载操作成功，此前没有加载过该库。

```kotlin
System.loadLibrary("native-player")
System.loadLibrary("native-player")
System.loadLibrary("native-player")
```

其中 `libnative-player.so` 定义了 `constructor()` 和 `JNI_OnLoad()`。

请分别判断它们通常会执行多少次。如果将播放器放到一个新启动的 `:player` 独立进程，并在该进程中再次加载这个动态库，又会发生什么？

### 实战题 4：判断 ABI

用户的播放器运行在 64 位 ARM 进程中。

使用 `llvm-readelf -h` 检查播放器依赖的 FFmpeg 动态库，发现：

```text
Class:    ELF32
Machine:  ARM
```

请解释为什么不能将该库加载到当前进程，以及如何修复。

## 实测记录

待提交四项练习与加载日志。记录设备、ABI、首次与重复加载方式、构造器／JNI_OnLoad／native 方法的实际调用次数，以及 APK 内的库清单和 `DT_NEEDED`。示例日志和地址均为教学预期。2.3 将在同一个工程对照两种注册方式。
