#include <jni.h>
#include <cstdint>

// Matches com.mut2.core.sys.NativeFilters.grayscaleInPlace(int[]).
// Pixels are ARGB_8888 ints. Converts each pixel to luma in place.
extern "C" JNIEXPORT void JNICALL
Java_com_mut2_core_sys_NativeFilters_grayscaleInPlace(
        JNIEnv* env, jclass /*clazz*/, jintArray pixels) {
    if (pixels == nullptr) return;

    jsize length = env->GetArrayLength(pixels);
    jint* data = env->GetIntArrayElements(pixels, nullptr);
    if (data == nullptr) return;

    for (jsize i = 0; i < length; ++i) {
        auto p = static_cast<uint32_t>(data[i]);
        auto a = static_cast<uint8_t>((p >> 24) & 0xFF);
        auto r = static_cast<uint8_t>((p >> 16) & 0xFF);
        auto g = static_cast<uint8_t>((p >> 8) & 0xFF);
        auto b = static_cast<uint8_t>(p & 0xFF);
        auto y = static_cast<uint8_t>(0.299f * r + 0.587f * g + 0.114f * b);
        data[i] = static_cast<jint>(
                (static_cast<uint32_t>(a) << 24) |
                (static_cast<uint32_t>(y) << 16) |
                (static_cast<uint32_t>(y) << 8) |
                static_cast<uint32_t>(y));
    }

    env->ReleaseIntArrayElements(pixels, data, 0);
}
