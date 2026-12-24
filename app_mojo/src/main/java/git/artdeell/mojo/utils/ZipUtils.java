package git.artdeell.mojo.utils;

import org.apache.commons.io.IOUtils;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.Enumeration;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import java.util.zip.ZipInputStream;

public class ZipUtils {
    /**
     * Gets an InputStream for a given ZIP entry, throwing an IOException if the ZIP entry does not
     * exist.
     * @param zipFile The ZipFile to get the entry from
     * @param entryPath The full path inside of the ZipFile
     * @return The InputStream provided by the ZipFile
     * @throws IOException if the entry was not found
     */
    public static InputStream getEntryStream(ZipFile zipFile, String entryPath) throws IOException{
        ZipEntry entry = zipFile.getEntry(entryPath);
        if(entry == null) throw new IOException("No entry in ZIP file: "+entryPath);
        return zipFile.getInputStream(entry);
    }

    /**
     * Extracts all files in a ZipFile inside of a given directory to a given destination directory
     * How to specify dirName:
     * If you want to extract all files in the ZipFile, specify ""
     * If you want to extract a single directory, specify its full path followed by a trailing /
     * @param zipFile The ZipFile to extract files from
     * @param dirName The directory to extract the files from
     * @param destination The destination directory to extract the files into
     * @throws IOException if it was not possible to create a directory or file extraction failed
     */
    public static void zipExtract(ZipFile zipFile, String dirName, File destination) throws IOException {
        Enumeration<? extends ZipEntry> zipEntries = zipFile.entries();
        long extracted = 0;
        int count = 0;
        while (zipEntries.hasMoreElements()) {
            ZipEntry entry = zipEntries.nextElement();
            String name = entry.getName();
            if (!name.startsWith(dirName) || entry.isDirectory()) continue;
            if (++count > 20000) throw new IOException("Archive contains too many files");
            File target = safeChild(destination, name.substring(dirName.length()));
            FileUtils.ensureParentDirectory(target);
            try (InputStream in = zipFile.getInputStream(entry); OutputStream out = new FileOutputStream(target)) {
                byte[] buffer = new byte[16384]; int n;
                while ((n = in.read(buffer)) != -1) {
                    extracted += n;
                    if (extracted > 1024L * 1024 * 1024) throw new IOException("Archive is too large");
                    out.write(buffer, 0, n);
                }
            }
        }
    }

    /** Reject absolute, traversal and symlink escapes, including sibling-prefix paths. */
    public static File safeChild(File root, String relative) throws IOException {
        if (relative == null || relative.isEmpty() || relative.startsWith("/") || relative.indexOf('\\') >= 0)
            throw new IOException("Invalid archive path");
        File base = root.getCanonicalFile();
        File child = new File(base, relative).getCanonicalFile();
        if (!child.getPath().startsWith(base.getPath() + File.separator)) throw new IOException("Archive path escapes destination");
        return child;
    }

    /**
     * Extract ZipInputStream to destination
     * @param inputStream ZipInputStream
     * @param destination Destination path
     * @throws IOException if file extraction failed
     */
    public static void zipStreamExtract(ZipInputStream inputStream, File destination) throws IOException {
        ZipEntry entry;
        while((entry = inputStream.getNextEntry()) != null) {
            if(entry.isDirectory()) {
                FileUtils.ensureDirectory(new File(destination, entry.getName()));
                continue;
            }
            try(FileOutputStream fs = new FileOutputStream(new File(destination, entry.getName()))) {
                IOUtils.copy(inputStream, fs);
            }
        }
    }
}
