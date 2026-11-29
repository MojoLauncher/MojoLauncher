package git.artdeell.mojo.game.renderer;

import static git.artdeell.mojo.game.renderer.def.Renderers.FREEDRENO_RENDERER;
import static git.artdeell.mojo.game.renderer.def.Renderers.GL4ES_RENDERER;
import static git.artdeell.mojo.game.renderer.def.Renderers.LEGACYZINK_RENDERER;
import static git.artdeell.mojo.game.renderer.def.Renderers.LTW_RENDERER;
import static git.artdeell.mojo.game.renderer.def.Renderers.MESA_RENDERER;
import static git.artdeell.mojo.game.renderer.def.Renderers.MESA_RENDERER_EXT;
import static git.artdeell.mojo.game.renderer.def.Renderers.ZINK_RENDERER;

import android.content.Context;
import android.util.Log;

import androidx.annotation.NonNull;

import git.artdeell.mojo.game.renderer.impl.GLESRenderSpec;
import git.artdeell.mojo.game.renderer.impl.MesaRenderSpec;

import git.artdeell.mojoexec.MojoExec;

/*
 How to add an extra renderer (guide 2026 mediafire works):

 1. Create RenderSpec for that renderer
 2. Add all requires locale strings and wire them up inside your freshly cooked RenderSpec
 3. Add the renderer tag onto the getKnownRenderer() mapping
 4. (Optional): Add the renderer tag into constant list in Renderers class
 5. Add the renderer tag onto the list of renderers to check for the compatibility (see RendererCache)
 6. ???
 7. PROFIT

*/

/**
 * Class for managing game renderers (OpenGL ES & Vulkan)
 */
public class GameRenderer {
    private final static String TAG = "RendererInfo";

    public static @NonNull RenderSpec requireCompatibleWithFallback(Context context, String renderer) {
        RenderSpec spec = requireCompatible(context, renderer);
        if(spec == null) spec = getKnownRenderer(GL4ES_RENDERER);
        if(spec == null) throw new IllegalStateException("Failed to create the current renderer!");
        return spec;
    }

    public static RenderSpec requireCompatible(Context context, String renderer) {
        RenderSpec spec = getKnownRenderer(renderer);
        if(spec == null || !spec.compatibleDevice(context)) return null;
        return spec;
    }

    /**
     * Map renderer string to a known RenderSpec
     *
     * @param tag renderer string
     * @return RenderSpec instance if found, null otherwise
     */
    public static RenderSpec getKnownRenderer(String tag) {
        switch (tag) {
            // For compatibility
            case "opengles2_4":
            case "opengles2_5":
            case GL4ES_RENDERER: return new GLESRenderSpec.GL4ESRenderSpec();
            case LTW_RENDERER: return new GLESRenderSpec.LTWRenderSpec();
            case ZINK_RENDERER: return new MesaRenderSpec.ZinkRenderSpec();
            case FREEDRENO_RENDERER: return new MesaRenderSpec.FreedrenoRenderSpec();
            case MESA_RENDERER: return new MesaRenderSpec();
            case MESA_RENDERER_EXT: return new MesaRenderSpec.ExtMesaRenderSpec();
            case LEGACYZINK_RENDERER: return new MesaRenderSpec.LegacyZinkRenderSpec();
            default:
                Log.e(TAG, "Unknown renderer " + tag);
                return null;
        }
    }

    /**
     * Set renderer library path
     *
     * @param mainPath       base library path
     * @param additionalPath additional library path to search libs at
     */
    public static void setRendererLibraryPath(String mainPath, String additionalPath) {
        if (additionalPath != null) mainPath = additionalPath + ":" + mainPath;
        MojoExec.setNativeLibraryDir(mainPath);
    }
}
