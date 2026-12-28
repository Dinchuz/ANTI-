package vn.anti.gate;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import static vn.anti.gate.Rules.MINUTE;

// A return requires actual entertainment. Protected time is never freely chosen time.
final class Stops {
    static final long WINDOW = 10 * MINUTE, REMINDER = 3 * MINUTE;
    enum Result { OPEN, HELD, SAME, OTHER, UNSPECIFIED, UNKNOWN }
    // Append only. Older records have no trustworthy information about breaks.
    enum Mode { SELF, AFTER_REST, LEGACY }
    static final class Stop {
        final long time;
        final Target origin; // null when started from ANTI or the quick settings tile
        final Mode mode;
        Result result;
        Stop(long time, Target origin, Result result, Mode mode) {
            this.mode = mode;
            this.time = time;
            this.origin = origin;
            this.result = result;
        }
    }
    final ArrayList<Stop> history = new ArrayList<>();
    // Elapsed times are deliberately not restored after a process or device restart.
    private long decided = -1, start = -1, cutoff, remindUntil = -1;
    private boolean reminded, unclassified;

    // An app can now be used without answering its reminder. A confirmed
    // entertainment choice still counts as a return, silence is inconclusive.
    void unclassified() {
        if (last() != null && last().result == Result.OPEN) unclassified = true;
    }
    private int action = -1;

    private Stop last() { return history.isEmpty() ? null : history.get(history.size()-1); }

    void begin(Target app, long now, long elapsed, boolean connected, int need) {
        begin(app, now, elapsed, connected, need, 0, Long.MAX_VALUE);
    }

    void begin(Target app, long now, long elapsed, boolean connected, int need,
               long restLeft, long freeUntil) {
        progress(elapsed, connected);
        if (restLeft > 0) {
            remindUntil = -1;
            if (elapsed < start) return; // Hitting the tile twice doesn't restart a break.
            interrupt();
        } else if (connected && elapsed >= remindUntil) {
            action = need;
            remindUntil = elapsed + REMINDER;
            reminded = false;
        }
        if (restLeft == 0 && start >= 0 && elapsed < start + WINDOW) return;
        unclassified = false;
        decided = elapsed;
        start = elapsed + restLeft;
        cutoff = freeUntil;
        history.add(new Stop(now, app, connected ? Result.OPEN : Result.UNKNOWN,
                restLeft > 0 ? Mode.AFTER_REST : Mode.SELF));
    }

    void endRest(long elapsed) {
        if (elapsed >= decided && elapsed < start) start = elapsed;
    }

    boolean due(long elapsed) {
        return !reminded && elapsed < remindUntil && elapsed >= start;
    }

    int consume() { reminded = true; return action; }

    boolean interrupt() {
        Stop s = last();
        if (s == null || s.result != Result.OPEN) return false;
        s.result = Result.UNKNOWN;
        return true;
    }

    boolean progress(long elapsed, boolean connected) {
        Stop s = last();
        if (!connected) remindUntil = -1;
        if (s == null || s.result != Result.OPEN) return false;
        if (decided < 0 || elapsed < decided) return interrupt();
        // Even if the next event arrives the next day, a night that overlapped
        // the observation must not be credited as a voluntary stop.
        if (cutoff < start + WINDOW && elapsed >= cutoff) return interrupt();
        if (elapsed >= start + WINDOW) s.result = unclassified ? Result.UNKNOWN : Result.HELD;
        else if (!connected) return interrupt();
        else return false;
        return true;
    }

    boolean played(Target app, long elapsed) {
        boolean changed = progress(elapsed, true);
        reminded = true;
        Stop s = last();
        if (s == null || s.result != Result.OPEN || elapsed < start) return changed;
        s.result = s.origin == null ? Result.UNSPECIFIED : app.equals(s.origin) ? Result.SAME : Result.OTHER;
        return true;
    }

    static final class Week {
        int held, same, other, unspecified, unknown, open, legacy;
        int afterRestHeld, afterRestReturned;
        int observed() { return held + same + other + unspecified; }
        int afterRest() { return afterRestHeld + afterRestReturned; }
    }

    Week week(long now, ZoneId zone) {
        Week w = new Week();
        LocalDate start = Ledger.local(now, zone).toLocalDate().minusDays(6);
        for (Stop s : history) {
            if (s.time > now || Ledger.local(s.time, zone).toLocalDate().isBefore(start)) continue;
            if (s.mode == Mode.LEGACY) { w.legacy++; continue; }
            if (s.mode == Mode.AFTER_REST) {
                if (s.result == Result.HELD) { w.afterRestHeld++; continue; }
                if (s.result == Result.SAME || s.result == Result.OTHER || s.result == Result.UNSPECIFIED) {
                    w.afterRestReturned++;
                    continue;
                }
            }
            switch (s.result) {
                case HELD: w.held++; break;
                case SAME: w.same++; break;
                case OTHER: w.other++; break;
                case UNSPECIFIED: w.unspecified++; break;
                case UNKNOWN: w.unknown++; break;
                case OPEN: w.open++; break;
            }
        }
        return w;
    }
}
