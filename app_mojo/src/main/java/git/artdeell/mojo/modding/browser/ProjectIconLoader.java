package git.artdeell.mojo.modding.browser;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.util.LruCache;
import android.widget.ImageView;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.lang.ref.WeakReference;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

import git.artdeell.mojo.R;
import git.artdeell.mojo.Tools;
import git.artdeell.mojo.prefs.LauncherPreferences;

/** Small bounded cache and worker pool for Modrinth project thumbnails. */
public final class ProjectIconLoader {
    private static final int MAX_IMAGE_BYTES = 1024 * 1024;
    private static final LruCache<String, Bitmap> CACHE = new LruCache<String, Bitmap>(4 * 1024 * 1024) {
        @Override protected int sizeOf(String key, Bitmap bitmap) { return bitmap.getByteCount(); }
    };
    private static final ThreadPoolExecutor WORKERS = new ThreadPoolExecutor(2, 2, 30, TimeUnit.SECONDS,
            new ArrayBlockingQueue<>(64), new ThreadPoolExecutor.DiscardPolicy());

    static { WORKERS.allowCoreThreadTimeOut(true); }

    private ProjectIconLoader() { }

    public static void load(ImageView image, String address) {
        image.setTag(address);
        image.setImageResource(R.drawable.orbit_modern_mods);
        if (address == null || address.isEmpty()) return;
        int maxDimension = LauncherPreferences.PREF_LOW_END_MODE ? 64 : 256;
        String cacheKey = address + "#" + maxDimension;
        Bitmap cached = CACHE.get(cacheKey);
        if (cached != null) { image.setImageBitmap(cached); return; }
        WeakReference<ImageView> target = new WeakReference<>(image);
        WORKERS.execute(() -> {
            Bitmap bitmap = download(address, maxDimension);
            if (bitmap == null) return;
            CACHE.put(cacheKey, bitmap);
            Tools.runOnUiThread(() -> {
                ImageView current = target.get();
                if (current != null && address.equals(current.getTag())) current.setImageBitmap(bitmap);
            });
        });
    }

    private static Bitmap download(String address, int maxDimension) {
        HttpURLConnection connection = null;
        try {
            URL url = new URL(address);
            if (!"https".equals(url.getProtocol()) || !("cdn.modrinth.com".equals(url.getHost()) || "media.forgecdn.net".equals(url.getHost()) || "mediafilez.forgecdn.net".equals(url.getHost()))) return null;
            connection = (HttpURLConnection) url.openConnection();
            connection.setInstanceFollowRedirects(false);
            connection.setConnectTimeout(10000);
            connection.setReadTimeout(15000);
            connection.setRequestProperty("User-Agent", "OrbitLauncher-ModBrowser/1.0");
            if (connection.getResponseCode() != 200 || connection.getContentLength() > MAX_IMAGE_BYTES) return null;
            byte[] bytes;
            try (InputStream input = connection.getInputStream(); ByteArrayOutputStream buffer = new ByteArrayOutputStream()) {
                byte[] chunk = new byte[8192]; int read; int total = 0;
                while ((read = input.read(chunk)) != -1) {
                    total += read;
                    if (total > MAX_IMAGE_BYTES) return null;
                    buffer.write(chunk, 0, read);
                }
                bytes = buffer.toByteArray();
            }
            BitmapFactory.Options options = new BitmapFactory.Options();
            options.inJustDecodeBounds = true;
            BitmapFactory.decodeByteArray(bytes, 0, bytes.length, options);
            if (options.outWidth <= 0 || options.outHeight <= 0 || options.outWidth > 8192 || options.outHeight > 8192) return null;
            options.inSampleSize = 1;
            while (options.outWidth / options.inSampleSize > maxDimension || options.outHeight / options.inSampleSize > maxDimension) options.inSampleSize *= 2;
            options.inJustDecodeBounds = false;
            return BitmapFactory.decodeByteArray(bytes, 0, bytes.length, options);
        } catch (IOException | RuntimeException ignored) {
            return null;
        } finally {
            if (connection != null) connection.disconnect();
        }
    }
}
