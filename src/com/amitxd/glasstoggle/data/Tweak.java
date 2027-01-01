package com.amitxd.glasstoggle.data;

public final class Tweak {
    public static final String APP_FEATURE_URI =
            "content://com.oplus.customize.coreapp.configmanager.configprovider.AppFeatureProvider/app_feature";

    public final String prefKey;
    public final String title;
    public final String settingLabel;
    public final String description;
    public final String[] features;
    public final String[] featureParams;
    public final String[] featureTitles;
    public final String[] featureNotes;
    public final String[] featureDetails;
    public final String[] featureLegacyKeys;
    public final boolean[] featureDefaults;
    public final boolean defaultEnabled;
    public final String enableCmd;
    public final String disableCmd;
    public final String extraEnableCmd;
    public final String extraDisableCmd;
    public final boolean restartLauncher;
    public final boolean restartSystemUi;
    public final boolean requiresBaseBlur;

    private Tweak(String prefKey, String title, String settingLabel, String description,
                  String[] features, String[] featureParams, String[] featureTitles,
                  String[] featureNotes, String[] featureDetails,
                  String[] featureLegacyKeys, boolean[] featureDefaults,
                  boolean defaultEnabled, String enableCmd, String disableCmd,
                  String extraEnableCmd, String extraDisableCmd,
                  boolean restartLauncher, boolean restartSystemUi, boolean requiresBaseBlur) {
        this.prefKey = prefKey;
        this.title = title;
        this.settingLabel = settingLabel;
        this.description = description;
        this.features = features;
        this.featureParams = featureParams;
        this.featureTitles = featureTitles;
        this.featureNotes = featureNotes;
        this.featureDetails = featureDetails;
        this.featureLegacyKeys = featureLegacyKeys;
        this.featureDefaults = featureDefaults;
        this.defaultEnabled = defaultEnabled;
        this.enableCmd = enableCmd;
        this.disableCmd = disableCmd;
        this.extraEnableCmd = extraEnableCmd;
        this.extraDisableCmd = extraDisableCmd;
        this.restartLauncher = restartLauncher;
        this.restartSystemUi = restartSystemUi;
        this.requiresBaseBlur = requiresBaseBlur;
    }

    static Tweak adb(String prefKey, String title, String label, String description,
                     boolean defaultEnabled, String enableCmd, String disableCmd) {
        return new Tweak(prefKey, title, label, description,
                new String[0], new String[0], new String[0], new String[0], new String[0],
                new String[0], new boolean[0],
                defaultEnabled, enableCmd, disableCmd, null, null, false, false, false);
    }

    static Tweak category(String prefKey, String title, String description,
                          String[] features, String[] params, String[] titles,
                          String[] notes, String[] details, String[] legacyKeys, boolean[] defaults,
                          String extraEnable, String extraDisable,
                          boolean restartLauncher, boolean restartSystemUi,
                          boolean requiresBaseBlur) {
        int n = features.length;
        if (n == 0
                || params.length != n
                || titles.length != n
                || notes.length != n
                || details.length != n
                || legacyKeys.length != n
                || defaults.length != n) {
            throw new IllegalArgumentException("Mismatched feature arrays for " + prefKey);
        }
        boolean anyDefault = false;
        for (boolean d : defaults) anyDefault |= d;
        String label = n == 1
                ? features[0] + (params[0] != null && !params[0].isEmpty() && !"boolean:true".equals(params[0])
                        ? " (" + params[0] + ")" : "")
                : n + " flags";
        return new Tweak(prefKey, title, label, description,
                features, params, titles, notes, details, legacyKeys, defaults,
                anyDefault, "", "", extraEnable, extraDisable,
                restartLauncher, restartSystemUi, requiresBaseBlur);
    }

    public static String shortLabel(String feature) {
        int last = feature.lastIndexOf('.');
        String tail = last >= 0 ? feature.substring(last + 1) : feature;
        if (last > 0 && "enable".equalsIgnoreCase(tail)) {
            int prev = feature.lastIndexOf('.', last - 1);
            return feature.substring(prev + 1);
        }
        return tail;
    }

    public String featurePrefKey(int index) {
        return "feat:" + features[index];
    }
}
