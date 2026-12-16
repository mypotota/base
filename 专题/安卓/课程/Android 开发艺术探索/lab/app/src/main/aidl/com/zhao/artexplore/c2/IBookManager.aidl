// E18 核心接口：跨进程"书店"。
// in 参数：客户端数据流向服务端（最常用）；out/inout 留到讲义面试题里展开。
package com.zhao.artexplore.c2;

import com.zhao.artexplore.c2.BookParcelable;
import com.zhao.artexplore.c2.IOnNewBookArrivedListener;

interface IBookManager {
    List<BookParcelable> getBookList();
    void addBook(in BookParcelable book);
    void registerListener(IOnNewBookArrivedListener listener);
    void unregisterListener(IOnNewBookArrivedListener listener);
}
