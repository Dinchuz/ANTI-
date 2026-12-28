package vn.anti.gate;

import static vn.anti.gate.Rules.MINUTE;

// Ask less as things settle. This only removes questions. It never loosens a rule.
final class Fade {
    static final int MAX = 2;
    static final long DAY = 24 * 60 * MINUTE;

    private static int[] doors(Ledger b, long now, long span) {
        int doors = 0, turns = 0, reopens = 0, plays = 0;
        for (Ledger.Entry e : b.entries) {
            if (e.time > now || now - e.time >= span) continue;
            if (e.kind == Ledger.Kind.RETURN || e.kind == Ledger.Kind.EXTEND) continue;
            doors++;
            if (e.kind == Ledger.Kind.ONCE) plays++;
            if (e.kind == Ledger.Kind.TURN) {
                turns++;
                if (e.reopened) reopens++;
            }
        }
        return new int[]{doors, turns, reopens, plays};
    }

    // Most doors in a week end in turning back, and few of those are undone within ten minutes.
    static boolean steady(Ledger b, long now) {
        int[] w = doors(b, now, 7 * DAY);
        return w[0] >= 7 && (w[1] - w[2]) * 100 >= w[0] * 60 && w[2] * 4 <= w[1];
    }

    static boolean slipped(Ledger b, long now) {
        // Work and scattered daytime sessions are not a burst of entertainment.
        return doors(b, now, 30 * MINUTE)[3] >= 3;
    }

    // One step at a time in both directions. Returns true when the ledger needs saving.
    static boolean update(Ledger b, long now) {
        if (now - b.slipAt >= 3 * DAY && slipped(b, now)) {
            b.slipAt = b.levelAt = now;
            b.slipOpen = true;
            if (b.level > 0) b.level--;
            return true;
        }
        if (b.level < MAX && now - Math.max(b.since, b.levelAt) >= 7 * DAY && steady(b, now)) {
            b.level++;
            b.levelAt = now;
            return true;
        }
        return false;
    }

    static boolean asksAboutSlip(Ledger b, long now) {
        return b.slipOpen && now >= b.slipAt && now - b.slipAt < 3 * DAY
                && slipped(b,b.slipAt);
    }

    static long questionGap(int level) { return level == 0 ? 0 : (level == 1 ? 3 : 7) * DAY; }
}
