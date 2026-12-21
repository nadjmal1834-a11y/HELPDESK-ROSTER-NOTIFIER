package mu.myt.helpdeskroster;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.speech.tts.TextToSpeech;
import java.util.Locale;
import android.util.Base64;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.CookieHandler;
import java.net.CookieManager;
import java.net.CookiePolicy;
import java.net.HttpURLConnection;
import java.net.URL;
import org.json.JSONObject;
import android.webkit.JavascriptInterface;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;

/** Shows the roster page and lets it hand duty alerts to the phone's alarm service. */
public class MainActivity extends Activity {
    private static final int PICK_FILE = 1;
    private WebView web;
    private ValueCallback<Uri[]> pending;
    private TextToSpeech tts;
    private boolean ttsReady;
    private String ttsQueued;

    @Override protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        tts = new TextToSpeech(this, st -> {
            ttsReady = st == TextToSpeech.SUCCESS;
            if (ttsReady) { tts.setLanguage(Locale.UK); if (ttsQueued != null) say(ttsQueued); }
        });
        web = new WebView(this);
        setContentView(web);
        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        // honour the page's width=device-width viewport tag, so the app lays out like mobile Chrome
        s.setUseWideViewPort(true);
        s.setLoadWithOverviewMode(true);
        web.addJavascriptInterface(new Bridge(), "Android");
        web.setWebViewClient(new WebViewClient() {
            @Override public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest r) {
                Uri u = r.getUrl();
                if ("file".equals(u.getScheme())) return false;
                try { startActivity(new Intent(Intent.ACTION_VIEW, u)); } catch (Exception ignored) { }
                return true; // Google Calendar links, phone numbers: open in their own apps
            }
        });
        web.setWebChromeClient(new WebChromeClient() {
            @Override public boolean onShowFileChooser(WebView v, ValueCallback<Uri[]> cb, FileChooserParams p) {
                if (pending != null) pending.onReceiveValue(null);
                pending = cb;
                Intent i = new Intent(Intent.ACTION_GET_CONTENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*");
                try { startActivityForResult(Intent.createChooser(i, "Choose the roster sheet"), PICK_FILE); }
                catch (Exception e) { pending = null; return false; }
                return true;
            }
        });
        if (saved == null) web.loadUrl("file:///android_asset/index.html"); else web.restoreState(saved);
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED)
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 2);
    }

    @Override protected void onActivityResult(int req, int res, Intent data) {
        if (req == PICK_FILE && pending != null) {
            pending.onReceiveValue(WebChromeClient.FileChooserParams.parseResult(res, data));
            pending = null;
        }
    }

    @Override protected void onSaveInstanceState(Bundle out) { super.onSaveInstanceState(out); web.saveState(out); }

    private void say(String t) {
        if (!ttsReady) { ttsQueued = t; return; }
        ttsQueued = null;
        tts.speak(t, TextToSpeech.QUEUE_FLUSH, null, "bot");
    }

    @Override protected void onDestroy() { if (tts != null) tts.shutdown(); super.onDestroy(); }

    @Override public void onBackPressed() { if (web.canGoBack()) web.goBack(); else super.onBackPressed(); }

    class Bridge {
        @JavascriptInterface public void schedule(String json) { Alarms.replace(MainActivity.this, json); }
        @JavascriptInterface public void speak(String text) { runOnUiThread(() -> say(text)); }
        /** Downloads the shared roster sheet and hands it back to the page as base64. */
        @JavascriptInterface public void fetchRoster(String url) {
            new Thread(() -> {
                String b64 = "", err = "";
                try { b64 = Base64.encodeToString(download(url), Base64.NO_WRAP); }
                catch (Exception e) { err = e.getMessage() == null ? e.toString() : e.getMessage(); }
                String js = "window.onRosterFetched&&onRosterFetched(" + JSONObject.quote(b64) + "," + JSONObject.quote(err) + ")";
                runOnUiThread(() -> web.evaluateJavascript(js, null));
            }).start();
        }
    }

    private static byte[] download(String url) throws IOException {
        if (!url.startsWith("https://")) throw new IOException("only https links are allowed");
        // OneDrive/SharePoint set a cookie on one redirect and expect it back on the next
        if (CookieHandler.getDefault() == null) CookieHandler.setDefault(new CookieManager(null, CookiePolicy.ACCEPT_ALL));
        for (int hop = 0; hop < 8; hop++) { // follow redirects ourselves: Google and OneDrive hop between hosts
            HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
            c.setInstanceFollowRedirects(false);
            c.setConnectTimeout(15000);
            c.setReadTimeout(30000);
            int code = c.getResponseCode();
            if (code >= 300 && code < 400 && c.getHeaderField("Location") != null) {
                url = new URL(new URL(url), c.getHeaderField("Location")).toString();
                if (!url.startsWith("https://")) throw new IOException("redirected to a non-https link");
                continue;
            }
            if (code != 200) throw new IOException("HTTP " + code);
            try (InputStream in = c.getInputStream()) {
                ByteArrayOutputStream out = new ByteArrayOutputStream();
                byte[] buf = new byte[8192];
                for (int n; (n = in.read(buf)) > 0; ) {
                    out.write(buf, 0, n);
                    if (out.size() > 10 * 1024 * 1024) throw new IOException("file larger than 10 MB");
                }
                return out.toByteArray();
            }
        }
        throw new IOException("too many redirects");
    }
}
