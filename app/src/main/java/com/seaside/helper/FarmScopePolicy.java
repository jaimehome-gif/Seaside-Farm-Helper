package com.seaside.helper;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Base64;

/** Binds remembered farm assistance to exactly the jobs and layout approved locally. */
final class FarmScopePolicy {
    static final int VERSION = 2;

    static boolean validMask(int mask) { return mask >= 0 && mask <= 7; }

    static boolean permits(int mask, int action) {
        if (!validMask(mask)) return false;
        return action == 0 || action == 2 || action == 1 && (mask & 1) != 0
                || action == 3 && (mask & 2) != 0 || action == 11 && (mask & 4) != 0;
    }

    static String signature(int profile, int mask, int rotation, int width, int height,
            String points, String visuals, String anchors) {
        if (profile < 0 || profile > 2 || !validMask(mask) || rotation < 0 || rotation > 3
                || width < 1 || width > 10000 || height < 1 || height > 10000
                || points == null || visuals == null || anchors == null
                || points.isEmpty() || visuals.isEmpty() || anchors.isEmpty()) return "";
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            // Length prefixes keep each serialized field distinct, including malformed input.
            for (String field : new String[]{"farm-scope-v2", String.valueOf(profile),
                    String.valueOf(mask), String.valueOf(rotation), String.valueOf(width),
                    String.valueOf(height), points, visuals, anchors}) {
                byte[] bytes = field.getBytes(StandardCharsets.UTF_8);
                digest.update((byte)(bytes.length >>> 24));
                digest.update((byte)(bytes.length >>> 16));
                digest.update((byte)(bytes.length >>> 8));
                digest.update((byte)bytes.length);
                digest.update(bytes);
            }
            return Base64.getEncoder().encodeToString(digest.digest());
        } catch (Exception e) { return ""; }
    }

    static boolean accepts(int version, int mask, String expected, String legacy, String current) {
        if (!validMask(mask) || expected == null || expected.isEmpty()
                || current == null || current.isEmpty()) return false;
        if (version == 1) return mask == 0 && legacy != null && expected.equals(legacy);
        return version == VERSION && expected.equals(current);
    }
}
