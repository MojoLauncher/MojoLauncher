import git.artdeell.mojo.modding.browser.CompatibilityPolicy;
import java.util.Arrays;
import java.util.Collections;
public class CompatibilityPolicyTest {
    static void expect(boolean expected, boolean actual) { if (expected != actual) throw new AssertionError(); }
    public static void main(String[] args) {
        expect(true, CompatibilityPolicy.matches(0, "1.20.1", "fabric", Arrays.asList("1.20.1"), Arrays.asList("fabric", "quilt")));
        expect(false, CompatibilityPolicy.matches(0, "1.20.1", "forge", Arrays.asList("1.20.1"), Arrays.asList("fabric")));
        expect(false, CompatibilityPolicy.matches(0, "1.20.2", "fabric", Arrays.asList("1.20.1"), Arrays.asList("fabric")));
        expect(false, CompatibilityPolicy.matches(0, "1.20.1", "vanilla", Arrays.asList("1.20.1"), Arrays.asList("fabric")));
        expect(false, CompatibilityPolicy.matches(0, "1.20.1", "unknown", Arrays.asList("1.20.1"), Arrays.asList("fabric")));
        expect(false, CompatibilityPolicy.matches(0, null, "fabric", Arrays.asList("1.20.1"), Arrays.asList("fabric")));
        expect(true, CompatibilityPolicy.matches(1, "1.20.1", "unknown", Arrays.asList("1.20.1"), Collections.emptyList()));
        expect(true, CompatibilityPolicy.matches(2, "1.20.1", "fabric", Arrays.asList("1.20.1"), Arrays.asList("iris")));
        expect(false, CompatibilityPolicy.matches(2, "1.19", "fabric", Arrays.asList("1.20.1"), Arrays.asList("iris")));
        expect(false, CompatibilityPolicy.matches(3, "1.20.1", "fabric", Arrays.asList("1.20.1"), Arrays.asList("iris")));
    }
}
