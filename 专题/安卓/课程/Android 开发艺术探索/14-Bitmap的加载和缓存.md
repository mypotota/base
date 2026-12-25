# 第 14 课 · Bitmap 加载和 Cache（书第 12 章）

> 进度：E55（inSampleSize 采样实测）/ E56（LruCache 逐出实测）进行中。
> 对照源：本课程第 12 课 E52（泄漏链、2MB payload 的直观分量）。Handler 专题与本课程此前均未覆盖 Bitmap/缓存——**全新领地**，但内存证据方法论复用 E40/E52 的"数字实锤"打法。

## 0. 双源对照地图

| 书 12 章小节 | 已掌握来源 | 增量实验 |
|---|---|---|
| 12.1 Bitmap 高效加载（inSampleSize） | 全新 | E55 文件大小 vs 内存占用 + 采样省 15/16（进行中） |
| 12.2.1 LruCache（内存缓存） | 全新（LRU 模型） | E56 逐出实测：场景A vs 场景B 命运反转（进行中） |
| 12.2.2 DiskLruCache（磁盘缓存） | 全新 | E57（待议：引库或手写 Mini 版） |
| 12.3 ImageLoader（综合实现） | 12.1+12.2 组装 | 随 E55~E57 结论走读 |

---

## 1. Bitmap 高效加载：文件大小 ≠ 内存占用（书 12.1）

### 痛点

一张"几百 KB 的图"把 App 弄 OOM——这是新手最经典的冤案。原因：**JPEG/PNG 压缩的是"存储"，decode 成 Bitmap 后按 `宽×高×每像素字节数` 全额展开**（ARGB_8888 每像素 4 字节）。2048×2048 的图不管文件多小，decode 后都占 2048×2048×4 = 16MB——而列表里它可能只需要显示 80×80 的小头像。

书 12.1 的解法三步：`inJustDecodeBounds` 只量尺寸不分配像素 → 按"2 的整数次幂"算 `inSampleSize` → 采样真解码。

### E55 · 全尺寸 vs 采样 decode（实验台第 1 节）

- **实验代码**：[BitmapLabActivity.kt](lab/app/src/main/kotlin/com/zhao/artexplore/c12/BitmapLabActivity.kt)（按钮 ①②，logcat 过滤 `BitmapLab`）
- **实验设计**：程序生成 2048×2048 JPEG 测试图（16 段彩色条，压缩率真实）；① 全尺寸 decode 记录 `byteCount`；② 走完整三步流程（bounds → sample → decode），对比内存并双图展示。
- **实验状态**：⏳ 待实机验证

## 2. LruCache：访问顺序改写命运（书 12.2.1）

### 痛点

缓存谁都会用，但**逐出时机**决定了缓存命中率。LruCache 的灵魂是"最久未访问先走"——问题来了：3 张图占满 3MB 后塞第 4 张，逐出的是 k1；如果塞之前先 `get(k1)` 摸一下呢？

### E56 · 场景A vs 场景B（实验台第 2 节）

- **实验代码**：同上（按钮 ③④），`LruCache<String, ByteArray>(3MB)`，每张 1MB，`entryRemoved` 回调逐出实锤，`hit/miss/eviction` 三计数器。
- **实验状态**：⏳ 待实机验证
