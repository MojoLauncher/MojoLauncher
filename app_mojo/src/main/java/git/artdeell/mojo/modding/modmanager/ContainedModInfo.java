package git.artdeell.mojo.modding.modmanager;

import android.util.Log;

import java.io.File;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Deque;
import java.util.List;

import me.andreasmelone.basicmodinfoparser.modfile.ModFile;
import me.andreasmelone.basicmodinfoparser.platform.BasicModInfo;
import me.andreasmelone.basicmodinfoparser.platform.Platform;

public class ContainedModInfo extends ModInfo {
    public ModFile modFile;
    public final BasicModInfo basicModInfo;
    private List<BasicModInfo> basicModInfos;
    private Platform modPlatform;

    public ContainedModInfo(File jarFile, ModFile modFile, BasicModInfo basicModInfo, String extraSearchTerms) {
        super(jarFile, extraSearchTerms);
        this.modFile = modFile;
        this.basicModInfo = basicModInfo;
    }

    public List<BasicModInfo> getAllBasicInfos(Platform platform) {
        if(basicModInfos != null && modPlatform == platform) return basicModInfos;
        List<BasicModInfo> infos = new ArrayList<>();
        infos.add(basicModInfo);
        try {
            Deque<ModFile> stack = new ArrayDeque<>(modFile.getJarInJars());
            while (!stack.isEmpty()) {
                ModFile innerJar = stack.removeFirst();
                BasicModInfo[] inner = innerJar.getInfo(platform);
                infos.addAll(Arrays.asList(inner));
                stack.addAll(innerJar.getJarInJars());
            }
        } catch (RuntimeException e) {
            Log.e("ContainedModInfo", "Failed to parse jar-in-jars of mod " + jarFile.getName(), e);
        }
        basicModInfos = infos;
        modPlatform = platform;
        return infos;
    }
}
