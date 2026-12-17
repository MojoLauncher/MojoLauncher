package git.artdeell.mojo.prefs.screens;


import android.Manifest;
import android.app.Activity;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Rect;
import android.os.Bundle;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.preference.Preference;
import androidx.preference.PreferenceFragmentCompat;
import androidx.preference.PreferenceScreen;
import androidx.preference.PreferenceGroup;
import androidx.recyclerview.widget.RecyclerView;
import git.artdeell.mojo.prefs.BackButtonPreference;

import git.artdeell.mojo.LauncherActivity;
import git.artdeell.mojo.R;
import git.artdeell.mojo.prefs.LauncherPreferences;

/**
 * Preference for the main screen, any sub-screen should inherit this class for consistent behavior,
 * overriding only onCreatePreferences
 */
public class LauncherPreferenceFragment extends PreferenceFragmentCompat implements SharedPreferences.OnSharedPreferenceChangeListener {
    protected Runnable mVisibilityUpdater = () -> {};

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        boolean workspace = getParentFragment() instanceof SettingsWorkspaceFragment;
        view.setBackgroundColor(workspace ? Color.TRANSPARENT : getResources().getColor(R.color.background_app));
        super.onViewCreated(view, savedInstanceState);
        if (workspace) {
            setDivider(null);
            int padding = (int) (8 * getResources().getDisplayMetrics().density + 0.5f);
            getListView().setPadding(padding, padding, padding, padding);
            getListView().setClipToPadding(false);
            getListView().addItemDecoration(new RecyclerView.ItemDecoration() {
                @Override public void getItemOffsets(@NonNull Rect outRect, @NonNull View item,
                                                      @NonNull RecyclerView parent, @NonNull RecyclerView.State state) {
                    outRect.bottom = padding / 2;
                }
            });
        }
    }

    @NonNull
    @Override
    protected RecyclerView.Adapter<?> onCreateAdapter(@NonNull PreferenceScreen preferenceScreen) {
        if (!(getParentFragment() instanceof SettingsWorkspaceFragment)) return super.onCreateAdapter(preferenceScreen);
        for (int i = 0; i < preferenceScreen.getPreferenceCount(); i++) {
            Preference preference = preferenceScreen.getPreference(i);
            if (preference instanceof BackButtonPreference) preference.setVisible(false);
            if (preference instanceof PreferenceGroup && containsOnlyNavigation((PreferenceGroup) preference)) preference.setVisible(false);
        }
        return new OrbitPreferenceAdapter(preferenceScreen);
    }

    private boolean containsOnlyNavigation(PreferenceGroup group) {
        if (group.getPreferenceCount() == 0) return false;
        for (int i = 0; i < group.getPreferenceCount(); i++) {
            if (group.getPreference(i).getFragment() == null) return false;
        }
        return true;
    }

    @Override
    public void onCreatePreferences(Bundle b, String str) {
        mVisibilityUpdater = this::updateVisibility;
        addPreferencesFromResource(R.xml.pref_main);
        setupNotificationRequestPreference();
        requirePreference("auto_performance").setOnPreferenceClickListener(preference -> {
            showPerformanceRecommendation();
            return true;
        });
    }

    private void showPerformanceRecommendation() {
        android.content.Context context = getContext();
        if (context == null) return;
        git.artdeell.mojo.instances.Instance instance = git.artdeell.mojo.instances.Instances.loadSelectedInstance();
        if (instance == null) {
            android.widget.Toast.makeText(context, R.string.auto_performance_no_profile, android.widget.Toast.LENGTH_LONG).show();
            return;
        }
        int total = git.artdeell.mojo.Tools.getTotalDeviceMemory(context);
        int available = git.artdeell.mojo.Tools.getFreeDeviceMemory(context);
        int heap = git.artdeell.mojo.prefs.HeapAllocationPolicy.recommendedAllocationMb(total, available, !git.artdeell.mojo.Architecture.is32BitsDevice());
        android.util.DisplayMetrics metrics = context.getResources().getDisplayMetrics();
        int side = Math.max(1, Math.min(metrics.widthPixels, metrics.heightPixels));
        int increment = context.getResources().getInteger(R.integer.resolution_seekbar_increment);
        int resolution = Math.min(100, Math.max(50, (int) Math.ceil((72000.0 / side) / increment) * increment));

        // The GLES3 built-in is a sensible modern starting point, not an FPS benchmark.
        // Old compatibility-context versions use GL4ES. Do not guess when metadata is absent.
        String chosen = instance.getLaunchRenderer();
        try {
            git.artdeell.mojo.JVersionList.Version version = git.artdeell.mojo.Tools.getVersionInfo(instance.versionId);
            java.util.Date release = git.artdeell.mojo.utils.DateUtils.getOriginalReleaseDate(version);
            if (release != null) {
                boolean old = git.artdeell.mojo.utils.DateUtils.dateBefore(release, 2021, 3, 9);
                String candidate = old ? git.artdeell.mojo.game.renderer.def.Renderers.GL4ES_RENDERER : git.artdeell.mojo.game.renderer.def.Renderers.LTW_RENDERER;
                git.artdeell.mojo.game.renderer.RenderSpec spec = git.artdeell.mojo.game.renderer.GameRenderer.getKnownRenderer(candidate);
                if (spec != null && spec.compatibleDevice(context)) chosen = candidate;
            }
        } catch (Exception ignored) { /* Keep selected renderer when game metadata is unavailable. */ }
        final String renderer = chosen;
        new androidx.appcompat.app.AlertDialog.Builder(context)
                .setTitle(R.string.auto_performance_title)
                .setMessage(getString(R.string.auto_performance_preview, instance.name, heap, resolution, renderer))
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(android.R.string.ok, (dialog, which) -> {
                    instance.renderer = renderer;
                    instance.jvmArgs = null;
                    try { instance.write(); }
                    catch (java.io.IOException e) { git.artdeell.mojo.Tools.showErrorRemote(e); return; }
                    LauncherPreferences.DEFAULT_PREF.edit().putInt("allocation", heap)
                            .putInt("resolutionRatio", resolution).putString("javaArgs", "")
                            .putBoolean("low_end_mode", total < 4096).apply();
                    LauncherPreferences.loadPreferences(context);
                    android.widget.Toast.makeText(context, R.string.auto_performance_done, android.widget.Toast.LENGTH_LONG).show();
                }).show();
    }

    private void updateVisibility(){
        requirePreference("notification_permission_request").setVisible(!getLauncherActivity().checkForPermission(33, Manifest.permission.POST_NOTIFICATIONS));
    }

    private void setupNotificationRequestPreference() {
        Preference mRequestNotificationPermissionPreference = requirePreference("notification_permission_request");
        Activity activity = getActivity();
        if(activity instanceof LauncherActivity) {
            mRequestNotificationPermissionPreference.setOnPreferenceClickListener(preference -> {
                ((LauncherActivity) activity).askForPermission(33, Manifest.permission.POST_NOTIFICATIONS);
                return true;
            });
        }else{
            mRequestNotificationPermissionPreference.setVisible(false);
        }
        updateVisibility();
    }

    @Override
    public void onResume() {
        super.onResume();
        SharedPreferences sharedPreferences = getPreferenceManager().getSharedPreferences();
        if(sharedPreferences != null) sharedPreferences.registerOnSharedPreferenceChangeListener(this);
        mVisibilityUpdater.run();
    }

    @Override
    public void onPause() {
        SharedPreferences sharedPreferences = getPreferenceManager().getSharedPreferences();
        if(sharedPreferences != null) sharedPreferences.unregisterOnSharedPreferenceChangeListener(this);
        super.onPause();
    }

    @Override
    public void onSharedPreferenceChanged(SharedPreferences p, String s) {
        LauncherPreferences.loadPreferences(getContext());
    }

    protected Preference requirePreference(CharSequence key) {
        Preference preference = findPreference(key);
        if(preference != null) return preference;
        throw new IllegalStateException("Preference "+key+" is null");
    }
    @SuppressWarnings("unchecked")
    protected <T extends Preference> T requirePreference(CharSequence key, Class<T> preferenceClass) {
        Preference preference = requirePreference(key);
        if(preferenceClass.isInstance(preference)) return (T)preference;
        throw new IllegalStateException("Preference "+key+" is not an instance of "+preferenceClass.getSimpleName());
    }
    protected LauncherActivity getLauncherActivity(){
        return ((LauncherActivity) getActivity());
    }
}
