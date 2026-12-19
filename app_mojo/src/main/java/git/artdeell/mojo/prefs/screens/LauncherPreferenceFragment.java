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
    private boolean mSkinSlim;
    private final androidx.activity.result.ActivityResultLauncher<Object> mSkinFile =
            registerForActivityResult(new git.artdeell.mojo.contracts.OpenDocumentWithExtension("png"), uri -> {
                if (uri == null || getContext() == null) return;
                android.content.Context context = requireContext().getApplicationContext();
                loadSkin(() -> git.artdeell.mojo.skin.SkinService.fromFile(context, uri, mSkinSlim));
            });
    private interface SkinLoader { git.artdeell.mojo.skin.SkinService.Skin load() throws java.io.IOException; }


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
        if (b != null) mSkinSlim = b.getBoolean("skin_slim", false);
        addPreferencesFromResource(R.xml.pref_main);
        setupNotificationRequestPreference();
        requirePreference("account_skin").setOnPreferenceClickListener(preference -> {
            showSkinChoices();
            return true;
        });
        requirePreference("auto_performance").setOnPreferenceClickListener(preference -> {
            showPerformanceRecommendation();
            return true;
        });
    }

    @Override
    public void onSaveInstanceState(@NonNull Bundle outState) {
        outState.putBoolean("skin_slim", mSkinSlim);
        super.onSaveInstanceState(outState);
    }

    private void showSkinChoices() {
        git.artdeell.mojo.authenticator.accounts.Account account = git.artdeell.mojo.authenticator.accounts.Accounts.getCurrent();
        if (account == null) {
            new androidx.appcompat.app.AlertDialog.Builder(requireContext()).setMessage(R.string.skin_signin_required)
                    .setPositiveButton(android.R.string.ok, null).show();
            return;
        }
        String[] options = account.authType == git.artdeell.mojo.authenticator.AuthType.ELY_BY
                ? new String[]{getString(R.string.skin_search), getString(R.string.skin_file), getString(R.string.skin_ely_site)}
                : new String[]{getString(R.string.skin_search), getString(R.string.skin_file)};
        new androidx.appcompat.app.AlertDialog.Builder(requireContext()).setTitle(R.string.skin_choices)
                .setItems(options, (dialog, item) -> {
                    if (item == 2) {
                        new androidx.appcompat.app.AlertDialog.Builder(requireContext()).setMessage(R.string.skin_ely_info)
                                .setNegativeButton(android.R.string.cancel, null)
                                .setPositiveButton(android.R.string.ok, (d, w) -> git.artdeell.mojo.Tools.openURL(requireActivity(), "https://ely.by/skins/add"))
                                .show();
                    } else if (item == 0) {
                        android.widget.EditText input = new android.widget.EditText(requireContext());
                        input.setSingleLine(true);
                        input.setHint(R.string.skin_player_name);
                        new androidx.appcompat.app.AlertDialog.Builder(requireContext()).setTitle(R.string.skin_search).setView(input)
                                .setNegativeButton(android.R.string.cancel, null)
                                .setPositiveButton(android.R.string.ok, (d, w) -> {
                                    String name = input.getText().toString().trim();
                                    loadSkin(() -> git.artdeell.mojo.skin.SkinService.fromPlayer(name));
                                }).show();
                    } else {
                        new androidx.appcompat.app.AlertDialog.Builder(requireContext()).setTitle(R.string.skin_model)
                                .setItems(new String[]{getString(R.string.skin_classic), getString(R.string.skin_slim)}, (d, selected) -> {
                                    mSkinSlim = selected == 1;
                                    mSkinFile.launch(null);
                                }).setNegativeButton(android.R.string.cancel, null).show();
                    }
                }).setNegativeButton(android.R.string.cancel, null).show();
    }

    private void loadSkin(SkinLoader loader) {
        git.artdeell.mojo.authenticator.accounts.Account account = git.artdeell.mojo.authenticator.accounts.Accounts.getCurrent();
        if (account == null) {
            if (isAdded()) android.widget.Toast.makeText(requireContext(), R.string.skin_signin_required, android.widget.Toast.LENGTH_LONG).show();
            return;
        }
        android.widget.Toast.makeText(requireContext(), R.string.skin_working, android.widget.Toast.LENGTH_SHORT).show();
        git.artdeell.mojo.MojoApplication.sExecutorService.execute(() -> {
            try {
                git.artdeell.mojo.skin.SkinService.Skin skin = loader.load();
                git.artdeell.mojo.Tools.runOnUiThread(() -> { if (isAdded()) confirmSkin(account, skin); });
            } catch (Exception e) { skinError(e); }
        });
    }

    private void confirmSkin(git.artdeell.mojo.authenticator.accounts.Account account, git.artdeell.mojo.skin.SkinService.Skin skin) {
        android.widget.ImageView image = new android.widget.ImageView(requireContext());
        android.graphics.Bitmap bitmap = android.graphics.BitmapFactory.decodeByteArray(skin.png, 0, skin.png.length);
        image.setImageBitmap(bitmap);
        image.setAdjustViewBounds(true);
        image.setMaxHeight((int) (240 * getResources().getDisplayMetrics().density));
        boolean microsoft = account.authType == git.artdeell.mojo.authenticator.AuthType.MICROSOFT && !account.isLocal();
        git.artdeell.mojo.instances.Instance instance = git.artdeell.mojo.instances.Instances.loadSelectedInstance();
        if (!microsoft && instance == null) {
            android.widget.Toast.makeText(requireContext(), R.string.skin_no_profile, android.widget.Toast.LENGTH_LONG).show();
            return;
        }
        java.io.File directory = instance == null ? null : instance.getGameDirectory();
        String message = microsoft ? getString(R.string.skin_confirm, account.username)
                : getString(R.string.skin_local_confirm, account.username, instance.name);
        new androidx.appcompat.app.AlertDialog.Builder(requireContext()).setTitle(R.string.skin_title)
                .setMessage(message).setView(image)
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(microsoft ? R.string.skin_apply : R.string.skin_local_apply, (d, w) -> {
                    git.artdeell.mojo.authenticator.accounts.Account current = git.artdeell.mojo.authenticator.accounts.Accounts.getCurrent();
                    if (current == null || current.authType != account.authType || !java.util.Objects.equals(account.profileId, current.profileId)
                            || !java.util.Objects.equals(account.username, current.username)) {
                        android.widget.Toast.makeText(requireContext(), R.string.skin_account_changed, android.widget.Toast.LENGTH_LONG).show();
                        return;
                    }
                    if (!microsoft) {
                        git.artdeell.mojo.instances.Instance selected = git.artdeell.mojo.instances.Instances.loadSelectedInstance();
                        if (selected == null || !directory.equals(selected.getGameDirectory())) {
                            android.widget.Toast.makeText(requireContext(), R.string.skin_profile_changed, android.widget.Toast.LENGTH_LONG).show();
                            return;
                        }
                    }
                    android.widget.Toast.makeText(requireContext(), R.string.skin_uploading, android.widget.Toast.LENGTH_SHORT).show();
                    git.artdeell.mojo.MojoApplication.sExecutorService.execute(() -> {
                        try {
                            if (microsoft) git.artdeell.mojo.skin.SkinService.upload(current.accessToken, skin);
                            else git.artdeell.mojo.skin.SkinService.saveLocal(directory, current.username, skin);
                            git.artdeell.mojo.Tools.runOnUiThread(() -> {
                                if (isAdded()) android.widget.Toast.makeText(requireContext(), microsoft ? R.string.skin_success : R.string.skin_local_success, android.widget.Toast.LENGTH_LONG).show();
                            });
                        } catch (Exception e) { skinError(e); }
                    });
                }).show();
    }

    private void skinError(Exception error) {
        String message = error instanceof java.io.IOException ? error.getMessage() : "Could not process the skin.";
        git.artdeell.mojo.Tools.runOnUiThread(() -> {
            if (isAdded()) new androidx.appcompat.app.AlertDialog.Builder(requireContext()).setTitle(R.string.skin_title)
                    .setMessage(message).setPositiveButton(android.R.string.ok, null).show();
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
