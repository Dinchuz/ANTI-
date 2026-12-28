package vn.anti.gate;

import java.io.*;
import java.util.zip.CRC32;
import java.util.LinkedHashMap;
import java.time.LocalDate;
import static vn.anti.gate.Ledger.*;

final class Backup {
    static final int MAX_BYTES = 12 * 1024 * 1024;
    private static final int MAGIC = 0x414E5449;
    private static final int VERSION = 6;

    private static final int NO_APP = 255;

    private static void require(boolean ok) throws IOException {
        if (!ok) throw new IOException("Invalid ANTI backup");
    }

    private static int checksum(byte[] bytes, int length) {
        CRC32 crc = new CRC32();
        crc.update(bytes, 0, length);
        return (int)crc.getValue();
    }

    // V5 uses a per-file dictionary with stable package IDs. Older files always
    // use exactly the seven original slots, independent of installed applications.
    private static LinkedHashMap<Target,Integer> catalog(Ledger b) {
        LinkedHashMap<Target,Integer> ids = new LinkedHashMap<>();
        for (Target t : b.enabled) ids.putIfAbsent(t, ids.size());
        for (Entry e : b.entries) ids.putIfAbsent(e.app, ids.size());
        for (Contract.Change c : b.pending) if (c.app != null) ids.putIfAbsent(c.app, ids.size());
        for (Stops.Stop st : b.stops.history) if (st.origin != null) ids.putIfAbsent(st.origin, ids.size());
        return ids;
    }

    private static Target target(Target[] apps, int id) throws IOException {
        require(id >= 0 && id < apps.length);
        return apps[id];
    }

    static byte[] encode(Ledger book) {
        ByteArrayOutputStream raw = new ByteArrayOutputStream();
        try (DataOutputStream out = new DataOutputStream(raw)) {
            out.writeInt(MAGIC);
            out.writeInt(VERSION);
            out.writeLong(book.since);
            out.writeInt(book.bed);
            out.writeInt(book.wake);
            for (String action : book.actions) out.writeUTF(action);
            LinkedHashMap<Target,Integer> ids = catalog(book);
            out.writeInt(ids.size());
            for (Target t : ids.keySet()) {
                out.writeUTF(t.name());
                out.writeUTF(t.title);
                out.writeByte(book.mode(t));
            }
            out.writeInt(book.entries.size());
            for (Entry e : book.entries) {
                out.writeInt(ids.get(e.app));
                out.writeByte(e.kind.ordinal());
                out.writeLong(e.time);
                out.writeBoolean(e.reopened);
                out.writeByte(e.reply.ordinal());
                out.writeLong(e.answered);
                out.writeUTF(e.note);
                out.writeLong(e.night == null ? Long.MIN_VALUE : e.night.toEpochDay());
            }
            out.writeBoolean(book.guard);
            out.writeByte(book.web.ordinal());
            out.writeByte(book.pauseSeconds);
            out.writeInt(book.checkIns.size());
            for (java.util.Map.Entry<java.time.LocalDate, Boolean> entry : book.checkIns.entrySet()) {
                out.writeLong(entry.getKey().toEpochDay());
                out.writeBoolean(entry.getValue());
            }
            out.writeByte(book.restMinutes);
            for (String action : book.nightActions) out.writeUTF(action);
            out.writeByte(book.level);
            out.writeLong(book.levelAt);
            out.writeLong(book.slipAt);
            out.writeBoolean(book.slipOpen);
            out.writeInt(book.watched.size());
            for (java.time.LocalDate night : book.watched) out.writeLong(night.toEpochDay());
            out.writeInt(book.pending.size());
            for (Contract.Change change : book.pending) {
                out.writeByte(change.rule.ordinal());
                out.writeInt(change.app == null ? -1 : ids.get(change.app));
                out.writeInt(change.value);
                out.writeLong(change.at);
            }
            out.writeInt(book.stops.history.size());
            for (Stops.Stop st : book.stops.history) {
                out.writeLong(st.time);
                out.writeInt(st.origin == null ? -1 : ids.get(st.origin));
                out.writeByte(st.result.ordinal());
                out.writeByte(st.mode.ordinal());
            }
            out.writeInt(checksum(raw.toByteArray(), raw.size()));
            return raw.toByteArray();
        } catch (IOException impossible) {
            throw new IllegalStateException(impossible);
        }
    }

    static Ledger read(InputStream source) throws IOException {
        ByteArrayOutputStream raw = new ByteArrayOutputStream();
        byte[] chunk = new byte[8192];
        int length;
        while ((length = source.read(chunk)) != -1) {
            require(raw.size() + length <= MAX_BYTES);
            raw.write(chunk, 0, length);
        }
        return decode(raw.toByteArray());
    }

    private static boolean flag(DataInputStream in) throws IOException {
        int value = in.readUnsignedByte();
        require(value < 2);
        return value == 1;
    }

    private static long date(long time) throws IOException {
        require(time > 0 && time < 253402300800000L);
        return time;
    }

    // Decode a separate candidate. The active ledger is replaced only after validation and consent.
    static Ledger decode(byte[] data) throws IOException {
        require(data.length >= 32 && data.length <= MAX_BYTES);
        int payload = data.length - 4;
        require(checksum(data, payload) == java.nio.ByteBuffer.wrap(data, payload, 4).getInt());
        try (DataInputStream in = new DataInputStream(new ByteArrayInputStream(data, 0, payload))) {
            require(in.readInt() == MAGIC);
            int version = in.readInt();
            require(version >= 1 && version <= VERSION);
            Ledger candidate = new Ledger(date(in.readLong()));
            candidate.bed = in.readInt();
            candidate.wake = in.readInt();
            require(candidate.bed >= 0 && candidate.bed < 1440 && candidate.wake >= 0
                    && candidate.wake < 1440 && candidate.bed != candidate.wake);
            for (int i = 0; i < candidate.actions.length; i++) {
                String action = in.readUTF();
                require(Ticket.hasText(action) && action.length() <= 200);
                candidate.actions[i] = action;
            }
            candidate.enabled.clear();
            Target[] apps;
            if (version < 5) {
                apps = Target.values();
                for (Target app : apps) if (flag(in)) candidate.enabled.add(app);
            } else {
                int size = in.readInt();
                require(size > 0 && size <= in.available() / 8 && size <= 100000);
                apps = new Target[size];
                java.util.Set<Target> seen = new java.util.HashSet<>();
                for (int i = 0; i < size; i++) {
                    Target app = Target.restore(in.readUTF(), in.readUTF());
                    int mode = in.readUnsignedByte();
                    require(app != null && seen.add(app) && mode <= Target.EVENING);
                    require(app != Target.WEB || mode == Target.ALWAYS);
                    apps[i] = app;
                    if (mode != Target.OFF) candidate.enabled.add(app);
                    if (mode == Target.EVENING) candidate.evenings.add(app);
                }
            }
            require(candidate.enabled.contains(Target.WEB));
            int count = in.readInt();
            require(count >= 0 && count <= in.available() / 22);
            for (int i = 0; i < count; i++) {
                Target app = target(apps, version >= 5 ? in.readInt() : in.readUnsignedByte());
                int type = in.readUnsignedByte();
                require(type < (version == 1 ? 4 : Kind.values().length));
                Entry e = candidate.add(app, Kind.values()[type], date(in.readLong()));
                e.reopened = flag(in);
                require(!e.reopened || e.kind == Kind.TURN);
                int answer = in.readUnsignedByte();
                require(answer < Reply.values().length);
                e.reply = Reply.values()[answer];
                e.answered = in.readLong();
                e.note = in.readUTF();
                if (version >= 5) {
                    long day = in.readLong();
                    require(day == Long.MIN_VALUE || (day >= -2 && day <= 2932896));
                    e.night = day == Long.MIN_VALUE ? null : LocalDate.ofEpochDay(day);
                }
                require(e.note.length() <= 200 && e.note.indexOf('\n') < 0 && e.note.indexOf('\r') < 0);
                if (e.reply == Reply.PENDING) require(e.answered == 0 && e.note.isEmpty());
                else {
                    require(e.kind == Kind.ONCE);
                    date(e.answered);
                    require(e.reply != Reply.SKIP || e.note.isEmpty());
                }
            }
            if (version >= 2) {
                candidate.guard = flag(in);
                int mode = in.readUnsignedByte();
                require(mode < (version == 2 ? 3 : Rules.Web.values().length));
                candidate.web = Rules.Web.values()[mode];
                int seconds = in.readUnsignedByte();
                require(seconds == 0 || seconds == 5 || seconds == 10);
                candidate.pauseSeconds = seconds;
                int nights = in.readInt();
                require(nights >= 0 && nights <= in.available() / 9);
                for (int i = 0; i < nights; i++) {
                    long day = in.readLong();
                    require(day >= -2 && day <= 2932896);
                    require(candidate.checkIns.put(java.time.LocalDate.ofEpochDay(day), flag(in)) == null);
                }
            }
            if (version >= 3) {
                candidate.restMinutes = in.readUnsignedByte();
                require(Rules.validRest(candidate.restMinutes) && (version >= 6 || candidate.restMinutes > 0));
                for (int i = 0; i < candidate.nightActions.length; i++) {
                    String action = in.readUTF();
                    require(Ticket.hasText(action) && action.length() <= 200);
                    candidate.nightActions[i] = action;
                }
            }
            if (version >= 4) {
                candidate.level = in.readUnsignedByte();
                require(candidate.level <= Fade.MAX);
                candidate.levelAt = in.readLong();
                candidate.slipAt = in.readLong();
                if (candidate.levelAt != 0) date(candidate.levelAt);
                if (candidate.slipAt != 0) date(candidate.slipAt);
                candidate.slipOpen = flag(in);
                int nights = in.readInt();
                require(nights >= 0 && nights <= in.available() / 8);
                for (int i = 0; i < nights; i++) {
                    long day = in.readLong();
                    require(day >= -2 && day <= 2932896);
                    require(candidate.watched.add(java.time.LocalDate.ofEpochDay(day)));
                }
                int changes = version >= 5 ? in.readInt() : in.readUnsignedByte();
                require(changes >= 0 && changes <= apps.length + Contract.Rule.values().length);
                for (int i = 0; i < changes; i++) {
                    int rule = in.readUnsignedByte();
                    int app = version >= 5 ? in.readInt() : in.readUnsignedByte();
                    require(rule < Contract.Rule.values().length);
                    Target key = app == (version >= 5 ? -1 : NO_APP) ? null : target(apps, app);
                    Contract.Change change = new Contract.Change(Contract.Rule.values()[rule],
                            key, in.readInt(), date(in.readLong()));
                    require(version >= 5 || change.rule != Contract.Rule.APP || change.value <= 1);
                    require(Contract.valid(change)
                            && Contract.find(candidate, change.rule, change.app) == null);
                    candidate.pending.add(change);
                }
            }
            if (version >= 5) {
                int stops = in.readInt();
                require(stops >= 0 && stops <= in.available() / 13);
                for (int i = 0; i < stops; i++) {
                    long time = date(in.readLong());
                    int id = in.readInt(), result = in.readUnsignedByte();
                    require(result < Stops.Result.values().length && (result != 0 || i == stops - 1));
                    int mode = version >= 6 ? in.readUnsignedByte() : Stops.Mode.LEGACY.ordinal();
                    require(mode < Stops.Mode.values().length);
                    candidate.stops.history.add(new Stops.Stop(time, id == -1 ? null : target(apps,id),
                            Stops.Result.values()[result], Stops.Mode.values()[mode]));
                }
            }
            require(in.available() == 0);
            return candidate;
        }
    }
}
