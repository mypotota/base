// 双向回调接口：服务端新书到达时反向调用客户端。
// AIDL 的方向是"谁定义谁被调"：这个接口的 Stub 在客户端实现，服务端拿到的是它的代理。
package com.zhao.artexplore.c2;

import com.zhao.artexplore.c2.BookParcelable;

interface IOnNewBookArrivedListener {
    void onNewBookArrived(in BookParcelable book);
}
