package vn.anti.gate;

import java.io.*;
import java.time.*;
import java.util.Arrays;
import static vn.anti.gate.Ledger.*;
import static vn.anti.gate.Rules.*;
import static vn.anti.gate.Rules.Phase.*;
import static vn.anti.gate.Target.*;
import static vn.anti.gate.UsageTracker.*;
import vn.anti.gate.UsageTracker.Prompt;

public final class TicketTest {
    private static int count;
    private static final ZoneId zone = ZoneId.of("Asia/Ho_Chi_Minh");
    private static long t(String local) {
        return LocalDateTime.parse(local).atZone(zone).toInstant().toEpochMilli();
    }

    private static void check(String label, boolean value) {
        if (!value) throw new AssertionError(label);
        System.out.println("PASS  " + label);
        count++;
    }

    private static void rejects(String label, byte[] bytes) {
        try {
            Backup.read(new ByteArrayInputStream(bytes));
            throw new AssertionError(label);
        } catch (IOException expected) { check(label, true); }
    }

    public static void main(String[] args) throws IOException {
        java.util.TimeZone.setDefault(java.util.TimeZone.getTimeZone(zone));
        String[] packages = {"com.ss.android.ugc.trill","com.facebook.katana",
                "com.instagram.android","com.twitter.android","com.instagram.barcelona","org.telegram.messenger"};
        for (int i=0; i<packages.length; i++) check(packages[i], find(packages[i]) == Target.values()[i]);
        check("TikTok global", find("com.zhiliaoapp.musically") == TIKTOK);
        check("Do not match lookalike or unknown apps", find("com.twitter.android.fake") == null
                && find("com.android.chrome") == null && find(null) == null);
        check("Reject empty purposes", !Ticket.hasText("  \t\u200b\u00a0") && Ticket.hasText("  Gọi bạn  "));
        check("Valid minutes", Ticket.valid(true,1) && !Ticket.valid(false,1)
                && Ticket.valid(false,15) && !Ticket.valid(true,20) && !Ticket.valid(false,0));
        long start = t("2026-12-31T23:58"), end = t("2027-01-01T00:03");
        int boot = 14;
        check("New ticket", Ticket.left(0, boot, boot, start) == 0);
        check("Five minutes across midnight", Ticket.left(end,boot,boot,start) == 300_000);
        check("One ms remaining", Ticket.left(end,boot,boot,end - 1) == 1);
        check("Exact expiry", Ticket.left(end,boot,boot,end) == 0);
        check("After expiry", Ticket.left(end,boot,boot,end + 1) == 0);
        check("Reboot clears ticket", Ticket.left(end,boot,boot + 1,start) == 0);
        check("Invalid deadline", Ticket.left(start + 900001,boot,boot,start) == 0);
        check("Expiry only in foreground", Ticket.due(true,true,0) && !Ticket.due(false,true,0));
        check("Not while locked", !Ticket.due(true,false,0));
        check("Ignore old timeout on renewal", !Ticket.due(true,true,Ticket.left(end + 300000,boot,boot,end)));

        Ledger book = new Ledger(start);
        check("Telegram off by default", !book.enabled.contains(TELEGRAM) && book.enabled.size()==6);
        Entry once = book.add(TIKTOK,Kind.ONCE,start);
        Entry second = book.add(WEB,Kind.ONCE,start+1);
        book.add(X,Kind.WORK,start+2);
        check("No same-day question", book.nextQuestion(t("2026-12-31T23:59:59.999"),zone)==null);
        check("Eligible at midnight", book.nextQuestion(t("2027-01-01T00:00"),zone)==once);
        once.reply=Reply.SKIP; once.answered=end;
        check("Skip is not an answer", book.nextQuestion(end,zone)==second && book.lastReply()==null);
        second.reply=Reply.UNSURE; second.note="Không nhớ rõ"; second.answered=end+1;
        check("No repeat or work prompt", book.nextQuestion(end+2,zone)==null && book.lastReply()==second);
        Entry another = book.add(X,Kind.ONCE,end+3);
        another.reply=Reply.NOT_WORTH; another.answered=t("2027-01-03T12:30");
        check("Latest reply by answer date",book.lastReply()==another);
        for (long diff : new long[]{-1,599999,600000,600001}) {
            Ledger b = new Ledger(start);
            b.add(X,Kind.TURN,start);
            check("Other app "+diff, !b.opened(TIKTOK,start+diff));
            boolean opened = b.opened(X,start+diff);
            check("Reopening "+diff+" ms", opened==(diff>=0 && diff<=600000));
            check("No duplicate "+diff,!b.opened(X,start+diff));
        }
        Ledger nights = new Ledger(t("2026-12-29T18:00"));
        nights.add(X,Kind.WORK,t("2026-12-29T22:59"));
        nights.add(X,Kind.TURN,t("2026-12-29T23:00"));
        nights.add(X,Kind.ONCE,t("2026-12-30T06:00"));
        nights.add(X,Kind.TURN,t("2026-12-30T23:15"));
        nights.opened(X,t("2026-12-30T23:25"));
        nights.add(X,Kind.RETURN,t("2026-12-31T05:59"));
        Stats partial = nights.stats(t("2026-12-30T05:59"),zone);
        check("Unfinished night excluded", partial.clear==0 && partial.unknown==0);
        check("One turn cannot prove a full night", nights.stats(t("2027-01-01T06:00"),zone).clear == 0);
        nights.watched.add(LocalDate.of(2026,12,29));
        Stats s=nights.stats(t("2027-01-01T06:00"),zone);
        check("Bed inclusive, wake exclusive", s.clear==1);
        check("Night spans date boundary", s.used==1);
        check("Missing night unknown", s.unknown==1);
        check("Returns do not inflate ratio", s.total==2 && s.percent()==50);
        check("Two turns, one retry", s.turns==2 && s.reopens==1);
        nights.bed=60;
        check("Sleep after midnight",nights.night(local(t("2027-01-01T00:45"),zone))==null
                && nights.night(local(t("2027-01-01T01:00"),zone))!=null);

        book.enabled.remove(X);
        book.actions[0]="Đứng lên rồi ngồi xuống.";
        byte[] exported = Backup.encode(book);
        Ledger restored = Backup.read(new ByteArrayInputStream(exported));
        check("Restore actions, notes and apps", restored.actions[0].equals(book.actions[0])
                && restored.entries.get(1).note.equals(second.note) && !restored.enabled.contains(X));
        check("Round trip",Arrays.equals(exported,Backup.encode(restored)));
        rejects("Empty",new byte[0]);
        rejects("Truncated",Arrays.copyOf(exported,exported.length-3));
        byte[] corrupt=exported.clone(); corrupt[23]^=1;
        rejects("Corrupt",corrupt);
        restored.wake=restored.bed;
        rejects("Invalid schedule even with valid checksum",Backup.encode(restored));
        restored.wake=360; restored.enabled.remove(WEB);
        rejects("Invalid manual gate",Backup.encode(restored));
        check("Original unaffected",Arrays.equals(exported,Backup.encode(book)));
        v2();
        v5();
        v3();
        contract();
        fade();
        System.out.println(count+" checks passed");
    }
    private static void v2() throws IOException {
        // A real v1 export from a synthetic four-entry ledger, with no user notes.
        Ledger old = Backup.decode(java.util.Base64.getDecoder().decode(
                "QU5USQAAAAEAAAGiqTF4VAAABWQAAAFoADXDmnAgbcOheSB4deG7kW5nLCBuaOG6r20gbeG6r3QgdHJvbmcgMTAgbmjhu4twIHRo4bufLgAixJDhu6luZyBsw6puLCBuaMOsbiByYSBj4butYSBz4buVLgAdVGjhu58gcmEgdGjhuq10IGTDoGkgNSBs4bqnbi4AMUfhu41pIGNobyBt4buZdCBuZ8aw4budaSBi4bqhbiDEkcOjIGNo4buNbiBz4bq1bi4BAQEBAQABAAAABAYCAAABoqkxeFUAAAAAAAAAAAAAAAAAAgAAAaKpMXhWAAAAAAAAAAAAAAAAAwIAAAGiqTF4VwAAAAAAAAAAAAAAAAICAAABoqkxeFgAAAAAAAAAAAAAAAC4lGiI"));
        check("Upgrade v1 diary", old.entries.size() == 4 && old.entries.get(0).app == WEB
                && old.entries.get(2).app == X && old.entries.get(1).kind == Kind.ONCE);
        check("Upgrade keeps manual browser", old.web == Web.MANUAL && old.guard
                && old.pauseSeconds == 10 && !old.enabled.contains(TELEGRAM));
        Ledger b = new Ledger(t("2026-12-24T19:45"));
        long bed = t("2026-12-31T23:00"), wake = t("2027-01-01T06:00");
        check("Before wind down", phase(b,bed-30*MINUTE-1,zone,0) == DAY);
        check("30 minutes exactly", phase(b,bed-30*MINUTE,zone,0) == WIND_DOWN);
        check("Before bedtime", phase(b,bed-1,zone,0) == WIND_DOWN);
        check("Bed starts now", phase(b,bed,zone,0) == NIGHT);
        check("Wake boundary", phase(b,wake-1,zone,0) == NIGHT && phase(b,wake,zone,0) == DAY);
        check("Rest overrides schedule", phase(b,bed,zone,1) == REST && phase(b,wake,zone,1) == REST);
        b.bed=10;
        check("After-midnight bedtime winds down previous day",
                phase(b,t("2026-12-31T23:40"),zone,0)==WIND_DOWN);
        b.bed=1380;
        b.guard=false;
        check("Guard is optional", phase(b,bed,zone,0)==DAY && scheduled(b,bed,zone)==NIGHT);
        b.guard=true;
        check("Cut a ticket at bedtime", duration(b,bed-500,zone,WIND_DOWN,5,0)==500);
        check("Join existing time", duration(b,bed-60*MINUTE,zone,DAY,15,73123)==73123);
        check("New work time", duration(b,wake,zone,DAY,1,0)==MINUTE);
        for (Phase p : new Phase[]{REST, NIGHT, TONIGHT}) {
            check("Urgent durations " + p, allowed(p,true,1,false) && allowed(p,true,5,false)
                    && allowed(p,true,10,false) && !allowed(p,true,15,false) && !allowed(p,true,2,false));
            check("No entertainment even on extension " + p, !allowed(p,false,5,false)
                    && !allowed(p,false,5,true) && !mayExtend(true,false,false,false,true,p,true));
            check("Only five more minutes " + p, allowed(p,true,5,true)
                    && !allowed(p,true,1,true) && !allowed(p,true,10,true));
            check("One urgent extension only " + p, mayExtend(true,false,true,true,false,p,true)
                    && !mayExtend(true,true,true,false,false,p,true)
                    && !mayExtend(false,false,true,false,false,p,true)
                    && !mayExtend(true,false,true,false,false,p,false));
            check("Remind but retain choices " + p, repeatedWork(p,1)
                    && urgentWork(p,1) && urgentWork(p,4) && !repeatedWork(p,0));
            check("Urgent expiry before quiet prompt " + p,
                    choose(true,p,false,true,true,true,true)==Prompt.EXPIRED
                    && choose(true,p,true,true,false,true,true)==Prompt.NONE);
        }
        check("Urgency doesn't open an entertainment extension",
                !allowed(DAY,false,5,true,true) && !allowed(WIND_DOWN,false,5,true,true));
        check("Urgent extension survives end of rest", mayExtend(true,false,true,false,false,WIND_DOWN,true)
                && mayExtend(true,false,true,false,false,DAY,true));
        check("Wind-down limit", allowed(WIND_DOWN,false,5,false) && !allowed(WIND_DOWN,false,10,false));
        check("Ordinary extensions by day only", allowed(DAY,false,5,true) && !allowed(WIND_DOWN,false,5,true)
                && !allowed(WIND_DOWN,true,5,true) && allowed(WIND_DOWN,true,5,true,true)
                && !mayExtend(true,false,true,false,false,WIND_DOWN,false));
        check("Extension on first session", mayExtend(true,false,false,false,true,DAY,false));
        check("No second extension", !mayExtend(true,true,true,false,true,DAY,false));
        check("Cannot extend on another app", !mayExtend(true,false,false,true,true,DAY,false));
        check("Old session cannot be extended", !mayExtend(true,false,false,false,false,DAY,false));
        check("Missing ticket cannot be extended", !mayExtend(false,false,true,false,false,DAY,false));
        check("Work independent", mayExtend(true,false,true,true,false,DAY,false));
        check("Manual stays manual", !autoWeb(Web.MANUAL,REST) && !autoWeb(Web.MANUAL,NIGHT));
        check("Opt-in browser scope", !autoWeb(Web.EVENING,DAY) && autoWeb(Web.EVENING,WIND_DOWN)
                && autoWeb(Web.EVENING,NIGHT) && autoWeb(Web.EVENING,REST) && autoWeb(Web.ALWAYS,DAY));
        check("Countdown boundaries", timer(1).equals("0:01") && timer(5*MINUTE).equals("5:00")
                && timer(-1).equals("0:00"));
        b.add(X, Kind.TURN, bed - 10*MINUTE);
        b.add(FACEBOOK, Kind.RETURN, bed - MINUTE);
        b.add(WEB, Kind.EXTEND, bed - 100);
        check("Housekeeping is not a decision", recent(b,bed) == 1);
        b.add(TIKTOK,Kind.ONCE,bed);
        check("Third door waits across apps",recent(b,bed)==2 && recent(b,bed+1)==1);
        b.add(WEB, Kind.JOIN, bed+MINUTE);
        b.add(X, Kind.TURN, bed-8*86400000L);
        b.checkIns.put(LocalDate.of(2026,12,31),false);
        b.checkIns.put(LocalDate.of(2026,12,30),true);
        b.checkIns.put(LocalDate.of(2026,12,24),true);
        Week week=b.week(wake,zone);
        check("Seven-day window",week.decisions==3 && week.late==2 && week.peak()==23);
        check("Switches and extensions",week.switches==2 && week.extensions==1);
        check("Self-report separate from observed nights", week.reported==2 && week.onTime==1);
        check("Unknown nights excluded", b.week(wake-1,zone).reported==2
                && b.week(wake-1,zone).onTime==2);
        check("Joining is not an extension", b.stats(wake,zone).total==2);
        b.web=Web.EVENING;
        b.guard=false;
        b.pauseSeconds=5;
        Ledger copy=Backup.decode(Backup.encode(b));
        check("v2 settings and check-ins",copy.web==Web.EVENING && !copy.guard && copy.pauseSeconds==5
                && copy.checkIns.equals(b.checkIns) && copy.entries.get(4).kind==Kind.JOIN);
        copy.pauseSeconds=99;
        rejects("Reject invalid time delay", Backup.encode(copy));
    }

    private static void v3() throws IOException {
        check("Only symbols", !Ticket.hasPurpose(".") && !Ticket.hasPurpose(" ... ")
                && !Ticket.hasPurpose("❄️") && !Ticket.hasPurpose(null));
        check("Vietnamese purposes", Ticket.hasPurpose("Gọi mẹ") && Ticket.hasPurpose("đi")
                && !Ticket.hasPurpose("á!"));
        checkMonitor();
        long now = t("2026-12-28T00:04");
        Ledger b = new Ledger(now - 10 * MINUTE);
        b.add(X, Kind.WORK, now - 10 * MINUTE);
        b.add(WEB, Kind.WORK, now - 9 * MINUTE);
        b.add(WEB, Kind.EXTEND, now - MINUTE);
        b.add(FACEBOOK, Kind.TURN, now - 1);
        check("Rolling ten minutes excludes exact cutoff", workCount(b, now) == 1);
        check("Urgent entry for night or repeated work before bed", urgentWork(NIGHT,1) && urgentWork(WIND_DOWN,1)
                && urgentWork(NIGHT,0) && !urgentWork(DAY,1) && !urgentWork(WIND_DOWN,0));
        for (Phase p : new Phase[]{DAY, WIND_DOWN}) {
            check("Choice retained for repeated work " + p, allowed(p,true,10,false,true)
                    && allowed(p,true,5,false,true) && allowed(p,true,1,false,true)
                    && !allowed(p,true,15,false,true) && !allowed(p,false,5,false,true));
        }
        check("Normal work times preserved", allowed(DAY,true,15,false,false)
                && !allowed(WIND_DOWN,true,10,false,false));
        b.add(TIKTOK, Kind.WORK, now);
        check("Third ticket uses urgent choices across apps", urgentWork(DAY,workCount(b, now)));
        Switches swaps = new Switches();
        check("Same app windows are not switches", !swaps.visit(X,now)
                && !swaps.visit(X,now+1) && !swaps.visit(X,now+2));
        check("Three transitions within three minutes", !swaps.visit(WEB,now+10)
                && !swaps.visit(X,now+11) && swaps.visit(WEB,now+3*MINUTE));
        check("Burst does not prompt twice", !swaps.visit(X,now+3*MINUTE+1));
        swaps.reset();
        check("Spaced out transitions", !swaps.visit(X,now) && !swaps.visit(WEB,now+MINUTE)
                && !swaps.visit(X,now+2*MINUTE) && !swaps.visit(WEB,now+3*MINUTE+1));
        check("Sliding burst window", swaps.visit(TIKTOK,now+3*MINUTE+2));
        check("Manual browser notice", b.restScope().contains("mở tự do"));
        check("Only during a break", autoWeb(Web.REST_ONLY,REST) && !autoWeb(Web.REST_ONLY,DAY)
                && !autoWeb(Web.REST_ONLY,WIND_DOWN) && !autoWeb(Web.REST_ONLY,NIGHT));
        check("Rest durations", validRest(5) && validRest(10) && validRest(15)
                && !validRest(1) && !validRest(20));
        b.web = Web.REST_ONLY;
        b.restMinutes = 15;
        b.nightActions[0] = "Cất điện thoại";
        b.checkIns.put(LocalDate.of(2026,12,26),true);
        Ledger copy = Backup.decode(Backup.encode(b));
        check("Restore night actions independently", copy.nightActions[0].equals("Cất điện thoại")
                && copy.actions[0].equals(b.actions[0]) && copy.web == Web.REST_ONLY
                && copy.restMinutes == 15 && copy.checkIns.equals(b.checkIns));
        copy.restMinutes = 16;
        rejects("Reject excessive rest", Backup.encode(copy));
        copy.restMinutes = 5;
        copy.nightActions[1] = " ";
        rejects("Reject invalid evening action", Backup.encode(copy));

        long bed = t("2026-12-28T23:00"), wake = t("2026-12-29T06:00");
        check("Tonight expires at next wake", nextWake(b,bed-12*60*MINUTE,zone) == wake
                && nextWake(b,bed+90*MINUTE,zone) == wake && nextWake(b,wake,zone) != wake);
        check("One-night boundaries", phase(b,bed-30*MINUTE-1,zone,0,true) == DAY
                && phase(b,bed-30*MINUTE,zone,0,true) == TONIGHT
                && phase(b,wake-1,zone,0,true) == TONIGHT && phase(b,wake,zone,0,true) == DAY);
        check("Rest has priority over tonight", phase(b,bed,zone,1,true) == REST);
        check("Active ticket stops at wind down", duration(b,bed-31*MINUTE,zone,DAY,15,0,true)==MINUTE
                && duration(b,bed-31*MINUTE,zone,DAY,5,2*MINUTE,true)==MINUTE);

        // Independent v2 fixture with one check-in, no entries and non-default settings.
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (DataOutputStream out = new DataOutputStream(bytes)) {
            out.writeInt(0x414E5449);
            out.writeInt(2);
            out.writeLong(now);
            out.writeInt(1320);
            out.writeInt(360);
            for (String value : b.actions) out.writeUTF(value);
            for (Target target : Target.values()) out.writeBoolean(target != X);
            out.writeInt(0);
            out.writeBoolean(true);
            out.writeByte(2);
            out.writeByte(5);
            out.writeInt(1);
            out.writeLong(LocalDate.of(2026,12,26).toEpochDay());
            out.writeBoolean(true);
            java.util.zip.CRC32 crc = new java.util.zip.CRC32();
            crc.update(bytes.toByteArray());
            out.writeInt((int)crc.getValue());
        }
        Ledger upgraded = Backup.decode(bytes.toByteArray());
        check("Upgrade 2.0 schedule and settings", upgraded.bed == 1320 && upgraded.web == Web.ALWAYS
                && upgraded.pauseSeconds == 5 && upgraded.checkIns.equals(b.checkIns)
                && upgraded.restMinutes == 5 && !upgraded.enabled.contains(X));
    }

    private static void contract() throws IOException {
        long now = t("2026-12-27T21:30"), day = 86_400_000L;
        Ledger b = new Ledger(now);
        check("Tighten now", Contract.request(b, Contract.Rule.APP, TELEGRAM, 1, now) == 0
                && b.enabled.contains(TELEGRAM) && b.pending.isEmpty());
        long at = Contract.request(b, Contract.Rule.APP, TIKTOK, 0, now);
        check("Loosen in 24 hours", at == now + day && b.enabled.contains(TIKTOK));
        check("Asking again keeps the deadline",
                Contract.request(b, Contract.Rule.APP, TIKTOK, 0, now + 5000) == at && b.pending.size() == 1);
        check("One ms early", !Contract.settle(b, at - 1) && b.enabled.contains(TIKTOK));
        check("Exactly 24 hours", Contract.settle(b, at) && !b.enabled.contains(TIKTOK) && b.pending.isEmpty());
        check("Tighten back at once", Contract.request(b, Contract.Rule.APP, TIKTOK, 1, at) == 0
                && b.enabled.contains(TIKTOK));
        Contract.request(b, Contract.Rule.APP, X, 0, now);
        check("Choosing the current rule cancels", Contract.request(b, Contract.Rule.APP, X, 1, now) == 0
                && b.pending.isEmpty() && !Contract.settle(b, now + 2 * day) && b.enabled.contains(X));

        check("Browser reach, not enum order",
                Contract.request(b, Contract.Rule.WEB, null, Web.REST_ONLY.ordinal(), now) == 0
                && Contract.request(b, Contract.Rule.WEB, null, Web.EVENING.ordinal(), now) == 0
                && Contract.request(b, Contract.Rule.WEB, null, Web.ALWAYS.ordinal(), now) == 0
                && Contract.request(b, Contract.Rule.WEB, null, Web.REST_ONLY.ordinal(), now) > 0
                && b.web == Web.ALWAYS);
        check("Another looser choice restarts the day", Contract.request(b, Contract.Rule.WEB, null,
                Web.EVENING.ordinal(), now + 1000) == now + 1000 + day && b.pending.size() == 1);
        b.pending.clear();
        check("Shorter wait waits", Contract.request(b, Contract.Rule.PAUSE, null, 0, now) > 0
                && b.pauseSeconds == 10);
        b.pending.clear();

        check("Longer night now", Contract.request(b, Contract.Rule.BED, null, 1350, now) == 0
                && Contract.request(b, Contract.Rule.WAKE, null, 390, now) == 0 && b.bed == 1350 && b.wake == 390);
        check("Shorter night waits", Contract.request(b, Contract.Rule.BED, null, 1410, now) > 0
                && Contract.request(b, Contract.Rule.WAKE, null, 330, now) > 0 && b.bed == 1350 && b.wake == 390);
        b.pending.clear();
        check("Bedtime after midnight waits", Contract.request(b, Contract.Rule.BED, null, 30, now) > 0);
        b.pending.clear();
        check("Much earlier bedtime still covers the old night",
                Contract.request(b, Contract.Rule.BED, null, 600, now) == 0 && b.bed == 600);
        b = new Ledger(now);
        check("Turning the guard off waits", Contract.request(b, Contract.Rule.GUARD, null, 0, now) > 0 && b.guard);
        Contract.settle(b, now + day);
        check("Unused schedule is free", !b.guard && Contract.request(b, Contract.Rule.BED, null, 1430, now) == 0);
        b.web = Web.EVENING;
        check("Browser still uses the schedule", Contract.request(b, Contract.Rule.BED, null, 1435, now) > 0);

        b = new Ledger(now);
        Contract.request(b, Contract.Rule.GUARD, null, 0, now);
        check("Clock moved back is capped", Contract.settle(b, now - 40 * day)
                && b.pending.get(0).at == now - 39 * day && b.guard);

        // Round trip, then an import that tries to loosen everything.
        b = new Ledger(now);
        Contract.request(b, Contract.Rule.APP, X, 0, now);
        Contract.request(b, Contract.Rule.PAUSE, null, 5, now);
        b.level = 1; b.levelAt = now; b.slipAt = now; b.slipOpen = true;
        b.watched.add(LocalDate.of(2026,12,26));
        Ledger copy = Backup.decode(Backup.encode(b));
        check("v4 round trip", Arrays.equals(Backup.encode(b), Backup.encode(copy)) && copy.pending.size() == 2
                && copy.pending.get(0).app == X && copy.level == 1 && copy.slipOpen && copy.watched.equals(b.watched));
        copy.level = 3;
        rejects("Reject unknown level", Backup.encode(copy));
        copy.level = 0;
        copy.pending.add(new Contract.Change(Contract.Rule.APP, WEB, 0, now));
        rejects("Reject turning off the manual gate", Backup.encode(copy));
        copy.pending.remove(2);
        copy.pending.add(new Contract.Change(Contract.Rule.APP, X, 1, now));
        rejects("Reject duplicate changes", Backup.encode(copy));

        Ledger strict = new Ledger(now), loose = new Ledger(now - day);
        strict.web = Web.EVENING;
        loose.enabled.clear(); loose.enabled.add(WEB); loose.enabled.add(TELEGRAM);
        loose.guard = false; loose.pauseSeconds = 0; loose.bed = 0;
        loose.actions[0] = "Uống nước"; loose.add(X, Kind.TURN, now - day);
        Contract.adopt(strict, loose, now);
        check("Import restores the diary now", loose.entries.size() == 1 && loose.actions[0].equals("Uống nước"));
        check("Import cannot loosen now", loose.guard && loose.pauseSeconds == 10 && loose.bed == 1380
                && loose.web == Web.EVENING && loose.enabled.contains(TIKTOK));
        check("Import tightens now", loose.enabled.contains(TELEGRAM));
        Contract.settle(loose, now + day);
        check("Import loosens after a day", !loose.guard && loose.pauseSeconds == 0 && loose.bed == 0
                && loose.web == Web.MANUAL && loose.enabled.size() == 2 && loose.pending.isEmpty());

        Ledger s = new Ledger(now);
        for (Contract.Trigger trigger : Contract.Trigger.values()) {
            Ledger each = new Ledger(now);
            int steps = 0;
            for (Contract.Change c; (c = Contract.suggest(each, trigger)) != null; steps++) {
                if (steps > 20 || Contract.loosens(each, c) || !Contract.valid(c)
                        || Contract.request(each, c.rule, c.app, c.value, now) != 0) throw new AssertionError(trigger);
            }
            check("Suggestions for " + trigger + " only tighten and end", steps > 0 && each.pending.isEmpty());
        }
        check("Awake in bed suggests an earlier night",
                Contract.suggest(s, Contract.Trigger.AWAKE).rule == Contract.Rule.BED);
    }

    private static void fade() {
        long day = 86_400_000L, start = t("2026-12-01T08:00"), now = start + 7 * day;
        Ledger b = new Ledger(start);
        for (int i = 0; i < 6; i++) b.add(X, Kind.TURN, now - day - i * 3_600_000L);
        check("Too few doors to tell", !Fade.update(b, now) && b.level == 0);
        b.add(X, Kind.WORK, now - 2 * day);
        check("Not before a week", !Fade.update(b, now - 1) && b.level == 0);
        check("Steady week asks less", Fade.update(b, now) && b.level == 1);
        check("One step a week", !Fade.update(b, now + 1) && b.level == 1);
        b.entries.get(0).reopened = b.entries.get(1).reopened = true;
        check("Quick returns are not steady", !Fade.steady(b, now));
        Ledger rules = new Ledger(start);
        check("Fading never touches rules", b.enabled.equals(rules.enabled) && b.web == rules.web
                && b.guard && b.pauseSeconds == 10 && b.pending.isEmpty());

        b = new Ledger(start);
        b.level = 2; b.levelAt = start;
        b.add(X, Kind.ONCE, now - 3000); b.add(X, Kind.ONCE, now - 2000);
        check("Two visits are fine", !Fade.update(b, now));
        b.add(X, Kind.ONCE, now - 1000);
        check("A slip is one step, not zero", Fade.update(b, now) && b.level == 1 && Fade.asksAboutSlip(b, now));
        check("Same slip counts once", !Fade.update(b, now + day / 2) && b.level == 1);
        check("Slip question expires", !Fade.asksAboutSlip(b, now + 3 * day));
        for (int i = 0; i < 3; i++) b.add(X, Kind.ONCE, now + 3 * day - i);
        check("Next slip after three days", Fade.update(b, now + 3 * day) && b.level == 0);

        b = new Ledger(start);
        Entry old = b.add(X, Kind.ONCE, start), recent = b.add(X, Kind.ONCE, now - day);
        check("Full questions start with the oldest", b.question(now, zone) == old);
        b.level = 1;
        check("Later only the latest visit", b.question(now, zone) == recent);
        old.reply = Reply.WORTH; old.answered = now - 3 * day + 1;
        check("At most one question in three days", b.question(now, zone) == null
                && b.question(now + 1, zone) == recent);
        b.level = 2;
        check("Then one in seven", b.question(now + 1, zone) == null);

        Ledger n = new Ledger(t("2026-12-20T08:00"));
        long morning = t("2026-12-28T07:00");
        n.watched.add(LocalDate.of(2026,12,27));
        n.watched.add(LocalDate.of(2026,12,26));
        n.watched.add(LocalDate.of(2026,12,20));
        n.add(X, Kind.RETURN, t("2026-12-27T01:00"));
        n.add(X, Kind.TURN, t("2026-12-25T23:30"));
        n.add(X, Kind.WORK, t("2026-12-20T12:00"));
        n.add(X, Kind.WORK, t("2026-12-22T00:00"));
        Stats w = n.stats(morning, zone, 7);
        check("Quiet watched night counts, a visit overrides it", w.clear == 1 && w.used == 2 && w.unknown == 4);
        check("Weekly counts ignore older days", w.total == 1 && w.turns == 1);
        check("Whole diary still counts all", n.stats(morning, zone).total == 2
                && n.stats(morning, zone).clear == 2);
    }

    private static void v5() throws IOException {
        long now = t("2026-12-27T22:40");
        Ledger old = Backup.decode(java.util.Base64.getDecoder().decode(
                "QU5USQAAAAQAAAGiuKjNAAAABWQAAAFoADXDmnAgbcOheSB4deG7kW5nLCBuaOG6r20gbeG6r3QgdHJvbmcgMTAgbmjhu4twIHRo4bufLgAixJDhu6luZyBsw6puLCBuaMOsbiByYSBj4butYSBz4buVLgAdVGjhu58gcmEgdGjhuq10IGTDoGkgNSBs4bqnbi4AMUfhu41pIGNobyBt4buZdCBuZ8aw4budaSBi4bqhbiDEkcOjIGNo4buNbiBz4bq1bi4BAQEBAQABAAAAAgABAAABoriozQAAAAAAAAAAAAAAAAADAgAAAaK4qM1kAAAAAAAAAAAAAAAAAQEKAAAAAAUAMcSQ4bq3dCBtw6F5IOG7nyBjaOG7lyBz4bqhYyBy4buTaSB24buBIGdpxrDhu51uZy4AOMSQ4buNYyB2w6BpIHRyYW5nIHPDoWNoIGdp4bqleSBkxrDhu5tpIMOhbmggxJHDqG4gZOG7i3UuADNHaGkgxJFp4buBdSDEkWFuZyBsbyByYSBnaeG6pXkgxJHhu4MgbWFpIHhlbSBs4bqhaS4AQlZp4bq/dCB2w6BpIGTDsm5nIG114buRbiBuaOG6r24gY2hvIG3hu5l0IG5nxrDhu51pIHbDoG8gc8OhbmcgbWFpLgAAAAAAAAAAAAAAAAAAAAAAAAAAAAABAAIAAAAAAAABor3PKQBT0mEA"));
        check("Real v4 sample", old.web == Web.EVENING && old.entries.get(0).app == TIKTOK
                && old.entries.get(1).app == X && old.pending.get(0).app == INSTAGRAM);
        Ledger b = new Ledger(now);
        Target yt = Target.installed("com.google.android.youtube","YouTube");
        Target alt = Target.installed("com.google.android.youtube","Other name");
        check("Stable app identity", yt.equals(alt) && !yt.equals(Target.installed("sample.example","YouTube")));
        check("Never select system tools", Target.installed("com.android.settings","Settings") == null
                && Target.installed("com.android.dialer","Dialer") == null
                && Target.restore("pkg:vn.anti.gate","ANTI") == null && Target.installed("bad/id","no") == null);
        check("Variant maps to legacy app", Target.installed("com.zhiliaoapp.musically","Test") == TIKTOK);
        check("Add custom app", Contract.request(b,Contract.Rule.APP,yt,Target.EVENING,now)==0
                && b.selected("com.google.android.youtube").equals(yt) && b.mode(alt)==Target.EVENING);
        check("Day and night custom rules", !b.guards(yt,DAY) && b.guards(yt,WIND_DOWN)
                && b.guards(yt,NIGHT) && b.guards(yt,REST) && !b.guards(WEB,REST));
        check("More protection immediately", Contract.request(b,Contract.Rule.APP,alt,Target.ALWAYS,now)==0
                && b.guards(yt,DAY));
        check("Custom evening waits", Contract.request(b,Contract.Rule.APP,yt,Target.EVENING,now)==now+Contract.WAIT);
        b.add(alt,Kind.WORK,now);
        Ledger copy = Backup.decode(Backup.encode(b));
        check("Stable entry IDs and waiting change", copy.entries.get(0).app.equals(yt)
                && Contract.find(copy,Contract.Rule.APP,alt)!=null && copy.guards(yt,DAY));
        Contract.settle(copy,now+Contract.WAIT);
        check("Custom evening becomes active", copy.mode(yt)==Target.EVENING);
        Ledger plan = Backup.decode(Backup.encode(b));
        Contract.adopt(new Ledger(now),plan,now+MINUTE);
        check("Import preserves compatible pending with fresh wait",
                Contract.find(plan, Contract.Rule.APP,yt).at == now+MINUTE+Contract.WAIT);
        Ledger loose = new Ledger(now);
        Contract.adopt(copy,loose,now);
        check("Import cannot silently remove a custom app", loose.mode(yt)==Target.EVENING
                && Contract.find(loose,Contract.Rule.APP,yt)!=null);
        Contract.settle(loose,now+Contract.WAIT);
        check("Removal clears evening mode", loose.mode(yt)==Target.OFF && loose.evenings.isEmpty());
        for(int i=0;i<310;i++){
            Target target=Target.installed("com.example.app"+i,"Test");
            Contract.request(b,Contract.Rule.APP,target,Target.EVENING,now);
            Contract.request(b,Contract.Rule.APP,target,Target.OFF,now);
        }
        copy=Backup.decode(Backup.encode(b));
        check("More than 255 apps and pending changes",copy.pending.size()==311 && copy.evenings.size()==310);
        Ledger work=new Ledger(now-10*Fade.DAY);
        work.level=1;
        for(int i=0;i<7;i++) work.add(X,Kind.WORK,now-i*Fade.DAY);
        check("Work does not cause a slip",!Fade.slipped(work,now));
        work.slipOpen=true;work.slipAt=now;
        check("Hide an inherited work-only alert",!Fade.asksAboutSlip(work,now));
        for(int i=0;i<3;i++) work.add(X,Kind.ONCE,now-i*5*60*MINUTE);
        check("Separated uses are not a burst",!Fade.slipped(work,now));
        work.add(X,Kind.ONCE,now-MINUTE);work.add(WEB,Kind.ONCE,now-2*MINUTE);
        check("Three recent sessions count",Fade.slipped(work,now));
        Ledger sleep=new Ledger(now);
        sleep.add(X,Kind.WORK,t("2026-12-27T23:30"));
        sleep.bed=23*60+45;
        sleep=Backup.decode(Backup.encode(sleep));
        check("Old admission remains with its original night",sleep.stats(t("2026-12-28T07:00"),zone,7).used==1);

        Stops log=b.stops;
        log.begin(yt,now,1,true,2);
        check("Reminder carries action exactly once",log.due(3*MINUTE) && log.consume()==2 && !log.due(3*MINUTE));
        log.begin(yt,now+MINUTE,1+MINUTE,true,-1);
        check("Overlapping decisions collapse",log.history.size()==1 && !log.due(2*MINUTE));
        check("Wrong to count simply opening",log.week(now,zone).open==1);
        check("First play on a different app",log.played(X,3*MINUTE) && !log.played(yt,5*MINUTE)
                && log.week(now,zone).other==1);
        log.begin(yt,now+10*MINUTE,10*MINUTE+1,true,-1);
        check("Reminder expires",!log.due(13*MINUTE+1));
        log.played(alt,14*MINUTE);
        log.begin(yt,now+20*MINUTE,20*MINUTE+1,true,-1);
        log.progress(24*MINUTE,false);
        log.begin(null,now+30*MINUTE,30*MINUTE+1,true,-1);
        log.progress(40*MINUTE+1,true);
        log.begin(yt,now+41*MINUTE,41*MINUTE+1,true,-1);
        copy=Backup.decode(Backup.encode(b));
        copy.stops.progress(1,true);
        Stops.Week stats=copy.stops.week(now+42*MINUTE,zone);
        check("Only complete observations count",stats.observed()==3 && stats.held==1
                && stats.same==1 && stats.other==1 && stats.unknown==2 && stats.open==0);
        checkBreaksAndPrivacy(now);
    }

    private static void checkAutoDoor() {
        AutoDoor d = new AutoDoor();
        AutoDoor.Step wait = AutoDoor.Step.WAIT, launch = AutoDoor.Step.LAUNCH;
        check("No door on first sample",d.observe("a",Prompt.OPEN,0,0,1)==wait && !d.pending());
        check("No door while leaving",d.observe(null,Prompt.NONE,180,180,2)==wait && !d.busy());
        d.observe("a",Prompt.OPEN,200,200,3);
        check("A different browser needs a fresh sample",d.observe("b",Prompt.OPEN,400,400,4)==wait);
        check("A change in phase needs confirmation",d.observe("b",Prompt.REST,600,600,5)==wait);
        check("Old worker result cannot launch",d.observe("b",Prompt.REST,650,1050,6)==wait);
        check("Confirmed app and rule",d.observe("b",Prompt.REST,1100,1100,7)==launch);
        check("No retries while pending",d.observe("b",Prompt.REST,1500,1500,8)==wait && d.pending());
        check("Other callback ignored",!d.confirm(8,1500));
        check("Resume confirms exactly once",d.confirm(7,1500) && !d.confirm(7,1510) && !d.busy());
        d.observe("a",Prompt.OPEN,2000,2000,9);
        d.observe("a",Prompt.OPEN,2200,2200,10);
        d.clear();
        check("Lock/stop cancels request",!d.confirm(10,2250));
        d.observe("a",Prompt.EXPIRED,3000,3000,11);
        check("Trigger also for timer",d.observe("a",Prompt.EXPIRED,3200,3200,12)==launch);
        long timeout = 3200 + AutoDoor.TIMEOUT_MS;
        check("Reject late door",!d.confirm(12,timeout));
        check("Silent denial falls back",d.observe("a",Prompt.EXPIRED,timeout,timeout,13)==AutoDoor.Step.FALLBACK
                && !d.busy() && !d.confirm(12,timeout+1));
        d.observe("a",Prompt.OPEN,5000,5000,14);
        d.observe("a",Prompt.OPEN,5200,5200,15);
        check("Switch cancels before resume",d.observe("b",Prompt.OPEN,5300,5300,16)==wait && !d.confirm(15,5400));
        check("Ticket cancels prompt",d.observe("b",Prompt.NONE,5800,5800,17)==wait && !d.busy());
        d.observe("a",Prompt.NIGHT,6000,6000,18);
        check("Do not launch on repeated stale snapshots",d.observe("a",Prompt.NIGHT,7300,7900,19)==AutoDoor.Step.FALLBACK);
    }

    private static void checkMonitor() {
        checkAutoDoor();
        UsageTracker u = new UsageTracker();
        u.reset(100);
        check("Read from explicit start",u.begin(150)==100);
        check("No pre-consent events",!u.accept(99,RESUME,"old","old") && u.foreground()==null);
        check("Ignore other event types",!u.accept(113,12,"old","old") && u.foreground()==null);
        check("See launch",u.accept(120,RESUME,"one","Main") && "one".equals(u.foreground()));
        check("Ignore future events",!u.accept(180,RESUME,"future","Main"));
        u.begin(230);
        check("Overlap doesn't duplicate",!u.accept(120,RESUME,"one","Main"));
        check("Two events in one ms",u.accept(120,RESUME,"two","Next") && "two".equals(u.foreground()));
        u.begin(245);
        check("Deduplicate both",!u.accept(120,RESUME,"one","Main") && !u.accept(120,RESUME,"two","Next"));
        u.accept(130,PAUSE,"one","Main");
        check("Old app pause after resume", "two".equals(u.foreground()));
        u.accept(140,RESUME,"two","New");
        u.accept(145,PAUSE,"two","Next");
        check("Internal navigation", "two".equals(u.foreground()));
        u.accept(200,PAUSE,"two","New");
        check("Leave foreground",u.foreground()==null);
        check("Clock rollback",u.gap(100));
        check("Long suspension",u.gap(245+MAX_GAP+1));
        check("Normal interval",!u.gap(1445));
        u.reset(4000);
        check("Unlock doesn't restore past usage",u.begin(4020)==4000 && u.foreground()==null);
        u.begin(7500);
        check("Short overlap only",u.begin(8000)==4500);
        u.accept(7700,RESUME,"one","Video");
        u.wake(80000);
        check("A resumed video survives screen off", "one".equals(u.foreground()) && !u.gap(80001));
        check("Backfill only unlock overlap",u.begin(80020)==80000-OVERLAP);
        check("Ignore old locked events",!u.accept(76800,RESUME,"two","Other"));
        check("Capture app switch just before unlock",u.accept(79900,RESUME,"two","Other")
                && "two".equals(u.foreground()));
        u.accept(80010,PAUSE,"two","Other");
        check("Clearing at unlock still works",u.foreground()==null);
        u.wake(100);
        check("Clock rollback resets unlock history",u.begin(110)==100 && u.foreground()==null);
        check("Selected package filter includes both TikTok variants",TIKTOK.packageNames().length==2);
        String[] copy=TIKTOK.packageNames(); copy[0]="changed";
        check("Cannot mutate allowed packages through snapshot",!TIKTOK.matches("changed"));
        check("Skip unselected foreground",choose(false,DAY,false,false,false,false,false)==Prompt.NONE);
        check("Prompt on selected foreground",choose(true,DAY,false,false,false,false,false)==Prompt.OPEN);
        check("Quiet during active work",choose(true,NIGHT,true,true,false,true,true)==Prompt.NONE);
        check("Reusing a valid timer",choose(true,DAY,true,false,false,false,false)==Prompt.NONE);
        check("Expiry for explicit manual browser",choose(false,DAY,false,true,true,false,false)==Prompt.EXPIRED);
        check("Night before open",choose(true,NIGHT,false,false,true,false,true)==Prompt.NIGHT);
        check("Tonight before open",choose(true,TONIGHT,false,false,false,false,false)==Prompt.NIGHT);
        check("Rest before all reminders",choose(true,REST,false,false,true,true,true)==Prompt.REST);
        check("Return reminder before switching",choose(true,DAY,true,false,false,true,true)==Prompt.REMEMBER);
        check("Switch while using time",choose(true,DAY,true,false,false,true,false)==Prompt.SWITCH);
        check("Expiry priority",choose(true,DAY,false,true,true,false,false)==Prompt.EXPIRED);
        Stops log = new Stops();
        long now=t("2026-12-27T10:00");
        log.begin(X,now,0,true,-1);
        log.unclassified();
        check("Unanswered direct visit cannot earn credit",log.progress(10*MINUTE,true)
                && log.week(now,zone).unknown==1 && log.week(now,zone).held==0);
        log.begin(X,now,11*MINUTE,true,-1);
        log.unclassified();
        check("Actual play after prompt is still a return", log.played(TIKTOK,12*MINUTE)
                && log.week(now,zone).other==1);
        log.begin(X,now,22*MINUTE,true,-1);
        check("Uncertainty does not leak into future windows",log.progress(32*MINUTE,true)
                && log.week(now,zone).held==1);
    }

    private static void checkBreaksAndPrivacy(long now) throws IOException {
        Ledger b = new Ledger(now);
        b.restMinutes = 0;
        check("Exit only is a valid setting",validRest(0) && Backup.decode(Backup.encode(b)).restMinutes==0);
        check("Reject negative break",!validRest(-5));
        long unlimited=Long.MAX_VALUE;
        Stops log=b.stops;
        log.begin(X,now,0,true,-1,10*MINUTE,unlimited);
        check("Rest has no automatic reminder",!log.due(1));
        check("During rest nothing is credited",!log.progress(9*MINUTE,true) && !log.played(X,9*MINUTE));
        check("Start observing only at the end of a break",!log.progress(10*MINUTE,true)
                && log.week(now,zone).afterRest()==0);
        check("Entertainment one minute later counts as a return",log.played(TIKTOK,11*MINUTE)
                && log.week(now,zone).afterRestReturned==1 && log.week(now,zone).observed()==0);
        log.begin(X,now,21*MINUTE,true,-1,15*MINUTE,unlimited);
        log.begin(X,now,22*MINUTE,true,-1,15*MINUTE,unlimited);
        check("A second tap during a break doesn't extend it",log.history.size()==2 && !log.progress(46*MINUTE-1,true));
        check("Exactly ten free minutes",log.progress(46*MINUTE,true) && !log.played(X,46*MINUTE));
        log.begin(null,now,47*MINUTE,true,-1,10*MINUTE,unlimited);
        log.endRest(48*MINUTE);
        log.begin(null,now,49*MINUTE,true,-1);
        check("An early end starts the assisted window and another turn doesn't replace it",
                log.history.size()==3 && !log.progress(58*MINUTE-1,true) && log.progress(58*MINUTE,true));
        log.begin(X,now,60*MINUTE,true,-1);
        log.begin(X,now,61*MINUTE,true,-1,5*MINUTE,unlimited);
        check("A new break invalidates an in-progress voluntary observation",
                log.week(now,zone).unknown==1 && !log.progress(70*MINUTE,true));
        check("Disconnect during free time",log.progress(71*MINUTE,false) && log.week(now,zone).unknown==2);
        log.begin(X,now,80*MINUTE,true,-1,0,89*MINUTE);
        check("No credit for overlap with sleep even if next event is the next day",
                log.progress(24*60*MINUTE,true) && log.week(now,zone).unknown==3);
        log.begin(X,now,1500*MINUTE,true,-1,5*MINUTE,1515*MINUTE);
        check("Sleep exactly at boundary still leaves ten minutes",log.progress(1515*MINUTE,true));
        Stops.Week w=Backup.decode(Backup.encode(b)).stops.week(now,zone);
        check("Independent rates survive backup",w.observed()==0 && w.afterRestHeld==3
                && w.afterRestReturned==1 && w.unknown==3);
        log.begin(X,now,1520*MINUTE,true,-1,5*MINUTE,unlimited);
        Stops restored=Backup.decode(Backup.encode(b)).stops;
        check("Cannot restore a live assisted clock",restored.progress(1600*MINUTE,true)
                && restored.week(now,zone).unknown==4);
        check("Normal and strict evening cutoffs",freeTime(b,t("2026-12-27T22:24"),zone,false)==36*MINUTE
                && freeTime(b,t("2026-12-27T22:24"),zone,true)==6*MINUTE);
        check("No observation in enforced sleep",freeTime(b,t("2026-12-27T23:01"),zone,false)==0);
        b.enabled.clear(); b.enabled.add(WEB);
        check("Manual browser alone cannot observe entertainment", freeTime(b,t("2026-12-27T14:00"),zone,false)==0);
        b.web=Web.REST_ONLY;
        check("Break-only browser does not observe free time",freeTime(b,t("2026-12-27T14:00"),zone,false)==0);
        b.web=Web.EVENING;
        check("Evening browser only observes while protected",freeTime(b,t("2026-12-27T14:00"),zone,false)==0
                && freeTime(b,t("2026-12-27T22:45"),zone,false)==15*MINUTE);

        Purposes notes=new Purposes();
        notes.rememberUrgent(X,100,"  Gọi về nhà  ");
        check("Repeat note private to app", notes.recentUrgent(WEB,150)==null
                && "Gọi về nhà".equals(notes.recentUrgent(X,150)));
        check("Urgent reminder exact cutoff", notes.recentUrgent(X,100+10*MINUTE)==null);
        notes.rememberUrgent(X,200,"Gọi lại");
        notes.rememberUrgent(X,300,null);
        check("New urgent visit without opt-in forgets previous",notes.recentUrgent(X,400)==null);
        notes.rememberUrgent(X,400,"Gọi lại");
        notes.clear();
        check("Wipe clears repeat reminder",notes.recentUrgent(X,500)==null);
        notes.replace(X,100,"  Nhắn Minh  ");
        check("Private reminder only for that app and timer",notes.take(WEB,100,100)==null
                && notes.take(X,90,100)==null && notes.take(X,100,99)==null);
        check("Read once on expiry","Nhắn Minh".equals(notes.take(X,100,100)) && notes.take(X,100,100)==null);
        notes.replace(X,100,"Gọi lại");
        notes.replace(X,120,null);
        check("No reminder if hidden",notes.take(X,100,100)==null && notes.take(X,120,120)==null);
        notes.replace(X,100,"Gọi lại");
        check("No late reminder",notes.take(X,100,100+Purposes.GRACE+1)==null);
        notes.replace(X,100,"Gọi lại"); notes.replace(WEB,130,"Tra từ");
        notes.remove(X);
        check("Revoke one",notes.take(X,100,100)==null && notes.take(WEB,130,130)!=null);
        notes.replace(WEB,100,"Tra từ"); notes.clear();
        check("Clear all reminders",notes.take(WEB,100,100)==null);

        // Actual format 5 fixture from ANTI 2.3, including a completed stop and a pending change.
        String old="QU5USQAAAAUAAAGiuKjNAAAABWQAAAFoADXDmnAgbcOheSB4deG7kW5nLCBuaOG6r20gbeG6r3QgdHJvbmcgMTAg"
                + "bmjhu4twIHRo4bufLgAixJDhu6luZyBsw6puLCBuaMOsbiByYSBj4butYSBz4buVLgAdVGjhu58gcmEgdGjhuq10"
                + "IGTDoGkgNSBs4bqnbi4AMUfhu41pIGNobyBt4buZdCBuZ8aw4budaSBi4bqhbiDEkcOjIGNo4buNbiBz4bq1bi4A"
                + "AAAGAAZUSUtUT0sABlRpa1RvawEACEZBQ0VCT09LAAhGYWNlYm9vawEACUlOU1RBR1JBTQAJSW5zdGFncmFtAQAB"
                + "WAABWAEAB1RIUkVBRFMAB1RocmVhZHMBAANXRUIADlRyw6xuaCBkdXnhu4d0AQAAAAIAAAAAAQAAAaK4qM0AAAAA"
                + "AAAAAAAAAAAAAAAAAAAAUU4AAAADAgAAAaK4qM1kAAAAAAAAAAAAAAAAAAAAAAAAUU4BAQoAAAAABQAxxJDhurd0"
                + "IG3DoXkg4bufIGNo4buXIHPhuqFjIHLhu5NpIHbhu4EgZ2nGsOG7nW5nLgA4xJDhu41jIHbDoGkgdHJhbmcgc8Oh"
                + "Y2ggZ2nhuqV5IGTGsOG7m2kgw6FuaCDEkcOobiBk4buLdS4AM0doaSDEkWnhu4F1IMSRYW5nIGxvIHJhIGdp4bql"
                + "eSDEkeG7gyBtYWkgeGVtIGzhuqFpLgBCVmnhur90IHbDoGkgZMOybmcgbXXhu5FuIG5o4bqvbiBjaG8gbeG7mXQg"
                + "bmfGsOG7nWkgdsOgbyBzw6FuZyBtYWkuAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAEAAAAAAgAAAAAAAAGivc8p"
                + "AAAAAAEAAAGiuKjNyAAAAAMB8CqUfw==";
        Ledger prior=Backup.decode(java.util.Base64.getDecoder().decode(old));
        check("Preserve 2.3 entries, rules and legacy decisions",prior.entries.size()==2
                && prior.pending.size()==1 && prior.web==Web.EVENING && prior.stops.history.size()==1);
        Stops.Week oldWeek=Backup.decode(Backup.encode(prior)).stops.week(prior.since+1000,zone);
        check("Old rests never inflate either rate",oldWeek.legacy==1 && oldWeek.observed()==0 && oldWeek.afterRest()==0);
    }
}
