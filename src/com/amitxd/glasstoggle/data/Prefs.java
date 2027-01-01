package com.amitxd.glasstoggle.data;

import android.content.Context;
import android.content.SharedPreferences;

public final class Prefs {
    private static final String NAME = "glass_prefs";
    private static final String KEY_ENABLED = "glass_enabled";
    private static final String KEY_PAIRED = "adb_paired";
    private static final String KEY_AUTO_BOOT = "auto_boot";
    private static final String KEY_ANIM_LEVEL = "root_anim_level";
    private static final String KEY_PERSIST_PIN = "root_persist_pin";
    private static final String KEY_FLAGSHIP_TIER = "root_flagship_tier";

    private Prefs() {}

    private static SharedPreferences sp(Context ctx) {
        return ctx.getSharedPreferences(NAME, Context.MODE_PRIVATE);
    }

    public static boolean isBootTargetEnabled(Context ctx) {
        return sp(ctx).getBoolean(KEY_ENABLED, false);
    }

    public static void setBootTargetEnabled(Context ctx, boolean val) {
        sp(ctx).edit().putBoolean(KEY_ENABLED, val).commit();
    }

    public static boolean isPaired(Context ctx) {
        return sp(ctx).getBoolean(KEY_PAIRED, false);
    }

    public static void setPaired(Context ctx, boolean val) {
        sp(ctx).edit().putBoolean(KEY_PAIRED, val).commit();
    }

    public static boolean isAutoBootEnabled(Context ctx) {
        return sp(ctx).getBoolean(KEY_AUTO_BOOT, true);
    }

    public static void setAutoBootEnabled(Context ctx, boolean val) {
        sp(ctx).edit().putBoolean(KEY_AUTO_BOOT, val).commit();
    }

    public static int getAnimLevel(Context ctx) {
        int v = sp(ctx).getInt(KEY_ANIM_LEVEL, 3);
        return (v >= 1 && v <= 3) ? v : 3;
    }

    public static void setAnimLevel(Context ctx, int level) {
        int clamped = Math.max(1, Math.min(3, level));
        sp(ctx).edit().putInt(KEY_ANIM_LEVEL, clamped).commit();
    }

    public static boolean isPersistPinEnabled(Context ctx) {
        return sp(ctx).getBoolean(KEY_PERSIST_PIN, false);
    }

    public static void setPersistPinEnabled(Context ctx, boolean val) {
        sp(ctx).edit().putBoolean(KEY_PERSIST_PIN, val).commit();
    }

    public static boolean isFlagshipTierEnabled(Context ctx) {
        return sp(ctx).getBoolean(KEY_FLAGSHIP_TIER, false);
    }

    public static void setFlagshipTierEnabled(Context ctx, boolean val) {
        sp(ctx).edit().putBoolean(KEY_FLAGSHIP_TIER, val).commit();
    }

    public static boolean getOpt(Context ctx, String key, boolean def) {
        return sp(ctx).getBoolean(key, def);
    }

    public static void setOpt(Context ctx, String key, boolean val) {
        sp(ctx).edit().putBoolean(key, val).commit();
    }

    public static boolean getFeatureOpt(Context ctx, Tweak group, int index) {
        SharedPreferences prefs = sp(ctx);
        String key = group.featurePrefKey(index);
        if (prefs.contains(key)) {
            return prefs.getBoolean(key, group.featureDefaults[index]);
        }
        String legacy = group.featureLegacyKeys[index];
        if (legacy != null && prefs.contains(legacy)) {
            return prefs.getBoolean(legacy, group.featureDefaults[index]);
        }
        return group.featureDefaults[index];
    }

    public static void setFeatureOpt(Context ctx, Tweak group, int index, boolean val) {
        sp(ctx).edit().putBoolean(group.featurePrefKey(index), val).commit();
    }

    public static int countEnabledFeatures(Context ctx, Tweak group) {
        int count = 0;
        for (int i = 0; i < group.features.length; i++) {
            if (getFeatureOpt(ctx, group, i)) count++;
        }
        return count;
    }

    public static void setGroupFeatures(Context ctx, Tweak group, boolean val) {
        SharedPreferences.Editor ed = sp(ctx).edit();
        for (int i = 0; i < group.features.length; i++) {
            ed.putBoolean(group.featurePrefKey(i), val);
        }
        ed.commit();
    }
}
