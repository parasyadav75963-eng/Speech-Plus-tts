package com.speechplus.tts;

import android.app.AlertDialog;
import android.app.ProgressDialog;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.FileProvider;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.util.Scanner;
import org.json.JSONArray;
import org.json.JSONObject;

public class AboutActivity extends AppCompatActivity {

    private void openUrl(String url) {
        try { startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url))); }
        catch (Exception e) { Toast.makeText(this, "Cannot open link", Toast.LENGTH_SHORT).show(); }
    }

    private void openWa(String phone, String msg) {
        try { openUrl("https://api.whatsapp.com/send?phone=" + phone + "&text=" + URLEncoder.encode(msg, "UTF-8")); }
        catch (Exception ignored) {}
    }

    private Button btn(String text, int bg, LinearLayout.LayoutParams lp) {
        Button b = new Button(this);
        b.setText(text); b.setTextColor(0xFFFFFFFF); b.setBackgroundColor(bg);
        b.setAllCaps(false); b.setPadding(24, 24, 24, 24); b.setLayoutParams(lp);
        return b;
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        ScrollView sv = new ScrollView(this);
        sv.setBackgroundColor(0xFF121212);
        LinearLayout ll = new LinearLayout(this);
        ll.setOrientation(LinearLayout.VERTICAL);
        ll.setPadding(36, 36, 36, 36);

        TextView t1 = new TextView(this);
        t1.setText("Developer: Paras Yadav"); t1.setTextSize(22); t1.setTextColor(0xFFFFFFFF);
        t1.setTypeface(null, android.graphics.Typeface.BOLD);
        ll.addView(t1);

        TextView t2 = new TextView(this);
        t2.setText("Speech Plus TTS — Interested Technology for Blind");
        t2.setTextSize(14); t2.setTextColor(0xFF00E676); t2.setPadding(0, 6, 0, 20);
        ll.addView(t2);

        TextView tvItfb = new TextView(this);
        tvItfb.setText("About Speech Plus TTS & ITFB\n\n" +
"Welcome to Speech Plus TTS by Interested Technology for Blind (ITFB) – The Real Game-Changer for Visually Impaired Users!\n\n" +
"Speech Plus TTS is a high-performance Text-to-Speech engine designed for crystal-clear multi-language synthesis, ultra-fast response with TalkBack, and smart Single, Auto, and Dual language switching.\n\n" +
"At Interested Technology for Blind, we don't just talk tech – we make tech feelable. From screen reader tricks to mind-blowing Android hacks, from accessible gaming to smart tutorials and accessible software – this is the ultimate zone for blind users who want to explore their phones beyond limits.\n\n" +
"Our community is not just content – it's confidence, clarity, and coolness rolled into one. Whether you're a beginner or a tech ninja with no sight, here you'll find tips, apps, reviews, and tools that truly speak your language – audio!\n\n" +
"⚡ Real tricks. 💡 Real talk. 🎧 100% Voice-Accessible.\nNo confusion. No complications. Just pure accessibility.");
        tvItfb.setTextColor(0xFFE0E0E0);
        tvItfb.setTextSize(14);
        tvItfb.setLineSpacing(6f, 1f);
        tvItfb.setPadding(0, 0, 0, 28);
        ll.addView(tvItfb);

        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.setMargins(0, 0, 0, 14);

        Button bUpd = btn("Check for Updates", 0xFF00897B, lp);
        bUpd.setOnClickListener(v -> checkForUpdatesDirect()); ll.addView(bUpd);

        Button bDhwani = btn("Download Dhwani TTS App", 0xFF1E88E5, lp);
        bDhwani.setOnClickListener(v -> openUrl("https://tinyurl.com/29eaogg2")); ll.addView(bDhwani);

        Button bYt = btn("Visit YouTube Channel & Tutorials", 0xFF2C2C2C, lp);
        bYt.setOnClickListener(v -> openUrl("https://www.youtube.com/@InterestedTechnologyforBlind")); ll.addView(bYt);

        Button bWeb = btn("Join Our Groups (Web Portal)", 0xFF2C2C2C, lp);
        bWeb.setOnClickListener(v -> openUrl("https://react-9bhsjt.onspace.build")); ll.addView(bWeb);

        Button bW1 = btn("Join Request (WhatsApp Support 1)", 0xFF2C2C2C, lp);
        bW1.setOnClickListener(v -> openWa("916260503286", "Hello, I want to join Interested Technology for Blind group")); ll.addView(bW1);

        Button bW2 = btn("Join Request (WhatsApp Support 2)", 0xFF2C2C2C, lp);
        bW2.setOnClickListener(v -> openWa("919303472553", "Hello, I want to join Interested Technology for Blind group")); ll.addView(bW2);

        Button bWc = btn("Follow WhatsApp Channel", 0xFF2C2C2C, lp);
        bWc.setOnClickListener(v -> openUrl("https://whatsapp.com/channel/0029Va4fpB4GJP8PZEIV5m2e")); ll.addView(bWc);

        Button bTg = btn("Join Telegram Channel", 0xFF2C2C2C, lp);
        bTg.setOnClickListener(v -> openUrl("https://t.me/interestedtechnologyforblind")); ll.addView(bTg);

        Button bFb = btn("Follow on Facebook", 0xFF2C2C2C, lp);
        bFb.setOnClickListener(v -> openUrl("https://facebook.com/Interestedtechnologyforblind")); ll.addView(bFb);

        Button bEm = btn("Contact Support via Email", 0xFF2C2C2C, lp);
        bEm.setOnClickListener(v -> {
            try {
                Intent i = new Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:contact.i.t.f.b@gmail.com"));
                i.putExtra(Intent.EXTRA_SUBJECT, "Speech Plus TTS - Feedback");
                startActivity(Intent.createChooser(i, "Send Email"));
            } catch (Exception e) { Toast.makeText(this, "No email app found", Toast.LENGTH_SHORT).show(); }
        });
        ll.addView(bEm);

        sv.addView(ll);
        setContentView(sv);
        if (getIntent().getBooleanExtra("auto_check_update", false)) checkForUpdatesDirect();
    }

    private void checkForUpdatesDirect() {
        ProgressDialog p = new ProgressDialog(this);
        p.setMessage("Checking for updates..."); p.setCancelable(false); p.show();
        new Thread(() -> {
            try {
                HttpURLConnection c = (HttpURLConnection) new URL("https://api.github.com/repos/parasyadav75963-eng/Speech-Plus-tts/releases/latest").openConnection();
                c.setRequestProperty("User-Agent", "SpeechPlusTTS");
                c.setConnectTimeout(10000); c.setReadTimeout(10000);
                if (c.getResponseCode() == 200) {
                    Scanner s = new Scanner(c.getInputStream()).useDelimiter("\\A");
                    JSONObject j = new JSONObject(s.hasNext() ? s.next() : "{}");
                    String tag = j.optString("tag_name", "").trim();
                    String dl = "";
                    JSONArray a = j.optJSONArray("assets");
                    if (a != null) {
                        for (int i = 0; i < a.length(); i++) {
                            if (a.getJSONObject(i).optString("name", "").endsWith(".apk")) {
                                dl = a.getJSONObject(i).optString("browser_download_url", ""); break;
                            }
                        }
                    }
                    final String finalDl = dl;
                    runOnUiThread(() -> {
                        p.dismiss();
                        String cur = BuildConfig.VERSION_NAME.replace("v", "").trim();
                        String lat = tag.replace("v", "").trim();
                        if (lat.isEmpty() || !isNewer(lat, cur)) {
                            new AlertDialog.Builder(this).setTitle("Up to Date")
                                .setMessage("You are already using the latest version (v" + cur + ").")
                                .setPositiveButton("OK", null).show();
                        } else if (!finalDl.isEmpty()) {
                            new AlertDialog.Builder(this).setTitle("Update Available (" + tag + ")")
                                .setMessage("Current: v" + cur + "\nLatest: " + tag + "\n\nDownload and install now?")
                                .setPositiveButton("Update Now", (d, w) -> downloadAndInstall(finalDl))
                                .setNegativeButton("Later", null).show();
                        } else Toast.makeText(this, "No APK found in " + tag, Toast.LENGTH_SHORT).show();
                    });
                } else {
                    int code = c.getResponseCode();
                    runOnUiThread(() -> { p.dismiss(); Toast.makeText(this, "Update error: HTTP " + code, Toast.LENGTH_SHORT).show(); });
                }
            } catch (Exception e) {
                runOnUiThread(() -> { p.dismiss(); Toast.makeText(this, "Network error: " + e.getMessage(), Toast.LENGTH_SHORT).show(); });
            }
        }).start();
    }

    private boolean isNewer(String lat, String cur) {
        try {
            String[] l = lat.split("\\."), c = cur.split("\\.");
            for (int i = 0; i < Math.max(l.length, c.length); i++) {
                int lv = i < l.length ? Integer.parseInt(l[i].replaceAll("[^0-9]", "")) : 0;
                int cv = i < c.length ? Integer.parseInt(c[i].replaceAll("[^0-9]", "")) : 0;
                if (lv != cv) return lv > cv;
            }
        } catch (Exception ignored) { return !lat.equals(cur); }
        return false;
    }

    private void downloadAndInstall(String dlUrl) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !getPackageManager().canRequestPackageInstalls()) {
            Toast.makeText(this, "Allow 'Install unknown apps' for Speech Plus TTS, then retry.", Toast.LENGTH_LONG).show();
            try { startActivity(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:" + getPackageName()))); } catch (Exception ignored) {}
            return;
        }
        ProgressDialog p = new ProgressDialog(this);
        p.setMessage("Downloading update..."); p.setProgressStyle(ProgressDialog.STYLE_HORIZONTAL);
        p.setMax(100); p.setCancelable(false); p.show();
        new Thread(() -> {
            try {
                HttpURLConnection c = (HttpURLConnection) new URL(dlUrl).openConnection();
                c.setInstanceFollowRedirects(true); c.setConnectTimeout(15000); c.setReadTimeout(30000);
                int len = c.getContentLength();
                File f = new File(getExternalFilesDir(null), "SpeechPlusTTS_update.apk");
                InputStream in = c.getInputStream(); FileOutputStream out = new FileOutputStream(f);
                byte[] buf = new byte[8192]; long tot = 0; int n;
                while ((n = in.read(buf)) != -1) {
                    tot += n; out.write(buf, 0, n);
                    if (len > 0) { int pct = (int)(tot * 100 / len); runOnUiThread(() -> p.setProgress(pct)); }
                }
                out.close(); in.close();
                runOnUiThread(() -> {
                    p.dismiss();
                    try {
                        Intent i = new Intent(Intent.ACTION_VIEW);
                        Uri u = Build.VERSION.SDK_INT >= Build.VERSION_CODES.N ? FileProvider.getUriForFile(this, getPackageName() + ".provider", f) : Uri.fromFile(f);
                        i.setDataAndType(u, "application/vnd.android.package-archive");
                        i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NEW_TASK);
                        startActivity(i);
                    } catch (Exception e) { Toast.makeText(this, "Install error: " + e.getMessage(), Toast.LENGTH_LONG).show(); }
                });
            } catch (Exception e) {
                runOnUiThread(() -> { p.dismiss(); Toast.makeText(this, "Download failed: " + e.getMessage(), Toast.LENGTH_SHORT).show(); });
            }
        }).start();
    }
}
