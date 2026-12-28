package vn.anti.gate;

final class Ticket {
    static final int[] WORK = {1, 5, 10, 15};
    static final int[] ONCE = {5, 10, 15};

    static boolean valid(boolean work, int minutes) {
        for (int m : work ? WORK : ONCE) if (m == minutes) return true;
        return false;
    }

    static boolean hasText(String value) {
        if (value == null) return false;
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            if (!Character.isWhitespace(c) && !Character.isSpaceChar(c)
                    && !Character.isISOControl(c) && Character.getType(c) != Character.FORMAT) return true;
        }
        return false;
    }

    static boolean hasPurpose(String value) {
        if (value == null) return false;
        int count = 0;
        for (int i = 0; i < value.length();) {
            int c = value.codePointAt(i);
            i += Character.charCount(c);
            if (Character.isLetterOrDigit(c) && ++count >= 2) return true;
        }
        return false;
    }

    static long left(long until, int grantedBoot, int currentBoot, long now) {
        if (grantedBoot != currentBoot || until <= now || now < 0) return 0;
        long left = until - now;
        return left <= 15 * 60_000L ? left : 0;
    }

    static boolean due(boolean foreground, boolean unlocked, long remaining) {
        return foreground && unlocked && remaining == 0;
    }
}
