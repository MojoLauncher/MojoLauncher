import git.artdeell.mojo.game.renderer.plugins.RendererPluginPolicy;
public class RendererPluginPolicyTest {
    static void check(boolean b) { if (!b) throw new AssertionError(); }
    public static void main(String[] args) {
        String[] p = RendererPluginPolicy.legacyRenderer("MobileGlues:libmobileglues.so:libmobileglues.so");
        check(p != null && p[1].equals("libmobileglues.so"));
        p = RendererPluginPolicy.legacyRenderer("opengles3:libpowervr.so:libEGL.so");
        check(p != null && p[2].equals("libEGL.so"));
        check(RendererPluginPolicy.legacyRenderer("opengles3:libx.so:/libEGL.so") != null);
        check(RendererPluginPolicy.legacyRenderer("opengles3:../../evil.so:libEGL.so") == null);
        check(RendererPluginPolicy.legacyRenderer("opengles3:libx.so:/../../bad.so") == null);
        check(RendererPluginPolicy.legacyRenderer(":libx.so:libEGL.so") == null);
        check(RendererPluginPolicy.legacyRenderer("bad") == null);
        check(RendererPluginPolicy.forceGles("opengles3", true));
        check(!RendererPluginPolicy.forceGles("vulkan_zink", true));
        check(RendererPluginPolicy.forceGles("anything", false));
    }
}
