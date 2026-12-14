# 来源说明

本目录四个文件取自 AOSP `android.googlesource.com` 的 `main` 分支（2026-12 拉取）：

| 文件 | 仓库路径 |
| --- | --- |
| Handler.java | platform/frameworks/base/core/java/android/os/Handler.java |
| Looper.java | platform/frameworks/base/core/java/android/os/Looper.java |
| Message.java | platform/frameworks/base/core/java/android/os/Message.java |
| MessageQueue.java | platform/frameworks/base/core/java/android/os/LegacyMessageQueue/MessageQueue.java |

仅作学习对照使用，遵循 Apache License 2.0（各文件头部保留原版权声明）。

注意：main 分支已把经典 MessageQueue 拆入 `LegacyMessageQueue/`，同目录还有
`ConcurrentMessageQueue/`、`LockedMessageQueue/` 等实验性并发实现；经典语义不变。
行号引用见 [../../03-对照-AOSP-源码.md](../../03-对照-AOSP-源码.md)。
