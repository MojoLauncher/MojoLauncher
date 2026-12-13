import git.artdeell.mojo.game.SurfaceResizePolicy;

public class SurfaceResizePolicyTest {
    private static void expect(boolean expected, boolean actual) {
        if (expected != actual) throw new AssertionError("Expected " + expected + ", got " + actual);
    }
    public static void main(String[] args) {
        expect(true, SurfaceResizePolicy.needsResize(0, 0, 1280, 720));
        expect(false, SurfaceResizePolicy.needsResize(1280, 720, 1280, 720));
        expect(true, SurfaceResizePolicy.needsResize(1280, 720, 960, 540));
        expect(true, SurfaceResizePolicy.needsResize(1280, 720, 720, 1280));
        expect(false, SurfaceResizePolicy.needsResize(1280, 720, 0, 720));
        expect(false, SurfaceResizePolicy.needsResize(1280, 720, 1280, -1));
    }
}
