package git.artdeell.mojo.tekdunya;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.Toast;

import java.io.File;

import git.artdeell.mojo.LauncherActivity;
import git.artdeell.mojo.MissingStorageActivity;
import git.artdeell.mojo.Tools;
import git.artdeell.mojo.prefs.LauncherPreferences;
import git.artdeell.mojo.tasks.AsyncAssetManager;

public class TekDunyaActivity extends Activity {

    private static final String PACK_URL = "https://github/gazzapalastine79/Goglebokgibi/releases/download/1.0/game.zip";
    private static final String PACK_SHA256 = "e99d96771e53f9c414f0f4b1237acc21007897c8db69c8225b4cfec09cf945ed";
    private static final String PACK_VERSION = "1.0";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        int pad = (int) (24 * getResources().getDisplayMetrics().density);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setGravity(Gravity.CENTER);
        root.setPadding(pad, pad, pad, pad);

        EditText nameInput = new EditText(this);
        nameInput.setHint("Oyuncu adı (3-16 karakter)");
        nameInput.setSingleLine(true);
        root.addView(nameInput, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
        ));

        EditText codeInput = new EditText(this);
        codeInput.setHint("Paylaşım kodu");
        codeInput.setSingleLine(true);
        LinearLayout.LayoutParams codeParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
        );
        codeParams.topMargin = pad / 2;
        root.addView(codeInput, codeParams);

        ProgressBar progressBar = new ProgressBar(
                this, null, android.R.attr.progressBarStyleHorizontal
        );
        progressBar.setVisibility(View.GONE);
        LinearLayout.LayoutParams pbParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
        );
        pbParams.topMargin = pad / 2;
        root.addView(progressBar, pbParams);

        Button playButton = new Button(this);
        playButton.setText("OYNA");
        LinearLayout.LayoutParams btnParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
        );
        btnParams.topMargin = pad / 2;
        root.addView(playButton, btnParams);

        setContentView(root);

        playButton.setOnClickListener(v -> {
            String playerName = nameInput.getText().toString().trim();
            String shareCode = codeInput.getText().toString().trim();

            if (!playerName.matches("[A-Za-z0-9_]{3,16}")) {
                Toast.makeText(this, "3-16 karakter arası geçerli bir ad gir", Toast.LENGTH_SHORT).show();
                return;
            }
            if (shareCode.isEmpty()) {
                Toast.makeText(this, "Paylaşım kodunu gir", Toast.LENGTH_SHORT).show();
                return;
            }

            playButton.setEnabled(false);
            progressBar.setVisibility(View.VISIBLE);

            new Thread(() -> {
                try {
                    if (!AccessGate.isCodeAllowed(shareCode)) {
                        runOnUiThread(() -> {
                            progressBar.setVisibility(View.GONE);
                            playButton.setEnabled(true);
                            playButton.setText("OYNA");
                            Toast.makeText(this, "Geçersiz veya kapalı paylaşım kodu", Toast.LENGTH_LONG).show();
                        });
                        return;
                    }

                    File gameDir = new File(getExternalFilesDir(null), "shared_dir");
                    GamePackInstaller.ensureInstalled(
                            PACK_URL,
                            PACK_SHA256,
                            gameDir,
                            PACK_VERSION,
                            (message, percent) -> runOnUiThread(() -> {
                                progressBar.setIndeterminate(false);
                                progressBar.setMax(100);
                                progressBar.setProgress(percent);
                                playButton.setText(message);
                            })
                    );

                    getSharedPreferences("tekdunya_prefs", MODE_PRIVATE)
                            .edit()
                            .putString("player_name", playerName)
                            .putString("forge_version", "1.20.1-forge-47.4.5")
                            .putString("world_folder", "Yeni Dünya")
                            .apply();

                    runOnUiThread(() -> {
                        if (!Tools.checkStorageRoot(this)) {
                            startActivity(new Intent(this, MissingStorageActivity.class));
                            finish();
                            return;
                        }
                        LauncherPreferences.loadPreferences(this);
                        AsyncAssetManager.unpackComponents(this);
                        AsyncAssetManager.unpackSingleFiles(this);

                        Intent next = new Intent(this, LauncherActivity.class);
                        next.putExtra("tekdunya_player", playerName);
                        next.putExtra("tekdunya_version", "1.20.1-forge-47.4.5");
                        next.putExtra("tekdunya_world", "Yeni Dünya");
                        startActivity(next);
                        finish();
                    });
                } catch (Exception e) {
                    runOnUiThread(() -> {
                        progressBar.setVisibility(View.GONE);
                        playButton.setEnabled(true);
                        playButton.setText("OYNA");
                        Toast.makeText(this, "Hata: " + e.getMessage(), Toast.LENGTH_LONG).show();
                    });
                }
            }).start();
        });
    }
}
