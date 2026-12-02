package com.freeflow.bubble;

import android.os.Build;
import java.util.Locale;

/** What to do when an update won't install, written for the phone brand in hand. */
final class InstallHelp {
    private InstallHelp() { }

    static String brand() {
        String m = (Build.MANUFACTURER + " " + Build.BRAND).toLowerCase(Locale.ROOT);
        if (m.contains("samsung")) return "samsung";
        if (m.contains("xiaomi") || m.contains("redmi") || m.contains("poco")) return "xiaomi";
        if (m.contains("google")) return "pixel";
        if (m.contains("huawei")) return "huawei";
        if (m.contains("honor")) return "honor";
        if (m.contains("oppo") || m.contains("realme") || m.contains("oneplus")) return "oppo";
        if (m.contains("motorola")) return "motorola";
        return "other";
    }

    static boolean isSamsung() { return "samsung".equals(brand()); }

    /** Steps for this phone, already translated. */
    static String steps() {
        String unknown = L.t("Make sure FreeFlow is allowed to install apps: Settings → Apps → FreeFlow Bubble → Install unknown apps → On.");
        String protect = L.t("If Google Play Protect warns you, tap \"More details\" → \"Install anyway\".");
        switch (brand()) {
            case "samsung":
                return L.t("Turn off Auto Blocker for a moment: Settings → Security and privacy → Auto Blocker → Off. Install, then turn it back on.");
            case "xiaomi":
                return unknown + "\n" + L.t("If a security scan appears, wait for it to finish and tap \"Install anyway\".") + "\n" + protect;
            case "pixel":
                return unknown + "\n" + protect + "\n" + L.t("If Advanced Protection is on, it blocks outside installs: Settings → Security and privacy → Advanced Protection.");
            case "huawei":
                return L.t("Turn off Pure mode for a moment: Settings → System & updates → Pure mode → Off.") + "\n" + unknown;
            case "honor":
                return L.t("Turn off Security/Pure mode for a moment: Settings → Security → More settings.") + "\n" + unknown;
            case "oppo":
                return unknown + "\n" + L.t("If a \"risky app\" warning appears, tap \"Install anyway\".") + "\n" + protect;
            default:
                return unknown + "\n" + protect;
        }
    }
}
