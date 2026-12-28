package vn.anti.gate;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;

final class Ledger {
    static final String[] NEEDS = {"Mệt", "Chán", "Căng thẳng", "Cô đơn"};
    final String[] actions = {
        "Úp máy xuống, nhắm mắt trong 10 nhịp thở.",
        "Đứng lên, nhìn ra cửa sổ.",
        "Thở ra thật dài 5 lần.",
        "Gọi cho một người bạn đã chọn sẵn."
    };
    final LinkedHashSet<Target> enabled = new LinkedHashSet<>(Arrays.asList(Target.values()));
    final LinkedHashSet<Target> evenings = new LinkedHashSet<>();
    final Stops stops = new Stops();

    Target selected(String pkg) {
        for (Target t : enabled) if (t.matches(pkg)) return t;
        return null;
    }

    int mode(Target app) {
        return !enabled.contains(app) ? Target.OFF : evenings.contains(app) ? Target.EVENING : Target.ALWAYS;
    }

    boolean guards(Target app, Rules.Phase phase) {
        if (app == Target.WEB) return Rules.autoWeb(web, phase);
        return enabled.contains(app) && (phase != Rules.Phase.DAY || !evenings.contains(app));
    }
    int bed = 23 * 60;
    int wake = 6 * 60;
    boolean guard = true;
    Rules.Web web = Rules.Web.MANUAL;
    int pauseSeconds = 10;
    int restMinutes = 5;
    final String[] nightActions = {
        "Đặt máy ở chỗ sạc rồi về giường.",
        "Đọc vài trang sách giấy dưới ánh đèn dịu.",
        "Ghi điều đang lo ra giấy để mai xem lại.",
        "Viết vài dòng muốn nhắn cho một người vào sáng mai."
    };
    // A voluntary morning check-in, keyed by the date on which the night began.
    final java.util.TreeMap<LocalDate, Boolean> checkIns = new java.util.TreeMap<>();
    final ArrayList<Entry> entries = new ArrayList<>();
    long since;
    // Looser rules waiting for their day to pass.
    final ArrayList<Contract.Change> pending = new ArrayList<>();
    // How much the door has faded, and the latest slip that may be looked at.
    int level;
    long levelAt, slipAt;
    boolean slipOpen;
    // Nights during which the service stayed connected from bedtime to wake.
    final java.util.TreeSet<LocalDate> watched = new java.util.TreeSet<>();

    Ledger(long start) { since = start; enabled.remove(Target.TELEGRAM); }

    String restScope() {
        int apps = enabled.size() - 1;
        if (web == Rules.Web.MANUAL) return apps == 0
                ? "Bạn chưa bật cửa nào. Trình duyệt vẫn mở tự do."
                : "Áp dụng cho " + apps + " ứng dụng. Trình duyệt vẫn mở tự do.";
        return apps == 0 ? "Chỉ áp dụng cho trình duyệt."
                : "Áp dụng cho " + apps + " ứng dụng và trình duyệt.";
    }

    // Stable ordinals in the on-device format. Only append new kinds.
    enum Kind { TURN, WORK, ONCE, RETURN, JOIN, EXTEND }
    enum Reply {
        PENDING(""), WORTH("Đáng"), NOT_WORTH("Không đáng"), UNSURE("Không nhớ"), SKIP("");
        final String label;
        Reply(String label) { this.label = label; }
    }

    static final class Entry {
        final Target app;
        final Kind kind;
        final long time;
        LocalDate night;
        boolean reopened;
        Reply reply = Reply.PENDING;
        long answered;
        String note = "";

        Entry(Target app, Kind kind, long time) {
            this.app = app;
            this.kind = kind;
            this.time = time;
        }
    }

    Entry add(Target app, Kind kind, long now) {
        Entry event = new Entry(app, kind, now);
        event.night = night(local(now, ZoneId.systemDefault()));
        entries.add(event);
        return event;
    }

    // Mark each turn at most once, even if the user passes the gate repeatedly.
    boolean opened(Target app, long now) {
        for (int i = entries.size() - 1; i >= 0; i--) {
            Entry e = entries.get(i);
            if (!e.app.equals(app)) continue;
            long age = now - e.time;
            if (e.kind != Kind.TURN || e.reopened || age < 0 || age > 600_000) return false;
            e.reopened = true;
            return true;
        }
        return false;
    }

    static LocalDateTime local(long millis, ZoneId zone) {
        return Instant.ofEpochMilli(millis).atZone(zone).toLocalDateTime();
    }

    Entry nextQuestion(long now, ZoneId zone) {
        LocalDate today = local(now, zone).toLocalDate();
        for (Entry e : entries) {
            if (e.kind == Kind.ONCE && e.reply == Reply.PENDING
                    && local(e.time, zone).toLocalDate().isBefore(today)) return e;
        }
        return null;
    }

    // Fewer questions once things are steady, and only about the latest visit.
    Entry question(long now, ZoneId zone) {
        if (level == 0) return nextQuestion(now, zone);
        LocalDate today = local(now, zone).toLocalDate();
        Entry latest = null;
        for (Entry e : entries) {
            if (now - e.answered < Fade.questionGap(level)) return null;
            if (e.kind == Kind.ONCE && e.reply == Reply.PENDING
                    && local(e.time, zone).toLocalDate().isBefore(today)) latest = e;
        }
        return latest;
    }

    Entry lastReply() { return lastReply(null); }

    Entry lastReply(Target app) {
        Entry last = null;
        for (Entry e : entries) {
            if (app != null && !app.equals(e.app)) continue;
            if (!e.reply.label.isEmpty() && (last == null || e.answered >= last.answered)) last = e;
        }
        return last;
    }

    // A night is keyed by the local date on which it starts. Its end is exclusive.
    LocalDate night(LocalDateTime t) {
        int m = t.getHour() * 60 + t.getMinute();
        if (bed < wake) return m >= bed && m < wake ? t.toLocalDate() : null;
        if (m >= bed) return t.toLocalDate();
        return m < wake ? t.toLocalDate().minusDays(1) : null;
    }

    static class Stats {
        int turns, reopens, work, total, clear, used;
        long unknown;
        int percent() { return total == 0 ? 0 : (int)Math.round(work * 100.0 / total); }
    }

    Stats stats(long now, ZoneId zone) { return stats(now, zone, 0); }

    // Today and the previous days, with as many finished nights. Zero covers the whole diary.
    Stats stats(long now, ZoneId zone, int days) {
        Stats stats = new Stats();
        LocalDateTime from = days == 0 ? null
                : local(now, zone).toLocalDate().minusDays(days - 1).atStartOfDay();
        LocalDate lastNight = lastNight(now, zone);
        LocalDateTime first = local(since, zone);
        LocalDate start = night(first);
        if (start == null) {
            start = first.toLocalDate();
            if (bed < wake && first.getHour() * 60 + first.getMinute() >= wake) start = start.plusDays(1);
        }
        if (days > 0 && start.isBefore(lastNight.minusDays(days - 1))) start = lastNight.minusDays(days - 1);
        Map<LocalDate, Boolean> visits = new HashMap<>();
        for (LocalDate night : watched) {
            if (!night.isBefore(start) && !night.isAfter(lastNight)) visits.put(night, false);
        }
        for (Entry e : entries) {
            if (from != null && (e.time > now || local(e.time, zone).isBefore(from))) {
                // Outside the window for decisions, yet it may belong to its first night.
            } else if (e.kind == Kind.TURN) {
                stats.turns++;
                if (e.reopened) stats.reopens++;
            } else if (e.kind != Kind.RETURN && e.kind != Kind.EXTEND) {
                stats.total++;
                if (e.kind == Kind.WORK) stats.work++;
            }
            LocalDate day = e.night;
            if (day == null || day.isAfter(lastNight) || day.isBefore(start)) continue;
            if (e.kind != Kind.TURN && e.time <= now) visits.put(day, true);
        }
        for (boolean used : visits.values()) {
            if (used) stats.used++; else stats.clear++;
        }
        stats.unknown = Math.max(0L, lastNight.toEpochDay() - start.toEpochDay() + 1 - visits.size());
        return stats;
    }

    LocalDate lastNight(long now, ZoneId zone) {
        LocalDateTime current = local(now, zone);
        int minute = current.getHour() * 60 + current.getMinute();
        return current.toLocalDate().minusDays((minute < wake ? 1 : 0) + (bed > wake ? 1 : 0));
    }

    static final class Week {
        int decisions, switches, late, extensions, onTime, reported, turns, reopens;
        final int[] hours = new int[24];
        int peak() {
            int best = 0;
            for (int hour = 1; hour < 24; hour++) if (hours[hour] > hours[best]) best = hour;
            return best;
        }
    }

    Week week(long now, ZoneId zone) {
        Week w = new Week();
        LocalDateTime start = local(now, zone).toLocalDate().minusDays(6).atStartOfDay();
        Entry prev = null;
        for (Entry e : entries) {
            if (e.time > now || e.kind == Kind.RETURN) continue;
            LocalDateTime t = local(e.time, zone);
            if (t.isBefore(start)) continue;
            if (e.kind == Kind.EXTEND) {
                w.extensions++;
                continue;
            }
            if (e.kind == Kind.TURN) {
                w.turns++;
                if (e.reopened) w.reopens++;
            }
            w.decisions++;
            w.hours[t.getHour()]++;
            if (prev != null && !prev.app.equals(e.app) && e.time >= prev.time
                    && e.time - prev.time <= 10 * Rules.MINUTE) w.switches++;
            if (e.kind != Kind.TURN && e.night != null) w.late++;
            prev = e;
        }
        LocalDate end = lastNight(now, zone);
        for (boolean onTime : checkIns.subMap(end.minusDays(6), true, end, true).values()) {
            w.reported++;
            if (onTime) w.onTime++;
        }
        return w;
    }
}
