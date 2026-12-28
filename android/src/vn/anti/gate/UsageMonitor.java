package vn.anti.gate;

import android.app.*;
import android.app.usage.*;
import android.content.*;
import android.content.pm.ServiceInfo;
import android.os.*;
import android.provider.Settings;
import java.time.ZoneId;
import java.util.*;
import static vn.anti.gate.UsageTracker.Prompt;

// Started from a visible Activity. The user separately opts in to opening
// ANTI's own opaque activity. We never add a window to another app.
public final class UsageMonitor extends Service {
    static final String STOP = "vn.anti.gate.STOP_MONITOR";
    static boolean connected;
    private static UsageMonitor live; // Service and DoorActivity use the same main looper.
    private static long nextId = SystemClock.elapsedRealtimeNanos();
    private final AutoDoor door = new AutoDoor();
    private String foregroundPackage;
    private boolean autoEnabled, shown;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final HandlerThread thread = new HandlerThread("ANTI-usage");
    private final UsageTracker tracker = new UsageTracker(); // worker thread only
    private final Rules.Switches switches = new Rules.Switches();
    private Handler worker;
    private Reminders notices;
    private UsageStatsManager usage;
    private Store store;
    private Target current;
    private Prompt posted = Prompt.NONE, issued = Prompt.NONE;
    // Immutable snapshot shared with the query worker. Never query an empty
    // filter on Android 15 because that would request events for every app.
    private Map<String, Target> scope = Collections.emptyMap();
    private Set<Target> selected;
    private boolean includeBrowsers;
    private long scanAt, connectedAt;
    private boolean watching, switching, expired, awake, running, firstSample = true;
    private int generation;
    private final Runnable poll = this::sample;
    private final BroadcastReceiver screen = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) {
            String action = i.getAction();
            if (Intent.ACTION_TIME_CHANGED.equals(action) || Intent.ACTION_TIMEZONE_CHANGED.equals(action)) {
                store.interruptObservation();
                connectedAt = System.currentTimeMillis();
                firstSample = true;
                suspend();
            }
            if (Intent.ACTION_SCREEN_OFF.equals(action) || !unlocked()) suspend();
            else resume();
        }
    };

    @Override public IBinder onBind(Intent intent) { return null; }

    @Override public void onCreate() {
        super.onCreate();
        store = Store.get(this);
        notices = new Reminders(this);
        usage = getSystemService(UsageStatsManager.class);
        thread.start();
        worker = new Handler(thread.getLooper());
    }

    static void start(Context context) {
        context.startForegroundService(new Intent(context, UsageMonitor.class));
    }

    static void disable(Context context) {
        context.stopService(new Intent(context, UsageMonitor.class));
        Store.get(context).manualMode(true);
    }

    static boolean permitted(Context context) {
        try { return Settings.canDrawOverlays(context); }
        catch (RuntimeException denied) { return false; }
    }

    static boolean automatic(Context context) {
        return connected && Store.get(context).autoDoor() && permitted(context);
    }

    // Delivered only on first resume, never on issue of the Intent. Reject a
    // delayed activity after a switch, timeout, lock, shutdown or permission loss.
    static boolean confirm(long id, Target target) {
        UsageMonitor m = live;
        if (m == null || !m.awake || !target.equals(m.current) || !m.unlocked()
                || !automatic(m) || !m.ready() || !m.door.confirm(id, SystemClock.elapsedRealtime())) return false;
        m.posted = m.issued;
        m.shown = true;
        m.switching = false;
        m.store.notePrompt(Store.Delivery.SCREEN);
        return true;
    }

    private boolean ready() {
        return usage != null && Reminders.usage(this) && Reminders.remindersEnabled(this);
    }

    @Override public int onStartCommand(Intent command, int flags, int id) {
        if (command != null && STOP.equals(command.getAction())) {
            store.manualMode(true);
            stopSelf();
            return START_NOT_STICKY;
        }
        if (running) return START_STICKY;
        if (!ready() || (command == null && !store.requested())) {
            stopSelf();
            return START_NOT_STICKY;
        }
        try {
            Notification status = notices.status();
            if (Build.VERSION.SDK_INT >= 34)
                startForeground(Reminders.ONGOING, status, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE);
            else startForeground(Reminders.ONGOING, status);
        } catch (RuntimeException denied) {
            stopSelf();
            return START_NOT_STICKY;
        }
        IntentFilter filter = new IntentFilter(Intent.ACTION_USER_PRESENT);
        filter.addAction(Intent.ACTION_SCREEN_OFF);
        filter.addAction(Intent.ACTION_SCREEN_ON);
        filter.addAction(Intent.ACTION_TIME_CHANGED);
        filter.addAction(Intent.ACTION_TIMEZONE_CHANGED);
        if (Build.VERSION.SDK_INT >= 33) registerReceiver(screen, filter, Context.RECEIVER_NOT_EXPORTED);
        else registerReceiver(screen, filter);
        connectedAt = System.currentTimeMillis();
        store.manualMode(false);
        live = this;
        running = connected = true;
        notices.clear();
        resume();
        return START_STICKY;
    }

    private boolean unlocked() {
        return getSystemService(PowerManager.class).isInteractive()
                && !getSystemService(KeyguardManager.class).isKeyguardLocked()
                && getSystemService(UserManager.class).isUserUnlocked();
    }

    private void suspend() {
        awake = false;
        generation++;
        main.removeCallbacks(poll);
        clearNotice();
        switches.reset();
        switching = false;
    }

    private void resume() {
        if (!running || awake || !unlocked()) return;
        awake = true;
        long floor = System.currentTimeMillis();
        boolean fresh = firstSample;
        firstSample = false;
        worker.post(() -> {
            if (fresh) tracker.reset(floor);
            else tracker.wake(floor);
        });
        main.post(poll);
    }

    private void sample() {
        if (!running || !awake) return;
        if (!unlocked()) { suspend(); return; }
        final int token = generation;
        final Set<String> packages;
        try {
            store.settle();
            autoEnabled = automatic(this);
            if (!autoEnabled && store.autoDoor()) store.autoDoor(false);
            refreshScope();
            packages = scope.keySet();
        } catch (RuntimeException unavailable) { fail(token); return; }
        worker.post(() -> {
            try {
                if (!ready()) { main.post(() -> fail(token)); return; }
                long sampledAt = SystemClock.elapsedRealtime();
                long now = System.currentTimeMillis();
                boolean gap = tracker.gap(now);
                if (gap) tracker.reset(now);
                long from = tracker.begin(now);
                if (packages.isEmpty()) {
                    tracker.reset(now);
                    main.post(() -> process(token, null, Collections.emptySet(), gap, sampledAt));
                    return;
                }
                UsageEvents events = Build.VERSION.SDK_INT >= 35
                        ? usage.queryEvents(new UsageEventsQuery.Builder(from, now + 1)
                                .setEventTypes(UsageTracker.RESUME, UsageTracker.PAUSE)
                                .setPackageNames(packages.toArray(new String[0])).build())
                        : usage.queryEvents(from, now + 1);
                if (events == null) { main.post(() -> fail(token)); return; }
                UsageEvents.Event event = new UsageEvents.Event();
                Set<String> resumed = new HashSet<>();
                while (events.hasNextEvent()) {
                    events.getNextEvent(event);
                    // On older Android the platform cannot filter the query for us.
                    if (!packages.contains(event.getPackageName())) continue;
                    if (tracker.accept(event.getTimeStamp(), event.getEventType(), event.getPackageName(),
                            event.getClassName())) resumed.add(event.getPackageName());
                }
                String front = tracker.foreground();
                main.post(() -> process(token, front, resumed, gap, sampledAt));
            } catch (RuntimeException unavailable) { main.post(() -> fail(token)); }
        });
    }

    private void fail(int token) {
        if (running && token == generation) {
            store.interruptObservation();
            suspend();
            stopSelf();
        }
    }

    private void refreshScope() {
        boolean web = store.book.web != Rules.Web.MANUAL || store.left(Target.WEB) > 0
                || (current == Target.WEB && (watching || expired));
        long now = SystemClock.elapsedRealtime();
        if (web == includeBrowsers && now - scanAt < Rules.MINUTE && store.book.enabled.equals(selected)) return;
        Set<String> blocked = AppCatalog.excluded(this);
        Map<String,Target> fresh = new HashMap<>();
        for (Target app : store.book.enabled) {
            for (String pkg : app.packageNames()) {
                if (!blocked.contains(pkg) && Target.allowedPackage(pkg)
                        && (!app.name().startsWith("pkg:") || AppCatalog.launchable(getPackageManager(), pkg)))
                    fresh.put(pkg, app);
            }
        }
        if (web) {
            for (String pkg : Browsers.installed(getPackageManager()))
                if (Target.allowedPackage(pkg)) fresh.put(pkg, Target.WEB);
        }
        scope = Collections.unmodifiableMap(fresh);
        selected = new HashSet<>(store.book.enabled);
        includeBrowsers = web;
        scanAt = now;
    }

    private boolean guarded(Target app) {
        return store.book.guards(app, store.restLeft() > 0 ? Rules.Phase.REST :
                Rules.scheduled(store.book, System.currentTimeMillis(), ZoneId.systemDefault()));
    }

    private void process(int token, String pkg, Set<String> resumed, boolean gap, long sampledAt) {
        if (!running || !awake || token != generation) return;
        if (!unlocked()) { suspend(); return; }
        try {
            if (gap) {
                store.interruptObservation();
                connectedAt = System.currentTimeMillis();
                clearNotice();
            }
            store.settle();
            Target next = scope.get(pkg);
            // A very short visit may start and finish between two queries. Do not
            // notify over the next app or credit that visit as a successful stop.
            for (String p : resumed) {
                if (p.equals(pkg)) continue;
                Target brief = scope.get(p);
                if (brief != null && guarded(brief)) visit(brief);
            }
            boolean changed = !Objects.equals(current, next) || !Objects.equals(foregroundPackage, pkg);
            foregroundPackage = pkg;
            // A fast exit followed by a reopen can land in one query batch.
            // Don't let an old automatic door suppress that fresh visit.
            if (!changed && shown && resumed.contains(pkg)) clearNotice();
            if (changed) {
                clearNotice();
                watching = switching = expired = false;
                current = next;
                if (next != null && guarded(next)) {
                    if (store.book.pauseSeconds == 0 || store.restLeft() > 0) switches.reset();
                    else switching = switches.visit(next, SystemClock.elapsedRealtime());
                    visit(next);
                }
            }
            if (current != null) check(sampledAt);
            store.observe(true);
            store.watched(connectedAt);
            // Recheck quickly only for a potential door. A cold activity gets
            // time to resume before we check for a silent launch rejection.
            long interval = !autoEnabled || scope.isEmpty() ? 1200 : door.pending() ? 600
                    : door.busy() ? AutoDoor.VERIFY_MS : 420;
            main.postDelayed(poll, interval);
        } catch (RuntimeException unavailable) { fail(token); }
    }

    private void visit(Target target) {
        store.recordReturn(target);
        if (store.left(target) > 0) {
            if (!store.work(target)) store.resumedPlay(target);
        } else {
            store.book.stops.unclassified();
            if (store.book.opened(target, System.currentTimeMillis())) store.save();
        }
    }

    private void check(long sampledAt) {
        boolean valid = store.left(current) > 0;
        if (valid) expired = false;
        else if (watching && store.hasTicket(current)) expired = true;
        watching = valid;
        boolean inScope = guarded(current);
        Prompt kind = UsageTracker.choose(inScope, store.phase(), valid, store.work(current),
                expired, switching, store.reminderDue());
        if (kind == posted || (posted == Prompt.REMEMBER && kind == Prompt.OPEN)) {
            door.clear();
            return;
        }
        if (posted != Prompt.NONE) clearNotice();
        if (kind == Prompt.NONE) { door.clear(); return; }
        boolean fallback = door.busy();
        if (autoEnabled && automatic(this)) {
            long id = ++nextId;
            AutoDoor.Step step = door.observe(foregroundPackage, kind, sampledAt,
                    SystemClock.elapsedRealtime(), id);
            if (step == AutoDoor.Step.WAIT) return;
            if (step == AutoDoor.Step.LAUNCH) {
                issued = kind;
                try {
                    startActivity(DoorActivity.intent(this, current, kind).putExtra(DoorActivity.REQUEST, id));
                    return;
                } catch (RuntimeException denied) {
                    // Do not retry or interfere with the OS decision.
                }
            }
            fallback = true;
        }
        door.clear();
        notices.show(current, kind, store);
        posted = kind;
        store.notePrompt(fallback ? Store.Delivery.FALLBACK : Store.Delivery.NOTICE);
    }

    private void clearNotice() {
        door.clear();
        if (!shown && posted != Prompt.NONE) notices.clear();
        shown = false;
        posted = Prompt.NONE;
    }

    @Override public void onDestroy() {
        if (running) {
            live = null;
            running = connected = false;
            suspend();
            store.observe(false);
            unregisterReceiver(screen);
            stopForeground(STOP_FOREGROUND_REMOVE);
        }
        thread.quitSafely();
        super.onDestroy();
    }
}
