package git.artdeell.mojo.skin;

import android.content.Context;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.util.Base64;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;

/** The official account skin endpoint changes the authenticated account globally. */
public final class SkinService {
    private static final int LIMIT = 1024 * 1024;
    private static final String API = "https://api.minecraftservices.com/minecraft/profile/skins";
    private SkinService() { }
    public static final class Skin {
        public final byte[] png;
        public final boolean slim;
        Skin(byte[] png, boolean slim) { this.png = png; this.slim = slim; }
    }
    private static byte[] readLimited(InputStream input) throws IOException {
        try (InputStream in = input; ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            byte[] buf = new byte[8192]; int n, total = 0;
            while ((n = in.read(buf)) != -1) {
                total += n;
                if (total > LIMIT) throw new IOException("Skin or response is too large (maximum 1 MB).");
                out.write(buf, 0, n);
            }
            return out.toByteArray();
        }
    }
    private static byte[] get(String url) throws IOException {
        HttpURLConnection connection = (HttpURLConnection) new URL(url).openConnection();
        connection.setConnectTimeout(10000); connection.setReadTimeout(20000);
        connection.setInstanceFollowRedirects(false);
        try {
            int code = connection.getResponseCode();
            if (code != 200) throw new IOException("Skin lookup failed (HTTP " + code + "). Check the name and connection.");
            return readLimited(connection.getInputStream());
        } finally { connection.disconnect(); }
    }
    private static JsonObject json(byte[] data) throws IOException {
        try { return JsonParser.parseString(new String(data, StandardCharsets.UTF_8)).getAsJsonObject(); }
        catch (RuntimeException e) { throw new IOException("Invalid profile response.", e); }
    }
    private static Skin validate(byte[] png, boolean slim) throws IOException {
        byte[] magic = {(byte)137,80,78,71,13,10,26,10};
        if (png.length < magic.length) throw new IOException("Select a PNG skin.");
        for (int i = 0; i < magic.length; i++) if (png[i] != magic[i]) throw new IOException("Select a PNG skin.");
        BitmapFactory.Options options = new BitmapFactory.Options(); options.inJustDecodeBounds = true;
        BitmapFactory.decodeByteArray(png, 0, png.length, options);
        if (options.outWidth != 64 || (options.outHeight != 64 && options.outHeight != 32))
            throw new IOException("Skin must be a 64x64 or 64x32 PNG.");
        android.graphics.Bitmap bitmap = BitmapFactory.decodeByteArray(png, 0, png.length);
        if (bitmap == null) throw new IOException("The PNG skin is invalid or damaged.");
        bitmap.recycle();
        return new Skin(png, slim);
    }
    public static Skin fromFile(Context context, Uri uri, boolean slim) throws IOException {
        InputStream input = context.getContentResolver().openInputStream(uri);
        if (input == null) throw new IOException("Cannot open selected file.");
        return validate(readLimited(input), slim);
    }
    public static Skin fromPlayer(String name) throws IOException {
        if (name == null || !name.matches("[A-Za-z0-9_]{1,16}")) throw new IOException("Enter a valid Minecraft player name.");
        JsonObject profile = json(get("https://api.mojang.com/users/profiles/minecraft/" + name));
        try {
            String id = profile.get("id").getAsString();
            if (!id.matches("[a-fA-F0-9]{32}")) throw new IOException("Invalid player profile ID.");
            JsonObject session = json(get("https://sessionserver.mojang.com/session/minecraft/profile/" + id));
            for (com.google.gson.JsonElement element : session.getAsJsonArray("properties")) {
                JsonObject prop = element.getAsJsonObject();
                if (!"textures".equals(prop.get("name").getAsString())) continue;
                byte[] decoded = Base64.decode(prop.get("value").getAsString(), Base64.DEFAULT);
                JsonObject textures = json(decoded).getAsJsonObject("textures");
                JsonObject skin = textures.getAsJsonObject("SKIN");
                if (skin == null) throw new IOException("This player has no custom skin.");
                String url = skin.get("url").getAsString();
                URL parsed = new URL(url);
                if (!("http".equals(parsed.getProtocol()) || "https".equals(parsed.getProtocol())) || !"textures.minecraft.net".equalsIgnoreCase(parsed.getHost()) || parsed.getPort() != -1 || !parsed.getPath().matches("/texture/[a-fA-F0-9]{1,128}") || parsed.getQuery() != null || parsed.getRef() != null)
                    throw new IOException("Untrusted skin URL.");
                JsonObject metadata = skin.getAsJsonObject("metadata");
                boolean slim = metadata != null && metadata.has("model") && "slim".equals(metadata.get("model").getAsString());
                return validate(get("https://textures.minecraft.net" + parsed.getPath()), slim);
            }
            throw new IOException("This player has no custom skin.");
        } catch (RuntimeException e) { throw new IOException("Invalid player profile response.", e); }
    }
    /** Write only the selected player's CustomSkinLoader local file, never game saves. */
    public static void saveLocal(java.io.File gameDirectory, String username, Skin skin) throws IOException {
        if (username == null || !username.matches("[A-Za-z0-9_]{1,16}"))
            throw new IOException("The offline account name must be 1–16 letters, numbers or underscores.");
        java.io.File folder = new java.io.File(gameDirectory, "CustomSkinLoader/LocalSkin/skins");
        if (!folder.isDirectory() && !folder.mkdirs() && !folder.isDirectory())
            throw new IOException("Cannot create the local skin folder.");
        java.io.File target = new java.io.File(folder, username + ".png");
        java.io.File temp = java.io.File.createTempFile("orbit-skin-", ".tmp", folder);
        try {
            try (java.io.FileOutputStream out = new java.io.FileOutputStream(temp)) {
                out.write(skin.png);
                out.getFD().sync();
            }
            try { android.system.Os.rename(temp.getAbsolutePath(), target.getAbsolutePath()); }
            catch (android.system.ErrnoException e) { throw new IOException("Cannot save the local skin.", e); }
        } finally { if (temp.exists()) temp.delete(); }
    }
    public static void upload(String accessToken, Skin skin) throws IOException {
        if (accessToken == null || accessToken.isEmpty() || accessToken.equals("0")) throw new IOException("Sign in with a Microsoft Minecraft account first.");
        String boundary = "OrbitSkin" + java.util.UUID.randomUUID().toString().replace("-", "");
        HttpURLConnection connection = (HttpURLConnection) new URL(API).openConnection();
        connection.setInstanceFollowRedirects(false);
        connection.setConnectTimeout(10000); connection.setReadTimeout(30000);
        connection.setRequestMethod("POST"); connection.setDoOutput(true);
        connection.setRequestProperty("Authorization", "Bearer " + accessToken);
        connection.setRequestProperty("Content-Type", "multipart/form-data; boundary=" + boundary);
        try {
            try (OutputStream out = connection.getOutputStream()) {
                out.write(("--" + boundary + "\r\nContent-Disposition: form-data; name=\"variant\"\r\n\r\n" + (skin.slim ? "slim" : "classic") + "\r\n--" + boundary + "\r\nContent-Disposition: form-data; name=\"file\"; filename=\"skin.png\"\r\nContent-Type: image/png\r\n\r\n").getBytes(StandardCharsets.UTF_8));
                out.write(skin.png);
                out.write(("\r\n--" + boundary + "--\r\n").getBytes(StandardCharsets.UTF_8));
            }
            int code = connection.getResponseCode();
            if (code != 200 && code != 204) throw new IOException("Skin upload failed (HTTP " + code + "). Check your connection or sign in again.");
        } finally { connection.disconnect(); }
    }
}
