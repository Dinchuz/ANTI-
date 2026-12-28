package vn.anti.gate;

import java.util.HashMap;

// Process memory only. Allow one minute to tap the expiry notification.
final class Purposes {
    static final long GRACE = Rules.MINUTE;
    private static final class Note {
        final String text;
        final long until;
        Note(String text, long until) { this.text = text; this.until = until; }
    }

    private final HashMap<Target, Note> notes = new HashMap<>();

    // Only the latest explicitly requested urgent reminder, never shared across apps.
    private Target lastApp;
    private Note lastUrgent;

    void rememberUrgent(Target app, long now, String text) {
        lastApp = app;
        lastUrgent = Ticket.hasPurpose(text) ? new Note(text.trim(), now + 10 * Rules.MINUTE) : null;
    }

    String recentUrgent(Target app, long now) {
        expire(now);
        return app.equals(lastApp) && lastUrgent != null ? lastUrgent.text : null;
    }

    void replace(Target app, long until, String optedInText) {
        notes.remove(app);
        if (Ticket.hasPurpose(optedInText)) notes.put(app, new Note(optedInText.trim(), until));
    }

    String take(Target app, long until, long now) {
        Note note = notes.get(app);
        if (note == null || note.until != until || now < until) return null;
        notes.remove(app);
        return now - until <= GRACE ? note.text : null;
    }

    void expire(long now) {
        notes.values().removeIf(note -> now - note.until > GRACE);
        if (lastUrgent != null && now >= lastUrgent.until) lastUrgent = null;
    }
    void remove(Target app) { notes.remove(app); }
    void clear() { notes.clear(); lastUrgent = null; lastApp = null; }
}
