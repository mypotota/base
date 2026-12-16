package com.zhao.artexplore.c2

import android.os.Bundle
import android.os.Parcel
import com.zhao.artexplore.c1.LifecycleLogActivity
import com.zhao.artexplore.databinding.C2SerialBinding
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.ObjectInputStream
import java.io.ObjectOutputStream

/**
 * E16：两种序列化的体积与回读对比。
 * BookParcelable.writeToParcel 还是空协议时，本页会展示"回读=空"——
 * 这就是协议两端没对齐的现场，补全 TODO 后再跑一次对比。
 */
class SerializableDemoActivity : LifecycleLogActivity() {

  override val sceneName: String = "Ser"

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    val binding = C2SerialBinding.inflate(layoutInflater)
    setContentView(binding.root)

    binding.btnCompare.setOnClickListener {
      binding.tvResult.text = compare()
    }
  }

  private fun compare(): String {
    val sb = StringBuilder()

    // —— Serializable：ObjectOutputStream 全自动 ——
    val bookS = BookSerializable("深入理解Java虚拟机", 129.0)
    val sBytes = ByteArrayOutputStream().let { out ->
      ObjectOutputStream(out).use { it.writeObject(bookS) }
      out.toByteArray()
    }
    val bookBack = ObjectInputStream(ByteArrayInputStream(sBytes)).use {
      it.readObject() as BookSerializable
    }
    sb.appendLine("Serializable：${sBytes.size} 字节")
    sb.appendLine("  回读：${bookBack.name} / ${bookBack.price}")

    // —— Parcelable：手写协议 ——
    val bookP = BookParcelable("深入理解Java虚拟机", 129.0)
    val parcel = Parcel.obtain()
    parcel.writeParcelable(bookP, 0)
    val pBytes = parcel.marshall()
    parcel.recycle()

    val parcel2 = Parcel.obtain()
    parcel2.unmarshall(pBytes, 0, pBytes.size)
    parcel2.setDataPosition(0)
    val bookPBack = parcel2.readParcelable<BookParcelable>(BookParcelable::class.java.classLoader)
    parcel2.recycle()

    sb.appendLine("Parcelable：${pBytes.size} 字节")
    sb.appendLine("  回读：${bookPBack?.name} / ${bookPBack?.price}")
    return sb.toString()
  }
}
