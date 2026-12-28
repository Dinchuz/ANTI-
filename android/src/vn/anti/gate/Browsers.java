package vn.anti.gate;

import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.net.Uri;
import java.util.HashSet;
import java.util.Set;

final class Browsers {
    // This intent is only used to ask Android which apps handle ordinary links.
    // Never start it. The launcher intent has no URL or other user data.
    private static Intent query() {
        return new Intent(Intent.ACTION_VIEW, Uri.parse("https://anti.invalid/"))
                .addCategory(Intent.CATEGORY_BROWSABLE);
    }

    static Set<String> installed(PackageManager pm) {
        Set<String> result = new HashSet<>();
        Intent category = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_APP_BROWSER);
        for (Intent test : new Intent[]{category, query()}) {
            for (ResolveInfo r : pm.queryIntentActivities(test, PackageManager.GET_RESOLVED_FILTER)) {
                // A verified link to one site does not make its handler a browser.
                if (test == category || (r.filter != null && r.filter.countDataAuthorities() == 0
                        && r.filter.countDataPaths() == 0)) result.add(r.activityInfo.packageName);
            }
        }
        return result;
    }

    static Intent launch(PackageManager pm) {
        ResolveInfo handler = pm.resolveActivity(query(), PackageManager.MATCH_DEFAULT_ONLY);
        if (handler != null && installed(pm).contains(handler.activityInfo.packageName)) {
            Intent direct = pm.getLaunchIntentForPackage(handler.activityInfo.packageName);
            if (direct != null) return direct;
        }
        Intent browser = Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_BROWSER);
        if (browser.resolveActivity(pm) == null) throw new ActivityNotFoundException();
        return browser;
    }
}
