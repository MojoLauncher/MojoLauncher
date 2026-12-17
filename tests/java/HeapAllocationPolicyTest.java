import git.artdeell.mojo.prefs.HeapAllocationPolicy;
public class HeapAllocationPolicyTest {
    private static void eq(int x, int y) { if (x != y) throw new AssertionError(x + " != " + y); }
    public static void main(String[] args) {
        eq(296, HeapAllocationPolicy.defaultAllocationMb(0, true));
        eq(696, HeapAllocationPolicy.defaultAllocationMb(8192, false));
        eq(1536, HeapAllocationPolicy.defaultAllocationMb(5000, true));
        eq(2048, HeapAllocationPolicy.defaultAllocationMb(8192, true));
        eq(3072, HeapAllocationPolicy.defaultAllocationMb(12288, true));
        eq(4096, HeapAllocationPolicy.defaultAllocationMb(32768, true));
        eq(512, HeapAllocationPolicy.initialAllocationMb(2048));
        eq(128, HeapAllocationPolicy.initialAllocationMb(256));
        eq(100, HeapAllocationPolicy.initialAllocationMb(100));
        eq(1000, HeapAllocationPolicy.recommendedAllocationMb(8192, 2000, true));
        eq(696, HeapAllocationPolicy.recommendedAllocationMb(8192, 4000, false));
        if (HeapAllocationPolicy.leavesLittleFreeMemory(750, 1000)) throw new AssertionError();
        if (!HeapAllocationPolicy.leavesLittleFreeMemory(751, 1000)) throw new AssertionError();
        if (HeapAllocationPolicy.leavesLittleFreeMemory(1000, 0)) throw new AssertionError();
    }
}
