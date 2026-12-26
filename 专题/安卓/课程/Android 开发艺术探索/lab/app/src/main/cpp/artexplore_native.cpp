// E58 · 书 14.1/14.2 JNI 实验：一个 .so 装三个剧本
//   ① 静态注册：函数名严格按公式 Java_类名(点→_)_方法名，ART 靠名字查号
//   ② 动态注册：C 函数名字随便起，靠 JNI_OnLoad 里的 RegisterNatives 表挂号
//   ③ C 调 Java：env 总开关 + CallVoidMethod 回头调 Kotlin 方法
#include <jni.h>
#include <unistd.h>
#include <android/log.h>

#define LOG_TAG "JniNative"
#define LOGI(...) __android_log_print(ANDROID_LOG_INFO, LOG_TAG, __VA_ARGS__)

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
