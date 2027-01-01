package git.artdeell.mojo.modding.modplatforms.api;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.util.Log;
import android.widget.Toast;

import com.kdt.mcgui.ProgressLayout;

import java.io.File;
import java.io.IOException;
import java.net.MalformedURLException;
import java.net.URL;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import git.artdeell.mojo.MojoApplication;
import git.artdeell.mojo.R;
import git.artdeell.mojo.Tools;
import git.artdeell.mojo.downloader.Downloader;
import git.artdeell.mojo.downloader.TaskMetadata;
import git.artdeell.mojo.instances.Instance;
import git.artdeell.mojo.modding.PlatformMetadata;
import git.artdeell.mojo.modding.modmanager.DependencyChecker;
import git.artdeell.mojo.modding.modmanager.ModInfo;
import git.artdeell.mojo.modding.modmanager.ModScanner;
import git.artdeell.mojo.modding.modplatforms.models.ModDependency;
import git.artdeell.mojo.modding.modplatforms.models.ModDetail;
import git.artdeell.mojo.modding.modplatforms.models.ModDownload;
import git.artdeell.mojo.modding.modplatforms.models.SearchFilters;
import git.artdeell.mojo.tasks.mojson.mirrors.DownloadMirror;
import git.artdeell.mojo.utils.FileUtils;
import git.artdeell.mojo.utils.lifecycle.ContextExecutor;
import git.artdeell.mojo.utils.lifecycle.ContextExecutorTask;
import kotlinx.coroutines.internal.ArrayQueue;

public class ModInstaller {
    public interface Callback {
        void onInstalled(File mod);
    }
    // TODO: Do we even need this?
    static class ModsDownloader extends Downloader {
        ModsDownloader() {
            super(ProgressLayout.MOD_INSTALL);
        }

        void download(ArrayList<TaskMetadata> tasks) throws IOException, InterruptedException {
            runDownloads(tasks);
        }
    }

    private static List<ModDownload> resolveDependencies(ModdingApi api, ModDetail detail, ModDownload root, SearchFilters filters) {
        List<ModDownload> resolved = new ArrayList<>();
        Set<String> visited = new HashSet<>();
        visited.add(detail.id.toLowerCase(Locale.ROOT));
        visited.add(root.versionId.toLowerCase(Locale.ROOT));
        Deque<ModDownload> queue = new ArrayDeque<>();
        queue.add(root);
        int iter = 0;
        while (!queue.isEmpty() && iter < 64) {
            ModDownload current = queue.poll();
            if(current == null) continue;
            iter++;
            if (current.deps == null) continue;
            for (ModDependency dependency : current.deps) {
                String key = dependency.projectId != null ? dependency.projectId : dependency.versionId;
                if(key == null) continue; // Not handling that
                key = key.toLowerCase(Locale.ROOT);
                if (!visited.add(key)) continue;
                ModDownload depDownload = api.resolveDependency(detail, dependency, filters);
                if (depDownload == null) {
                    Log.e("ModInstaller", "Unable to resolve dependency " + dependency);
                    continue;
                }
                if (depDownload.versionId != null) {
                    visited.add(depDownload.versionName.toLowerCase(Locale.ROOT));
                }
                resolved.add(depDownload);
                queue.add(depDownload);
            }
        }
        return resolved;
    }

    public static void install(Context context, Instance to, ModdingApi api, ModDetail detail, int versionIndex, Callback callback) throws IOException {
        if(detail == null || detail.isModpack) {
            Log.e("ModInstaller", "Cannot install mod: null or modpack");
            return;
        }
        if(detail.downloads == null || detail.downloads.length < 1) {
            throw new IllegalArgumentException("Corrupted mod details");
        }
        if(versionIndex < 0 || versionIndex >=  detail.downloads.length) {
            throw new IllegalArgumentException("Incorrect mod version");
        }

        ModDownload downloader = detail.downloads[versionIndex];
        File modsDir = new File(to.getGameDirectory(), "mods");
        FileUtils.ensureDirectory(modsDir);
        if(downloader.fileName == null) {
            throw new IllegalArgumentException("Installing mods without fileName isn't supported yet");
        }
        String fileName = FileUtils.escapeFileName(downloader.fileName);
        File target = new File(modsDir, fileName);
        ProgressLayout.setProgress(ProgressLayout.MOD_INSTALL, 0, R.string.mod_manager_deps_resolving);

        MojoApplication.sExecutorService.execute(() -> {
            SearchFilters sf = new SearchFilters();
            sf.mcVersion = to.moddingData.gameVersion;
            sf.modLoader = PlatformMetadata.loaderName(to.moddingData.platform);
            List<ModDownload> deps = resolveDependencies(api, detail, downloader, sf);
            if(deps.isEmpty()) startDownload(context, to, modsDir, target, downloader, deps, callback);
            else notifyAndInstall(context, to, modsDir, target, downloader, deps, callback);
        });
    }

    private static void notifyAndInstall(Context context, Instance t, File modsDir, File target, ModDownload root, List<ModDownload> deps, Callback callback) {
        StringBuilder sb = new StringBuilder();
        for(int idx = 0; idx < deps.size(); idx++) {
            if(idx > 0) sb.append('\n');
            ModDownload dep = deps.get(idx);
            sb.append(dep.fileName != null ? dep.fileName : dep.versionName);
        }
        ContextExecutor.execute(new ContextExecutorTask() {
            @Override
            public void executeWithApplication(Context context) {
                Toast.makeText(context, context.getString(R.string.mod_manager_deps_modapi_installing, deps.size()), Toast.LENGTH_LONG).show();
                startDownload(context, t, modsDir, target, root, deps, callback);
            }

            @Override
            public void executeWithActivity(Activity activity) {
                new AlertDialog.Builder(activity)
                        .setTitle(R.string.mod_manager_deps_modapi_title)
                        .setMessage(activity.getString(R.string.mod_manager_deps_modapi_message, deps.size(), sb.toString()))
                        .setPositiveButton(android.R.string.ok, (d, w) -> startDownload(context, t, modsDir, target, root, deps, callback))
                        .setNegativeButton(android.R.string.cancel, (d,w) -> ProgressLayout.clearProgress(ProgressLayout.MOD_INSTALL))
                        .setOnCancelListener(d -> ProgressLayout.clearProgress(ProgressLayout.MOD_INSTALL))
                        .show();
            }
        });
    }
    private static void startDownload(Context context, Instance to, File modsDir, File target, ModDownload root, List<ModDownload> deps, Callback callback) {
        MojoApplication.sExecutorService.execute(() -> performInstall(context, to, modsDir, target, root, deps, callback));
    }

    private static void performInstall(Context context, Instance to, File modsDir, File target, ModDownload root, List<ModDownload> deps, Callback callback) {
        try {
            LinkedHashMap<String, TaskMetadata> tasksByPath = new LinkedHashMap<>();
            addDownloadTask(tasksByPath, modsDir, root);
            for(ModDownload dep : deps) {
                addDownloadTask(tasksByPath, modsDir, dep);
            }
            ProgressLayout.setProgress(ProgressLayout.MOD_INSTALL, 0, R.string.global_waiting);
            ArrayList<TaskMetadata> tasks = new ArrayList<>(tasksByPath.values());
            new ModsDownloader().download(tasks);

            ProgressLayout.setProgress(ProgressLayout.MOD_INSTALL, 0, R.string.mod_manager_deps_checking);
            List<ModInfo> modInfos = ModScanner.findMods(modsDir, to.moddingData.platform, to.moddingData.gameVersion);
            if(modInfos != null) {
                DependencyChecker.Result result = new DependencyChecker(modInfos, to.moddingData).checkAndDisable();
                if(result.hasMissingDeps()) DependencyChecker.Result.showReport(result);
            }
        } catch (InterruptedException | IOException e) {
            Log.e("ModInstaller", "Unable to install mod", e);
            Tools.showErrorRemote(e);
        } finally {
            ProgressLayout.clearProgress(ProgressLayout.MOD_INSTALL);
        }
    }

    private static void addDownloadTask(Map<String, TaskMetadata> tasksByPath, File modsDir, ModDownload download) throws MalformedURLException {
        String fileName = FileUtils.escapeFileName(download.fileName);
        File target = new File(modsDir, fileName);
        String targetPath = target.getAbsolutePath();
        if(tasksByPath.containsKey(targetPath)) return;
        File disabledTarget = new File(modsDir, fileName + ".disabled");
        if(disabledTarget.exists() && !target.exists()) disabledTarget.renameTo(target);
        tasksByPath.put(targetPath, new TaskMetadata(target, new URL(download.versionUrl), download.fileSize > 0 ? download.fileSize : -1, download.versionHash, DownloadMirror.DOWNLOAD_CLASS_NONE));
    }
}
