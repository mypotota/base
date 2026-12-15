# Handler 消息机制学习笔记

交互式学习整理 · 更新于 2026-12-14

从线程基础出发理解 Android Handler 消息机制：先建立全景模型（01），再用纯 Java 亲手实现一个可运行的 Mini 版（02），最后逐段对照 AOSP 真实源码验证（03）。所有结论都经过 [lab/](lab/) 下的可运行实验验证，真实业务案例取自 rx01 项目 MainActivity 的图纸导入线程切换。

| 课次 | 笔记 | 内容 |
| --- | --- | --- |
| 01 | [消息机制全景](01-消息机制全景.md) | 为什么需要 Handler、四角色模型、一条消息的旅程、三个必问问题 |
| 02 | [亲手实现 Mini-Handler](02-亲手实现-Mini-Handler.md) | 纯 Java 五件套、排序插入算法图解、实现踩坑记录、运行输出逐行验收 |
| 03 | [对照 AOSP 源码](03-对照-AOSP-源码.md) | Handler / Looper / MessageQueue / Message 逐段对照、工业化差异解读 |
| 04 | [同步屏障与异步消息](04-同步屏障与异步消息.md) | when 排序的盲区、屏障哨兵设计、亲手实现（含哨兵静默失效踩坑）、屏障泄漏推演 |

## 实验

- [lab/](lab/)：Mini-Handler 五个 Java 文件 + `run.sh`，只需 JDK 即可复现，命令：`./run.sh`。
- [lab/aosp/](lab/aosp/)：AOSP 参考源码四件（main 分支，Apache-2.0），来源见 [SOURCE.md](lab/aosp/SOURCE.md)，[03](03-对照-AOSP-源码.md) 按行号引用。

学习路径：概念 → 亲手实现 → 真源码对照。进阶待学：IdleHandler、HandlerThread 与 IntentService 的取舍、Handler 内存泄漏。
