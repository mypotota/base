# 1.6 fork 与 MiniZygote 专项

**已讲解并批改，分支推导待巩固。** 两次有记录的专项各为 2/6（33.3 分），与第一章综合考核 90 分是不同记录。原对话提及已提交 MiniZygote，原文件、运行输出及独立评分无法从当前可读记录恢复。

```mermaid
flowchart TD
  F["fork()"] -->|负数| E["创建失败，处理错误"]
  F -->|返回子 PID| P["父进程按子 PID waitpid"]
  F -->|返回 0| C["子进程执行任务后退出"]
  C --> W["父进程回收并继续下一次请求"]
  P --> W
```

`getpid()` 返回当前 PID，`getppid()` 返回当前父进程 PID，`fork()` 的返回值区分执行分支。父子进程各有独立地址空间，普通私有内存写入由写时复制隔离。`waitpid(pid, ...)` 等指定子进程，`waitpid(-1, ...)` 等任意符合条件的子进程。实际代码先检查等待结果，再使用 `WIFEXITED`、`WEXITSTATUS`。

## 错题记录

| 专项题 | 提交答案 | 历史批改与要点 |
| --- | --- | --- |
| 父分支的 fork 返回值和当前 PID | 0、900 | 1600、900，父进程拿到子 PID |
| 四轮循环内子分支直接退出 | 16 个 | 4 个新进程，含原父累计 5 个 |
| waitpid(-1) | 任意子进程 | 判正确 |
| 子进程从 startApp 提前 return | App、Parent、Finish | 子进程输出 App、Finish；Parent 来自父分支 |
| 只有子分支再次 fork 后打印 | 2 次 | 3 次，由父、子、孙分别打印 |
| 取正常退出码 | WIFEXITED + WEXITSTATUS | 判正确 |

变量推导题设父 PID 为 1000、子 PID 为 3000，`waitpid` 成功。父进程提交 `(1000, 0, 10)`，正确是 `(1000, 3000, 30)`。子进程提交 `(3000, 1000, 30)`，正确是 `(3000, 0, 20)`。两个自身 PID 正确，其余四格有误。

## 单步实验

把以下代码保存为 `main.cpp`。先写一张父、子两列的变量表，再用 `c++ -std=c++17 main.cpp -o ProcessDemo && ./ProcessDemo` 对照。

```cpp
#include <cerrno>
#include <iostream>
#include <sys/wait.h>
#include <unistd.h>

int main() {
    int value = 10;
    const pid_t result = fork();
    if (result < 0) {
        perror("fork");
        return 1;
    }

    if (result == 0) {
        value += 10;
    } else {
        pid_t waited;
        do {
            waited = waitpid(result, nullptr, 0);
        } while (waited < 0 && errno == EINTR);
        if (waited < 0) {
            perror("waitpid");
            return 1;
        }
        value += 20;
    }

    std::cout << "PID=" << getpid() << " result=" << result
              << " value=" << value << std::endl;
}
```

理论上子进程先打印 `result=0 value=20`，父进程在成功等待后打印 `result=<子 PID> value=30`。真实 PID 随运行改变，原学习对话没有实测输出。

## MiniZygote 复习

在单线程父进程中循环处理 4 次孵化请求。子进程打印 PID 后用 `_exit` 结束，父进程按 PID 回收后继续循环。打印若用缓冲 I/O，先处理 fork 前遗留缓冲，并显式刷新子分支日志。检查 fork 失败和等待失败；调试多次输出时每行带上 PID、循环次数与分支。练习比较每次创建一个子进程与每个分支都继续 fork 的进程数。真实 Android Zygote 的 fork 与特化流程留到第四章复盘。 [AOSP Zygote Native 实现](https://android.googlesource.com/platform/frameworks/base/+/refs/heads/main/core/jni/com_android_internal_os_Zygote.cpp)

## 整理时的本机验证

2026-11-30 在 Work 的本机环境编译并运行上述改编示例。实际输出如下。这是整理时的验证记录，原学习实验仍待用户补录。

```text
PID=96095 result=0 value=20
PID=96060 result=96095 value=30
```
