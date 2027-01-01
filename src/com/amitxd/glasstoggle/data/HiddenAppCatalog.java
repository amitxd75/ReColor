package com.amitxd.glasstoggle.data;

public final class HiddenAppCatalog {
    public static final String OPLUS_FEATURE_XML = "/my_product/etc/extension/com.oplus.oplus-feature.xml";
    public static final String OPLUS_FEATURE_TMP = "/data/local/tmp/com.oplus.oplus-feature.xml";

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
        public final String infoText;

        public HiddenApp(String id, String title, String subtitle, String pkg,
                         String romApkPath, String romLibDir, String helperPkg,
                         String helperLabel, String helperUrl, String helperSha256,
                         String oplusFeature, String infoText) {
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
            this.infoText = infoText;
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
                    "Installs stock /product/app/AIMemory/AIMemory.apk, copies its native libs into /data/app/, and downloads Smart Data Sensing (IN 17.8.2) from the repo on demand (all survive reboots).\n\n"
                            + "The capture hook toggle bind-mounts oplus-feature.xml and soft-reboots zygote for both 3-finger swipe up and screenshot Add to Mind Space (resets on normal reboot)."
            )
    };

    private HiddenAppCatalog() {}
}
