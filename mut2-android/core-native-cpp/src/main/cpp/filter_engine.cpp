#include <jni.h>
#include <cstdint>

namespace {

// Clamps a float to 0..255 and rounds it to the nearest channel value.
inline uint8_t clamp8(float v) {
    if (v < 0.0f) return 0;
    if (v > 255.0f) return 255;
    return static_cast<uint8_t>(v + 0.5f);
}

// Runs fn(r, g, b) on every pixel. Alpha is kept as-is.
// Pixels are ARGB_8888 ints, one per element.
template <typename Fn>
void transformPixels(jint* data, jsize length, Fn fn) {
    for (jsize i = 0; i < length; ++i) {
        auto p = static_cast<uint32_t>(data[i]);
        auto a = (p >> 24) & 0xFFu;
        auto r = static_cast<uint8_t>((p >> 16) & 0xFFu);
        auto g = static_cast<uint8_t>((p >> 8) & 0xFFu);
        auto b = static_cast<uint8_t>(p & 0xFFu);
        fn(r, g, b);
        data[i] = static_cast<jint>(
                (a << 24) |
                (static_cast<uint32_t>(r) << 16) |
                (static_cast<uint32_t>(g) << 8) |
                static_cast<uint32_t>(b));
    }
}

}  // namespace

extern "C" {

// Matches com.mut2.core.sys.NativeFilters.grayscaleInPlace(int[]).
JNIEXPORT void JNICALL
Java_com_mut2_core_sys_NativeFilters_grayscaleInPlace(
        JNIEnv* env, jclass /*clazz*/, jintArray pixels) {
    if (pixels == nullptr) return;
    jsize length = env->GetArrayLength(pixels);
    jint* data = env->GetIntArrayElements(pixels, nullptr);
    if (data == nullptr) return;

    transformPixels(data, length, [](uint8_t& r, uint8_t& g, uint8_t& b) {
        uint8_t y = clamp8(0.299f * r + 0.587f * g + 0.114f * b);
        r = y;
        g = y;
        b = y;
    });

    env->ReleaseIntArrayElements(pixels, data, 0);
}

// Matches com.mut2.core.sys.NativeFilters.warmVintageInPlace(int[]).
JNIEXPORT void JNICALL
Java_com_mut2_core_sys_NativeFilters_warmVintageInPlace(
        JNIEnv* env, jclass /*clazz*/, jintArray pixels) {
    if (pixels == nullptr) return;
    jsize length = env->GetArrayLength(pixels);
    jint* data = env->GetIntArrayElements(pixels, nullptr);
    if (data == nullptr) return;

    transformPixels(data, length, [](uint8_t& r, uint8_t& g, uint8_t& b) {
        r = clamp8(r * 1.10f);  // lift reds
        g = clamp8(g * 1.00f);  // keep greens
        b = clamp8(b * 0.80f);  // pull blues down
    });

    env->ReleaseIntArrayElements(pixels, data, 0);
}

// Matches com.mut2.core.sys.NativeFilters.highContrastInPlace(int[]).
JNIEXPORT void JNICALL
Java_com_mut2_core_sys_NativeFilters_highContrastInPlace(
        JNIEnv* env, jclass /*clazz*/, jintArray pixels) {
    if (pixels == nullptr) return;
    jsize length = env->GetArrayLength(pixels);
    jint* data = env->GetIntArrayElements(pixels, nullptr);
    if (data == nullptr) return;

    auto contrast = [](uint8_t c) -> uint8_t {
        return clamp8((static_cast<float>(c) - 128.0f) * 1.4f + 128.0f);
    };
    transformPixels(data, length, [&contrast](uint8_t& r, uint8_t& g, uint8_t& b) {
        r = contrast(r);
        g = contrast(g);
        b = contrast(b);
    });

    env->ReleaseIntArrayElements(pixels, data, 0);
}

}  // extern "C"
