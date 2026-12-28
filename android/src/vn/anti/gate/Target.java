package vn.anti.gate;

import java.util.regex.Pattern;

// The first seven IDs and their order are part of the 1.0–2.2 on-device format.
final class Target {
    static final Target TIKTOK = new Target("TIKTOK","TikTok","com.ss.android.ugc.trill","com.zhiliaoapp.musically"),
            FACEBOOK = new Target("FACEBOOK","Facebook","com.facebook.katana"),
            INSTAGRAM = new Target("INSTAGRAM","Instagram","com.instagram.android"),
            X = new Target("X","X","com.twitter.android"),
            THREADS = new Target("THREADS","Threads","com.instagram.barcelona"),
            TELEGRAM = new Target("TELEGRAM","Telegram","org.telegram.messenger","org.telegram.messenger.web"),
            WEB = new Target("WEB","Trình duyệt");
    private static final Target[] LEGACY = {TIKTOK, FACEBOOK, INSTAGRAM, X, THREADS, TELEGRAM, WEB};
    static Target[] values() { return LEGACY.clone(); }

    static final int OFF = 0, ALWAYS = 1, EVENING = 2;
    final String title;
    private final String key;
    private final String[] packages;
    private static final Pattern PACKAGE = Pattern.compile("[A-Za-z][A-Za-z0-9_]*(?:\\.[A-Za-z][A-Za-z0-9_]*)++");

    private Target(String id, String title, String... packages) {
        key = id;
        this.title = title;
        this.packages = packages;
    }

    String name() { return key; }
    String[] packageNames() { return packages.clone(); }
    @Override public String toString() { return key; }
    @Override public boolean equals(Object other) {
        return other instanceof Target && key.equals(((Target)other).key);
    }
    @Override public int hashCode() { return key.hashCode(); }

    boolean matches(String pkg) {
        for (String p : packages) if (p.equals(pkg)) return true;
        return false;
    }

    static Target find(String pkg) {
        for (Target app : LEGACY) if (app.matches(pkg)) return app;
        return null;
    }

    static boolean allowedPackage(String pkg) {
        if (pkg == null || pkg.length() > 255 || !PACKAGE.matcher(pkg).matches()) return false;
        switch (pkg) {
            case "vn.anti.gate": case "com.android.settings": case "com.android.systemui":
            case "miui.systemui.plugin": case "com.miui.securitycenter": case "com.miui.home":
            case "com.android.deskclock": case "com.google.android.deskclock":
            case "com.android.documentsui": case "com.google.android.documentsui":
            case "com.android.phone": case "com.android.server.telecom": case "com.android.dialer":
            case "com.android.incallui": case "com.google.android.dialer": case "com.android.contacts":
            case "com.android.emergency": case "com.google.android.apps.safetyhub":
            case "com.android.permissioncontroller": case "com.google.android.permissioncontroller":
            case "com.android.packageinstaller": case "com.google.android.packageinstaller":
                return false;
            default: return !pkg.contains(".emergency") && !pkg.endsWith(".incallui");
        }
    }

    static Target installed(String pkg, String label) {
        if (!allowedPackage(pkg)) return null;
        Target legacy = find(pkg);
        if (legacy != null) return legacy;
        String name = label == null ? "" : label.replaceAll("[\\p{Cc}\\p{Cf}\\p{Zl}\\p{Zp}]", "").trim();
        if (name.isEmpty()) name = pkg;
        if (name.length() > 60) name = name.substring(0, 60).trim();
        return new Target("pkg:" + pkg, name, pkg);
    }

    static Target restore(String id, String title) {
        for (Target app : LEGACY) if (app.key.equals(id)) return app;
        if (!id.startsWith("pkg:") || title.length() > 60 || !Ticket.hasText(title)) return null;
        Target app = installed(id.substring(4), title);
        return app != null && app.key.equals(id) && app.title.equals(title) ? app : null;
    }

    static String label(int mode) {
        return mode == ALWAYS ? "Cả ngày" : mode == EVENING ? "Tối và khi nghỉ" : "Không nhắc";
    }
}
