cmake_minimum_required(VERSION 3.22.1)
project("artexplore_native")

# E58：书 14.1/14.2 的 JNI 实验库——静态注册 / 动态注册 / C 调 Java 三个剧本全在这一个 .so 里
add_library(artexplore_native SHARED artexplore_native.cpp)

# C 侧打 logcat 需要 NDK 的 log 库（__android_log_print）
find_library(log-lib log)
target_link_libraries(artexplore_native ${log-lib})
