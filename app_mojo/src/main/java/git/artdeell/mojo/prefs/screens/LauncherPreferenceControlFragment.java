package git.artdeell.mojo.prefs.screens;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Bundle;

import androidx.preference.PreferenceCategory;

import git.artdeell.mojo.R;
import git.artdeell.mojo.Tools;
import git.artdeell.mojo.prefs.CustomSeekBarPreference;
import git.artdeell.mojo.prefs.LauncherPreferences;

public class LauncherPreferenceControlFragment extends LauncherPreferenceFragment {
    private boolean mGyroAvailable = false;
    private String pendingCursorShape;
    private final androidx.activity.result.ActivityResultLauncher<Object> cursorPicker =
            registerForActivityResult(new git.artdeell.mojo.contracts.OpenDocumentWithExtension("png"), uri -> {
                if (uri == null || !isAdded() || !git.artdeell.mojo.input.cursor.CursorSettings.valid(pendingCursorShape)) return;
                final String shape = pendingCursorShape;
                final Context context = requireContext().getApplicationContext();
                git.artdeell.mojo.MojoApplication.sExecutorService.execute(() -> {
                    try {
                        git.artdeell.mojo.input.cursor.CursorSettings.importPng(context, shape, uri);
                        Tools.runOnUiThread(() -> { if (isAdded()) android.widget.Toast.makeText(requireContext(), R.string.cursor_import_done, android.widget.Toast.LENGTH_LONG).show(); });
                    } catch (Exception e) {
                        Tools.runOnUiThread(() -> { if (isAdded()) android.widget.Toast.makeText(requireContext(), R.string.cursor_import_error, android.widget.Toast.LENGTH_LONG).show(); });
                    }
                });
            });
    @Override public void onSaveInstanceState(@androidx.annotation.NonNull Bundle out) {
        out.putString("pending_cursor_shape", pendingCursorShape);
        super.onSaveInstanceState(out);
    }
    private void configureCursor(String shape, CharSequence title) {
        new androidx.appcompat.app.AlertDialog.Builder(requireContext()).setTitle(title)
                .setItems(new String[]{getString(R.string.cursor_choose_image), getString(R.string.cursor_set_hotspot), getString(R.string.cursor_reset)}, (dialog, choice) -> {
                    if (choice == 0) { pendingCursorShape = shape; cursorPicker.launch(null); }
                    else if (choice == 1) editHotspot(shape);
                    else git.artdeell.mojo.input.cursor.CursorSettings.reset(requireContext(), shape);
                }).setNegativeButton(android.R.string.cancel, null).show();
    }
    private void editHotspot(String shape) {
        android.graphics.Bitmap image = git.artdeell.mojo.input.cursor.CursorSettings.load(requireContext(), shape);
        if (image == null) { android.widget.Toast.makeText(requireContext(), R.string.cursor_choose_first, android.widget.Toast.LENGTH_LONG).show(); return; }
        git.artdeell.mojo.input.cursor.HotspotView preview = new git.artdeell.mojo.input.cursor.HotspotView(requireContext(), image,
                git.artdeell.mojo.input.cursor.CursorSettings.hotspot(shape, "x"), git.artdeell.mojo.input.cursor.CursorSettings.hotspot(shape, "y"));
        new androidx.appcompat.app.AlertDialog.Builder(requireContext()).setTitle(R.string.cursor_hotspot_help).setView(preview)
                .setPositiveButton(android.R.string.ok, (dialog, which) -> git.artdeell.mojo.input.cursor.CursorSettings.setHotspot(shape, preview.getHotX(), preview.getHotY()))
                .setNegativeButton(android.R.string.cancel, null).setOnDismissListener(dialog -> image.recycle()).show();
    }
    @Override
    public void onCreatePreferences(Bundle b, String str) {
        // Get values
        int longPressTrigger = LauncherPreferences.PREF_LONGPRESS_TRIGGER;
        int prefButtonSize = (int) LauncherPreferences.PREF_BUTTONSIZE;
        int mouseScale = (int) (LauncherPreferences.PREF_MOUSESCALE * 100);
        int gyroSampleRate = LauncherPreferences.PREF_GYRO_SAMPLE_RATE;
        float mouseSpeed = LauncherPreferences.PREF_MOUSESPEED;
        float gyroSpeed = LauncherPreferences.PREF_GYRO_SENSITIVITY;
        float joystickDeadzone = LauncherPreferences.PREF_DEADZONE_SCALE;


        //Triggers a write for some reason which resets the value
        addPreferencesFromResource(R.xml.pref_control);
        if (b != null) pendingCursorShape = b.getString("pending_cursor_shape");
        for (String shape : git.artdeell.mojo.input.cursor.CursorSettings.SHAPES) {
            androidx.preference.Preference preference = requirePreference("cursor_" + shape);
            preference.setOnPreferenceClickListener(p -> { configureCursor(shape, p.getTitle()); return true; });
        }

        CustomSeekBarPreference seek2 = requirePreference("timeLongPressTrigger",
                CustomSeekBarPreference.class);
        seek2.setValue(longPressTrigger);
        seek2.setSuffix(" ms");

        CustomSeekBarPreference seek3 = requirePreference("buttonscale",
                CustomSeekBarPreference.class);
        seek3.setValue(prefButtonSize);
        seek3.setSuffix(" %");

        CustomSeekBarPreference seek4 = requirePreference("mousescale",
                CustomSeekBarPreference.class);
        seek4.setValue(mouseScale);
        seek4.setSuffix(" %");

        CustomSeekBarPreference seek6 = requirePreference("mousespeed",
                CustomSeekBarPreference.class);
        seek6.setValue((int)(mouseSpeed *100f));
        seek6.setSuffix(" %");

        CustomSeekBarPreference deadzoneSeek = requirePreference("gamepad_deadzone_scale",
                CustomSeekBarPreference.class);
        deadzoneSeek.setValue((int) (joystickDeadzone * 100f));
        deadzoneSeek.setSuffix(" %");

        CustomSeekBarPreference buttonTransparency = requirePreference("buttonTransparency",
                CustomSeekBarPreference.class);
        buttonTransparency.setValue(LauncherPreferences.PREF_BUTTON_TRANSPARENCY);
        buttonTransparency.setSuffix(" %");


        Context context = getContext();
        if(context != null) {
            mGyroAvailable = Tools.deviceSupportsGyro(context);
        }
        PreferenceCategory gyroCategory =  requirePreference("gyroCategory",
                PreferenceCategory.class);
        gyroCategory.setVisible(mGyroAvailable);

        CustomSeekBarPreference gyroSensitivitySeek = requirePreference("gyroSensitivity",
                CustomSeekBarPreference.class);
        gyroSensitivitySeek.setValue((int) (gyroSpeed*100f));
        gyroSensitivitySeek.setSuffix(" %");

        CustomSeekBarPreference gyroSampleRateSeek = requirePreference("gyroSampleRate",
                CustomSeekBarPreference.class);
        gyroSampleRateSeek.setValue(gyroSampleRate);
        gyroSampleRateSeek.setSuffix(" ms");
        computeVisibility();
    }

    @Override
    public void onSharedPreferenceChanged(SharedPreferences p, String s) {
        super.onSharedPreferenceChanged(p, s);
        computeVisibility();
    }

    private void computeVisibility(){
        requirePreference("timeLongPressTrigger").setVisible(!LauncherPreferences.PREF_DISABLE_GESTURES);
        requirePreference("gyroSensitivity").setVisible(LauncherPreferences.PREF_ENABLE_GYRO);
        requirePreference("gyroSampleRate").setVisible(LauncherPreferences.PREF_ENABLE_GYRO);
        requirePreference("gyroInvertX").setVisible(LauncherPreferences.PREF_ENABLE_GYRO);
        requirePreference("gyroInvertY").setVisible(LauncherPreferences.PREF_ENABLE_GYRO);
        requirePreference("gyroSmoothing").setVisible(LauncherPreferences.PREF_ENABLE_GYRO);
    }

}
