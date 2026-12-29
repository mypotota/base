# 个人知识库

## 安卓

| 专题 | 内容 |
| --- | --- |
| [《深入理解 Android 卷 I》](专题/安卓/课程/深入理解%20Android%20卷%20I/README.md) | 课程讲义、进度、实验与错题。已讲到 2.4，下一课为 2.5 JNI |
| [Handler 消息机制](专题/安卓/课程/Handler%20消息机制/README.md) | 四篇交互式学习笔记：全景图解、亲手实现 Mini-Handler、AOSP 源码对照、同步屏障与异步消息，附可运行 lab |
| [《Android 开发艺术探索》](专题/安卓/课程/Android%20开发艺术探索/README.md) | 任玉刚同名书逐章精读 + ArtExplore Demo 工程（传统 View 体系），已完成第 1~14 章（E1~E63 全验收；第 14 章 JNI/NDK 于 2026-12-28 收官：E58 注册契约、E59 类型映射与描述符、E60 引用类型三寿命、E61 交叉编译与 ABI 走读、E62 装机两世界/loadLibrary 物理终点、E63 CMake 指挥权+abiFilters+loadLibrary 五级跳——含费曼检验六道关卡与全章避坑清单）；第 17 课（书 15 章 性能优化，全书最后一课）进行中：E64 ✅ 布局优化三样本实测（主犯=inflate 节点税 84%、深度税仅 +15%；ViewStub 节点账 7→10 纠正"零开销"误解 + 二次 inflate 抛错实锤）；E65 过度绘制待开） |
| [AOSP 8.1](专题/安卓/AOSP/Android-8.1/安卓8.1专题索引.md) | 版本实战、Settings 崩溃修复、整编和模拟器启动 |
| [AOSP 10](专题/安卓/AOSP/Android-10/学习路线与章节索引.md) | 历史实验与源码学习路线，含进程地图、Settings 改动、日志与调用栈 |
| [HSkydroid-H16](专题/安卓/设备/HSkydroid-H16/专题索引.md) | Android 8.1 移植、实机反馈、风扇、音频、显示、旋钮与无线排障 |
| [RX01 项目](专题/安卓/项目/rx01/专题索引.md) | 网络绑定、Wi-Fi TCP 桥接与 SOCKS5 代理的源码、原理和最小实验 |

## 音视频与远程桌面

| 专题 | 内容 |
| --- | --- |
| [跨平台音视频、国标推流与远程桌面（30 天实战）](专题/音视频与远程桌面/README.md) | 从 C++ 零基础起步，30 天 30 实验（E01~E30）：Week 1 现代 C++ 与 FFmpeg 基石 → Week 2 多线程推拉流与手写 Socket/RTP → Week 3 国标 GB28181 模拟推流与远程桌面内核 → Week 4 Android 摄像头硬编/音频 3A 降噪/性能优化 → Day 29~30 Flutter FFI+External Texture 三端封装；当前 Day 01 进行中（E01 待手敲验收） |

## Linux 工具

- [终端搜索命令](专题/Linux%20工具/终端搜索命令.md)

## 维护

笔记、实验与附件随所属专题存放；各系列目录内的 README 即该系列的总目录。

- 自动同步：launchd 每 15 分钟 commit + rebase + push，平时无需任何 git 操作
- 想立即同步：`./scripts/sync.sh`（加 `--dry-run` 可先演练）
- 构建产物（public/、db.json 等）不入库，本地生成即可
