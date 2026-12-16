// 业务 Binder 二：加解密接口（书 2.4 的示例业务）。
package com.zhao.artexplore.c2;

interface ISecurityCenter {
    String encrypt(String content);
    String decrypt(String content);
}
