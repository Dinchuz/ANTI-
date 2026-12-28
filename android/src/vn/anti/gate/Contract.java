package vn.anti.gate;

import java.util.ArrayList;
import java.util.List;
import static vn.anti.gate.Rules.*;

// The calm self sets rules for the tempted self. Tightening is immediate, loosening waits a day.
// Emergency tickets, ending a break, turning off Accessibility and wiping data never wait.
final class Contract {
    static final long WAIT = 24 * 60 * MINUTE;

    // Stable ordinals in the on-device format. Only append new rules.
    enum Rule { APP, WEB, GUARD, BED, WAKE, PAUSE }

    static final class Change {
        final Rule rule;
        final Target app; // Only for APP.
        final int value;
        long at;

        Change(Rule rule, Target app, int value, long at) {
            this.rule = rule;
            this.app = app;
            this.value = value;
            this.at = at;
        }
    }

    static int current(Ledger b, Rule rule, Target app) {
        switch (rule) {
            case APP: return b.mode(app);
            case WEB: return b.web.ordinal();
            case GUARD: return b.guard ? 1 : 0;
            case BED: return b.bed;
            case WAKE: return b.wake;
            default: return b.pauseSeconds;
        }
    }

    // Browser modes in order of how often the door appears.
    private static int reach(int web) {
        switch (Web.values()[web]) {
            case MANUAL: return 0;
            case REST_ONLY: return 1;
            case EVENING: return 2;
            default: return 3;
        }
    }

    private static boolean covers(int bed, int wake, int oldBed, int oldWake) {
        int length = (wake - bed + 1440) % 1440, old = (oldWake - oldBed + 1440) % 1440;
        return length > 0 && (oldBed - bed + 1440) % 1440 + old <= length;
    }

    static boolean loosens(Ledger b, Change c) {
        int now = current(b, c.rule, c.app);
        if (c.value == now) return false;
        switch (c.rule) {
            case APP: return now == Target.ALWAYS || c.value == Target.OFF;
            case WEB: return reach(c.value) < reach(now);
            case BED: case WAKE:
                int bed = c.rule == Rule.BED ? c.value : b.bed, wake = c.rule == Rule.WAKE ? c.value : b.wake;
                if (bed == wake) return true;
                return (b.guard || b.web == Web.EVENING || !b.evenings.isEmpty()) && !covers(bed, wake, b.bed, b.wake);
            default: return c.value < now;
        }
    }

    // Returns false when a schedule would collapse to an empty night.
    private static boolean apply(Ledger b, Change c) {
        switch (c.rule) {
            case APP:
                if (c.value == Target.OFF) b.enabled.remove(c.app); else b.enabled.add(c.app);
                if (c.value == Target.EVENING) b.evenings.add(c.app); else b.evenings.remove(c.app);
                break;
            case WEB: b.web = Web.values()[c.value]; break;
            case GUARD: b.guard = c.value == 1; break;
            case BED: if (c.value == b.wake) return false; b.bed = c.value; break;
            case WAKE: if (c.value == b.bed) return false; b.wake = c.value; break;
            case PAUSE: b.pauseSeconds = c.value; break;
        }
        return true;
    }

    static Change find(Ledger b, Rule rule, Target app) {
        for (Change c : b.pending) if (c.rule == rule && java.util.Objects.equals(c.app, app)) return c;
        return null;
    }

    // Returns 0 if the change is in force now, otherwise the time it takes effect.
    // Choosing the current value again cancels a waiting change.
    static long request(Ledger b, Rule rule, Target app, int value, long now) {
        Change next = new Change(rule, app, value, now + WAIT), old = find(b, rule, app);
        if (loosens(b, next)) {
            if (old != null && old.value == value) return old.at;
            b.pending.remove(old);
            b.pending.add(next);
            return next.at;
        }
        b.pending.remove(old);
        apply(b, next);
        return 0;
    }

    static boolean settle(Ledger b, long now) {
        boolean changed = false;
        List<Change> due = new ArrayList<>();
        for (Change c : b.pending) {
            // A clock moved backwards must not turn one day into many.
            if (c.at - now > WAIT) {
                c.at = now + WAIT;
                changed = true;
            }
            if (c.at <= now) due.add(c);
        }
        if (due.isEmpty()) return changed;
        b.pending.removeAll(due);
        List<Change> again = new ArrayList<>();
        for (Change c : due) if (!apply(b, c)) again.add(c);
        for (Change c : again) apply(b, c);
        return true;
    }

    // An imported diary is restored at once. Its rules go through the same contract.
    static void adopt(Ledger current, Ledger next, long now) {
        List<Change> wanted = new ArrayList<>();
        List<Change> planned = new ArrayList<>(next.pending);
        java.util.Set<Target> apps = new java.util.LinkedHashSet<>(current.enabled);
        apps.addAll(next.enabled);
        for (Rule rule : Rule.values()) {
            if (rule != Rule.APP) wanted.add(new Change(rule, null, current(next, rule, null), 0));
            else for (Target app : apps) {
                if (app != Target.WEB) wanted.add(new Change(rule, app, current(next, rule, app), 0));
            }
        }
        next.enabled.clear();
        next.enabled.addAll(current.enabled);
        next.evenings.clear();
        next.evenings.addAll(current.evenings);
        next.web = current.web;
        next.guard = current.guard;
        next.bed = current.bed;
        next.wake = current.wake;
        next.pauseSeconds = current.pauseSeconds;
        next.pending.clear();
        for (Change c : wanted) request(next, c.rule, c.app, c.value, now);
        // Keep a compatible waiting choice, never the deadline from an imported file.
        // An already active stricter local rule takes precedence.
        for (Change c : planned) {
            if (find(next,c.rule,c.app) == null && loosens(next,c)) {
                request(next,c.rule,c.app,c.value,now);
            }
        }
        for (Change c : next.pending) {
            Change local = find(current,c.rule,c.app);
            if (local != null && local.value == c.value) c.at = Math.min(c.at,local.at);
        }
    }

    static boolean valid(Change c) {
        switch (c.rule) {
            case APP: return c.app != null && c.app != Target.WEB && c.value >= Target.OFF && c.value <= Target.EVENING;
            case WEB: return c.app == null && c.value >= 0 && c.value < Web.values().length;
            case GUARD: return c.app == null && (c.value == 0 || c.value == 1);
            case BED: case WAKE: return c.app == null && c.value >= 0 && c.value < 1440;
            default: return c.app == null && (c.value == 0 || c.value == 5 || c.value == 10);
        }
    }

    static String webLabel(Web mode) {
        switch (mode) {
            case ALWAYS: return "Cả ngày";
            case EVENING: return "Tối và khi nghỉ";
            case REST_ONLY: return "Chỉ khi nghỉ";
            default: return "Thủ công";
        }
    }

    static String label(Change c) {
        switch (c.rule) {
            case APP: return c.app.title + " · " + Target.label(c.value);
            case WEB: return "Cửa trình duyệt: " + webLabel(Web.values()[c.value]);
            case GUARD: return (c.value == 1 ? "Bật" : "Tắt") + " bảo vệ giờ ngủ";
            case BED: return "Đi ngủ lúc " + clock(c.value);
            case WAKE: return "Thức dậy lúc " + clock(c.value);
            default: return c.value == 0 ? "Không chờ khi mở liên tục" : "Chờ " + c.value + " giây khi mở liên tục";
        }
    }

    enum Trigger { DRIFT, URGE, AWAKE, STRESS, LONELY }

    // One tightening that fits the trigger, or null when every rule is already firm.
    static Change suggest(Ledger b, Trigger trigger) {
        Rule[] order;
        switch (trigger) {
            case AWAKE: order = new Rule[]{Rule.GUARD, Rule.BED, Rule.WEB, Rule.PAUSE}; break;
            case URGE: order = new Rule[]{Rule.WEB, Rule.PAUSE, Rule.GUARD, Rule.BED}; break;
            default: order = new Rule[]{Rule.PAUSE, Rule.WEB, Rule.GUARD, Rule.BED};
        }
        for (Rule rule : order) {
            switch (rule) {
                case GUARD: if (!b.guard) return new Change(rule, null, 1, 0); break;
                case PAUSE: if (b.pauseSeconds < 10) return new Change(rule, null, b.pauseSeconds + 5, 0); break;
                case WEB:
                    if (b.web != Web.ALWAYS) return new Change(rule, null,
                            (b.web == Web.EVENING ? Web.ALWAYS : Web.EVENING).ordinal(), 0);
                    break;
                case BED:
                    // Half an hour earlier, up to ten hours of night.
                    if (b.guard && (b.wake - b.bed + 1440) % 1440 <= 570)
                        return new Change(rule, null, (b.bed + 1410) % 1440, 0);
                    break;
                default: break;
            }
        }
        return null;
    }
}
