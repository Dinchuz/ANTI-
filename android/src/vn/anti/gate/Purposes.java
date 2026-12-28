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

    void expire(long now) { notes.values().removeIf(note -> now - note.until > GRACE); }
    void remove(Target app) { notes.remove(app); }
    void clear() { notes.clear(); }
}
