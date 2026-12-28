package vn.anti.gate;

import java.util.Objects;

// Merge overlapping queryEvents batches. In Android 8 and 9 the same two
// integer event types were named MOVE_TO_FOREGROUND / MOVE_TO_BACKGROUND.
final class UsageTracker {
    static final int RESUME = 1, PAUSE = 2;
    static final long OVERLAP = 3000, MAX_GAP = 8000;
    private long floor, last = -1, through;
    private int atLast, skip;
    private String current, activity;

    void reset(long now) {
        floor = through = now;
        last = -1;
        atLast = skip = 0;
        current = activity = null;
    }

    // Android can resume the app before USER_PRESENT, or leave it resumed
    // throughout a screen-off interval. Preserve that one app and replay only
    // the small overlap near unlock, never events predating opt-in.
    void wake(long now) {
        if (now < through) { reset(now); return; }
        through = now;
        floor = Math.max(floor, now - OVERLAP);
    }

    boolean gap(long now) { return now < through || now - through > MAX_GAP; }

    long begin(long now) {
        long from = Math.max(floor, through - OVERLAP);
        through = now;
        skip = atLast;
        return from;
    }

    boolean accept(long time, int type, String pkg, String name) {
        if (pkg == null || time < floor || time < last || time > through
                || (type != RESUME && type != PAUSE)) return false;
        if (time > last) {
            last = time;
            atLast = skip = 0;
        } else if (skip > 0) {
            skip--;
            return false;
        }
        atLast++;
        if (type == RESUME) {
            current = pkg;
            activity = name;
            return true;
        }
        if (pkg.equals(current) && (name == null || Objects.equals(activity, name))) {
            current = activity = null;
        }
        return false;
    }

    String foreground() { return current; }

    // Gate decisions are always made on the main thread using live settings.
    enum Prompt { NONE, OPEN, EXPIRED, SWITCH, REST, NIGHT, REMEMBER }

    static Prompt choose(boolean guarded, Rules.Phase phase, boolean valid, boolean work,
                         boolean expired, boolean switching, boolean reminder) {
        if (valid && work) return Prompt.NONE;
        if (expired && work) return Prompt.EXPIRED;
        if (guarded && phase == Rules.Phase.REST) return Prompt.REST;
        if (guarded && phase.night()) return Prompt.NIGHT;
        if (expired) return Prompt.EXPIRED;
        if (!guarded) return Prompt.NONE;
        if (reminder) return Prompt.REMEMBER;
        if (valid) return switching ? Prompt.SWITCH : Prompt.NONE;
        return Prompt.OPEN;
    }
}
