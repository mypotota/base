// 声明式文件：告诉 AIDL 编译器 BookParcelable 是一个可跨进程传输的 Parcelable。
// 真正的打包逻辑在 Kotlin 的 BookParcelable（ writeToParcel/CREATOR），这里只是登记。
package com.zhao.artexplore.c2;

parcelable BookParcelable;
