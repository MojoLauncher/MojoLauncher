package git.artdeell.mojo.prefs;

/** Conservative defaults and warnings. Never changes an existing user-selected heap. */
public final class HeapAllocationPolicy {
    private HeapAllocationPolicy() { }

    public static int defaultAllocationMb(int ram, boolean is64Bit) {
        if (ram < 1024) return 296;
        if (ram < 1536) return 448;
        if (ram < 2048) return 656;
        if (!is64Bit) return 696;
        if (ram < 3064) return 936;
        if (ram < 4096) return 1144;
        if (ram < 6144) return 1536;
        if (ram < 8192) return 2048;
        return Math.min(4096, Math.max(2048, ram / 4));
    }

    /** Limit initial commitment while allowing the heap to grow to the chosen maximum. */
    public static int initialAllocationMb(int maximum) {
        return Math.min(Math.max(1, maximum), Math.max(128, maximum / 4));
    }

    /** Conservative recommendation; never claims RAM currently in use will remain free. */
    public static int recommendedAllocationMb(int total, int available, boolean is64Bit) {
        int target = defaultAllocationMb(total, is64Bit);
        if (available > 0) target = Math.min(target, Math.max(256, available / 2));
        return Math.max(256, target / 8 * 8);
    }

    public static boolean leavesLittleFreeMemory(int heap, int available) {
        return heap > 0 && available > 0 && heap > available - available / 4;
    }
}
