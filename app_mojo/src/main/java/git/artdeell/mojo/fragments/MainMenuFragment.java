package git.artdeell.mojo.fragments;

import static git.artdeell.mojo.Tools.openPath;
import static git.artdeell.mojo.Tools.shareLog;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.ImageButton;
import android.widget.Toast;
import android.widget.TextView;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AlertDialog;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.kdt.mcgui.ProgressLayout;
import com.kdt.mcgui.mcVersionSpinner;

import git.artdeell.mojo.CustomControlsActivity;
import git.artdeell.mojo.R;
import git.artdeell.mojo.LauncherActivity;
import git.artdeell.mojo.prefs.screens.SettingsWorkspaceFragment;
import git.artdeell.mojo.prefs.LauncherPreferences;

import git.artdeell.mojo.Tools;
import git.artdeell.mojo.contracts.OpenDocumentWithExtension;
import git.artdeell.mojo.extra.ExtraConstants;
import git.artdeell.mojo.extra.ExtraCore;
import git.artdeell.mojo.instances.Instance;
import git.artdeell.mojo.instances.Instances;
import git.artdeell.mojo.utils.FileUtils;

import java.io.File;

public class MainMenuFragment extends Fragment {
    public static final String TAG = "MainMenuFragment";

    private mcVersionSpinner mVersionSpinner;

    private final ActivityResultLauncher<Object> mModInstallerLauncher =
            registerForActivityResult(new OpenDocumentWithExtension("jar"), (data)->{
                if(data != null) Tools.launchModInstaller(requireContext(), data);
            });

    private final ActivityResultLauncher<String[]> mBackgroundPicker = registerForActivityResult(
            new ActivityResultContracts.OpenDocument(), uri -> {
                if (uri == null) return;
                try {
                    requireContext().getContentResolver().takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION);
                    LauncherPreferences.DEFAULT_PREF.edit().putString("launcher_video_background", uri.toString()).apply();
                    ((LauncherActivity) requireActivity()).applyLauncherBackground();
                } catch (SecurityException | IllegalArgumentException e) {
                    Toast.makeText(requireContext(), R.string.launcher_video_error, Toast.LENGTH_LONG).show();
                }
            });

    public MainMenuFragment(){
        super(R.layout.fragment_launcher);
    }

    private void applyPanelOpacity(View view) {
        if ("orbit_panel".equals(view.getTag()) && view.getBackground() != null) {
            int percent = Math.max(15, Math.min(100, LauncherPreferences.DEFAULT_PREF.getInt("launcher_panel_opacity", 80)));
            view.getBackground().mutate().setAlpha(Math.round(percent * 255f / 100f));
        }
        if (view instanceof android.view.ViewGroup) {
            android.view.ViewGroup group = (android.view.ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) applyPanelOpacity(group.getChildAt(i));
        }
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        applyPanelOpacity(view);
        Button mNewsButton = view.findViewById(R.id.news_button);
        Button mDiscordButton = view.findViewById(R.id.social_media_button);
        Button mCustomControlButton = view.findViewById(R.id.custom_control_button);
        Button mInstallJarButton = view.findViewById(R.id.install_jar_button);
        Button mShareLogsButton = view.findViewById(R.id.share_logs_button);
        Button mOpenDirectoryButton = view.findViewById(R.id.open_files_button);

        ImageButton mEditProfileButton = view.findViewById(R.id.edit_profile_button);
        Button mPlayButton = view.findViewById(R.id.play_button);
        // MineButton sets its own background at construction; override in both layouts.
        mPlayButton.setBackgroundTintList(null);
        mPlayButton.setBackgroundResource(R.drawable.orbit_play_button);
        mPlayButton.setTextColor(android.graphics.Color.rgb(15, 18, 23));
        mVersionSpinner = view.findViewById(R.id.mc_version_spinner);

        View versionsButton = view.findViewById(R.id.versions_button);
        if (versionsButton != null) {
            View toolsPanel = view.findViewById(R.id.tools_panel);
            view.findViewById(R.id.home_button).setOnClickListener(v -> toolsPanel.setVisibility(View.GONE));
            Instance selected = Instances.loadSelectedInstance();
            ((TextView) view.findViewById(R.id.renderer_summary)).setText(getString(R.string.launcher_renderer_summary,
                    selected == null ? LauncherPreferences.PREF_RENDERER : selected.getLaunchRenderer()));
            ((TextView) view.findViewById(R.id.memory_summary)).setText(getString(R.string.launcher_memory_summary, LauncherPreferences.PREF_RAM_ALLOCATION));
            versionsButton.setOnClickListener(v -> mVersionSpinner.performClick());
            view.findViewById(R.id.mods_button).setOnClickListener(v ->
                    Tools.swapFragment(requireActivity(), ModsDownloadFragment.class, ModsDownloadFragment.TAG, null));
            view.findViewById(R.id.modpacks_button).setOnClickListener(v ->
                    Tools.swapFragment(requireActivity(), SearchModFragment.class, SearchModFragment.TAG, null));
            view.findViewById(R.id.settings_button).setOnClickListener(v ->
                    Tools.swapFragment(requireActivity(), SettingsWorkspaceFragment.class, LauncherActivity.SETTING_FRAGMENT_TAG, null));
            view.findViewById(R.id.tools_button).setOnClickListener(v ->
                    toolsPanel.setVisibility(toolsPanel.getVisibility() == View.VISIBLE ? View.GONE : View.VISIBLE));
        }

        view.findViewById(R.id.background_video_button).setOnClickListener(v ->
                new AlertDialog.Builder(requireContext()).setTitle(R.string.launcher_video_background)
                        .setItems(new String[]{getString(R.string.launcher_video_choose), getString(R.string.launcher_video_remove)}, (dialog, which) -> {
                            if (which == 0) mBackgroundPicker.launch(new String[]{"video/*", "image/*"});
                            else {
                                LauncherPreferences.DEFAULT_PREF.edit().remove("launcher_video_background").apply();
                                ((LauncherActivity) requireActivity()).applyLauncherBackground();
                            }
                        }).setNegativeButton(android.R.string.cancel, null).show());

        mNewsButton.setOnClickListener(v -> Tools.openURL(requireActivity(), Tools.URL_HOME));
        mDiscordButton.setOnClickListener(v -> Tools.openURL(requireActivity(), getString(R.string.social_media_invite)));
        mCustomControlButton.setOnClickListener(v -> startActivity(new Intent(requireContext(), CustomControlsActivity.class)));
        mInstallJarButton.setOnClickListener(v -> runInstallerWithConfirmation());
        mEditProfileButton.setOnClickListener(v -> mVersionSpinner.openProfileEditor(requireActivity()));

        mPlayButton.setOnClickListener(v -> ExtraCore.setValue(ExtraConstants.LAUNCH_GAME, true));

        mShareLogsButton.setOnClickListener((v) -> shareLog(requireContext()));

        mOpenDirectoryButton.setOnClickListener((v)-> openGameDirectory(v.getContext()));


        mNewsButton.setOnLongClickListener((v)->{
            Tools.swapFragment(requireActivity(), GamepadMapperFragment.class, GamepadMapperFragment.TAG, null);
            return true;
        });
    }

    private void openGameDirectory(Context context) {
        Instance instance = Instances.loadSelectedInstance();
        if(instance == null) {
            Toast.makeText(context, R.string.no_instance, Toast.LENGTH_LONG).show();
            return;
        }
        File gameDirectory = instance.getGameDirectory();
        if(FileUtils.ensureDirectorySilently(gameDirectory)) {
            openPath(context, gameDirectory, false);
        }else {
            Toast.makeText(context, R.string.gamedir_open_failed, Toast.LENGTH_LONG).show();
        }
    }

    @Override
    public void onResume() {
        super.onResume();
        ExtraCore.setValue(ExtraConstants.REFRESH_ACCOUNT_SPINNER, true);
    }

    private void runInstallerWithConfirmation() {
        if(!ProgressLayout.ensureNoOngoingTasks(requireContext())) return;
        mModInstallerLauncher.launch(null);
    }
}
