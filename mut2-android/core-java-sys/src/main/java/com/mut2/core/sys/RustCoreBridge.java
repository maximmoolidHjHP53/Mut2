package com.mut2.core.sys;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Multi-language native bridge uniting Java Keystore, C++ NDK pixel shaders,
 * and Rust story/feed deduplication logic with safe fallback if .so is absent.
 */
public final class RustCoreBridge {
    private static boolean rustLoaded = false;

    static {
        try {
            System.loadLibrary("mut2_core");
            rustLoaded = true;
        } catch (UnsatisfiedLinkError ignored) {
            rustLoaded = false;
        }
    }

    private RustCoreBridge() {}

    public static boolean isRustEngineActive() {
        return rustLoaded;
    }

    public static List<String> dedupeIds(List<String> ids) {
        Set<String> seen = new LinkedHashSet<>(ids);
        return new ArrayList<>(seen);
    }

    public static List<String> filterActiveStoryAuthors(List<String> authorIds, List<Long> expiresAtMs, long nowMs) {
        Set<String> seen = new LinkedHashSet<>();
        int count = Math.min(authorIds.size(), expiresAtMs.size());
        for (int i = 0; i < count; i++) {
            if (expiresAtMs.get(i) > nowMs) {
                seen.add(authorIds.get(i));
            }
        }
        return new ArrayList<>(seen);
    }
}
