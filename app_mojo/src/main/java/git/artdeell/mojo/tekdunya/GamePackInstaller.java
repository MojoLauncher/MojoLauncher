
package git.artdeell.mojo.tekdunya;


import java.io.BufferedInputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.security.MessageDigest;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

public class GamePackInstaller {

    public interface ProgressListener {
        void onStatus(String message, int percent);
    }

    public static void ensureInstalled(
            String downloadUrl,
            String expectedSha256,
            File gameDir,
            String versionTag,
            ProgressListener listener
    ) throws Exception {
        File marker = new File(gameDir, ".pack_" + versionTag);
        if (marker.exists()) {
            return;
        }

        File cacheDir = gameDir.getParentFile();
        if (cacheDir != null && !cacheDir.exists()) {
            cacheDir.mkdirs();
        }
        File tempZip = new File(cacheDir, "game_download.zip");

        downloadWithRedirects(downloadUrl, tempZip, listener);

        listener.onStatus("Dosya doğrulanıyor...", 100);
        String actualHash = computeSha256(tempZip);
        String normalizedExpected = expectedSha256.replace("sha256:", "").trim().toLowerCase();
        if (!normalizedExpected.isEmpty() && !actualHash.equals(normalizedExpected)) {
            tempZip.delete();
            throw new SecurityException("SHA-256 eşleşmedi.");
        }

        listener.onStatus("Oyun dosyaları açılıyor...", 100);
        unzip(tempZip, gameDir);
        tempZip.delete();

        if (!gameDir.exists()) {
            gameDir.mkdirs();
        }
        marker.createNewFile();
    }

    private static void downloadWithRedirects(
            String startUrl,
            File targetFile,
            ProgressListener listener
    ) throws Exception {
        String currentUrl = startUrl;
        HttpURLConnection conn = null;

        for (int i = 0; i < 6; i++) {
            conn = (HttpURLConnection) new URL(currentUrl).openConnection();
            conn.setInstanceFollowRedirects(false);
            conn.setConnectTimeout(15000);
            conn.setReadTimeout(30000);
            conn.setRequestProperty("User-Agent", "tekdunya-launcher");

            int code = conn.getResponseCode();
            if (code == HttpURLConnection.HTTP_MOVED_PERM
                    || code == HttpURLConnection.HTTP_MOVED_TEMP
                    || code == HttpURLConnection.HTTP_SEE_OTHER
                    || code == 307
                    || code == 308) {
                String next = conn.getHeaderField("Location");
                conn.disconnect();
                if (next == null || next.isEmpty()) {
                    throw new IllegalStateException("Yönlendirme adresi boş döndü.");
                }
                currentUrl = next;
                continue;
            }
            break;
        }

        if (conn == null || conn.getResponseCode() != HttpURLConnection.HTTP_OK) {
            int status = conn != null ? conn.getResponseCode() : -1;
            if (conn != null) conn.disconnect();
            throw new IllegalStateException("İndirme başarısız (HTTP " + status + ")");
        }

        long totalBytes = conn.getContentLengthLong();
        try (InputStream is = new BufferedInputStream(conn.getInputStream());
             FileOutputStream fos = new FileOutputStream(targetFile)) {
            byte[] buffer = new byte[16384];
            long downloaded = 0;
            int lastPercent = -1;
            int len;
            while ((len = is.read(buffer)) > 0) {
                fos.write(buffer, 0, len);
                downloaded += len;
                if (totalBytes > 0) {
                    int percent = (int) ((downloaded * 100L) / totalBytes);
                    if (percent != lastPercent) {
                        lastPercent = percent;
                        listener.onStatus("Paket indiriliyor: %" + percent, percent);
                    }
                }
            }
        } finally {
            conn.disconnect();
        }
    }

    private static String computeSha256(File file) throws Exception {
        MessageDigest digest = MessageDigest.getInstance("SHA-256");
        try (InputStream is = new FileInputStream(file)) {
            byte[] buffer = new byte[16384];
            int len;
            while ((len = is.read(buffer)) > 0) {
                digest.update(buffer, 0, len);
            }
        }
        byte[] hash = digest.digest();
        StringBuilder hex = new StringBuilder(hash.length * 2);
        for (byte b : hash) {
            hex.append(String.format("%02x", b));
        }
        return hex.toString();
    }

    private static void unzip(File zipFile, File targetDir) throws Exception {
        String canonicalTarget = targetDir.getCanonicalPath() + File.separator;
        try (InputStream is = new BufferedInputStream(new FileInputStream(zipFile));
             ZipInputStream zis = new ZipInputStream(is)) {
            ZipEntry entry;
            byte[] buffer = new byte[16384];
            while ((entry = zis.getNextEntry()) != null) {
                String entryName = entry.getName();
                if (entryName.endsWith("/session.lock") || entryName.equals("session.lock")) {
                    zis.closeEntry();
                    continue;
                }
                File outFile = new File(targetDir, entryName);
                if (!outFile.getCanonicalPath().startsWith(canonicalTarget)) {
                    throw new SecurityException("Geçersiz arşiv yolu: " + entryName);
                }
                if (entry.isDirectory()) {
                    outFile.mkdirs();
                } else {
                    File parent = outFile.getParentFile();
                    if (parent != null) parent.mkdirs();
                    try (FileOutputStream fos = new FileOutputStream(outFile)) {
                        int len;
                        while ((len = zis.read(buffer)) > 0) {
                            fos.write(buffer, 0, len);
                        }
                    }
                }
                zis.closeEntry();
            }
        }
    }
}
