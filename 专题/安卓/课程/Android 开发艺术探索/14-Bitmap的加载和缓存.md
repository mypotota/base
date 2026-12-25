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
- **实测闭环（2026-12-25 · 真机 Android 17）**：
  1. **① 全尺寸 decode——赌注「几MB」差了一个数量级**：

     ```
     [①全尺寸] 2048x2048 config=ARGB_8888 byteCount=16777216(16.0MB) 解码耗时=17ms
     状态栏: 文件本身只有 26KB！
     ```

     **内存 = 2048 × 2048 × 4B = 16MB，与文件 26KB 相差 640 倍**。压缩（JPEG/PNG）只存在于文件里——decode 后是裸像素数组，`ARGB_8888` 每像素 4 字节全额展开。
  2. **② 三步采样——16.0MB → 1.0MB（÷16 = inSampleSize²）**：

     ```
     [②量尺寸] outWidth=2048 outHeight=2048 outMimeType=image/jpeg 返回值=null（没分配任何像素！）
     [②采样]   inSampleSize=4 → 512x512 byteCount=1048576(1.0MB) 耗时=7ms
     ```

     `inJustDecodeBounds` 阶段返回 `null` 实锤——量尺寸零成本；`inSampleSize=4` 后只占 1.0MB，还省一半解码时间（17ms→7ms）。
  3. **预期 vs 实测纠正（我亲手埋的 bug）**：首跑版本输出 `inSampleSize=8 → 256×256`——目标 400px 却跌破到 256px！对质书上经典算法发现：**官方算法从 `height/2` 起步判定**（`while (h/2/sample >= req)`），保证最终尺寸不小于目标；我从全尺寸起步判定，多采了一档。修正一行后 `sample=4 → 512×512`。**算法差一行，结果差一倍**——采样率的"不跌破目标"语义全靠这个起步细节。
- **实机留影**：
  ![E55 实机：全尺寸 decode 后状态栏——2048×2048 占内存 16.0MB 而文件仅 26KB，640 倍落差](img/e55a-全尺寸16MB对比文件26KB.png)
  ![E55 实机：采样后双图对比——左全尺寸右 512×512，视觉几乎无差而内存 16MB→1MB](img/e55b-采样后1MB双图对比.png)
  图解——内存展开算术、三步流水线、算法纠正与 LRU 双场景全景：
  ![E55/E56 图解：文件 26KB→内存 16MB（2048×2048×4B）、inJustDecodeBounds 返回 null、inSampleSize=4 后 1MB、官方算法 height/2 起步判定的纠正记录、LRU 场景A 逐出 k1 与场景B 摸一下后逐出 k2 的队列模型对比](img/14-Bitmap内存展开与LRU.svg)
  拆解：上排红绿对照就是"压缩骗文件、内存不认账"；中排三步流水线每步的成本都标了数；右侧黄框记录了本次采样算法的纠正——一行起步细节决定结果差一倍。
- **工程含义**：列表/头像类展示**必须**走三步采样（ImageView 80dp 却塞 16MB 是 OOM 常规死法）；`byteCount = 宽×高×每像素字节数` 是心算内存的万能公式（ARGB_8888=4B、RGB_565=2B——后者无透明但内存减半）。
- **实验状态**：✅ 已实机验证（2026-12-25 真机 Android 17 / API 37）

## 2. LruCache：访问顺序改写命运（书 12.2.1）

### 痛点

缓存谁都会用，但**逐出时机**决定了缓存命中率。LruCache 的灵魂是"最久未访问先走"——问题来了：3 张图占满 3MB 后塞第 4 张，逐出的是 k1；如果塞之前先 `get(k1)` 摸一下呢？

### E56 · 场景A vs 场景B（实验台第 2 节）

- **实验代码**：同上（按钮 ③④），`LruCache<String, ByteArray>(3MB)`，每张 1MB，`entryRemoved` 回调逐出实锤，`hit/miss/eviction` 三计数器。
- **实测闭环（2026-12-25 · 真机 Android 17）**：
  1. **场景A（put k1,k2,k3 → 直接 put k4）——赌注 ✔ 逐出 k1**：

     ```
     [逐出] k1 被挤出（最久未访问的先走）
     [场景A] put k4 后：get(k1)=未命中(miss·已不在缓存) get(k4)=命中(hit)
     [统计A] hit=1 miss=1 eviction=1 putCount=4
     ```
  2. **场景B（同起点 → get(k1) 摸一下 → put k4）——赌注 ✔ 逐出 k2**：

     ```
     [场景B] 已摸 k1——新鲜度排序变为 k1(最新) > k3 > k2(最旧)
     [逐出] k2 被挤出（最久未访问的先走）
     [场景B] put k4 后：get(k1)=命中(hit) get(k2)=未命中 get(k3)=命中(hit)
     [统计B] hit=3 miss=1 eviction=1
     ```

     同样的三张图、同样的第 4 张，逐出对象从 k1 翻转为 k2——**`get` 不创造数据，只刷新"新鲜度"**。LRU 的判据是"最久未访问"的时间序，不是插入序。
- **机制源码**：`LruCache` 是 `LinkedHashMap(accessOrder=true)` 的壳——`get/put` 都会把节点挪到链表尾（最新端），容量超限时 `trimToSize` 从链表头（最旧端）删除并回调 `entryRemoved(evicted=true)`（本实验的逐出日志正是它）。`hit/miss/eviction` 三计数器是缓存健康度的仪表盘，线上排查命中率全靠它。
- **工程含义**：① 书 12.2 的容量经验值 `maxSize = app 最大堆的 1/8`（`Runtime.maxMemory()/8`）——不是拍脑袋，是给 GC 留活路；② 命中率低于预期时先看**访问顺序**而不是容量：本实验证明一次 `get` 就能改写逐出命运；③ `sizeOf` 必须重写成真实单位（本实验按字节），默认按"条数"会导致容量语义错乱。
- **实验状态**：✅ 已实机验证（2026-12-25 真机 Android 17 / API 37）

---

## 3. DiskLruCache：journal 心电图（书 12.2.2）

### 痛点：内存缓存进程一死就归零

LruCache 再聪明，App 被杀就全没了。磁盘层解决"杀进程也不丢"——但磁盘写入不原子，**写到一半崩了怎么办**？DiskLruCache 的答案是老手艺：**WAL（预写日志）**——journal 文件先记账、后干活，崩溃后重放账本重建索引。

### E57 · 写入读回闭环 + journal 取证（实验台第 3 节 · 按钮 ⑤⑥）

- **实验代码**：[BitmapLabActivity.kt](lab/app/src/main/kotlin/com/zhao/artexplore/c12/BitmapLabActivity.kt)；依赖 `com.jakewharton:disklrucache:2.0.2`（书 12.2.2 的原版库，剥离自 AOSP libcore）
- **实测闭环（2026-12-25 · 真机 Android 17）**：
  1. **⑤ 写入→读回**：`edit("img1") → 写 100KB → commit() → flush()`，随后 `get("img1")` 命中——`len=102400B 读回=102400B 逐字节一致=true`；目录占用 ≈103KB / maxSize 512KB。
  2. **⑥ journal 实拍（60B · 7 行）**：

     ```
     0: libcore.io.DiskLruCache     ← 魔符
     1: 1                           ← 库版本 VERSION_1（:355）
     2: 1                           ← appVersion（open 第 2 参）
     3: 1                           ← valueCount（open 第 3 参）
     4:                             ← 空行（头/指令流分界）
     5: DIRTY img1                  ← edit() 开工
     6: CLEAN img1 102400           ← commit() 成功 + 尺寸
     ```

     字节账 60B 精确对上（24+2+2+2+1+11+18）。adb 侧 `run-as cat cache/disksample/journal` 与 App 内日志逐行一致——双通道印证。
  3. **预期 vs 实测（两个）**：① **书上四段头 vs 库实际五段头**——AOSP 版头是 `magic/appVersion/valueCount/空行`，jakewharton 剥离版在魔符后**多一行库版本 `VERSION_1`**（源码 `rebuildJournal :353-361`），三个 "1" 各有名主；② **⑥ 的 journal 里没有 READ 行**——journal 是"内存缓冲 + flush 落盘"的追加日志，⑤ 里 `flush()` 发生在 `get()` 之前，`READ img1` 还躺在缓冲里（再 flush 一次才落盘）。
- **实机留影**：
  ![E57 实机：100KB 写入读回逐字节一致 + journal 五段结构（魔符/库版本/应用版本/值数/空行 + DIRTY→CLEAN 指令流）](img/e57-journal心电图.png)
  图解——三级缓存全景、journal 五段结构（含四段 vs 五段的版本差异）、Editor 三态机：
  ![E57 图解：网络→磁盘→内存→UI 三级缓存读向、journal 7 行实拍逐行标注（rebuildJournal :353-361）、edit→DIRTY/commit→CLEAN/get→READ 三态机与 flush 落盘时机](img/14-DiskLruCache与三级缓存.svg)
  拆解：journal 本质是磁盘缓存的 WAL——DIRTY 表示"正在写、此 key 不可读"（防读到半截数据），CLEAN 表示"写完转正"，崩了就重放账本。Editor 的 commit/abort 对应记账的"落笔/撕页"。
- **工程含义**：① journal 三指令（DIRTY/CLEAN/READ）+ REMOVE 就是磁盘缓存的全部语言，Glide 的 DiskCache 换汤不换药；② `flush()` 是落盘开关——只在关键点（如 `onPause`）调，别每写一行 flush 一次；③ 实际项目几乎不手接 DiskLruCache，直接 Glide/Coil——但 journal 的 WAL 思想值得带走（任何"写一半会崩"的存储场景都用得上）。
- **实验状态**：✅ 已实机验证（2026-12-25 真机 Android 17 / API 37）

---

## 4. 第 12 章收官：生产与面试避坑清单

1. **内存 = 宽×高×每像素字节数**——压缩格式只存在于文件；ARGB_8888 每像素 4B、RGB_565 2B（无透明）。列表/头像必走三步采样，80dp 的 ImageView 塞 16MB 是 OOM 常规死法。
2. **采样算法的"不跌破目标"语义**靠官方循环**从 height/2 起步判定**保证——自己从全尺寸起步会多采一档（实测 8→256px 跌破 400 目标，修正后 4→512px）。
3. **LruCache 的 L 判据是"最久未访问"，不是插入序**——一次 `get` 就能改写逐出命运（E56 实锤）；`sizeOf` 必须重写成真实单位；容量经验值 = 最大堆 1/8。
4. **DiskLruCache 的 journal 是 WAL**：DIRTY（写中锁 key）→ CLEAN（转正+尺寸）→ READ；`flush()` 控制落盘时机；崩溃恢复靠重放 journal。
5. 书上的 journal 头是四段（AOSP 版），jakewharton 剥离版多一行库版本——**引第三方库时以实测源码为准，别拿书背格式**。
6. 三级缓存读向内存→磁盘→网络、写向网络→磁盘+内存→UI——Glide/Coil 的骨架，也是面试"图片加载原理"的标准答案骨架。
