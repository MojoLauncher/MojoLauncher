package git.artdeell.mojo.tekdunya;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;

public final class AccessGate {
    private static final String ACCESS_URL =
        "https://raw.githubusercontent.com/gazzapalastine79/tekdunya/v3_openjdk/erisim.json";


    public static boolean isCodeAllowed(String inputCode) throws Exception {
        String cleanCode = inputCode == null ? "" : inputCode.trim();
        if (cleanCode.isEmpty()) return false;

        HttpURLConnection conn = (HttpURLConnection) new URL(ACCESS_URL).openConnection();
        conn.setConnectTimeout(10000);
        conn.setReadTimeout(10000);
        conn.setUseCaches(false);

        int status = conn.getResponseCode();
        if (status < 200 || status >= 300) {
            throw new Exception("Erişim listesi okunamadı (HTTP " + status + ")");
        }

        StringBuilder body = new StringBuilder();
        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(conn.getInputStream(), StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                body.append(line);
            }
        } finally {
            conn.disconnect();
        }

        JSONObject json = new JSONObject(body.toString());
        if (!json.optBoolean("aktif", false)) return false;

        JSONArray codes = json.optJSONArray("kodlar");
        if (codes == null) return false;

        for (int i = 0; i < codes.length(); i++) {
            if (cleanCode.equals(codes.optString(i, "").trim())) {
                return true;
            }
        }
        return false;
    }
}
