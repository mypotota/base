package com.zhao.artexplore.c2

import android.os.Parcel
import android.os.Parcelable

/**
 * 手写 Parcelable 样本（书 2.2.2）。
 * 这是一条两端协议：writeToParcel 按顺序写，CREATOR 按完全相同的顺序读。
 * 和第 1 课 onSaveInstanceState 的 key 配对是同一条铁律——只不过那里配对的是字符串 key，
 * 这里配对的是字段顺序和类型。
 */
data class BookParcelable(
  var name: String,
  var price: Double
) : Parcelable {

  override fun describeContents(): Int = 0

  /** 序列化方向：把字段按约定顺序写进 Parcel。 */
  override fun writeToParcel(dest: Parcel, flags: Int) {
    dest.writeString(name)
    dest.writeDouble(price)
  }

  companion object {
    /** 反序列化方向：必须与 writeToParcel 的写入顺序严格配对。 */
    @JvmField
    val CREATOR: Parcelable.Creator<BookParcelable> = object : Parcelable.Creator<BookParcelable> {
      override fun createFromParcel(source: Parcel): BookParcelable {
        val name = source.readString() ?: ""
        val price = source.readDouble()
        return BookParcelable(name, price)
      }

      override fun newArray(size: Int): Array<BookParcelable?> = arrayOfNulls(size)
    }
  }
}
