# ArtExplore — 课程实验工程

《Android 开发艺术探索》配套 Android Demo。**传统 View 体系**（XML 布局 + ViewBinding），Activity 继承原生 `android.app.Activity`，刻意不用 AppCompat/Compose，减少封装层让行为贴近 Framework 本来面目。

- minSdk 24 / targetSdk & compileSdk 36 / Kotlin (AGP 内置插件)
- 生命周期统一日志：继承 `c1/LifecycleLogActivity`，`adb logcat -s LifeCycle` 过滤
- 每章一个包：`c1/`（生命周期与启动模式），随课程推进增加

## 常用命令

```bash
cd lab
./gradlew installDebug                                  # 构建 + 安装到连接的设备
adb shell am start -n com.zhao.artexplore/.MainActivity # 启动
adb logcat -s LifeCycle                                 # 生命周期日志

# 模拟器（无设备时）
android emulator list
android emulator start Medium_Phone
```
