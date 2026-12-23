package git.artdeell.mojo;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.View;
import android.util.Log;
import android.webkit.ConsoleMessage;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceError;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;

/** Nightly-only, local, self-contained startup animation. */
public final class OrbitIntroActivity extends Activity {
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable finishIntro = this::continueToLauncher;
    private WebView webView;
    private long deadline;
    private boolean completed;
    private boolean resumed;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        Log.i("OrbitIntro", "ORBIT_INTRO_STARTED");
        getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_FULLSCREEN
                | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                | View.SYSTEM_UI_FLAG_LAYOUT_STABLE);
        deadline = SystemClock.elapsedRealtime() + 10000; // Fallback if the page cannot finish loading.
        try {
            webView = new WebView(this);
            webView.setBackgroundColor(Color.rgb(3, 8, 13));
            WebSettings settings = webView.getSettings();
            settings.setJavaScriptEnabled(true);
            settings.setMediaPlaybackRequiresUserGesture(false);
            settings.setBlockNetworkLoads(true);
            settings.setAllowContentAccess(false);
            settings.setAllowFileAccess(true); // Only bundled file:///android_asset content is loaded.
            settings.setAllowFileAccessFromFileURLs(false);
            settings.setAllowUniversalAccessFromFileURLs(false);
            webView.setWebChromeClient(new WebChromeClient() {
                @Override public boolean onConsoleMessage(ConsoleMessage message) {
                    Log.i("OrbitIntro", "JS: " + message.message());
                    return true;
                }
            });
            webView.setWebViewClient(new WebViewClient() {
                @Override public void onPageFinished(WebView view, String url) {
                    deadline = SystemClock.elapsedRealtime() + 6500;
                    handler.removeCallbacks(finishIntro);
                    if (resumed) handler.postDelayed(finishIntro, 6500);
                }
                @Override public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                    return true; // Never navigate away from the local animation.
                }
                @Override public void onReceivedError(WebView view, WebResourceRequest request, WebResourceError error) {
                    Log.e("OrbitIntro", "WebView error: " + error.getDescription());
                    if (request.isForMainFrame()) continueToLauncher();
                }
            });
            setContentView(webView);
            webView.loadUrl("file:///android_asset/orbit_intro/index.html");
        } catch (RuntimeException e) {
            Log.e("OrbitIntro", "Unable to initialize intro", e);
            // Missing/broken WebView must never prevent the launcher from starting.
            continueToLauncher();
        }
    }

    @Override protected void onResume() {
        super.onResume();
        resumed = true;
        if (webView != null) {
            webView.onResume();
            webView.evaluateJavascript("if (typeof audio !== 'undefined' && audio) audio.resume()", null);
        }
        handler.removeCallbacks(finishIntro);
        handler.postDelayed(finishIntro, Math.max(0, deadline - SystemClock.elapsedRealtime()));
    }

    @Override protected void onPause() {
        resumed = false;
        handler.removeCallbacks(finishIntro);
        if (webView != null) {
            webView.evaluateJavascript("if (typeof audio !== 'undefined' && audio) audio.suspend()", null);
            webView.onPause();
        }
        super.onPause();
    }

    @Override public void onBackPressed() { continueToLauncher(); }

    private void continueToLauncher() {
        if (completed || isFinishing()) return;
        completed = true;
        handler.removeCallbacks(finishIntro);
        Intent intent = new Intent(this, TestStorageActivity.class);
        intent.putExtra("orbit_intro_complete", true);
        startActivity(intent);
        finish();
    }

    @Override protected void onDestroy() {
        handler.removeCallbacks(finishIntro);
        if (webView != null) { webView.stopLoading(); webView.destroy(); webView = null; }
        super.onDestroy();
    }
}
