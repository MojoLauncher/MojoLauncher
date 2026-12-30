package git.artdeell.mojo.modding.modmanager;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.util.Log;
import android.widget.Toast;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import git.artdeell.mojo.R;
import git.artdeell.mojo.modding.PlatformMetadata;
import git.artdeell.mojo.utils.FileUtils;
import git.artdeell.mojo.utils.lifecycle.ContextExecutor;
import git.artdeell.mojo.utils.lifecycle.ContextExecutorTask;
import me.andreasmelone.basicmodinfoparser.modfile.ModFile;
import me.andreasmelone.basicmodinfoparser.platform.BasicModInfo;
import me.andreasmelone.basicmodinfoparser.platform.Platform;
import me.andreasmelone.basicmodinfoparser.platform.dependency.Dependency;
import me.andreasmelone.basicmodinfoparser.platform.dependency.PresenceStatus;
import me.andreasmelone.basicmodinfoparser.platform.dependency.fabric.LooseSemanticVersion;
import me.andreasmelone.basicmodinfoparser.platform.dependency.forge.DependencySide;
import me.andreasmelone.basicmodinfoparser.platform.dependency.forge.ForgeDependency;
import me.andreasmelone.basicmodinfoparser.platform.dependency.forge.MavenVersion;
import me.andreasmelone.basicmodinfoparser.platform.dependency.version.Version;
import me.andreasmelone.basicmodinfoparser.platform.dependency.version.VersionRange;
import me.andreasmelone.basicmodinfoparser.platform.modinfo.StandardBasicModInfo;

public class DependencyChecker {

    private static String getModName(ModInfo mi){
        if(mi instanceof ContainedModInfo) return ((ContainedModInfo) mi).basicModInfo.getName();
        String file = mi.jarFile.getName();
        // Or we can just call double removeExtension. Unsure.
        if(file.endsWith(".disabled")) file = file.substring(0, file.length() - ".disabled".length());
        return FileUtils.removeExtension(file);
    }
    private static Version<?> parseGameVersion(Platform platform, String version) {
        if(platform == Platform.FABRIC || platform == Platform.QUILT) return LooseSemanticVersion.parse(version).orElse(null);
        return MavenVersion.parse(version).orElse(null);
    }
    private static String getLoader(Platform platform) {
        switch(platform) {
            case FABRIC: return "fabricloader";
            case QUILT: return "quilt_loader";
            case NEOFORGE: return "neoforge";
            default: return "forge"; // leftover options are related to forge; change this if new platform is added
        }
    }

    private static List<MissingDependency> findMissingDependencies(ContainedModInfo modInfo, List<BasicModInfo> availableInfos, Platform platform) {
        Map<String, MissingDependency> modMissing = new LinkedHashMap<>();
        for(BasicModInfo basicModInfo : modInfo.getAllBasicInfos(platform)) {
            List<Dependency> deps;
            try {
                deps = basicModInfo.getDependencies();
            } catch (RuntimeException e) {
                Log.e("DependencyChecker", "Failed to find dependencies of mod " + modInfo.jarFile.getName(), e);
                continue;
            }
            for(Dependency dependency : deps) {
                if(!dependency.isMandatory()) continue;
                if(dependency instanceof ForgeDependency && ((ForgeDependency) dependency).getSide() == DependencySide.SERVER) continue;
                PresenceStatus status = dependency.isPresent(availableInfos);
                if(status.isSuccess()) continue;
                VersionRange<?> range = dependency.getVersionRange();
                String key = dependency.getModId().toLowerCase(Locale.ROOT) + "|" + (range != null ? range.getStringRepresentation() : "");
                if(!modMissing.containsKey(key)) modMissing.put(key, new MissingDependency(dependency, status));
            }
        }
        return new ArrayList<>(modMissing.values());
    }


    public static Result check(List<ModInfo> modInfos, PlatformMetadata metadata) {
        List<ContainedModInfo> enabled = new ArrayList<>();
        for(ModInfo mi : modInfos) {
            if(mi instanceof ContainedModInfo && !mi.disabled) enabled.add((ContainedModInfo) mi);
        }
        List<BasicModInfo> baseInfos = new ArrayList<>();
        baseInfos.add(new StandardBasicModInfo("java", "Java", null, null, Collections.emptyList(), null, metadata.platform));
        baseInfos.add(new StandardBasicModInfo("minecraft", "Minecraft", parseGameVersion(metadata.platform, metadata.gameVersion), null, Collections.emptyList(), null, metadata.platform));
        BasicModInfo loaderInfo = metadata.platform.createLoaderInfo(metadata.modloaderVersion).orElse(null);
        if(loaderInfo == null) {
            // Ok. Falling back to manual
            String loader = getLoader(metadata.platform);
            loaderInfo = new StandardBasicModInfo(loader, loader, null, null, Collections.emptyList(), null, metadata.platform);
        }
        baseInfos.add(loaderInfo);
        Map<ModInfo, List<MissingDependency>> missing = new LinkedHashMap<>();
        Set<ContainedModInfo> unavail = new HashSet<>();
        boolean changed;
        // I hope this shit works
        do {
            changed = false;
            List<BasicModInfo> available = new ArrayList<>(baseInfos);
            for(ContainedModInfo modInfo : enabled) {
                if(!unavail.contains(modInfo)) available.addAll(modInfo.getAllBasicInfos(metadata.platform));
            }
            for(ContainedModInfo modInfo : enabled) {
                if(unavail.contains(modInfo)) continue;
                List<MissingDependency> modMissing = findMissingDependencies(modInfo, available, metadata.platform);
                if(!modMissing.isEmpty()) {
                    unavail.add(modInfo);
                    missing.put(modInfo, modMissing);
                    changed = true;
                }
            }
        } while(changed);
        return new Result(missing);
    }
    public static boolean setModDisabled(ModInfo modInfo, boolean disabled) {
        if(modInfo.disabled == disabled) return true;
        String path = modInfo.jarFile.getAbsolutePath();
        String newPath;
        if(disabled) newPath = path + ".disabled";
        else {
            if(!path.endsWith(".jar.disabled")) return false;
            newPath = path.substring(0, path.length() - ".disabled".length());
        }
        File newFile = new File(newPath);
        if(!modInfo.jarFile.renameTo(newFile)) return false;
        modInfo.jarFile = newFile;
        modInfo.disabled = disabled;
        if(modInfo instanceof ContainedModInfo) {
            try {
                ((ContainedModInfo) modInfo).modFile = ModFile.create(newFile);
            } catch (IOException e) {
                Log.e("DependencyChecker", "Unable to reopen mod " + newFile.getName(), e);
            }
        }
        return true;
    }
    public static Result checkAndDisable(List<ModInfo> modInfos, PlatformMetadata metadata) {
        Result result = check(modInfos, metadata);
        for(ModInfo modInfo : result.missingDependencies.keySet()) {
            if(!modInfo.disabled) setModDisabled(modInfo, true);
        }
        return result;
    }
    public static class MissingDependency {
        public final Dependency dependency;
        public final PresenceStatus status;


        public MissingDependency(Dependency dependency, PresenceStatus status) {
            this.dependency = dependency;
            this.status = status;
        }
    }

    public static class Result {
        private final Map<ModInfo, List<MissingDependency>> missingDependencies;

        public Result(Map<ModInfo, List<MissingDependency>> missingDependencies) {
            this.missingDependencies = missingDependencies;
        }

        public boolean hasMissingDeps() {
            return !this.missingDependencies.isEmpty();
        }
        public int getMissingDepAmount(){
            return this.missingDependencies.size();
        }

        /**
         * Build a report of missing dependencies for the current mod
         * @param context context to fetch strings from
         * @return full user-faceable string containing missing dependencies list
         */
        public String createReport(Context context) {
            StringBuilder sb = new StringBuilder();
            for(Map.Entry<ModInfo, List<MissingDependency>> e : missingDependencies.entrySet()) {
                ModInfo mi = e.getKey();
                sb.append(context.getString(R.string.mod_deps_report_mod, getModName(mi), mi.jarFile.getName())).append('\n');
                for(MissingDependency md : e.getValue()) {
                    String mid = md.dependency.getModId();
                    VersionRange<?> range = md.dependency.getVersionRange();
                    if(md.status == PresenceStatus.VERSION_MISMATCH && range != null)
                        sb.append(context.getString(R.string.mod_deps_report_version_mismatch, mid, range.getStringRepresentation()));
                    else // Assuming it's not present. Well, it won't be in this list if it's present, right?
                        sb.append(context.getString(R.string.mod_deps_report_missing, mid));
                    sb.append('\n');
                }
            }
            sb.append('\n').append(context.getString(R.string.mod_deps_report_suggest));
            return sb.toString();
        }
        public static void showReport(Result result) {
            if(!result.hasMissingDeps()) return;
            ContextExecutor.execute(new ContextExecutorTask() {
                @Override
                public void executeWithApplication(Context context) {
                    // TODO: spawn toast
                }

                @Override
                public void executeWithActivity(Activity activity) {
                    new AlertDialog.Builder(activity)
                            .setTitle(R.string.mod_deps_report_title)
                            .setMessage(result.createReport(activity))
                            .setPositiveButton(android.R.string.ok, null)
                            .show();
                }
            });
        }
    }
}
