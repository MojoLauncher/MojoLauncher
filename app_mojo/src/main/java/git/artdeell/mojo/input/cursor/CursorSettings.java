package git.artdeell.mojo.input.cursor;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import git.artdeell.mojo.prefs.LauncherPreferences;

/** Private, bounded cursor images and normalized hotspots. */
public final class CursorSettings {
    public static final String[] SHAPES = {"default", "hand", "text", "crosshair", "vertical"};
    private CursorSettings() { }
    public static boolean valid(String shape) {
        for (String s : SHAPES) if (s.equals(shape)) return true;
        return false;
    }
    private static File file(Context context, String shape) {
        if (!valid(shape)) throw new IllegalArgumentException("Invalid cursor shape");
        return new File(context.getFilesDir(), "orbit-cursor-" + shape + ".png");
    }
    public static Bitmap load(Context context, String shape) {
        if (!valid(shape)) return null;
        BitmapFactory.Options options = new BitmapFactory.Options();
        options.inJustDecodeBounds = true;
        BitmapFactory.decodeFile(file(context, shape).getPath(), options);
        if (options.outWidth < 1 || options.outHeight < 1 || options.outWidth > 256 || options.outHeight > 256) return null;
        return BitmapFactory.decodeFile(file(context, shape).getPath());
    }
    public static void importPng(Context context, String shape, Uri uri) throws IOException {
        BitmapFactory.Options bounds = new BitmapFactory.Options();
        bounds.inJustDecodeBounds = true;
        try (InputStream in = context.getContentResolver().openInputStream(uri)) {
            if (in == null) throw new IOException("Cannot open image");
            BitmapFactory.decodeStream(in, null, bounds);
        }
        if (!"image/png".equals(bounds.outMimeType) || bounds.outWidth < 1 || bounds.outHeight < 1 || bounds.outWidth > 256 || bounds.outHeight > 256)
            throw new IOException("Choose a PNG no larger than 256 by 256 pixels");
        Bitmap bitmap;
        try (InputStream in = context.getContentResolver().openInputStream(uri)) {
            if (in == null) throw new IOException("Cannot open image");
            bitmap = BitmapFactory.decodeStream(in);
        }
        if (bitmap == null || bitmap.getWidth() > 256 || bitmap.getHeight() > 256) throw new IOException("Invalid image");
        File target = file(context, shape);
        File temp = new File(target.getPath() + ".tmp");
        try {
            try (FileOutputStream out = new FileOutputStream(temp)) {
                if (!bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)) throw new IOException("Cannot save cursor");
                out.getFD().sync();
            }
            if (!temp.renameTo(target)) throw new IOException("Cannot replace cursor image");
        } finally {
            bitmap.recycle();
            temp.delete();
        }
        setHotspot(shape, 0f, 0f);
    }
    public static void reset(Context context, String shape) {
        file(context, shape).delete();
        LauncherPreferences.DEFAULT_PREF.edit().remove("cursor_hot_x_" + shape).remove("cursor_hot_y_" + shape).apply();
    }
    public static float hotspot(String shape, String axis) {
        return Math.max(0f, Math.min(1f, LauncherPreferences.DEFAULT_PREF.getFloat("cursor_hot_" + axis + "_" + shape, 0f)));
    }
    public static void setHotspot(String shape, float x, float y) {
        LauncherPreferences.DEFAULT_PREF.edit().putFloat("cursor_hot_x_" + shape, Math.max(0f, Math.min(1f, x)))
                .putFloat("cursor_hot_y_" + shape, Math.max(0f, Math.min(1f, y))).apply();
    }
}
