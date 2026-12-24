package git.artdeell.mojo.fragments;

import android.os.Bundle;
import android.content.Intent;
import android.database.Cursor;
import android.net.Uri;
import android.provider.OpenableColumns;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Spinner;
import android.widget.AdapterView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.Fragment;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.HashMap;
import java.util.Locale;

import git.artdeell.mojo.MojoApplication;
import git.artdeell.mojo.R;
import git.artdeell.mojo.Tools;
import git.artdeell.mojo.instances.Instance;
import git.artdeell.mojo.instances.Instances;
import git.artdeell.mojo.modding.browser.ProjectResultsAdapter;
import git.artdeell.mojo.modding.browser.ProfileCompatibility;
import git.artdeell.mojo.modding.browser.CompatibilityPolicy;
import git.artdeell.mojo.modding.browser.CurseForgeSettings;
import android.view.LayoutInflater;
import android.view.ViewGroup;

/** Searches Modrinth and installs a selected download into the active profile. */
public class ModsDownloadFragment extends Fragment {
    public static final String TAG = "ModsDownloadFragment";
    private int requestId;
    private int offset;
    private String activeQuery = "";
    private String activeVersion = "";
    private static final int PAGE_SIZE = 30;
    private static final String[] TYPES = {"mod", "resourcepack", "shader"};
    private static final String[] FOLDERS = {"mods", "resourcepacks", "shaderpacks"};

    private ProfileCompatibility importProfile;
    private int importType;
    private final ActivityResultLauncher<String[]> importFile = registerForActivityResult(
            new ActivityResultContracts.OpenDocument(), uri -> {
                if (uri != null) installLocalFile(uri);
            });

    public ModsDownloadFragment() { super(R.layout.fragment_mods_download); }

    private void installLocalFile(Uri uri) {
        View view = getView();
        ProfileCompatibility profile = importProfile;
        int type = importType;
        if (view == null || profile == null || !profile.sameProfile(ProfileCompatibility.resolve(Instances.loadSelectedInstance()))) {
            if (view != null) status(view, getString(R.string.profile_changed));
            return;
        }
        String name = null;
        try (Cursor cursor = requireContext().getContentResolver().query(uri, new String[]{OpenableColumns.DISPLAY_NAME}, null, null, null)) {
            if (cursor != null && cursor.moveToFirst()) name = cursor.getString(0);
        } catch (Exception ignored) { }
        if (name == null || !name.equals(new File(name).getName()) || name.contains("\\") ||
                !name.toLowerCase(Locale.ROOT).endsWith(type == 0 ? ".jar" : ".zip")) {
            status(view, getString(R.string.manual_file_invalid)); return;
        }
        final String filename = name;
        final android.content.Context context = requireContext().getApplicationContext();
        new AlertDialog.Builder(requireContext()).setTitle(R.string.mods_confirm_title)
                .setMessage(getString(R.string.manual_import_confirm, filename, profile.profileVersion, profile.gameVersion, profile.loader))
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(R.string.mods_install, (dialog, which) -> {
                    if (!profile.sameProfile(ProfileCompatibility.resolve(Instances.loadSelectedInstance()))) { status(view, getString(R.string.profile_changed)); return; }
                    File directory = new File(profile.directory, FOLDERS[type]);
                    status(view, getString(R.string.mods_installing));
                    MojoApplication.sExecutorService.execute(() -> {
                        File temp = null;
                        try {
                            if (!directory.isDirectory() && !directory.mkdirs()) throw new IOException("Cannot create destination folder");
                            File target = new File(directory, filename);
                            if (target.exists()) throw new IOException("A file with this name already exists");
                            temp = File.createTempFile("mod-import-", ".tmp", directory);
                            try (InputStream input = context.getContentResolver().openInputStream(uri); FileOutputStream output = new FileOutputStream(temp)) {
                                if (input == null) throw new IOException("Cannot open selected file");
                                byte[] buffer = new byte[16384]; int count; long total = 0;
                                while ((count = input.read(buffer)) != -1) {
                                    total += count;
                                    if (total > 200L * 1024 * 1024) throw new IOException("File is too large");
                                    output.write(buffer, 0, count);
                                }
                            }
                            synchronized (ModsDownloadFragment.class) {
                                if (target.exists() || !temp.renameTo(target)) throw new IOException("Cannot save file");
                            }
                            status(view, context.getString(R.string.mods_installed, filename));
                        } catch (Exception e) {
                            status(view, context.getString(R.string.mods_install_error, e.getMessage()));
                        } finally { if (temp != null) temp.delete(); }
                    });
                }).show();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        EditText query = view.findViewById(R.id.mods_query);
        Spinner sources = view.findViewById(R.id.download_source);
        ArrayAdapter<String> sourceAdapter = new ArrayAdapter<>(requireContext(), android.R.layout.simple_spinner_item, new String[]{"Modrinth", "CurseForge"});
        sourceAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        sources.setAdapter(sourceAdapter);
        sources.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override public void onItemSelected(AdapterView<?> parent, View item, int position, long id) { search(view, query.getText().toString()); }
            @Override public void onNothingSelected(AdapterView<?> parent) { }
        });
        view.findViewById(R.id.curseforge_website).setOnClickListener(v -> {
            Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse("https://www.curseforge.com/minecraft"));
            try { startActivity(intent); }
            catch (android.content.ActivityNotFoundException e) { status(view, getString(R.string.manual_browser_missing)); }
        });
        view.findViewById(R.id.import_downloaded_file).setOnClickListener(v -> {
            ProfileCompatibility profile = ProfileCompatibility.resolve(Instances.loadSelectedInstance());
            int type = ((Spinner) view.findViewById(R.id.download_type)).getSelectedItemPosition();
            if (profile == null || type < 0 || type >= FOLDERS.length) { status(view, getString(R.string.profile_compatibility_unknown)); return; }
            importProfile = profile;
            importType = type;
            importFile.launch(new String[]{"*/*"});
        });
        view.findViewById(R.id.curseforge_key).setOnClickListener(v -> {
            EditText input = new EditText(requireContext());
            input.setSingleLine(true);
            input.setInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD);
            new AlertDialog.Builder(requireContext()).setTitle(R.string.curseforge_key_title)
                    .setMessage(R.string.curseforge_key_help).setView(input)
                    .setNegativeButton(android.R.string.cancel, null)
                    .setPositiveButton(android.R.string.ok, (dialog, which) -> {
                        CurseForgeSettings.setKey(requireContext(), input.getText().toString());
                        if (sources.getSelectedItemPosition() == 1) search(view, query.getText().toString());
                    }).show();
        });
        view.findViewById(R.id.download_previous).setOnClickListener(v -> {
            offset = Math.max(0, offset - PAGE_SIZE);
            searchPage(view);
        });
        view.findViewById(R.id.download_next).setOnClickListener(v -> {
            offset += PAGE_SIZE;
            searchPage(view);
        });
        view.findViewById(R.id.mods_search).setOnClickListener(v -> search(view, query.getText().toString()));
        query.setOnEditorActionListener((v, action, event) -> {
            if (action != EditorInfo.IME_ACTION_SEARCH) return false;
            search(view, query.getText().toString());
            return true;
        });
        EditText versionInput = view.findViewById(R.id.download_game_version);
        ProfileCompatibility selected = ProfileCompatibility.resolve(Instances.loadSelectedInstance());
        if (selected != null && selected.gameVersion != null) versionInput.setText(selected.gameVersion);
        ((TextView) view.findViewById(R.id.download_profile_summary)).setText(selected != null && selected.gameVersion != null
                ? getString(R.string.profile_compatibility_summary, selected.profileVersion, selected.gameVersion, selected.loader)
                : getString(R.string.profile_compatibility_unknown));
        versionInput.setOnEditorActionListener((v, action, event) -> {
            if (action != EditorInfo.IME_ACTION_SEARCH && action != EditorInfo.IME_ACTION_DONE) return false;
            search(view, query.getText().toString());
            return true;
        });
        Spinner types = view.findViewById(R.id.download_type);
        ArrayAdapter<CharSequence> typesAdapter = ArrayAdapter.createFromResource(requireContext(), R.array.download_types, android.R.layout.simple_spinner_item);
        typesAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        types.setAdapter(typesAdapter);
        int[] categoryButtons = {R.id.download_mods, R.id.download_resources, R.id.download_shaders};
        for (int i = 0; i < categoryButtons.length; i++) {
            final int index = i;
            view.findViewById(categoryButtons[i]).setOnClickListener(v -> {
                if (types.getSelectedItemPosition() == index) search(view, query.getText().toString());
                else types.setSelection(index);
            });
        }
        view.findViewById(R.id.installed_mods_button).setOnClickListener(v ->
                Tools.swapFragment(requireActivity(), InstalledModsFragment.class, InstalledModsFragment.TAG, null));
        view.findViewById(R.id.download_modpacks).setOnClickListener(v ->
                Tools.swapFragment(requireActivity(), SearchModFragment.class, SearchModFragment.TAG, null));
        types.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override public void onItemSelected(AdapterView<?> parent, View item, int position, long id) {
                for (int i = 0; i < categoryButtons.length; i++) {
                    view.findViewById(categoryButtons[i]).setAlpha(i == position ? 1f : 0.65f);
                }
                search(view, query.getText().toString());
            }
            @Override public void onNothingSelected(AdapterView<?> parent) { }
        });
    }

    private void status(View view, String text) {
        Tools.runOnUiThread(() -> {
            if (getView() == view) ((TextView) view.findViewById(R.id.mods_status)).setText(text);
        });
    }

    private HttpURLConnection open(String address) throws IOException {
        URL url = new URL(address);
        if (!"https".equals(url.getProtocol()) ||
                !("api.modrinth.com".equals(url.getHost()) || "cdn.modrinth.com".equals(url.getHost()) || "api.curseforge.com".equals(url.getHost()) || "edge.forgecdn.net".equals(url.getHost()) || "media.forgecdn.net".equals(url.getHost()) || "mediafilez.forgecdn.net".equals(url.getHost())))
            throw new IOException("Unexpected download host");
        HttpURLConnection connection = (HttpURLConnection) url.openConnection();
        connection.setInstanceFollowRedirects(false);
        connection.setConnectTimeout(15000);
        connection.setReadTimeout(30000);
        connection.setRequestProperty("User-Agent", "MojoLauncher-ModBrowser/1.0");
        if ("api.curseforge.com".equals(url.getHost())) {
            String key = CurseForgeSettings.key(requireContext().getApplicationContext());
            if (key.isEmpty()) throw new IOException(getString(R.string.curseforge_key_required));
            connection.setRequestProperty("x-api-key", key);
        }
        if (connection.getResponseCode() != 200) {
            int code = connection.getResponseCode();
            connection.disconnect();
            throw new IOException("HTTP " + code);
        }
        return connection;
    }

    private JsonElement json(String address) throws IOException {
        HttpURLConnection connection = open(address);
        try (InputStreamReader reader = new InputStreamReader(connection.getInputStream(), "UTF-8")) {
            return Tools.GLOBAL_GSON.fromJson(reader, JsonElement.class);
        } finally { connection.disconnect(); }
    }

    private void search(View view, String query) {
        offset = 0;
        activeQuery = query;
        activeVersion = ((EditText) view.findViewById(R.id.download_game_version)).getText().toString().trim();
        searchPage(view);
    }

    private void searchPage(View view) {
        final int pageOffset = offset;
        final String query = activeQuery;
        final String version = activeVersion;
        view.findViewById(R.id.download_previous).setEnabled(false);
        view.findViewById(R.id.download_next).setEnabled(false);
        final int request = ++requestId;
        final int type = ((Spinner) view.findViewById(R.id.download_type)).getSelectedItemPosition();
        if (type < 0 || type >= TYPES.length) return;
        if (((Spinner) view.findViewById(R.id.download_source)).getSelectedItemPosition() == 1) {
            searchCurseForge(view, query, version, pageOffset, request, type); return;
        }
        status(view, getString(R.string.mods_loading));
        ((ListView) view.findViewById(R.id.mods_results)).setAdapter(null);
        MojoApplication.sExecutorService.execute(() -> {
            try {
                JsonArray facets = new JsonArray();
                JsonArray typeFacet = new JsonArray();
                typeFacet.add("project_type:" + TYPES[type]);
                facets.add(typeFacet);
                if (!version.isEmpty()) {
                    JsonArray versionFacet = new JsonArray();
                    versionFacet.add("versions:" + version);
                    facets.add(versionFacet);
                }
                String address = "https://api.modrinth.com/v2/search?limit=" + PAGE_SIZE + "&offset=" + pageOffset + "&facets=" +
                        URLEncoder.encode(facets.toString(), "UTF-8") + "&query=" + URLEncoder.encode(query, "UTF-8");
                JsonObject response = json(address).getAsJsonObject();
                JsonArray hits = response.getAsJsonArray("hits");
                int total = response.get("total_hits").getAsInt();
                List<ProjectResultsAdapter.Project> projects = new ArrayList<>();
                for (JsonElement hit : hits) {
                    JsonObject item = hit.getAsJsonObject();
                    String iconUrl = item.has("icon_url") && !item.get("icon_url").isJsonNull() ? item.get("icon_url").getAsString() : null;
                    projects.add(new ProjectResultsAdapter.Project(item.get("project_id").getAsString(),
                            item.get("title").getAsString(), item.get("description").getAsString(), iconUrl));
                }
                Tools.runOnUiThread(() -> {
                    if (getView() != view || request != requestId) return;
                    ListView list = view.findViewById(R.id.mods_results);
                    list.setAdapter(new ProjectResultsAdapter(requireContext(), projects));
                    list.setOnItemClickListener((parent, row, position, id) -> versions(view, projects.get(position).id, type));
                    ((TextView) view.findViewById(R.id.mods_status)).setText(projects.isEmpty()
                            ? getString(R.string.mods_empty) : getString(R.string.download_page, pageOffset + 1, pageOffset + projects.size(), total));
                    view.findViewById(R.id.download_previous).setEnabled(pageOffset > 0);
                    view.findViewById(R.id.download_next).setEnabled(pageOffset + projects.size() < total);
                });
            } catch (Exception e) {
                Tools.runOnUiThread(() -> {
                    if (getView() == view && request == requestId) {
                        ((TextView) view.findViewById(R.id.mods_status)).setText(getString(R.string.mods_error, e.getMessage()));
                        view.findViewById(R.id.download_previous).setEnabled(pageOffset > 0);
                    }
                });
            }
        });
    }

    private void searchCurseForge(View view, String query, String version, int pageOffset, int request, int type) {
        status(view, getString(R.string.mods_loading));
        ((ListView) view.findViewById(R.id.mods_results)).setAdapter(null);
        MojoApplication.sExecutorService.execute(() -> {
            try {
                int[] classes = {6, 12, 6552};
                String url = "https://api.curseforge.com/v1/mods/search?gameId=432&classId=" + classes[type] + "&pageSize=" + PAGE_SIZE + "&index=" + pageOffset + "&searchFilter=" + URLEncoder.encode(query, "UTF-8") + (version.isEmpty() ? "" : "&gameVersion=" + URLEncoder.encode(version, "UTF-8"));
                JsonObject response = json(url).getAsJsonObject();
                JsonArray data = response.getAsJsonArray("data");
                List<ProjectResultsAdapter.Project> projects = new ArrayList<>();
                for (JsonElement entry : data) {
                    JsonObject item = entry.getAsJsonObject();
                    JsonObject logo = item.has("logo") && item.get("logo").isJsonObject() ? item.getAsJsonObject("logo") : null;
                    projects.add(new ProjectResultsAdapter.Project(item.get("id").getAsString(), jsonString(item, "name", "Unknown"), jsonString(item, "summary", ""), logo == null ? null : jsonString(logo, "thumbnailUrl", null)));
                }
                int total = response.getAsJsonObject("pagination").get("totalCount").getAsInt();
                Tools.runOnUiThread(() -> {
                    if (getView() != view || request != requestId) return;
                    ListView list = view.findViewById(R.id.mods_results);
                    list.setAdapter(new ProjectResultsAdapter(requireContext(), projects));
                    list.setOnItemClickListener((parent, row, position, id) -> curseVersions(view, projects.get(position).id, type));
                    ((TextView) view.findViewById(R.id.mods_status)).setText(projects.isEmpty() ? getString(R.string.mods_empty) : getString(R.string.download_page, pageOffset + 1, pageOffset + projects.size(), total));
                    view.findViewById(R.id.download_previous).setEnabled(pageOffset > 0);
                    view.findViewById(R.id.download_next).setEnabled(pageOffset + data.size() < total);
                });
            } catch (Exception e) { status(view, getString(R.string.mods_error, e.getMessage())); }
        });
    }

    private void curseVersions(View view, String projectId, int type) {
        final ProfileCompatibility profile = ProfileCompatibility.resolve(Instances.loadSelectedInstance());
        if (profile == null || profile.gameVersion == null || (type == 0 && profile.loader.equals("unknown"))) { status(view, getString(R.string.profile_compatibility_unknown)); return; }
        if (type == 0 && profile.loader.equals("vanilla")) { status(view, getString(R.string.profile_vanilla_mods)); return; }
        if (!projectId.matches("[0-9]+")) return;
        final int request = ++requestId;
        status(view, getString(R.string.mods_loading));
        MojoApplication.sExecutorService.execute(() -> {
            try {
                String url = "https://api.curseforge.com/v1/mods/" + projectId + "/files?pageSize=50&gameVersion=" + URLEncoder.encode(profile.gameVersion, "UTF-8");
                JsonArray data = json(url).getAsJsonObject().getAsJsonArray("data");
                List<JsonObject> choices = new ArrayList<>();
                List<String> names = new ArrayList<>();
                for (JsonElement entry : data) {
                    JsonObject item = entry.getAsJsonObject();
                    if (item.has("isServerPack") && !item.get("isServerPack").isJsonNull() && item.get("isServerPack").getAsBoolean()) continue;
                    List<String> versions = strings(item.getAsJsonArray("gameVersions"));
                    if (!versions.contains(profile.gameVersion)) continue;
                    if (type == 0) {
                        boolean matching = false;
                        for (String v : versions) if (v.equalsIgnoreCase(profile.loader)) matching = true;
                        if (!matching) continue;
                    }
                    String name = jsonString(item, "fileName", ""), download = jsonString(item, "downloadUrl", ""), sha1 = null;
                    JsonArray hashes = item.getAsJsonArray("hashes");
                    if (hashes != null) for (JsonElement hash : hashes) {
                        JsonObject h = hash.getAsJsonObject();
                        if (h.has("algo") && h.get("algo").getAsInt() == 1) sha1 = jsonString(h, "value", null);
                    }
                    if (download.isEmpty() || sha1 == null || !sha1.matches("[0-9a-fA-F]{40}") || !name.toLowerCase(Locale.ROOT).endsWith(type == 0 ? ".jar" : ".zip")) continue;
                    JsonObject f = new JsonObject(); f.addProperty("filename", name); f.addProperty("url", download);
                    JsonObject h = new JsonObject(); h.addProperty("sha1", sha1); f.add("hashes", h);
                    choices.add(f); names.add(jsonString(item, "displayName", name));
                }
                Tools.runOnUiThread(() -> {
                    if (getView() != view || request != requestId) return;
                    if (!profile.sameProfile(ProfileCompatibility.resolve(Instances.loadSelectedInstance()))) { status(view, getString(R.string.profile_changed)); return; }
                    if (choices.isEmpty()) { status(view, getString(R.string.profile_no_match) + " (CurseForge files without an authorized download URL or checksum cannot be installed automatically.)"); return; }
                    status(view, "");
                    new AlertDialog.Builder(requireContext()).setTitle(R.string.mods_choose_version)
                            .setItems(names.toArray(new String[0]), (dialog, which) -> confirmInstall(view, choices.get(which), type, getString(R.string.curseforge_dependencies_manual), profile))
                            .setNegativeButton(android.R.string.cancel, null).show();
                });
            } catch (Exception e) { status(view, getString(R.string.mods_error, e.getMessage())); }
        });
    }

    private static List<String> strings(JsonArray array) {
        List<String> result = new ArrayList<>();
        if (array != null) for (JsonElement item : array) if (item.isJsonPrimitive() && item.getAsJsonPrimitive().isString()) result.add(item.getAsString());
        return result;
    }

    private static String jsonString(JsonObject object, String key, String fallback) {
        JsonElement item = object.get(key);
        return item != null && item.isJsonPrimitive() && item.getAsJsonPrimitive().isString() ? item.getAsString() : fallback;
    }

    private void versions(View view, String projectId, int type) {
        if (((Spinner) view.findViewById(R.id.download_source)).getSelectedItemPosition() == 1) {
            curseVersions(view, projectId, type); return;
        }
        final ProfileCompatibility profile = ProfileCompatibility.resolve(Instances.loadSelectedInstance());
        if (profile == null || profile.gameVersion == null || (type == 0 && profile.loader.equals("unknown"))) {
            status(view, getString(R.string.profile_compatibility_unknown)); return;
        }
        if (type == 0 && profile.loader.equals("vanilla")) { status(view, getString(R.string.profile_vanilla_mods)); return; }
        final int request = ++requestId;
        status(view, getString(R.string.mods_loading));
        MojoApplication.sExecutorService.execute(() -> {
            try {
                JsonArray gameVersions = new JsonArray(); gameVersions.add(profile.gameVersion);
                String address = "https://api.modrinth.com/v2/project/" + URLEncoder.encode(projectId, "UTF-8")
                        + "/version?game_versions=" + URLEncoder.encode(gameVersions.toString(), "UTF-8");
                JsonArray versions = json(address).getAsJsonArray();
                List<JsonObject> matched = new ArrayList<>();
                for (JsonElement element : versions) {
                    if (!element.isJsonObject()) continue;
                    JsonObject version = element.getAsJsonObject();
                    if (!CompatibilityPolicy.matches(type, profile.gameVersion, profile.loader,
                            strings(version.getAsJsonArray("game_versions")), strings(version.getAsJsonArray("loaders")))) continue;
                    if (primaryFile(version, type) != null) matched.add(version);
                }
                matched.sort((a, b) -> {
                    boolean aRelease = "release".equals(jsonString(a, "version_type", ""));
                    boolean bRelease = "release".equals(jsonString(b, "version_type", ""));
                    if (aRelease != bRelease) return aRelease ? -1 : 1;
                    return jsonString(b, "date_published", "").compareTo(jsonString(a, "date_published", ""));
                });
                Tools.runOnUiThread(() -> {
                    if (getView() != view || request != requestId) return;
                    if (!profile.sameProfile(ProfileCompatibility.resolve(Instances.loadSelectedInstance()))) { status(view, getString(R.string.profile_changed)); return; }
                    ((TextView) view.findViewById(R.id.mods_status)).setText("");
                    if (matched.isEmpty()) { status(view, getString(R.string.profile_no_match)); return; }
                    ArrayAdapter<JsonObject> adapter = new ArrayAdapter<JsonObject>(requireContext(), R.layout.item_compatible_version, matched) {
                        @Override public View getView(int position, View convertView, ViewGroup parent) {
                            View row = convertView == null ? LayoutInflater.from(getContext()).inflate(R.layout.item_compatible_version, parent, false) : convertView;
                            JsonObject item = matched.get(position);
                            String name = jsonString(item, "name", "Version");
                            ((TextView) row.findViewById(R.id.version_card_title)).setText(position == 0 ? getString(R.string.version_recommended, name) : name);
                            ((TextView) row.findViewById(R.id.version_card_detail)).setText(getString(R.string.version_card_detail,
                                    profile.gameVersion, android.text.TextUtils.join(", ", strings(item.getAsJsonArray("loaders"))), jsonString(item, "version_type", "")));
                            return row;
                        }
                    };
                    new AlertDialog.Builder(requireContext()).setTitle(R.string.mods_choose_version)
                            .setAdapter(adapter, (dialog, which) -> loadDependenciesAndConfirm(view, primaryFile(matched.get(which), type), matched.get(which), type, profile))
                            .setNegativeButton(android.R.string.cancel, null).show();
                });
            } catch (Exception e) {
                Tools.runOnUiThread(() -> {
                    if (getView() == view && request == requestId)
                        ((TextView) view.findViewById(R.id.mods_status)).setText(getString(R.string.mods_error, e.getMessage()));
                });
            }
        });
    }

    private static JsonObject primaryFile(JsonObject version, int type) {
        JsonArray candidates = version.getAsJsonArray("files");
        if (candidates == null) return null;
        JsonObject fallback = null;
        int validCount = 0;
        for (JsonElement candidate : candidates) {
            if (!candidate.isJsonObject()) continue;
            JsonObject file = candidate.getAsJsonObject();
            String name = jsonString(file, "filename", "").toLowerCase(Locale.ROOT);
            if (!name.endsWith(type == 0 ? ".jar" : ".zip") || !file.has("url") || !file.has("hashes") || !file.get("hashes").isJsonObject()
                    || !file.getAsJsonObject("hashes").has("sha512")) continue;
            validCount++;
            if (fallback == null) fallback = file;
            if (file.has("primary") && file.get("primary").isJsonPrimitive() && file.get("primary").getAsBoolean()) return file;
        }
        return validCount == 1 ? fallback : null;
    }

    private void loadDependenciesAndConfirm(View view, JsonObject file, JsonObject version, int type, ProfileCompatibility profile) {
        if (!profile.sameProfile(ProfileCompatibility.resolve(Instances.loadSelectedInstance()))) { status(view, getString(R.string.profile_changed)); return; }
        if (type != 0) { confirmInstall(view, file, type, "", profile); return; }
        final int request = ++requestId;
        status(view, getString(R.string.mods_loading_dependencies));
        MojoApplication.sExecutorService.execute(() -> {
            String summary;
            try { summary = dependencySummary(version, view.getResources()); }
            catch (Exception e) { summary = view.getContext().getString(R.string.mods_dependencies_unavailable); }
            final String result = summary;
            Tools.runOnUiThread(() -> {
                if (getView() != view || request != requestId) return;
                ((TextView) view.findViewById(R.id.mods_status)).setText("");
                confirmInstall(view, file, type, result, profile);
            });
        });
    }

    private String dependencySummary(JsonObject version, android.content.res.Resources resources) {
        if (!version.has("dependencies") || !version.get("dependencies").isJsonArray())
            return resources.getString(R.string.mods_dependencies_unavailable);
        JsonArray dependencies = version.getAsJsonArray("dependencies");
        if (dependencies.size() == 0) return resources.getString(R.string.mods_dependencies_none);
        JsonArray ids = new JsonArray();
        for (JsonElement entry : dependencies) {
            if (ids.size() >= 40) break;
            if (!entry.isJsonObject()) continue;
            JsonObject dep = entry.getAsJsonObject();
            if (dep.has("project_id") && !dep.get("project_id").isJsonNull()) ids.add(dep.get("project_id").getAsString());
        }
        Map<String, String> titles = new HashMap<>();
        if (ids.size() > 0) {
            try {
                JsonArray projects = json("https://api.modrinth.com/v2/projects?ids=" + URLEncoder.encode(ids.toString(), "UTF-8")).getAsJsonArray();
                for (JsonElement item : projects) {
                    JsonObject project = item.getAsJsonObject();
                    titles.put(project.get("id").getAsString(), project.get("title").getAsString());
                }
            } catch (Exception ignored) { }
        }
        StringBuilder result = new StringBuilder(resources.getString(R.string.mods_dependencies_heading));
        int count = 0;
        for (JsonElement entry : dependencies) {
            if (count++ >= 40) { result.append("\n…"); break; }
            if (!entry.isJsonObject()) continue;
            JsonObject dep = entry.getAsJsonObject();
            String kind = dep.has("dependency_type") && !dep.get("dependency_type").isJsonNull() ? dep.get("dependency_type").getAsString() : "unknown";
            if (kind.length() > 40) kind = kind.substring(0, 40);
            String projectId = dep.has("project_id") && !dep.get("project_id").isJsonNull() ? dep.get("project_id").getAsString() : null;
            String name = projectId == null ? null : titles.get(projectId);
            if (name == null) name = projectId == null ? "" : "Project " + projectId;
            if (name.isEmpty() && dep.has("file_name") && !dep.get("file_name").isJsonNull()) name = dep.get("file_name").getAsString();
            if (name.isEmpty() && dep.has("version_id") && !dep.get("version_id").isJsonNull()) name = "Version " + dep.get("version_id").getAsString();
            if (name.isEmpty()) name = "Unknown";
            if (name.length() > 120) name = name.substring(0, 120) + "…";
            result.append("\n• ").append(kind).append(": ").append(name);
        }
        result.append("\n\n").append(resources.getString(R.string.mods_dependencies_manual));
        return result.toString();
    }

    private void confirmInstall(View view, JsonObject file, int type, String dependencyInfo, ProfileCompatibility profile) {
        Instance instance = Instances.loadSelectedInstance();
        if (!profile.sameProfile(ProfileCompatibility.resolve(instance))) { status(view, getString(R.string.profile_changed)); return; }
        String filename = file.get("filename").getAsString();
        File destination = new File(instance.getGameDirectory(), FOLDERS[type]);
        new AlertDialog.Builder(requireContext()).setTitle(R.string.mods_confirm_title)
                .setMessage(getString(R.string.profile_install_destination, profile.profileVersion, profile.gameVersion, profile.loader) + "\n\n"
                        + getString(R.string.mods_confirm, filename, FOLDERS[type]) + (type == 2 ? "\n\n" + getString(R.string.shader_engine_warning) : "")
                        + (dependencyInfo.isEmpty() ? "" : "\n\n" + dependencyInfo))
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(R.string.mods_install, (dialog, which) -> {
                    if (!profile.sameProfile(ProfileCompatibility.resolve(Instances.loadSelectedInstance()))) { status(view, getString(R.string.profile_changed)); return; }
                    JsonObject hashes = file.getAsJsonObject("hashes");
                    String hash = hashes.has("sha512") ? hashes.get("sha512").getAsString() : hashes.get("sha1").getAsString();
                    install(view, destination, filename, file.get("url").getAsString(), hash, type);
                })
                .show();
    }

    private void install(View view, File directory, String name, String url, String hash, int type) {
        status(view, getString(R.string.mods_installing));
        MojoApplication.sExecutorService.execute(() -> {
            File temp = null;
            try {
                if (!name.equals(new File(name).getName()) || !(name.toLowerCase(Locale.ROOT).endsWith(type == 0 ? ".jar" : ".zip")))
                    throw new IOException("Invalid mod filename");
                if (!directory.isDirectory() && !directory.mkdirs()) throw new IOException("Cannot create mods folder");
                File target = new File(directory, name);
                if (target.exists()) throw new IOException("A file with this name already exists");
                temp = File.createTempFile("mod-download-", ".tmp", directory);
                HttpURLConnection connection = open(url);
                if (!hash.matches("[0-9a-fA-F]{40}|[0-9a-fA-F]{128}")) throw new IOException("Invalid checksum");
                MessageDigest digest = MessageDigest.getInstance(hash.length() == 40 ? "SHA-1" : "SHA-512");
                try (InputStream input = connection.getInputStream(); FileOutputStream output = new FileOutputStream(temp)) {
                    byte[] buffer = new byte[16384]; int count; long total = 0;
                    while ((count = input.read(buffer)) != -1) {
                        total += count;
                        if (total > 200L * 1024 * 1024) throw new IOException("File is too large");
                        digest.update(buffer, 0, count); output.write(buffer, 0, count);
                    }
                } finally { connection.disconnect(); }
                StringBuilder actual = new StringBuilder();
                for (byte b : digest.digest()) actual.append(String.format(Locale.ROOT, "%02x", b & 0xff));
                if (!actual.toString().equalsIgnoreCase(hash)) throw new IOException("Checksum mismatch");
                synchronized (ModsDownloadFragment.class) {
                    if (target.exists() || !temp.renameTo(target)) throw new IOException("Cannot save mod file");
                }
                status(view, view.getContext().getString(R.string.mods_installed, name));
            } catch (Exception e) {
                status(view, view.getContext().getString(R.string.mods_install_error, e.getMessage()));
            } finally { if (temp != null) temp.delete(); }
        });
    }
}
