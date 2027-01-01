package git.artdeell.mojo.fragments.modding;

import android.content.Context;
import android.net.Uri;
import android.util.Log;
import android.view.View;
import android.widget.Button;
import android.widget.ImageButton;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;

import com.kdt.mcgui.ProgressLayout;

import org.apache.commons.io.IOUtils;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.List;

import git.artdeell.mojo.MojoApplication;
import git.artdeell.mojo.R;
import git.artdeell.mojo.Tools;
import git.artdeell.mojo.contracts.OpenDocumentWithExtension;
import git.artdeell.mojo.modding.PlatformMetadata;
import git.artdeell.mojo.modding.modmanager.DependencyChecker;
import git.artdeell.mojo.modding.modmanager.ModInfo;
import git.artdeell.mojo.modding.modmanager.ModScanner;
import git.artdeell.mojo.modding.modplatforms.ModItemAdapter;
import git.artdeell.mojo.modding.modplatforms.api.ModInstaller;
import git.artdeell.mojo.modding.modplatforms.models.SearchFilters;
import git.artdeell.mojo.utils.FileUtils;
import me.andreasmelone.basicmodinfoparser.platform.Platform;

public class ModSearchFragment extends BaseSearchFragment {

    public static final String TAG = "ModSearchFragment";

    @Override
    protected int getSearchHint() {
        return R.string.hint_search_mods;
    }

    @Override
    protected int getNoResultsString() {
        return R.string.mod_manager_search_mod_no_result;
    }

    @Override
    protected int getErrorString() {
        return R.string.mod_manager_search_mod_error;
    }

    @Override
    protected void prepareFilters(SearchFilters filters) {
        filters.isModpack = false;
        if(instance == null || instance.moddingData == null) return;
        filters.mcVersion = instance.moddingData.gameVersion;
        filters.modLoader = PlatformMetadata.loaderName(instance.moddingData.platform);
    }

    private void importMod(String fileName, Uri modUri, Context context) {
        File modsFolder = new File(instance.getGameDirectory(), "mods");
        FileUtils.ensureDirectorySilently(modsFolder);
        try (InputStream inputStream = context.getContentResolver().openInputStream(modUri);
             OutputStream outputStream = new FileOutputStream(new File(modsFolder, fileName))){
            if(inputStream == null) throw new IOException("Failed to open mod input stream");
            IOUtils.copy(inputStream, outputStream);
        }catch (IOException e) {
            Tools.showErrorRemote(e);
            return;
        }
        postInstallCheck();
        Tools.runOnUiThread(() -> onModInstalled(context));
    }

    private void postInstallCheck() {
        ProgressLayout.setProgress(ProgressLayout.MOD_DEP, 0, R.string.mod_manager_deps_checking);
        try {
            File modsDir = new File(instance.getGameDirectory(), "mods");
            // TODO: Might be better to handoff scanned mod list from mod manager fragment. Somehow.
            List<ModInfo> modInfos = ModScanner.findMods(modsDir, instance.moddingData.platform, instance.moddingData.gameVersion);
            if(modInfos == null) return;
            // TODO: THIS IS HELLA SLOW!!! FOR NOW
            DependencyChecker.Result result = new DependencyChecker(modInfos, instance.moddingData).check();
            if(result.hasMissingDeps()) DependencyChecker.Result.showReport(result);
        } catch (RuntimeException e) {
            Log.e("ModSearchFragment", "Failed to check mod dependencies", e);
        } finally {
            ProgressLayout.clearProgress(ProgressLayout.MOD_DEP);
        }
    }

    private final ActivityResultLauncher<Object> mModImportLauncher =
            registerForActivityResult(new OpenDocumentWithExtension("jar"), (data)->{
                if(data == null) return;
                Context context = getContext();
                if(context == null) return;
                String fileName = Tools.getFileName(context, data);
                MojoApplication.sExecutorService.execute(() -> importMod(fileName, data, context));
            });

    @Override
    protected void setupImportButton(Button button) {
        button.setText(R.string.mod_manager_local_install);
        button.setOnClickListener(v -> mModImportLauncher.launch(null));
    }

    @Override
    protected void setupFilterButton(ImageButton button) {
        button.setVisibility(View.GONE);
    }

    @Override
    protected ModItemAdapter.ModInstallHandler createInstallHandler() {
        return ((context, detail, version) -> {
            try {
                ModInstaller.install(context, instance, moddingApi, detail, version, f -> onModInstalled(context));
            } catch (IOException e) {
                Tools.showError(context, e);
            }
        });
    }

    private void onModInstalled(Context context) {
        Toast.makeText(context, R.string.mod_manager_install_toast_success,
                Toast.LENGTH_SHORT).show();
    }

}
