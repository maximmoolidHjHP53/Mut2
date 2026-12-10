package com.mut2.core.sys;

/**
 * JNI bridge to core-native-cpp (filter_engine.cpp). Each method works on
 * ARGB_8888 pixels (for example from Bitmap.getPixels()) and changes them in place.
 */
public final class NativeFilters {

    static {
        System.loadLibrary("mut2_native");
    }

    private NativeFilters() {
    }

    /** Converts pixels to grayscale in place. */
    public static native void grayscaleInPlace(int[] pixels);

    /** Applies a warm, vintage tint in place. */
    public static native void warmVintageInPlace(int[] pixels);

    /** Increases contrast around mid-gray in place. */
    public static native void highContrastInPlace(int[] pixels);
}
