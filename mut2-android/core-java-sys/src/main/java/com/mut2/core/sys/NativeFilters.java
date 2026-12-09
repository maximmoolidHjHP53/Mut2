package com.mut2.core.sys;

/**
 * JNI bridge to core-native-cpp. The library is built by the NDK and loaded once.
 */
public final class NativeFilters {

    static {
        System.loadLibrary("mut2_native");
    }

    private NativeFilters() {
    }

    /** Converts ARGB_8888 pixels to grayscale in place. */
    public static native void grayscaleInPlace(int[] pixels);
}
