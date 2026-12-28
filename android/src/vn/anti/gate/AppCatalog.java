package vn.anti.gate;

import android.content.*;
import android.content.pm.*;
import android.graphics.drawable.Drawable;
import android.net.Uri;
import android.provider.Settings;
import android.telecom.TelecomManager;
import android.view.inputmethod.InputMethodInfo;
import android.view.inputmethod.InputMethodManager;
import java.text.Collator;
import java.util.*;

final class AppCatalog {
    static final String EXTRA_PACKAGE = "package";
    private static Intent launcher() {
        return new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
    }

    // Use the same exclusions on selection and when evaluating a restored rule.
    static Set<String> excluded(Context context) {
        PackageManager pm = context.getPackageManager();
        Set<String> blocked = Browsers.installed(pm);
        blocked.add(context.getPackageName());
        for (Intent query : new Intent[]{
                new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME),
                new Intent(Intent.ACTION_DIAL, Uri.parse("tel:")),
                new Intent(Settings.ACTION_SETTINGS),
                new Intent("android.telephony.action.EMERGENCY_ASSISTANCE")}) {
            for (ResolveInfo r : pm.queryIntentActivities(query, 0)) blocked.add(r.activityInfo.packageName);
        }
        TelecomManager calls = context.getSystemService(TelecomManager.class);
        if (calls != null) blocked.add(calls.getDefaultDialerPackage());
        InputMethodManager keyboards = context.getSystemService(InputMethodManager.class);
        if (keyboards != null) {
            for (InputMethodInfo ime : keyboards.getEnabledInputMethodList()) blocked.add(ime.getPackageName());
        }
        return blocked;
    }

    static boolean launchable(PackageManager pm, String pkg) {
        return Target.allowedPackage(pkg) && !pm.queryIntentActivities(launcher().setPackage(pkg), 0).isEmpty();
    }

    static final class Item {
        final Target target;
        final ApplicationInfo info;
        Item(Target target, ApplicationInfo info) { this.target = target; this.info = info; }

        Drawable icon(PackageManager pm) {
            try { return info.loadIcon(pm); }
            catch (RuntimeException gone) { return pm.getDefaultActivityIcon(); }
        }
    }

    static Map<Target,Item> list(Context context) {
        PackageManager pm = context.getPackageManager();
        Set<String> blocked = excluded(context);
        Map<Target,Item> apps = new LinkedHashMap<>();
        for (ResolveInfo r : pm.queryIntentActivities(launcher(), 0)) {
            ApplicationInfo info = r.activityInfo.applicationInfo;
            if (!r.activityInfo.exported || !info.enabled || blocked.contains(info.packageName)
                    || !Target.allowedPackage(info.packageName)) continue;
            Target t = Target.installed(info.packageName, info.loadLabel(pm).toString());
            if (t != null) apps.putIfAbsent(t, new Item(t, info));
        }
        return apps;
    }

    static List<Item> available(Context context, Set<Target> selected) {
        Map<Target,Item> apps = list(context);
        apps.keySet().removeAll(selected);
        List<Item> result = new ArrayList<>(apps.values());
        Collator collator = Collator.getInstance(new Locale("vi"));
        result.sort((a,b) -> collator.compare(a.target.title,b.target.title));
        return result;
    }
}
