package com.mut2.core.sys;

import java.util.*;

public final class RustCoreBridge {
    private static boolean rustLoaded = false;
    static {
        try { System.loadLibrary("mut2_core"); rustLoaded = true; }
        catch (UnsatisfiedLinkError ignored) { rustLoaded = false; }
    }
    private RustCoreBridge() {}
    public static boolean isRustEngineActive() { return rustLoaded; }
    private static native String[] nativeDedupeIds(String[] ids);
    private static native String[] nativeFilterActiveStoryAuthors(String[] authorIds, long[] expiresAtMs, long nowMs);

    public static List<String> dedupeIds(List<String> ids) {
        if (rustLoaded) return Arrays.asList(nativeDedupeIds(ids.toArray(new String[0])));
        return new ArrayList<>(new LinkedHashSet<>(ids));
    }

    public static List<String> filterActiveStoryAuthors(List<String> authorIds, List<Long> expiresAtMs, long nowMs) {
        int count = Math.min(authorIds.size(), expiresAtMs.size());
        if (rustLoaded) {
            long[] exp = new long[count];
            for (int i = 0; i < count; i++) exp[i] = expiresAtMs.get(i);
            return Arrays.asList(nativeFilterActiveStoryAuthors(authorIds.subList(0, count).toArray(new String[0]), exp, nowMs));
        }
        Set<String> seen = new LinkedHashSet<>();
        for (int i = 0; i < count; i++) if (expiresAtMs.get(i) > nowMs) seen.add(authorIds.get(i));
        return new ArrayList<>(seen);
    }
}
