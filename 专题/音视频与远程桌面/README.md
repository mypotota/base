# 30 天实战课程：跨平台音视频、国标推流与远程桌面（C++ → Android → Flutter）

> **课程目标**：从 **C++ 零基础**起步，用 **30 天（每天 1 个聚焦微主题 + 1 个可验收实验 `E01`~`E30`）**，先在 PC 端（macOS / Linux）吃透现代 C++、FFmpeg、H.264、RTP、国标 GB28181 与低延迟远程桌面原理，亲手构建跨平台核心库 `libstreamcore`，最终落地到 **Android（摄像头推流 + 音频 3A 降噪 + 性能优化）** 与 **Flutter 三端统一客户端（Android / macOS / Linux）**。
>
> **教学与实操铁律**：
> 1. **原理文档 + 多张带数值的 SVG 图解**打底，拒绝黑盒调库；
> 2. **代码绝不代写**——由 AI 按步骤拆解思路、讲解语法和 API 线索，你亲手从零敲完、编译、抓包、实测并逐项验收；
> 3. **每天一个闭环**：当天写完当天跑出肉眼可见的现象（日志 / `ffplay` 画面 / Wireshark 抓包 / 真机实测）再打勾。

---

## 一、30 天全景路线图

下面这张图展示了 4 周 + 2 天收官冲刺如何围绕**同一套 C++ 核心引擎 `libstreamcore`** 逐周生长：

![30天实战路线图：Week 1现代C++与FFmpeg基石(Day 01-07)，Week 2多线程推拉流与手写Socket/RTP(Day 08-14)，Week 3国标GB28181模拟推流与远程桌面内核(Day 15-21)，Week 4 Android摄像头硬编与音频3A降噪优化(Day 22-28)，收官冲刺Flutter FFI与External Texture三端交付(Day 29-30)](img/00-五阶段全景架构路线.svg)

> **架构分层（从 Day 01 就定好规矩，后面不推倒重来）**：
> - **核心层（纯 C++17）**：协议状态机（SIP / RTP / MPEG-PS / RTMP）、封包解包、线程安全帧队列、拥塞与码率控制、音频 3A 处理——**零平台依赖**，一套代码编译到 macOS / Linux / Android。
> - **平台适配层（接口抽象）**：视频采集（Mac `ScreenCaptureKit` / Linux `X11-PipeWire` / Android `Camera2`）、硬编硬解（`VideoToolbox` / `VAAPI` / `MediaCodec`）、渲染与键鼠注入。
> - **对外边界（纯 C ABI）**：`extern "C"` 导出简洁稳定的句柄 API，Android JNI 与 Flutter Dart FFI 对接同一套入口。

---

## 二、30 天详细课程表与进度追踪

### Week 1（Day 01 ~ Day 07）：现代 C++ 音视频地基 + FFmpeg 拆包 / 解码 / 编码（PC 端）

> **本周目标**：零基础拿下音视频开发最常用的 80% 现代 C++ 语法（指针/引用/RAII/智能指针/容器/位运算），并亲手跑通 FFmpeg **解复用 → 解码 → H.264 剖析 → 编码** 全流程。

| 天次 | 课程文档 / 主题 | 本日核心 C++ 技能 | 本日核心音视频原理 | 亲手编码验收实验 | 状态 |
| --- | --- | --- | --- | --- | --- |
| **Day 01** | [为什么要压缩与 C++ 管好 FFmpeg 资源](01-为什么要压缩与C++管好FFmpeg资源.md) | `CMake`、`PkgConfig`、`extern "C"`、指针、`class`、析构函数、RAII | RGB 带宽账、YUV420 砍半、H.264 I/P 帧与 GOP、`AVFormatContext` | `E01` 手写最小媒体探测器：打开视频打印流信息 + 亲眼验证 RAII 析构日志 | 🚧 进行中 |
| **Day 02** | 指针、引用与压缩数据包时间轴 | 引用(`&`)、二级指针(`T**`)、`const` 契约、按位与(`&`) | `AVPacket` 生命周期(`alloc`/`unref`/`free`)、`time_base` 分数时间基、PTS/DTS 换算秒数 | `E02` 遍历数据包，统计 I/P 帧数量、字节对比与严格 1.0s 关键帧间隔 | 待开始 |
| **Day 03** | 零泄漏封装：禁止拷贝与智能指针 | 拷贝构造 `= delete`、移动语义直觉、`std::unique_ptr` 自定义删除器 | 为什么 FFmpeg 上下文绝不能浅拷贝（双重释放崩溃 Double Free） | `E03` 写出复用全课程的 `ffmpeg_raii.hpp`（把 Format/Codec/Packet/Frame 全部管起来） | 待开始 |
| **Day 04** | 视频解码流水线：把压缩包变回像素 | `std::vector<uint8_t>`、`std::ofstream` 二进制写文件、错误码 `av_strerror` | 解复用 → `avcodec_send_packet` / `receive_frame`、`AVFrame`、`linesize` 内存对齐坑 | `E04` 手写视频解码器，导出前 10 帧 YUV420P 原始文件并用 `ffplay` 播出来 | 待开始 |
| **Day 05** | 音频解码与重采样：听见 440Hz | 指针偏移运算、`enum class`、结构体初始化 | PCM（采样率/声道/位深）、Planar(`FLTP`) vs Packed(`S16`)、`libswresample` 重采样 | `E05` 手写音频解码器，导出 S16LE PCM 并用 `ffplay` 亲耳听到正弦波 | 待开始 |
| **Day 06** | H.264 码流解剖：亲眼看懂二进制字节 | 位运算（移位 `>>`、掩码 `& 0x1F`）、字节流状态机扫描 | Annex-B 起始码 `00 00 00 01`、`nal_unit_type`（7=SPS, 8=PPS, 5=IDR, 1=非IDR） | `E06` **零 FFmpeg**，纯 C++ 手写 H.264 裸流 NALU 剖析器，逐帧打印类型与大小 | 待开始 |
| **Day 07** | **Week 1 综合**：H.264 编码与低延迟调参 | 函数模块化、参数配置结构体、`std::chrono` 计时 | `libx264` 编码流程、`CRF`/`CBR`、GOP、关 B 帧、`preset=ultrafast` + `tune=zerolatency` | `E07` 用代码生成动态渐变 YUV 画面，编码成 `.h264` 裸流并用 `E06` 剖析 + `ffplay` 播放 | 待开始 |

---

### Week 2（Day 08 ~ Day 14）：C++ 多线程架构 + 推拉流闭环 + 手写 Socket & RTP（PC 端）

> **本周目标**：掌握音视频引擎的骨架——**多线程生产者-消费者模型**，跑通标准 RTMP/RTSP 推拉流，再抛开 FFmpeg 封装，**用原生 Socket 亲手把 H.264 拆成 RTP 包发出去并重组回来**。

| 天次 | 课程文档 / 主题 | 本日核心 C++ / 系统技能 | 本日核心网络与音视频原理 | 亲手编码验收实验 | 状态 |
| --- | --- | --- | --- | --- | --- |
| **Day 08** | C++ 多线程与线程安全帧队列 | `std::thread`、`std::mutex`、`std::condition_variable`、`std::atomic` | 音视频为什么必须异步解耦？有界队列满时“阻塞” vs “丢旧帧保低延迟”策略 | `E08` 手写模板类 `ThreadSafeQueue<T>`，跑并发压测验证无死锁、无竞态、优雅退出 | 待开始 |
| **Day 09** | 推流器与 PTS 精准控速 | `std::chrono::steady_clock`、`sleep_until`、时间戳重映射 `av_packet_rescale_ts` | 推流流程（`write_header` → `interleaved_write_frame` → `write_trailer`）、为什么不控速会瞬间推爆服务器 | `E09` 手写多线程推流器，向本地流媒体服务（MediaMTX / ZLMediaKit）稳定推送 H.264+AAC 并用 `ffplay` 实时观看 | 待开始 |
| **Day 10** | 拉流器与断线重连状态机 | 回调函数指针、`enum class State` 状态机、资源重置 | FFmpeg `interrupt_callback` 防网络卡死、弱网断流检测、指数退避重连 | `E10` 手写 C++ 拉流器，实测中途停掉推流端再重启，拉流端自动恢复且内存零增长 | 待开始 |
| **Day 11** | POSIX 网络 Socket 与字节序 | `socket`/`bind`/`sendto`/`recvfrom`、`htons`/`htonl`、RAII 封装 `fd` | UDP vs TCP 在实时音视频里的取舍、网络大端字节序、收发缓冲区调优 `SO_SNDBUF` | `E11` 手写跨平台（macOS/Linux）`UdpSocket` 类，本机回环实测吞吐与丢包统计 | 待开始 |
| **Day 12** | RTP 协议 12 字节头精讲 | 位域陷阱（为什么手写移位比 C bitfield 更跨平台）、序列化/反序列化 | RFC 3550：V/P/X/CC/M/PT、16位 `Seq`、32位 90kHz `Timestamp`、`SSRC` | `E12` 手写 `RtpPacket` 打包/解包器 + 用 `tcpdump`/Wireshark 抓包逐字节核对 | 待开始 |
| **Day 13** | H.264 over RTP：单包与 FU-A 分片 | 字节切片、边界条件处理（首片 S=1 / 中间片 / 尾片 E=1） | RFC 6184：为什么超过 MTU (~1400B) 必须用 **FU-A** 切片？SPS/PPS 带内发送策略 | `E13` **零 FFmpeg 网络层**，纯 C++ 把 `.h264` 拆成 RTP/UDP 推出，用 `ffplay` 凭手写 `.sdp` 直接播放出画面 | 待开始 |
| **Day 14** | **Week 2 综合**：RTP 接收端重组与抖动缓冲 | 滑动窗口数据结构、序号回绕比较（uint16 溢出处理） | FU-A 拼回完整 NALU、检测丢包并丢弃残缺帧防花屏、简易 JitterBuffer | `E14` 跑通纯手写 C++ `RtpSender` → `RtpReceiver` 端到端推拉闭环 | 待开始 |

---

### Week 3（Day 15 ~ Day 21）：国标 GB28181 模拟推流库 + 远程桌面内核（Mac ↔ Linux）

> **本周目标**：亲手攻克**国标 GB28181**（媒体面 PS-RTP + 信令面 SIP），并把前面所有成果抽象成**跨平台核心库 `libstreamcore`**，跑通 Mac/Linux 低延迟远程桌面原型。

| 天次 | 课程文档 / 主题 | 本日核心 C++ / 架构技能 | 本日核心协议与远程桌面原理 | 亲手编码验收实验 | 状态 |
| --- | --- | --- | --- | --- | --- |
| **Day 15** | 国标媒体面（上）：MPEG-PS 封装原理 | 位级写入器 `BitWriter`、大端 90kHz SCR/PTS 编码 | 为什么国标要套一层 PS？PS Header / System Header / PSM(0xBC) / PES(0xE0) 结构 | `E15` 手写 H.264 → MPEG-PS 封装器，生成 `.ps` 文件并用 `ffprobe`/`ffplay` 验证可播 | 待开始 |
| **Day 16** | 国标媒体面（下）：PS-RTP（UDP 与 TCP 透传） | TCP 流式粘包处理、2 字节大端长度头（RFC 4571） | 国标 PayloadType=96(PS)、UDP 推流 vs TCP 被动/主动推流、SSRC 10 进制与 16 进制转换坑 | `E16` 手写 `GbMediaPusher`（支持 UDP/TCP 两种模式推送 PS-RTP 流） | 待开始 |
| **Day 17** | 国标信令面（上）：SIP 注册、鉴权与心跳 | 字符串协议解析器、MD5 Digest 计算、定时线程 | 20 位国标 ID 规则、`REGISTER` → `401 Unauthorized` → 带 `Authorization` 重发 → `200 OK`、`Keepalive` XML 心跳 | `E17` 手写 `SipClient`，成功向本地国标平台（ZLMediaKit/WVP 或自建 Mock SIP）注册上线并保活 | 待开始 |
| **Day 18** | 国标信令面（下）：目录上报与 INVITE 点播推流 | 信令状态机与媒体线程联动、SDP 解析（`c=IN IP4` / `m=video` / `y=SSRC`） | `Catalog` 通道目录回复、`INVITE` → `200 OK(SDP)` → `ACK` 触发 `GbMediaPusher` → `BYE` 优雅停流 | `E18` 跑通完整 **GB28181 模拟摄像头推流库**（本地视频/测试画面直接模拟国标设备被平台点播观看） | 待开始 |
| **Day 19** | 跨平台核心库 `libstreamcore` 架构重构 | 纯虚接口 `virtual = 0`、PImpl 惯用法、CMake `add_library` 导出头文件 | 剥离平台相关代码：统一定义 `IVideoSource`、`IVideoEncoder`、`ITransport`、`IEventSink` | `E19` 把前 18 天代码整理成结构清晰的 `libstreamcore` 静态/动态库与独立测试程序 | 待开始 |
| **Day 20** | 远程桌面内核（上）：屏幕采集与超低延迟编码 | 平台条件编译（`#ifdef __APPLE__` / `__linux__`）、Objective-C++ `.mm` 桥接初体验 | 抓屏链路（Mac CoreGraphics/ScreenCaptureKit、Linux X11）、编码延迟剖析（关 B 帧、单帧刷新、动态强制 IDR） | `E20` 实现本机抓屏插件接入 `libstreamcore`，实测“抓屏 + 编码”单帧耗时 < 25ms | 待开始 |
| **Day 21** | **Week 3 综合**：远程桌面反向控制与抗丢包 | 双通道架构（媒体 UDP + 控制 TCP）、二进制控制指令协议 | 坐标归一化 `[0.0, 1.0]` 适配不同分辨率、键鼠事件注入、接收端丢包发 **PLI** 请求推流端立刻插 I 帧 | `E21` 跑通最小远程桌面原型：画面低延迟投屏 + 远端点击与键盘输入闭环 | 待开始 |

---

### Week 4（Day 22 ~ Day 28）：Android 实战（摄像头推流 + 音频 3A 降噪 + 性能优化）

> **本周目标**：把 `libstreamcore` 搬上 Android 真机，解决移动端三大核心工程难题：**Camera2+MediaCodec 硬件零拷贝推流**、**实时音频采集与 3A 降噪**、**端到端延迟剖析与弱网优化**。

| 天次 | 课程文档 / 主题 | 本日核心 Android / NDK 技能 | 本日核心音视频优化原理 | 亲手编码验收实验 | 状态 |
| --- | --- | --- | --- | --- | --- |
| **Day 22** | `libstreamcore` 交叉编译进 Android | NDK CMake toolchain、`arm64-v8a`、JNI 线程 `AttachCurrentThread`/`DetachCurrentThread` | 结合已学 JNI 知识，打通 C++ 后台线程安全回调 Kotlin/Java 层状态与统计数据 | `E22` Android Demo 加载 `libstreamcore.so`，手机端成功拉流/向 PC 推测试流 | 待开始 |
| **Day 23** | Android Camera2 采集与 YUV 排布排坑 | Camera2 `ImageReader`、JNI `GetDirectBufferAddress` 零拷贝传裸内存 | `YUV_420_888` 三平面排布、`rowStride` / `pixelStride` 步长对齐坑（彻底消灭绿边和斜纹花屏） | `E23` 真机摄像头画面正常送入 C++ 推流库，PC 端 `ffplay` 看到清晰实时画面 | 待开始 |
| **Day 24** | MediaCodec 硬件编码与 Surface 零拷贝 | `MediaCodec` / NDK `AMediaCodec`、`createInputSurface()`、EGL 纹理直通 | 为什么 CPU 软转 YUV + 软编会让手机发烫掉帧？对比 **ByteBuffer 拷贝** vs **Surface 零拷贝直通编码** | `E24` 真机实测软编 vs 硬编的帧率、CPU 占用、功耗与编码耗时，产出实测对比表 | 待开始 |
| **Day 25** | Android 低延迟音频采集与无锁环形队列 | `Oboe` (AAudio/OpenSL ES) C++ 回调、`std::atomic` 内存序（acquire/release） | 为什么音频实时回调线程里**绝对不能加锁、不能 `new`、不能打日志**？手写 `SPSC RingBuffer` | `E25` 手机麦克风稳定采集 48kHz PCM 送入无锁队列并编码 AAC 推送，连续 5 分钟零爆音 | 待开始 |
| **Day 26** | 音频 3A 处理：降噪(NS) / 回声消除(AEC) / 增益(AGC) | 第三方 C/C++ 音频库 CMake 集成（RNNoise / WebRTC APM）、10ms/20ms 分帧处理 | 平稳噪声与非平稳噪声抑制原理、双讲回声消除参考信号（远端播放馈送给 AEC） | `E26` 在风扇/敲键盘噪声下录制“开关降噪”对照音频，用波形/频谱图与主观听感双验收 | 待开始 |
| **Day 27** | 音画同步（Audio Master）与端到端延迟打点 | 高精度单调时钟打点、环形统计窗口（P50 / P95 / P99 耗时） | 为什么以音频时钟为主时钟？全链路 6 节点打点（采集→编码→发包→收包→解码→渲染） | `E27` 实测 Android→PC 推流端到端玻璃到玻璃（Glass-to-Glass）延迟并把瓶颈压低到 < 150ms | 待开始 |
| **Day 28** | **Week 4 综合**：弱网抗抖动与自适应码率（ABR） | 弱网模拟（macOS Network Link Conditioner / `tc`）、动态码率反馈闭环 | 丢包/RTT 飙升时如何动态降码率、降帧率、果断丢积压帧（宁丢帧不攒延迟） | `E28` 10% 丢包 + 1Mbps 限速下实测 Android 摄像头+降噪音频推流，验证不花屏、不雪崩 | 待开始 |

---

### 收官冲刺（Day 29 ~ Day 30）：Flutter 跨平台三端统一封装（Android / macOS / Linux）

> **本周目标**：用 **纯 C ABI + Dart FFI + Flutter External Texture** 把前面 28 天的心血封装成一个真正三端统一的 Flutter 插件。

| 天次 | 课程文档 / 主题 | 本日核心 Flutter / FFI 技能 | 本日核心跨平台渲染原理 | 亲手编码验收实验 | 状态 |
| --- | --- | --- | --- | --- | --- |
| **Day 29** | 纯 C ABI 设计与 Dart FFI 绑定 | `extern "C"` 不透明句柄 `void*`、`dart:ffi`、`NativeCallable.listener` 异步回调 | 为什么跨语言边界必须用纯 C ABI 而不能直接导 C++ 类？隔离 Dart GC 与 C++ 堆内存 | `E29` Flutter 一套 Dart 代码在 macOS / Linux / Android 控制 `libstreamcore` 启停推拉流、国标注册与键鼠事件 | 待开始 |
| **Day 30** | **30 天总收官**：Flutter External Texture 零拷贝上屏 | Android `SurfaceTexture`、macOS `FlutterTexture` (`CVPixelBuffer`)、Linux `FlPixelBufferTexture` | 为什么不能把视频帧拷贝成 `Uint8List` 给 Flutter `Image.memory`？（内存带宽爆炸）直接共享 GPU 纹理 | `E30` 跑通三端统一的「推流 / 拉流 / 国标模拟 / 远程桌面」Flutter 客户端 + 完成 30 天架构复盘 | 待开始 |

---

## 三、本机实验环境基线（macOS）

已于 2026-12-29 验证本机环境就绪：
- 编译器：Apple `clang++`
- 构建工具：`cmake 4.5.1`、`pkg-config`
- 音视频库：Homebrew `ffmpeg 9.1`（`libavformat 63.16`、`libavcodec 63.24`、`libavutil 61.19`、`ffplay`、`ffprobe`）
- 公共测试素材：[lab/assets/test_gop30.mp4](lab/assets/test_gop30.mp4)（1280×720 @ 30fps，严格每 30 帧 = 1.0 秒 1 个 I 帧，无 B 帧，440Hz 正弦波 AAC 音频）
