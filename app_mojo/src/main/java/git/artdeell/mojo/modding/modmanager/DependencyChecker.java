package git.artdeell.mojo.modding.modmanager;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.util.Log;

import java.io.File;
import java.io.IOException;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import git.artdeell.mojo.R;
import git.artdeell.mojo.Tools;
import git.artdeell.mojo.modding.PlatformMetadata;
import git.artdeell.mojo.utils.FileUtils;
import git.artdeell.mojo.utils.lifecycle.ContextExecutor;
import git.artdeell.mojo.utils.lifecycle.ContextExecutorTask;
import me.andreasmelone.basicmodinfoparser.modfile.ModFile;
import me.andreasmelone.basicmodinfoparser.platform.BasicModInfo;
import me.andreasmelone.basicmodinfoparser.platform.Platform;
import me.andreasmelone.basicmodinfoparser.platform.dependency.Dependency;
import me.andreasmelone.basicmodinfoparser.platform.dependency.PresenceStatus;
import me.andreasmelone.basicmodinfoparser.platform.dependency.ProvidedMod;
import me.andreasmelone.basicmodinfoparser.platform.dependency.fabric.LooseSemanticVersion;
import me.andreasmelone.basicmodinfoparser.platform.dependency.forge.DependencySide;
import me.andreasmelone.basicmodinfoparser.platform.dependency.forge.ForgeDependency;
import me.andreasmelone.basicmodinfoparser.platform.dependency.forge.MavenVersion;
import me.andreasmelone.basicmodinfoparser.platform.dependency.version.Version;
import me.andreasmelone.basicmodinfoparser.platform.dependency.version.VersionRange;
import me.andreasmelone.basicmodinfoparser.platform.modinfo.ProvidesList;
import me.andreasmelone.basicmodinfoparser.platform.modinfo.StandardBasicModInfo;

// Hell on earth
/**
 * A class for checking/resolving mod dependencies
 */
public class DependencyChecker {
    private final List<ModInfo> mods;
    private final PlatformMetadata metadata;
    private final List<BasicModInfo> baseInfos;
    private final Map<ModInfo, List<BasicModInfo>> parsedInfos = new HashMap<>();
    private final Map<ModInfo, List<String>> modProvides = new HashMap<>(); // what dependency ids does the mod provide
    private final Map<ModInfo, List<String>> modDependencies = new HashMap<>(); // what mandatory dependencies does the mod have
    private final Map<String, List<ModInfo>> dependants = new HashMap<>(); // what mods depend on the id
    private final Map<String, List<ModInfo>> providers = new HashMap<>(); // what mods provide the id

    public DependencyChecker(List<ModInfo> mods, PlatformMetadata metadata) {
        this.metadata = metadata;
        this.mods = mods;
        this.baseInfos = buildBaseInfos();
        this.buildIndex();
    }

    // Prepare the dependency graph
    private void buildIndex() {
        for(ModInfo mi : mods) {
            if(!(mi instanceof ContainedModInfo)) continue;
            ContainedModInfo cmi = (ContainedModInfo) mi;
            List<BasicModInfo> infos = cmi.getAllBasicInfos(metadata.platform);
            parsedInfos.put(mi, infos);
            List<String> provides = new ArrayList<>();
            List<String> depends = new ArrayList<>();
            for(BasicModInfo bmi : infos) {
                collectIds(bmi, provides);
                List<Dependency> deps = bmi.getDependencies(); // can this throw an exception?? A: yes it can, but I'm lazy checking it rn
                for(Dependency dep : deps) {
                    if(!dep.isMandatory()) continue;
                    if(dep instanceof ForgeDependency && ((ForgeDependency) dep).getSide() == DependencySide.SERVER) continue;
                    String id = dep.getModId();
                    if(!depends.contains(id)) depends.add(id);
                    List<ModInfo> modDependants = dependants.get(id);
                    if(modDependants == null) {
                        modDependants = new ArrayList<>();
                        dependants.put(id, modDependants);
                    }
                    if(!modDependants.contains(mi)) modDependants.add(mi);
                }
            }
            modProvides.put(mi, provides);
            modDependencies.put(mi, depends);
            for(String id : provides) {
                List<ModInfo> modProviders = providers.get(id);
                if(modProviders == null) {
                    modProviders = new ArrayList<>();
                    providers.put(id, modProviders);
                }
                if(!modProviders.contains(mi)) modProviders.add(mi);
            }
        }
    }

    // Build basic builtin infos (aka Java/MC dependencies so user won't install 1.20.1 mod on 1.21)
    // Note that Java check is essentially unused (and not useful in our context). For now.
    private List<BasicModInfo> buildBaseInfos() {
        List<BasicModInfo> ret = new ArrayList<>();
        ret.add(new StandardBasicModInfo("java", "Java", null, null, Collections.emptyList(), null, metadata.platform));
        ret.add(new StandardBasicModInfo("minecraft", "Minecraft", parseGameVersion(metadata.platform, metadata.gameVersion), null, Collections.emptyList(), null, metadata.platform));
        BasicModInfo loaderInfo = metadata.platform.createLoaderInfo(metadata.modloaderVersion).orElse(null);
        if(loaderInfo == null) {
            // Ok. Falling back to manual
            String loader = getLoader(metadata.platform);
            loaderInfo = new StandardBasicModInfo(loader, loader, null, null, Collections.emptyList(), null, metadata.platform);
        }
        ret.add(loaderInfo);
        collectLoaderInfos(ret);
        return ret;
    }

    private void collectIds(BasicModInfo bmi, List<String> ids) {
        if(Tools.isValidString(bmi.getId())) ids.add(bmi.getId());
        if(!(bmi instanceof ProvidesList)) return;
        List<? extends ProvidedMod<?>> provided = ((ProvidesList<?>) bmi).getProvidedIds();
        if(provided == null) return;
        for(ProvidedMod<?> mod : provided) {
            if(Tools.isValidString(mod.getId())) ids.add(mod.getId());
        }
    }

    // Collect all basic infos from loader jars. Applicable only to fabric/quilt
    // Let me explain why is this needed: fabric(quilt) loader jar provides some extra dependencies such as mixintrace
    // Some mods depend on it, however, we ignored it causing unresolved dependencies (version mismatch or straight up missing mod)
    private void collectLoaderInfos(List<BasicModInfo> infos) {
        String path = null;
        switch(metadata.platform) {
            case FABRIC: path =  "net/fabricmc/fabric-loader/" + metadata.modloaderVersion + "/fabric-loader-" + metadata.modloaderVersion + ".jar"; break;
            case QUILT: path = "org/quiltmc/quilt-loader/" + metadata.modloaderVersion + "/quilt-loader-" + metadata.modloaderVersion + ".jar"; break;
        }
        if(path == null) return;
        File loaderJar = new File(Tools.DIR_HOME_LIBRARY, path);
        if(!loaderJar.isFile()) return;
        try {
            Deque<ModFile> stack = new ArrayDeque<>();
            stack.add(ModFile.create(loaderJar));
            while(!stack.isEmpty()) {
                ModFile mod = stack.removeFirst();
                infos.addAll(Arrays.asList(mod.getInfo(metadata.platform)));
                stack.addAll(mod.getJarInJars());
            }
        } catch (IOException | RuntimeException e) {
            Log.e("DependencyChecker", "Failed to parse loader jar " + loaderJar.getName(), e);
        }
    }

    // Get basic mod info or create if it doesn't exist
    private List<BasicModInfo> getOrCreateInfos(ContainedModInfo cmi) {
        List<BasicModInfo> infos = parsedInfos.get(cmi);
        if(infos == null) {
            infos = cmi.getAllBasicInfos(metadata.platform);
            parsedInfos.put(cmi, infos);
        }
        return infos;
    }

    // Same as the method above but for provides
    private List<String> getOrCreateProvides(ModInfo mi) {
        List<String> ids = modProvides.get(mi);
        if(ids == null&& mi instanceof ContainedModInfo) {
            ids = new ArrayList<>();
            for(BasicModInfo info : getOrCreateInfos((ContainedModInfo) mi)) {
                collectIds(info, ids);
            }
            modProvides.put(mi, ids);
        }
        return ids;
    }

    private void enqueueDepending(ModInfo mi, List<ContainedModInfo> queue) {
        List<String> ids = getOrCreateProvides(mi);
        for(String id : ids) {
            List<ModInfo> deps = dependants.get(id);
            if (deps == null) continue;
            for (ModInfo dependant : deps) {
                if (dependant instanceof ContainedModInfo) queue.add((ContainedModInfo) dependant);
            }
        }
    }

    private boolean isBroken(ModInfo mi, Set<String> lost, Set<ModInfo> removed) {
        List<String> deps = modDependencies.get(mi);
        if(deps == null) return false;
        for(String id : deps) {
            if(!lost.contains(id)) continue;
            if(hasRemainingProvider(id, removed)) continue;
            return true;
        }
        return false;
    }

    private void enqueueDependants(List<String> ids, Deque<ModInfo> queue) {
        for(String id : ids) {
            List<ModInfo> affected = dependants.get(id);
            if(affected != null) queue.addAll(affected);
        }
    }

    private boolean hasRemainingProvider(String id, Set<ModInfo> removed) {
        for(BasicModInfo info : baseInfos) {
            if(id.equalsIgnoreCase(info.getId())) return true;
        }
        List<ModInfo> modProviders = providers.get(id);
        if(modProviders == null) return false;
        for(ModInfo provider : modProviders) {
            if(removed.contains(provider)) continue;
            if(provider.disabled || !mods.contains(provider)) continue;
            return true;
        }
        return false;
    }

    /**
     * Get list of mods that are enabled and depend on the provided mod i.e. mods that will break if it's disabled
     * @param mi provided mod
     * @return list of the currently enabled mods
     */
    public List<ModInfo> getEnabledDependants(ModInfo mi) {
        List<ModInfo> result = new ArrayList<>();
        List<String> targetProvides = getOrCreateProvides(mi);
        if(targetProvides == null) return Collections.emptyList();
        Set<ModInfo> removed = new HashSet<>();
        removed.add(mi);
        Set<String> lostIds = new HashSet<>(targetProvides);
        Deque<ModInfo> queue = new ArrayDeque<>();
        enqueueDependants(targetProvides, queue);
        while(!queue.isEmpty()) {
            ModInfo current = queue.poll();
            if(current == null || current == mi || removed.contains(current) || current.disabled || !mods.contains(current)) continue;
            if(!isBroken(current, lostIds, removed)) continue;
            removed.add(current);
            result.add(current);
            List<String> currentProvides = getOrCreateProvides(current);
            lostIds.addAll(currentProvides);
            enqueueDependants(currentProvides, queue);
        }
        return result;
    }

    private static List<MissingDependency> findMissingDependencies(List<BasicModInfo> modInfos, List<BasicModInfo> availableInfos) {
        Map<String, MissingDependency> modMissing = new LinkedHashMap<>();
        for(BasicModInfo basicModInfo : modInfos) {
            // TODO: check if this can actually throw an exception
            List<Dependency> deps = basicModInfo.getDependencies();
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

    private static void removeInfos(List<BasicModInfo> available, List<BasicModInfo> infos) {
        for(BasicModInfo info : infos) {
            for(int i = 0; i < available.size(); i++) {
                if(available.get(i) == info) {
                    available.remove(i);
                    break;
                }
            }
        }
    }

    /**
     * Scan for mod dependency issues
     * @return result of the scan
     */
    public Result check() {
        List<ContainedModInfo> enabled = new ArrayList<>();
        for (ModInfo mi : mods) {
            if (mi instanceof ContainedModInfo && !mi.disabled) enabled.add((ContainedModInfo) mi);
        }

        Set<ContainedModInfo> active = new LinkedHashSet<>(enabled);
        List<BasicModInfo> available = new ArrayList<>(baseInfos);
        for (ContainedModInfo cmi : enabled) {
            available.addAll(getOrCreateInfos(cmi));
        }

        Map<ModInfo, List<MissingDependency>> missing = new LinkedHashMap<>();
        List<ContainedModInfo> recheck = new ArrayList<>(enabled);

        for (int i = 0; i < recheck.size(); i++) {
            ContainedModInfo cmi = recheck.get(i);
            if (!active.contains(cmi)) continue;
            List<BasicModInfo> infos = getOrCreateInfos(cmi);
            List<MissingDependency> modMissing = findMissingDependencies(infos, available);
            if (modMissing.isEmpty()) continue;
            active.remove(cmi);
            missing.put(cmi, modMissing);
            removeInfos(available, infos);
            enqueueDepending(cmi, recheck);
        }
        return new Result(missing);
    }

    /**
     * Scan for the mod dependency issues and disable all mods that have unresolved dependencies
     * @return result of the scan
     */
    public Result checkAndDisable() {
        Result result = check();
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

    /**
     * A result of the mod dependency scan
     */
    public static class Result {
        private final Map<ModInfo, List<MissingDependency>> missingDependencies;

        public Result(Map<ModInfo, List<MissingDependency>> missingDependencies) {
            this.missingDependencies = missingDependencies;
        }

        /**
         * Whether the result has unresolved dependencies
         * @return boolean
         */
        public boolean hasMissingDeps() {
            return !this.missingDependencies.isEmpty();
        }

        /**
         * Number of mods with unresolved dependencies
         * @return int
         */
        public int getMissingDepAmount(){
            return this.missingDependencies.size();
        }

        /**
         * Build a report of missing dependencies
         * @param context context to fetch strings from
         * @return full user-faceable string containing missing dependencies list
         */
        public String createReport(Context context) {
            StringBuilder sb = new StringBuilder();
            for(Map.Entry<ModInfo, List<MissingDependency>> e : missingDependencies.entrySet()) {
                ModInfo mi = e.getKey();
                sb.append(context.getString(R.string.mod_manager_deps_report_mod, getModName(mi), mi.jarFile.getName())).append('\n');
                for(MissingDependency md : e.getValue()) {
                    String mid = md.dependency.getModId();
                    VersionRange<?> range = md.dependency.getVersionRange();
                    if(md.status == PresenceStatus.VERSION_MISMATCH && range != null)
                        sb.append(context.getString(R.string.mod_manager_deps_report_version_mismatch, mid, range.getStringRepresentation()));
                    else // Assuming it's not present. Well, it won't be in this list if it's present, right?
                        sb.append(context.getString(R.string.mod_manager_deps_report_missing, mid));
                    sb.append('\n');
                }
            }
            sb.append('\n').append(context.getString(R.string.mod_manager_deps_report_suggest));
            return sb.toString();
        }

        /**
         * Show unresolved dependencies report to the user
         * @param result result of the scan to show
         */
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
                            .setTitle(R.string.mod_manager_deps_report_title)
                            .setMessage(result.createReport(activity))
                            .setPositiveButton(android.R.string.ok, null)
                            .show();
                }
            });
        }
    }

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

    // Might be better moved into another place
    /**
     * Disable or enable provided mod
     * @param modInfo mod to disable/enable
     * @param disabled status
     * @return whether the renaming succeeded
     */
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
}
