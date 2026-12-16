// 连接池入口：整个应用只 bind 这一个接口，按编号取回各业务的 Binder。
package com.zhao.artexplore.c2;

interface IBinderPool {
    IBinder queryBinder(int binderCode);
}
