// E58 · 书 14.1/14.2 JNI 实验：一个 .so 装三个剧本
//   ① 静态注册：函数名严格按公式 Java_类名(点→_)_方法名，ART 靠名字查号
//   ② 动态注册：C 函数名字随便起，靠 JNI_OnLoad 里的 RegisterNatives 表挂号
//   ③ C 调 Java：env 总开关 + CallVoidMethod 回头调 Kotlin 方法
#include <jni.h>
#include <unistd.h>
#include <string>
#include <android/log.h>

#define LOG_TAG "JniNative"
#define LOGI(...) __android_log_print(ANDROID_LOG_INFO, LOG_TAG, __VA_ARGS__)
#define LOGE(...) __android_log_print(ANDROID_LOG_ERROR, LOG_TAG, __VA_ARGS__)

// ═══ ① 静态注册 ═══
// 类 com.zhao.artexplore.c14.JniLabActivity 的方法 helloFromCpp
// → 公式拼出符号 Java_com_zhao_artexplore_c14_JniLabActivity_helloFromCpp（一个字符都不能差）
extern "C" JNIEXPORT jstring JNICALL
Java_com_zhao_artexplore_c14_JniLabActivity_helloFromCpp(JNIEnv* env, jobject /*thiz*/) {
  LOGI("helloFromCpp 被调到了！C 世界向你问好（tid=%d：C 就跑在调用者的线程上）", gettid());
  // 数据翻译也是契约的一半：C 字符串必须经 env 构造成 jstring 才能还给 Java
  return env->NewStringUTF("Hi from C++（静态注册：名字撞上了）");
}

// ═══ ② 动态注册的实现函数：名字与公式无关，全靠下面的登记表 ═══
static jint native_add(JNIEnv* /*env*/, jobject /*thiz*/, jint a, jint b) {
  LOGI("native_add(%d, %d) = %d —— 函数名不按公式照样被调到（RegisterNatives 挂的号）", a, b,
       a + b);
  return a + b;
}

// ═══ ③ C 调 Java ═══
static void native_call_java(JNIEnv* env, jobject thiz) {
  LOGI("C 侧：我准备回头调 Java 的 onNativeCallback 了（tid=%d）", gettid());
  jclass cls = env->GetObjectClass(thiz);
  // 签名 (Ljava/lang/String;)V = 参数是 String、返回 void——方法身份证
  jmethodID mid = env->GetMethodID(cls, "onNativeCallback", "(Ljava/lang/String;)V");
  if (mid != nullptr) {
    jstring msg = env->NewStringUTF("我是 C，回过头调用了你的 Java 方法");
    env->CallVoidMethod(thiz, mid, msg);
    env->DeleteLocalRef(msg);
  } else {
    LOGI("C 侧：没找到 onNativeCallback（签名不匹配？）");
  }
  env->DeleteLocalRef(cls);
}

// ═══ RegisterNatives 登记表：三元组 = Java 方法名 + 签名 + C 函数指针 ═══
static const JNINativeMethod kMethods[] = {
    {"nativeAdd", "(II)I", (void*)native_add},
    {"nativeCallJava", "()V", (void*)native_call_java},
};

// ═══ System.loadLibrary 时 ART 回调这里：挂号时机=加载期，比静态注册的"首次调用"早 ═══
JNIEXPORT jint JNI_OnLoad(JavaVM* vm, void* /*reserved*/) {
  JNIEnv* env = nullptr;
  if (vm->GetEnv((void**)&env, JNI_VERSION_1_6) != JNI_OK) return JNI_ERR;
  jclass cls = env->FindClass("com/zhao/artexplore/c14/JniLabActivity");
  if (cls == nullptr) return JNI_ERR;
  if (env->RegisterNatives(cls, kMethods, sizeof(kMethods) / sizeof(JNINativeMethod)) != JNI_OK) {
    return JNI_ERR;
  }
  LOGI("JNI_OnLoad：动态注册完成，nativeAdd / nativeCallJava 已挂号（此刻还没人点过按钮！）");
  env->DeleteLocalRef(cls);
  return JNI_VERSION_1_6;
}

// ═══ E59 · 数据类型映射与描述符 ═══
// ⑤ 同名双胞胎分流：show 有 int/String 两个重载，方法名查号会命中两份，
//    必须靠第二把钥匙——描述符密文（class 文件里本来就存这个形式）——做字符串全等比对。
static void call_show_by_sig(JNIEnv* env, jobject thiz, const char* sig, bool isInt) {
  jclass cls = env->GetObjectClass(thiz);
  jmethodID mid = env->GetMethodID(cls, "show", sig);
  if (mid == nullptr) {
    LOGE("GetMethodID(show, %s) 返回 null —— 名字对、密文对不上任何重载 → 查无此人", sig);
    // JNI 规范：GetMethodID 失败会往 env 里塞一个 pending NoSuchMethodError，
    // 不清掉带出 native 帧 = Java 侧当场炸（E59 实测三连 FATAL 的元凶）
    env->ExceptionClear();
    env->DeleteLocalRef(cls);
    return;
  }
  LOGI("GetMethodID(show, %s) 命中 → CallVoidMethod 派发", sig);
  if (isInt) {
    env->CallVoidMethod(thiz, mid, (jint) 42);
  } else {
    jstring s = env->NewStringUTF("C 侧现场造的串");
    env->CallVoidMethod(thiz, mid, s);
    env->DeleteLocalRef(s);
  }
  env->DeleteLocalRef(cls);
}

extern "C" JNIEXPORT void JNICALL
Java_com_zhao_artexplore_c14_JniLabActivity_callShowAsInt(JNIEnv* env, jobject thiz) {
  call_show_by_sig(env, thiz, "(I)V", true);
}

extern "C" JNIEXPORT void JNICALL
Java_com_zhao_artexplore_c14_JniLabActivity_callShowAsString(JNIEnv* env, jobject thiz) {
  call_show_by_sig(env, thiz, "(Ljava/lang/String;)V", false);
}

extern "C" JNIEXPORT void JNICALL
Java_com_zhao_artexplore_c14_JniLabActivity_callShowWrongSig(JNIEnv* env, jobject thiz) {
  call_show_by_sig(env, thiz, "(J)V", false); // 故意传 long 密文：show 没有这个重载
}

// ⑥ 陷阱①：jboolean = unsigned char（u8）。jlong 直接强转 = 只留低 8 位，
//    256 & 0xFF = 0 → Java 收到 false！255/257 反而都 true。
extern "C" JNIEXPORT jboolean JNICALL
Java_com_zhao_artexplore_c14_JniLabActivity_nativeTruth(JNIEnv* /*env*/, jobject /*thiz*/, jlong value) {
  jboolean raw = (jboolean) value;
  LOGI("native_truth(%lld) → 截成 u8 = %d（0 才是 false，非 0 都算 true）", (long long) value,
       (int) raw);
  return raw;
}

// ⑦ 陷阱②：jstring 是句柄不是 char*。直接 printf("%s", str) 打的是句柄背后的垃圾字节；
//    必须 GetStringUTFChars 翻译成 UTF-8，用完 Release 归还。
extern "C" JNIEXPORT jstring JNICALL
Java_com_zhao_artexplore_c14_JniLabActivity_nativeEcho(JNIEnv* env, jobject /*thiz*/, jstring msg) {
  LOGI("jstring 句柄本体 = %p（这是引用表的钥匙，不是文字！）", (void*) msg);
  const char* utf = env->GetStringUTFChars(msg, nullptr); // 翻译：Java UTF-16 → C UTF-8
  jsize bytes = env->GetStringUTFLength(msg);
  LOGI("GetStringUTFChars 译出 %d 字节 UTF-8：「%s」", bytes, utf);
  std::string stamped = std::string("C 盖章→") + utf;
  env->ReleaseStringUTFChars(msg, utf); // 纪律：用完必还
  return env->NewStringUTF(stamped.c_str());
}

// ═══ E60 · 引用类型：三种寿命 ═══
// 局部引用（LocalRef）只在「本次 native 调用」的引用表里有效——方法返回整张表销毁；
// 全局引用（GlobalRef）显式登记为 GC root，跨调用有效，纪律 = 配对 DeleteGlobalRef；
// 弱全局引用（WeakGlobalRef）不锁对象（E52 WeakReference 同款），对象可被 GC 收割。
static jobject g_staleLocal = nullptr;  // ① 埋雷：LocalRef 存全局
static jobject g_globalRef = nullptr;   // ② 正解：GlobalRef
static jobject g_strongRef = nullptr;   // ③ 强引用对照组（扣 tokenA）
static jobject g_weakRef = nullptr;     // ③ 弱引用实验组（挂 tokenB）

extern "C" JNIEXPORT void JNICALL
Java_com_zhao_artexplore_c14_JniLabActivity_nativeStowLocalRef(JNIEnv* env, jobject /*thiz*/) {
  g_staleLocal = env->NewStringUTF("第一次调用创建的本地引用");
  LOGI("已把 LocalRef %p 存入全局变量——方法即将返回，这张引用表的条目将被整体回收",
       (void*) g_staleLocal);
}

extern "C" JNIEXPORT jstring JNICALL
Java_com_zhao_artexplore_c14_JniLabActivity_nativeUseStaleLocal(JNIEnv* env, jobject /*thiz*/) {
  LOGI("第二次调用：拿旧钥匙 %p 去开已换锁的门……", (void*) g_staleLocal);
  const char* s = env->GetStringUTFChars((jstring) g_staleLocal, nullptr); // CheckJNI 抓包点
  std::string r = std::string("居然没死？") + s;
  env->ReleaseStringUTFChars((jstring) g_staleLocal, s);
  return env->NewStringUTF(r.c_str());
}

extern "C" JNIEXPORT void JNICALL
Java_com_zhao_artexplore_c14_JniLabActivity_nativeStowGlobalRef(JNIEnv* env, jobject /*thiz*/) {
  jstring local = env->NewStringUTF("全局引用登记的字符串");
  g_globalRef = env->NewGlobalRef(local);
  env->DeleteLocalRef(local); // 局部引用用完即删；全局引用自己管寿命
  LOGI("NewGlobalRef 登记 %p 为 GC root——本方法返回后依然有效", (void*) g_globalRef);
}

extern "C" JNIEXPORT jstring JNICALL
Java_com_zhao_artexplore_c14_JniLabActivity_nativeUseGlobalRef(JNIEnv* env, jobject /*thiz*/) {
  const char* s = env->GetStringUTFChars((jstring) g_globalRef, nullptr);
  LOGI("跨调用复用 GlobalRef 成功：「%s」——对象被 root 抓着，没被回收", s);
  jstring r = env->NewStringUTF(s);
  env->ReleaseStringUTFChars((jstring) g_globalRef, s);
  return r;
}

extern "C" JNIEXPORT void JNICALL
Java_com_zhao_artexplore_c14_JniLabActivity_nativeStowStrongAndWeak(JNIEnv* env, jobject /*thiz*/,
                                                              jobject strongToken, jobject weakToken) {
  g_strongRef = env->NewGlobalRef(strongToken);
  g_weakRef = env->NewWeakGlobalRef(weakToken);
  LOGI("强引用扣住 tokenA、弱引用只挂 tokenB——Java 侧即将双双置空 + gc×2（E52 验尸法）");
}

extern "C" JNIEXPORT jstring JNICALL
Java_com_zhao_artexplore_c14_JniLabActivity_nativeCheckStrongAndWeak(JNIEnv* env, jobject /*thiz*/) {
  bool strongAlive = env->IsSameObject(g_strongRef, nullptr) != JNI_TRUE;
  bool weakAlive = env->IsSameObject(g_weakRef, nullptr) != JNI_TRUE; // 弱引用：被收走后与 null 同值
  LOGI("验尸：强引用组 alive=%s（它自己就是 root，锁死）· 弱引用组 alive=%s（不锁，任 GC 收割）",
       strongAlive ? "true" : "false", weakAlive ? "true" : "false");
  return env->NewStringUTF(strongAlive
      ? (weakAlive ? "两组都活着（tokenB 没收走？再加一次 gc）"
                   : "强引用组：活着（root 锁死=泄漏根源）· 弱引用组：已回收✔")
      : (weakAlive ? "强引用组被回收（异常！）· 弱引用组活着（异常！）" : "两组都回收了（强引用组不该回收？）"));
}
