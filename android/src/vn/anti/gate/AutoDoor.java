package vn.anti.gate;

import static vn.anti.gate.UsageTracker.Prompt;

// Main thread only. Two fresh observations of the same package and decision
// are required. A startActivity call can return normally even if Android
// blocked it. Only the matching activity can confirm delivery, once.
final class AutoDoor {
    enum Step { WAIT, LAUNCH, FALLBACK }
    static final long VERIFY_MS = 130, TIMEOUT_MS = 1700, MAX_AGE_MS = 300;
    private String candidate;
    private Prompt prompt;
    private long since, pending, deadline;

    void clear() {
        candidate = null;
        prompt = null;
        pending = deadline = 0;
    }

    boolean busy() { return candidate != null; }
    boolean pending() { return pending != 0; }

    Step observe(String pkg, Prompt kind, long sampledAt, long now, long requestId) {
        if (pkg == null || kind == Prompt.NONE) {
            clear();
            return Step.WAIT;
        }
        if (!pkg.equals(candidate) || kind != prompt) {
            clear();
            candidate = pkg;
            prompt = kind;
            since = now;
        }
        if (pending()) {
            if (now < deadline) return Step.WAIT;
            clear();
            return Step.FALLBACK;
        }
        if (sampledAt > now || now - sampledAt > MAX_AGE_MS || sampledAt - since < VERIFY_MS) {
            if (now - since >= TIMEOUT_MS) {
                clear();
                return Step.FALLBACK;
            }
            return Step.WAIT;
        }
        pending = requestId;
        deadline = now + TIMEOUT_MS;
        return Step.LAUNCH;
    }

    boolean confirm(long id, long now) {
        if (!pending() || id != pending || now >= deadline) return false;
        clear();
        return true;
    }
}
