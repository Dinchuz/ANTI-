package vn.anti.gate;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.SystemClock;
import android.provider.Settings;
import android.util.Base64;
import java.io.IOException;
import java.time.ZoneId;
import static vn.anti.gate.Rules.*;

final class Store {
    private static Store instance;
    private final SharedPreferences prefs;
    private final int boot;
    private java.time.LocalDate checkedNight;
    private long coverageSince, lastNightDoor = -1;
    private final Purposes purposes = new Purposes();
    private final android.os.Handler handler = new android.os.Handler(android.os.Looper.getMainLooper());
    private final Runnable expire = () -> purposes.expire(SystemClock.elapsedRealtime());
    Ledger book;

    // Monitor decisions and activities run on the main looper in the same process.
    static Store get(Context context) {
        if (instance == null) instance = new Store(context.getApplicationContext());
        return instance;
    }

    private Store(Context context) {
        prefs = context.getSharedPreferences("anti", Context.MODE_PRIVATE);
        boot = Settings.Global.getInt(context.getContentResolver(), Settings.Global.BOOT_COUNT, -1);
        String saved = prefs.getString("book", null);
        if (saved != null) {
            try {
                book = Backup.decode(Base64.decode(saved, Base64.NO_WRAP));
            } catch (IOException | IllegalArgumentException invalid) {
                // Leave unreadable local data untouched until the user takes a decision.
            }
        }
        if (book == null) {
            book = new Ledger(System.currentTimeMillis());
            if (saved == null) save();
        }
        observe(false);
        // Preserve any unexpired five-minute ticket from build 0.
        SharedPreferences old = context.getSharedPreferences("tiktok", Context.MODE_PRIVATE);
        if (old.contains("until")) {
            long until = old.getLong("until", 0);
            if (Ticket.left(until, old.getInt("boot", -2), boot, SystemClock.elapsedRealtime()) > 0) {
                prefs.edit().putInt("boot.TIKTOK", boot).putLong(Target.TIKTOK.name(), until).apply();
            }
            old.edit().clear().apply();
        }
    }

    private String encoded() { return Base64.encodeToString(Backup.encode(book), Base64.NO_WRAP); }
    void save() { prefs.edit().putString("book", encoded()).apply(); }

    // Permission decisions belong to this installation, never to diary backups.
    boolean manualMode() { return prefs.getBoolean("manualOnly", false); }
    boolean requested() { return prefs.getBoolean("requested", false); }
    void manualMode(boolean manual) {
        SharedPreferences.Editor edit = prefs.edit().putBoolean("manualOnly", manual).putBoolean("requested", !manual);
        if (manual) edit.remove("autoDoor");
        edit.apply();
    }

    boolean autoDoor() { return prefs.getBoolean("autoDoor", false); }
    void autoDoor(boolean enabled) { prefs.edit().putBoolean("autoDoor", enabled).apply(); }

    enum Delivery { NOTICE, SCREEN, FALLBACK }
    void notePrompt(Delivery kind) {
        prefs.edit().putLong("noticeTime", System.currentTimeMillis()).putString("delivery", kind.name()).apply();
    }
    Delivery delivery() { return Delivery.valueOf(prefs.getString("delivery", Delivery.NOTICE.name())); }
    long promptTime() { return prefs.getLong("noticeTime", 0); }

    // Wiping is always immediate and returns to the default rules.
    void wipe() {
        purposes.clear();
        book = new Ledger(System.currentTimeMillis());
        resetCoverage();
        prefs.edit().clear().putString("book", encoded()).apply();
    }

    void restore(Ledger next) {
        long now = System.currentTimeMillis();
        boolean strict = tonight();
        Contract.settle(book, now);
        Contract.adopt(book, next, now);
        purposes.clear();
        book = next;
        resetCoverage();
        book.stops.progress(SystemClock.elapsedRealtime(), false);
        SharedPreferences.Editor edit = prefs.edit().clear().putString("book", encoded())
                .putBoolean("manualOnly", manualMode()).putBoolean("requested", requested()).putBoolean("autoDoor", autoDoor());
        if (strict) edit.putLong("tonight", nextWake(book, now, ZoneId.systemDefault()));
        edit.apply();
    }

    // Returns 0 when the rule is in force now, otherwise when it will be.
    long change(Contract.Rule rule, Target app, int value) {
        settle();
        int before = Contract.current(book, rule, app);
        boolean strict = tonight();
        long at = Contract.request(book, rule, app, value, System.currentTimeMillis());
        if (at == 0 && value != before) {
            if (rule != Contract.Rule.PAUSE) interruptObservation();
            if (rule == Contract.Rule.BED || rule == Contract.Rule.WAKE) resetCoverage();
            if (rule == Contract.Rule.WEB) revoke(Target.WEB);
            else if (rule != Contract.Rule.APP && rule != Contract.Rule.PAUSE) resetTickets();
            keepTonight(strict);
        }
        save();
        return at;
    }

    void cancel(Contract.Change change) {
        book.pending.remove(change);
        save();
    }

    // Called wherever a rule is about to matter. Usually nothing is waiting.
    void settle() {
        if (book.pending.isEmpty()) return;
        boolean strict = tonight();
        long now = System.currentTimeMillis();
        int bed = book.bed, wake = book.wake;
        for (Contract.Change c : book.pending) {
            if (c.at <= now && c.rule == Contract.Rule.APP) revoke(c.app);
            if (c.at <= now && c.rule == Contract.Rule.WEB) revoke(Target.WEB);
        }
        if (!Contract.settle(book, now)) return;
        interruptObservation();
        if (book.bed != bed || book.wake != wake) resetCoverage();
        keepTonight(strict);
        save();
    }

    // Tonight is tied to the wake time, so a new schedule must not quietly drop it.
    private void keepTonight(boolean strict) {
        if (strict && book.guard) prefs.edit().putLong("tonight",
                nextWake(book, System.currentTimeMillis(), ZoneId.systemDefault())).apply();
    }

    void updateFade() { if (Fade.update(book, System.currentTimeMillis())) save(); }

    void closeSlip() {
        book.slipOpen = false;
        save();
    }

    private void resetCoverage() {
        checkedNight = null;
        lastNightDoor = -1;
        coverageSince = System.currentTimeMillis();
    }

    boolean repeatNightDoor() {
        long now = SystemClock.elapsedRealtime();
        boolean repeated = lastNightDoor >= 0 && now - lastNightDoor < 10 * MINUTE;
        lastNightDoor = now;
        return repeated;
    }

    void interruptObservation() {
        if (book.stops.progress(SystemClock.elapsedRealtime(), UsageMonitor.connected)
                || book.stops.interrupt()) save();
    }

    void observe(boolean connected) {
        if (book.stops.progress(SystemClock.elapsedRealtime(), connected)) save();
    }

    boolean reminderDue() {
        if (!book.stops.due(SystemClock.elapsedRealtime())) return false;
        Phase p = phase();
        return p == Phase.DAY || p == Phase.WIND_DOWN;
    }

    // Closing an individual door does not cancel other timers. An explicit stop
    // clears all of them together, with an optional break starting at the same instant.
    void stopped(Target app, int action) {
        if (restLeft() == 0) recordStop(app, action, SystemClock.elapsedRealtime(), 0);
        save();
    }

    void stopAll(Target app, int action, int minutes) {
        if (!validRest(minutes)) throw new IllegalArgumentException();
        long elapsed = SystemClock.elapsedRealtime();
        boolean alreadyResting = restLeft() > 0;
        SharedPreferences.Editor edit = clearTickets();
        if (!alreadyResting) {
            long delay = minutes * MINUTE;
            if (delay > 0) edit.putInt("boot.rest", boot).putLong("rest", elapsed + delay);
            recordStop(app, action, elapsed, delay);
        }
        edit.putString("book", encoded()).apply();
    }

    private void recordStop(Target app, int action, long elapsed, long delay) {
        long now = System.currentTimeMillis();
        ZoneId zone = ZoneId.systemDefault();
        long free = freeTime(book, now, zone, tonight(now, zone));
        if (free == 0 && book.guard && Rules.phase(book, now, zone, 0, tonight(now, zone)).night()) {
            book.stops.progress(elapsed, UsageMonitor.connected);
            book.stops.interrupt();
            return;
        }
        long cutoff = free == Long.MAX_VALUE ? free : elapsed + free;
        book.stops.begin(app, now, elapsed, UsageMonitor.connected && free > 0, action, delay, cutoff);
    }

    void resumedPlay(Target target) {
        if (book.stops.played(target, SystemClock.elapsedRealtime())) save();
    }

    // The service saw the whole of the latest finished night, so no visit means no visit.
    void watched(long connectedAt) {
        ZoneId zone = ZoneId.systemDefault();
        java.time.LocalDate night = book.lastNight(System.currentTimeMillis(), zone);
        if (night.equals(checkedNight)) return;
        checkedNight = night;
        long bed = night.atTime(book.bed / 60, book.bed % 60).atZone(zone).toInstant().toEpochMilli();
        if (Math.max(connectedAt, coverageSince) > bed || !book.watched.add(night)) return;
        book.watched.headSet(night.minusDays(60)).clear();
        save();
    }

    private long remaining(String key) {
        return Ticket.left(prefs.getLong(key, 0), prefs.getInt("boot." + key, -2),
                boot, SystemClock.elapsedRealtime());
    }

    long left(Target app) { return remaining(app.name()); }
    long playLeft() { return remaining("play"); }
    long restLeft() { return remaining("rest"); }

    boolean tonight() { return tonight(System.currentTimeMillis(), ZoneId.systemDefault()); }

    private boolean tonight(long now, ZoneId zone) {
        long wake = prefs.getLong("tonight", 0);
        return book.guard && wake > now && wake == nextWake(book, now, zone);
    }

    // Only for tightening. It ends by itself at the next wake time.
    void startTonight() {
        interruptObservation();
        clearTickets().putLong("tonight",
                nextWake(book, System.currentTimeMillis(), ZoneId.systemDefault())).apply();
    }

    Phase phase() {
        long now = System.currentTimeMillis();
        ZoneId zone = ZoneId.systemDefault();
        return Rules.phase(book, now, zone, restLeft(), tonight(now, zone));
    }

    boolean work(Target app) { return prefs.getBoolean("work." + app, false); }
    boolean hasTicket(Target app) {
        return prefs.contains(app.name()) && prefs.getInt("boot." + app, -2) == boot;
    }

    boolean urgent(Target app) {
        return hasTicket(app) && work(app) && prefs.getBoolean("urgent." + app, false);
    }

    boolean canExtend(Target app) {
        if (left(app) > 0) return false;
        if (!urgent(app) && work(app) && workCount(book, System.currentTimeMillis()) > 2) return false;
        return Rules.mayExtend(hasTicket(app), prefs.getBoolean("extra." + app, false),
                work(app), prefs.getBoolean("playExtra", false),
                prefs.getLong(app.name(), 0) == prefs.getLong("play", -1), phase(), urgent(app));
    }

    private SharedPreferences.Editor clearTickets() {
        purposes.clear();
        SharedPreferences.Editor edit = prefs.edit().remove("play").remove("boot.play").remove("playExtra");
        for (Target t : book.enabled) {
            edit.remove(t.name()).remove("boot." + t).remove("work." + t).remove("extra." + t).remove("urgent." + t);
        }
        return edit;
    }

    void resetTickets() { clearTickets().apply(); }

    void cancelRest() {
        book.stops.endRest(SystemClock.elapsedRealtime());
        prefs.edit().remove("rest").remove("boot.rest").apply();
    }

    String recentUrgent(Target app) {
        return purposes.recentUrgent(app, SystemClock.elapsedRealtime());
    }

    String takePurpose(Target app) {
        return purposes.take(app, prefs.getLong(app.name(), 0), SystemClock.elapsedRealtime());
    }

    void recordReturn(Target app) {
        long now = System.currentTimeMillis();
        java.time.ZoneId zone = java.time.ZoneId.systemDefault();
        java.time.LocalDate night = book.night(Ledger.local(now, zone));
        if (night == null) return;
        // One observation of an admission is enough for this night.
        for (int i = book.entries.size() - 1; i >= 0; i--) {
            Ledger.Entry entry = book.entries.get(i);
            if (!night.equals(entry.night)) break;
            if (entry.kind != Ledger.Kind.TURN) return;
        }
        book.add(app, Ledger.Kind.RETURN, now);
        save();
    }

    void revoke(Target app) {
        purposes.remove(app);
        prefs.edit().remove(app.name()).remove("boot." + app).remove("work." + app)
                .remove("extra." + app).remove("urgent." + app).apply();
    }

    boolean enter(Target app, boolean work, int minutes, boolean extra, String purpose, boolean urgentChoice) {
        long now = System.currentTimeMillis();
        ZoneId zone = ZoneId.systemDefault();
        boolean plan = tonight(now, zone);
        Phase phase = Rules.phase(book, now, zone, restLeft(), plan);
        boolean urgent = work && (extra ? urgent(app) : urgentWork(phase, workCount(book, now)));
        if (work && !extra && urgent != urgentChoice) return false;
        if (!Rules.allowed(phase, work, minutes, extra, urgent)
                || (extra && (work != work(app) || !canExtend(app)))) return false;
        long elapsed = SystemClock.elapsedRealtime();
        long shared = work || extra ? 0 : playLeft();
        long until = elapsed + (urgent ? minutes * MINUTE
                : Rules.duration(book, now, zone, phase, minutes, shared, plan));
        SharedPreferences.Editor edit = prefs.edit();
        if (!work) {
            book.stops.played(app, elapsed);
            long old = prefs.getLong("play", 0);
            // Joining a different app never resets the shared clock or grants another extension.
            if (shared > 0) until = Math.min(old, until);
            boolean used = extra || (shared > 0 && prefs.getBoolean("playExtra", false));
            if (extra) {
                for (Target other : book.enabled) {
                    if (hasTicket(other) && !work(other) && prefs.getLong(other.name(), 0) == old) {
                        edit.putLong(other.name(), until).putBoolean("extra." + other, true);
                    }
                }
            }
            edit.putLong("play", until).putInt("boot.play", boot).putBoolean("playExtra", used);
        }
        if (work && !extra) {
            purposes.rememberUrgent(app, elapsed, urgent ? purpose : null);
            if (urgent && purpose != null) handler.postDelayed(expire, 10 * MINUTE);
        }
        purposes.replace(app, until, work ? purpose : null);
        if (work && purpose != null) handler.postDelayed(expire, until - elapsed + Purposes.GRACE + 1);
        book.add(app, extra ? Ledger.Kind.EXTEND : work ? Ledger.Kind.WORK
                : shared > 0 ? Ledger.Kind.JOIN : Ledger.Kind.ONCE, now);
        edit.putInt("boot." + app, boot).putBoolean("work." + app, work)
                .putBoolean("urgent." + app, urgent)
                .putLong(app.name(), until).putBoolean("extra." + app, extra)
                .putString("book", encoded()).apply();
        return true;
    }
}
