package vn.anti.gate;

import java.time.*;
import java.util.Locale;

// Wall time sets the sleep schedule. Durations and temporary breaks use elapsed time.
final class Rules {
    static final long MINUTE = 60_000L;
    enum Phase {
        DAY, WIND_DOWN, NIGHT, REST, TONIGHT;
        boolean night() { return this == NIGHT || this == TONIGHT; }
        boolean urgentOnly() { return this == REST || night(); }
    }
    enum Web { MANUAL, EVENING, ALWAYS, REST_ONLY }

    static long untilBed(Ledger b, long now, ZoneId zone) {
        ZonedDateTime here = Instant.ofEpochMilli(now).atZone(zone);
        LocalTime bed = LocalTime.of(b.bed / 60, b.bed % 60);
        ZonedDateTime next = here.toLocalDate().atTime(bed).atZone(zone);
        if (!next.isAfter(here)) next = next.plusDays(1);
        return next.toInstant().toEpochMilli() - now;
    }

    static Phase phase(Ledger b, long now, ZoneId zone, long rest) {
        return phase(b, now, zone, rest, false);
    }

    // A one-night choice expires at the next scheduled wake, including across midnight.
    static long nextWake(Ledger b, long now, ZoneId zone) {
        ZonedDateTime here = Instant.ofEpochMilli(now).atZone(zone);
        LocalTime wake = LocalTime.of(b.wake / 60, b.wake % 60);
        LocalDate day = here.toLocalDate();
        if (!here.toLocalTime().isBefore(wake)) day = day.plusDays(1);
        return day.atTime(wake).atZone(zone).toInstant().toEpochMilli();
    }

    static Phase phase(Ledger b, long now, ZoneId zone, long rest, boolean tonight) {
        if (rest > 0) return Phase.REST;
        if (!b.guard) return Phase.DAY;
        Phase scheduled = scheduled(b, now, zone);
        return tonight && scheduled != Phase.DAY ? Phase.TONIGHT : scheduled;
    }

    static Phase scheduled(Ledger b, long now, ZoneId zone) {
        if (b.night(Ledger.local(now, zone)) != null) return Phase.NIGHT;
        return untilBed(b, now, zone) <= 30 * MINUTE ? Phase.WIND_DOWN : Phase.DAY;
    }

    static boolean autoWeb(Web web, Phase phase) {
        return web == Web.ALWAYS || (web == Web.EVENING && phase != Phase.DAY)
                || (web == Web.REST_ONLY && phase == Phase.REST);
    }

    static int workCount(Ledger book, long now) {
        int times = 0;
        for (int i = book.entries.size() - 1; i >= 0; i--) {
            Ledger.Entry e = book.entries.get(i);
            long age = now - e.time;
            if (age >= 10 * MINUTE) break;
            if (age >= 0 && e.kind == Ledger.Kind.WORK) times++;
        }
        return times;
    }

    static boolean repeatedWork(Phase phase, int previous) {
        return previous >= (phase == Phase.DAY ? 2 : 1);
    }

    static boolean urgentWork(Phase phase, int previous) {
        return phase.urgentOnly() || repeatedWork(phase, previous);
    }

    static boolean validRest(int minutes) {
        return minutes == 0 || minutes == 5 || minutes == 10 || minutes == 15;
    }

    // Maximum time before entertainment becomes unavailable, even without a break.
    static long freeTime(Ledger b, long now, ZoneId zone, boolean tonight) {
        Phase p = scheduled(b, now, zone);
        if (b.guard && (p == Phase.NIGHT || (tonight && p == Phase.WIND_DOWN))) return 0;
        boolean allDay = b.web == Web.ALWAYS || b.enabled.size() - 1 > b.evenings.size();
        if (!allDay && (p == Phase.DAY || (b.web != Web.EVENING && b.evenings.isEmpty()))) return 0;
        if (!b.guard) return allDay ? Long.MAX_VALUE : nextWake(b, now, zone) - now;
        return untilBed(b, now, zone) - (tonight ? 30 * MINUTE : 0);
    }

    // Count transitions, not repeated window events within the same app.
    // No list of app identities is retained or written to the ledger.
    static final class Switches {
        private Target last;
        private long first, second, third;

        boolean visit(Target next, long now) {
            if (next.equals(last)) return false;
            last = next;
            boolean burst = first > 0 && now - first <= 3 * MINUTE;
            first = second;
            second = third;
            third = now;
            if (burst) reset();
            return burst;
        }

        void reset() {
            last = null;
            first = second = third = 0;
        }
    }

    static boolean allowed(Phase phase, boolean work, int minutes, boolean extension) {
        return allowed(phase, work, minutes, extension, false);
    }

    static boolean allowed(Phase phase, boolean work, int minutes, boolean extension, boolean urgent) {
        if (!Ticket.valid(work, minutes)) return false;
        // Eligibility for an extension depends on the original ticket (see mayExtend).
        if (extension) return minutes == 5 && (urgent || phase.urgentOnly() ? work : phase == Phase.DAY);
        if (phase.urgentOnly() || urgent) return work && minutes <= 10;
        return phase != Phase.WIND_DOWN || minutes <= 5;
    }

    static long duration(Ledger b, long now, ZoneId zone, Phase phase, int minutes, long shared) {
        return duration(b, now, zone, phase, minutes, shared, false);
    }

    static long duration(Ledger b, long now, ZoneId zone, Phase phase, int minutes, long shared,
                         boolean tonight) {
        long ms = shared > 0 ? shared : minutes * MINUTE;
        if (b.guard && (phase == Phase.DAY || phase == Phase.WIND_DOWN)) {
            long limit = untilBed(b, now, zone);
            if (tonight && phase == Phase.DAY) limit = Math.max(0, limit - 30 * MINUTE);
            ms = Math.min(ms, limit);
        }
        return ms;
    }

    static String clock(int m) {
        return String.format(Locale.ROOT, "%02d:%02d", m / 60, m % 60);
    }

    static String timer(long remaining) {
        long s = (Math.max(0, remaining) + 999) / 1000;
        return String.format(Locale.ROOT, "%d:%02d", s / 60, s % 60);
    }

    // Ignore extensions and background bookkeeping. Only count actual decisions.
    static int recent(Ledger book, long now) {
        int count = 0;
        for (int i = book.entries.size() - 1; i >= 0; i--) {
            Ledger.Entry e = book.entries.get(i);
            long elapsed = now - e.time;
            if (elapsed > 10 * MINUTE) break;
            if (elapsed >= 0 && e.kind != Ledger.Kind.RETURN && e.kind != Ledger.Kind.EXTEND) {
                if (++count == 2) break;
            }
        }
        return count;
    }

    static boolean mayExtend(boolean exists, boolean used, boolean work, boolean sharedUsed,
                             boolean sameSession, Phase phase, boolean urgent) {
        if (!exists || used) return false;
        if (work && urgent) return true;
        return phase == Phase.DAY && (work || (!sharedUsed && sameSession));
    }
}
