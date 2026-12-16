package com.zhao.artexplore.c2

import java.io.Serializable

/**
 * Serializable 样本（书 2.2.1）。
 * serialVersionUID 显式声明：类结构变化时旧字节流仍可反序列化；
 * 不写的话 JVM 按类结构自动计算，类一改就失效。
 */
data class BookSerializable(
  var name: String,
  var price: Double
) : Serializable {

  companion object {
    private const val serialVersionUID = 1L
  }
}
