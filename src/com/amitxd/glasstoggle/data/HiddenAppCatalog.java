package com.amitxd.glasstoggle.data;

public final class HiddenAppCatalog {
    public static final String OPLUS_FEATURE_XML = "/my_product/etc/extension/com.oplus.oplus-feature.xml";
    public static final String OPLUS_FEATURE_TMP = "/data/local/tmp/com.oplus.oplus-feature.xml";
    public static final String APP_V2_XML = "/my_stock/etc/config/app_v2.xml";
    public static final String APP_V2_TMP = "/data/local/tmp/app_v2.xml";

    public static final class HiddenApp {
        public final String id;
        public final String title;
        public final String subtitle;
        public final String pkg;
        public final String romApkPath;
        public final String romLibDir;
        public final String helperPkg;
        public final String helperLabel;
        public final String helperUrl;
        public final String helperSha256;
        public final String oplusFeature;
        public final String appV2DisablePkgs;
        public final String roleToSet;
        public final String fallbackRolePkgs;
        public final String infoText;

        public HiddenApp(String id, String title, String subtitle, String pkg,
                         String romApkPath, String romLibDir, String helperPkg,
                         String helperLabel, String helperUrl, String helperSha256,
                         String oplusFeature, String appV2DisablePkgs,
                         String roleToSet, String fallbackRolePkgs, String infoText) {
            this.id = id;
            this.title = title;
            this.subtitle = subtitle;
            this.pkg = pkg;
            this.romApkPath = romApkPath;
            this.romLibDir = romLibDir;
            this.helperPkg = helperPkg;
            this.helperLabel = helperLabel;
            this.helperUrl = helperUrl;
            this.helperSha256 = helperSha256;
            this.oplusFeature = oplusFeature;
            this.appV2DisablePkgs = appV2DisablePkgs;
            this.roleToSet = roleToSet;
            this.fallbackRolePkgs = fallbackRolePkgs;
            this.infoText = infoText;
        }

        public boolean usesAppV2Mount() {
            return appV2DisablePkgs != null && !appV2DisablePkgs.isEmpty();
        }
    }

    public static final HiddenApp[] ALL = {
            new HiddenApp(
                    "aimemory",
                    "AI Mind Space",
                    "Hidden in ROM · capture, OCR & AI summary",
                    "com.oplus.aimemory",
                    "/product/app/AIMemory/AIMemory.apk",
                    "/product/app/AIMemory/lib/arm64",
                    "com.oplus.gleanerservice",
                    "Smart Data Sensing (IN 17.8.2)",
                    "https://raw.githubusercontent.com/amitxd75/ReColor/main/assets/apks/gleanerservice-in-17.8.2.apk",
                    "6fabb9167a1fffa95f2356735a57d36f94196421624c081058fddd9737295d08",
                    "oplus.software.directservice.finger_flashnotes_enable",
                    "",
                    "",
                    "",
                    "Installs stock /product/app/AIMemory/AIMemory.apk, copies its native libs into /data/app/, and downloads Smart Data Sensing (IN 17.8.2) from the repo on demand (all survive reboots).\n\n"
                            + "The capture hook toggle bind-mounts oplus-feature.xml and soft-reboots zygote for both 3-finger swipe up and screenshot Add to Mind Space (resets on normal reboot)."
            ),
            new HiddenApp(
                    "dialer",
                    "ColorOS Stock Dialer",
                    "Contacts & InCallUI · ROM preload (no Core Patch)",
                    "com.android.contacts",
                    "/product/priv-app/InCallUI/InCallUI.apk",
                    "",
                    "com.android.incallui",
                    "InCallUI (ROM preload)",
                    "",
                    "",
                    "",
                    "com.android.contacts com.android.incallui",
                    "android.app.role.DIALER",
                    "com.oplus.dialer com.google.android.dialer",
                    "Step 1 (Enable): Temporarily bind-mounts /my_stock/etc/config/app_v2.xml without the <disable> entries for Contacts and InCallUI and soft-reboots zygote so both load from /product/priv-app/ as real system preloads (0 MB download).\n\n"
                            + "Step 2 (Persist & set default): Installs both ROM APKs into /data/app/ with pm install -r (no Core Patch or LSPosed needed while preload is active), grants MANAGE_EXTERNAL_STORAGE to InCallUI, and sets com.android.contacts as default Phone app. Persists across soft reboots even after app_v2.xml is unmounted.\n\n"
                            + "Disable restores the previous dialer, uninstalls the /data/app/ copies, and unmounts app_v2.xml if active."
            )
    };

    private HiddenAppCatalog() {}
}
