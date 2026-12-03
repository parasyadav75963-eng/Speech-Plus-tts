package com.speechplus.tts;

import android.app.AlertDialog;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Build;
import android.Manifest;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import com.google.firebase.messaging.FirebaseMessaging;
import android.os.PowerManager;
import android.provider.Settings;
import android.speech.RecognizerIntent;
import android.speech.tts.TextToSpeech;
import android.speech.tts.Voice;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.RadioGroup;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import com.google.android.material.bottomnavigation.BottomNavigationView;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Scanner;
import java.util.Set;
import org.json.JSONObject;

public class MainActivity extends AppCompatActivity {

    private static final int REQ_VOICE_SEARCH = 101;
    private SharedPreferences prefs;
    private List<TtsScanner.EngineItem> installedEngines = new ArrayList<>();
    private final String[][] LANGUAGES = loadDeviceLanguages();

    private static String[][] loadDeviceLanguages() {
        java.util.Map<String, String> map = new java.util.HashMap<>();
        for (Locale loc : Locale.getAvailableLocales()) {
            String c = loc.getLanguage();
            if (c == null || c.length() < 2 || map.containsKey(c)) continue;
            String en = loc.getDisplayLanguage(Locale.ENGLISH);
            if (en == null || en.isEmpty()) continue;
            String nat = loc.getDisplayLanguage(loc);
            map.put(c, (!nat.isEmpty() && !nat.equalsIgnoreCase(en)) ? en + " (" + nat + ")" : en);
        }
        java.util.List<String[]> list = new java.util.ArrayList<>();
        for (java.util.Map.Entry<String, String> e : map.entrySet()) list.add(new String[]{e.getKey(), e.getValue()});
        java.util.Collections.sort(list, (a, b) -> a[1].compareToIgnoreCase(b[1]));
        return list.toArray(new String[0][]);
    }

    private ScrollView scrollModes, scrollLanguages, scrollVoices, scrollAdvanced, scrollMore;
    private EditText etSearch;
    private ImageButton btnClearSearch;
    private LinearLayout llLanguagesContainer;
    private Spinner spinnerPrimaryEngine, spinnerSecondaryEngine;
    private Spinner spinnerVoiceLang, spinnerVoiceEngine, spinnerVoiceVariant;
    private Spinner spinnerPunctuation, spinnerNumberLang, spinnerNumberFormat;
    private SeekBar seekRate, seekPitch, seekVolume;
    private TextView tvRateLabel, tvPitchLabel, tvVolLabel, tvConfiguredMappings;
    private TextToSpeech testTts;
    private List<String> currentVariants = new ArrayList<>();
    private boolean isLoadingVoiceUi = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (!getSharedPreferences("SpeechPlusPrefs", MODE_PRIVATE).getBoolean("welcome_shown", false)) {
            startActivity(new Intent(this, WelcomeActivity.class));
            finish();
            return;
        }
        setContentView(R.layout.activity_main);
        try { FirebaseMessaging.getInstance().subscribeToTopic("all_users"); } catch (Throwable ignored) {}
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 101);
        }
        prefs = getSharedPreferences("SpeechPlusPrefs", MODE_PRIVATE);
        installedEngines = TtsScanner.getInstalledEngines(this);

        scrollModes = findViewById(R.id.scrollModes);
        scrollLanguages = findViewById(R.id.scrollLanguages);
        scrollVoices = findViewById(R.id.scrollVoices);
        scrollAdvanced = findViewById(R.id.scrollAdvanced);
        scrollMore = findViewById(R.id.scrollMore);
        etSearch = findViewById(R.id.etSearch);
        btnClearSearch = findViewById(R.id.btnClearSearch);

        setupHeaderAndNav();
        setupModesTab();
        setupLanguagesTab("");
        setupVoicesTab();
        setupAdvancedTab();
        setupMoreTab();
    }

    private void setupHeaderAndNav() {
        findViewById(R.id.btnNotifications).setOnClickListener(v -> showNotificationDialog());
        findViewById(R.id.btnVoiceSearch).setOnClickListener(v -> {
            try {
                Intent i = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
                i.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
                startActivityForResult(i, REQ_VOICE_SEARCH);
            } catch (Exception e) { Toast.makeText(this, "Voice search unavailable", Toast.LENGTH_SHORT).show(); }
        });
        btnClearSearch.setOnClickListener(v -> etSearch.setText(""));
        etSearch.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            public void afterTextChanged(Editable s) {}
            public void onTextChanged(CharSequence s, int a, int b, int c) {
                String q = s.toString().trim();
                btnClearSearch.setVisibility(q.isEmpty() ? View.GONE : View.VISIBLE);
                setupLanguagesTab(q);
            }
        });

        BottomNavigationView nav = findViewById(R.id.bottomNavigation);
        nav.setOnItemSelectedListener(item -> {
            int id = item.getItemId();
            scrollModes.setVisibility(id == R.id.nav_modes ? View.VISIBLE : View.GONE);
            scrollLanguages.setVisibility(id == R.id.nav_languages ? View.VISIBLE : View.GONE);
            scrollVoices.setVisibility(id == R.id.nav_voices ? View.VISIBLE : View.GONE);
            scrollAdvanced.setVisibility(id == R.id.nav_advanced ? View.VISIBLE : View.GONE);
            scrollMore.setVisibility(id == R.id.nav_more ? View.VISIBLE : View.GONE);
            return true;
        });
    }

    private void setupModesTab() {
        RadioGroup rg = findViewById(R.id.rgMode);
        int savedMode = prefs.getInt("tts_mode", 2);
        rg.check(savedMode == 0 ? R.id.rbModeSingle : (savedMode == 1 ? R.id.rbModeAuto : R.id.rbModeDual));
        rg.setOnCheckedChangeListener((g, id) -> {
            int m = (id == R.id.rbModeSingle) ? 0 : (id == R.id.rbModeAuto ? 1 : 2);
            prefs.edit().putInt("tts_mode", m).apply();
        });

        spinnerPrimaryEngine = findViewById(R.id.spinnerPrimaryEngine);
        spinnerSecondaryEngine = findViewById(R.id.spinnerSecondaryEngine);
        List<String> labels = new ArrayList<>();
        labels.add("System Default");
        for (TtsScanner.EngineItem e : installedEngines) labels.add(e.label);

        ArrayAdapter<String> ad = new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, labels);
        spinnerPrimaryEngine.setAdapter(ad);
        spinnerSecondaryEngine.setAdapter(ad);

        selectEngineInSpinner(spinnerPrimaryEngine, prefs.getString("primary_engine", ""));
        selectEngineInSpinner(spinnerSecondaryEngine, prefs.getString("secondary_engine", ""));

        spinnerPrimaryEngine.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            public void onNothingSelected(AdapterView<?> p) {}
            public void onItemSelected(AdapterView<?> p, View v, int pos, long id) {
                String pkg = (pos > 0 && pos <= installedEngines.size()) ? installedEngines.get(pos - 1).packageName : "";
                prefs.edit().putString("primary_engine", pkg).apply();
            }
        });
        spinnerSecondaryEngine.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            public void onNothingSelected(AdapterView<?> p) {}
            public void onItemSelected(AdapterView<?> p, View v, int pos, long id) {
                String pkg = (pos > 0 && pos <= installedEngines.size()) ? installedEngines.get(pos - 1).packageName : "";
                prefs.edit().putString("secondary_engine", pkg).apply();
            }
        });

        findViewById(R.id.btnQuickTest).setOnClickListener(v ->
            speakTest(getPackageName(), "Hello! नमस्ते! Speech Plus TTS is working super fast.", 1.0f, 1.0f, "Default"));
    }

    private void selectEngineInSpinner(Spinner sp, String pkg) {
        if (pkg == null || pkg.isEmpty()) { sp.setSelection(0); return; }
        for (int i = 0; i < installedEngines.size(); i++) {
            if (installedEngines.get(i).packageName.equals(pkg)) { sp.setSelection(i + 1); return; }
        }
        sp.setSelection(0);
    }

    private void setupLanguagesTab(String filter) {
        llLanguagesContainer = findViewById(R.id.llLanguagesContainer);
        llLanguagesContainer.removeAllViews();
        Set<String> enabled = new HashSet<>(prefs.getStringSet("enabled_languages", getDefaultLangSet()));
        String f = filter.toLowerCase(Locale.US);

        for (String[] lang : LANGUAGES) {
            if (!f.isEmpty() && !lang[1].toLowerCase(Locale.US).contains(f) && !lang[0].contains(f)) continue;
            CheckBox cb = new CheckBox(this);
            cb.setText(lang[1]); cb.setTextColor(0xFFFFFFFF); cb.setTextSize(15); cb.setPadding(8, 12, 8, 12);
            cb.setChecked(enabled.contains(lang[0]));
            cb.setOnCheckedChangeListener((b, chk) -> {
                Set<String> cur = new HashSet<>(prefs.getStringSet("enabled_languages", getDefaultLangSet()));
                if (chk) cur.add(lang[0]); else cur.remove(lang[0]);
                prefs.edit().putStringSet("enabled_languages", cur).apply();
            });
            llLanguagesContainer.addView(cb);
        }

        findViewById(R.id.btnSelectAllLang).setOnClickListener(v -> {
            Set<String> all = new HashSet<>();
            for (String[] l : LANGUAGES) all.add(l[0]);
            prefs.edit().putStringSet("enabled_languages", all).apply();
            setupLanguagesTab(etSearch.getText().toString());
        });
        findViewById(R.id.btnClearAllLang).setOnClickListener(v -> {
            prefs.edit().putStringSet("enabled_languages", new HashSet<>()).apply();
            setupLanguagesTab(etSearch.getText().toString());
        });
    }

    private Set<String> getDefaultLangSet() {
        Set<String> s = new HashSet<>(); s.add("en"); s.add("hi"); return s;
    }

    private void setupVoicesTab() {
        spinnerVoiceLang = findViewById(R.id.spinnerVoiceLang);
        spinnerVoiceEngine = findViewById(R.id.spinnerVoiceEngine);
        spinnerVoiceVariant = findViewById(R.id.spinnerVoiceVariant);
        seekRate = findViewById(R.id.seekRate);
        seekPitch = findViewById(R.id.seekPitch);
        seekVolume = findViewById(R.id.seekVolume);
        tvRateLabel = findViewById(R.id.tvRateLabel);
        tvPitchLabel = findViewById(R.id.tvPitchLabel);
        tvVolLabel = findViewById(R.id.tvVolLabel);
        tvConfiguredMappings = findViewById(R.id.tvConfiguredMappings);

        List<String> langNames = new ArrayList<>();
        for (String[] l : LANGUAGES) langNames.add(l[1]);
        spinnerVoiceLang.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, langNames));

        List<String> engLabels = new ArrayList<>();
        engLabels.add("*Disabled");
        for (TtsScanner.EngineItem e : installedEngines) engLabels.add(e.label);
        spinnerVoiceEngine.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, engLabels));

        currentVariants.clear(); currentVariants.add("Default Voice");
        spinnerVoiceVariant.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, currentVariants));

        spinnerVoiceLang.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            public void onNothingSelected(AdapterView<?> p) {}
            public void onItemSelected(AdapterView<?> p, View v, int pos, long id) { loadLangVoiceUi(LANGUAGES[pos][0]); }
        });
        spinnerVoiceEngine.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            public void onNothingSelected(AdapterView<?> p) {}
            public void onItemSelected(AdapterView<?> p, View v, int pos, long id) {
                if (!isLoadingVoiceUi && pos > 0) loadVariantsForEngine(installedEngines.get(pos - 1).packageName, "Default Voice");
            }
        });

        SeekBar.OnSeekBarChangeListener sbL = new SeekBar.OnSeekBarChangeListener() {
            public void onStartTrackingTouch(SeekBar s) {}
            public void onStopTrackingTouch(SeekBar s) {}
            public void onProgressChanged(SeekBar s, int pr, boolean u) { updateSliderLabels(); }
        };
        seekRate.setOnSeekBarChangeListener(sbL);
        seekPitch.setOnSeekBarChangeListener(sbL);
        seekVolume.setOnSeekBarChangeListener(sbL);

        findViewById(R.id.btnRateMinus).setOnClickListener(v -> seekRate.setProgress(Math.max(0, seekRate.getProgress() - 1)));
        findViewById(R.id.btnRatePlus).setOnClickListener(v -> seekRate.setProgress(Math.min(seekRate.getMax(), seekRate.getProgress() + 1)));
        findViewById(R.id.btnPitchMinus).setOnClickListener(v -> seekPitch.setProgress(Math.max(0, seekPitch.getProgress() - 1)));
        findViewById(R.id.btnPitchPlus).setOnClickListener(v -> seekPitch.setProgress(Math.min(seekPitch.getMax(), seekPitch.getProgress() + 1)));

        findViewById(R.id.btnResetVoice).setOnClickListener(v -> {
            seekRate.setProgress(15); seekPitch.setProgress(15); seekVolume.setProgress(100); updateSliderLabels();
        });
        findViewById(R.id.btnTestVoice).setOnClickListener(v -> {
            int ePos = spinnerVoiceEngine.getSelectedItemPosition();
            String pkg = ePos > 0 ? installedEngines.get(ePos - 1).packageName : getPackageName();
            String lang = LANGUAGES[spinnerVoiceLang.getSelectedItemPosition()][0];
            String sample = "hi".equals(lang) ? "नमस्ते, यह स्पीच प्लस टीटीएस की आवाज़ है।" : "Hello, this is Speech Plus TTS voice test.";
            String var = spinnerVoiceVariant.getSelectedItem() != null ? spinnerVoiceVariant.getSelectedItem().toString() : "Default Voice";
            speakTest(pkg, sample, 0.25f + seekRate.getProgress() * 0.05f, 0.25f + seekPitch.getProgress() * 0.05f, var);
        });
        findViewById(R.id.btnSaveVoice).setOnClickListener(v -> saveCurrentLangVoice());
        updateSliderLabels();
        refreshMappingsSummary();
    }

    private void updateSliderLabels() {
        tvRateLabel.setText(String.format(Locale.US, "Speech Rate: %.2fx", 0.25f + seekRate.getProgress() * 0.05f));
        tvPitchLabel.setText(String.format(Locale.US, "Speech Pitch: %.2fx", 0.25f + seekPitch.getProgress() * 0.05f));
        tvVolLabel.setText("Voice Volume: " + seekVolume.getProgress() + "%");
    }

    private void loadLangVoiceUi(String code) {
        isLoadingVoiceUi = true;
        try {
            String raw = prefs.getString("lang_map_" + code, "");
            if (!raw.isEmpty()) {
                JSONObject o = new JSONObject(raw);
                String pkg = o.optString("engine_pkg", "disabled");
                selectEngineInSpinner(spinnerVoiceEngine, "disabled".equals(pkg) ? "" : pkg);
                seekRate.setProgress(Math.max(0, Math.min(75, Math.round((float)(o.optDouble("rate", 1.0) - 0.25) / 0.05f))));
                seekPitch.setProgress(Math.max(0, Math.min(35, Math.round((float)(o.optDouble("pitch", 1.0) - 0.25) / 0.05f))));
                seekVolume.setProgress(o.optInt("volume", 100));
                if (!"disabled".equals(pkg) && !pkg.isEmpty()) loadVariantsForEngine(pkg, o.optString("voice_variant", "Default Voice"));
            } else {
                spinnerVoiceEngine.setSelection(0); seekRate.setProgress(15); seekPitch.setProgress(15); seekVolume.setProgress(100);
            }
        } catch (Exception ignored) {}
        updateSliderLabels();
        isLoadingVoiceUi = false;
    }

    private void loadVariantsForEngine(String pkg, String selectName) {
        final TextToSpeech[] holder = new TextToSpeech[1];
        holder[0] = new TextToSpeech(this, status -> {
            List<String> vars = new ArrayList<>();
            vars.add("Default Voice");
            if (status == TextToSpeech.SUCCESS && Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                try {
                    Set<Voice> vs = holder[0].getVoices();
                    if (vs != null) for (Voice v : vs) if (v != null && v.getName() != null) vars.add(v.getName());
                } catch (Throwable ignored) {}
            }
            try { holder[0].shutdown(); } catch (Throwable ignored) {}
            runOnUiThread(() -> {
                currentVariants = vars;
                spinnerVoiceVariant.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, currentVariants));
                int idx = currentVariants.indexOf(selectName);
                spinnerVoiceVariant.setSelection(Math.max(0, idx));
            });
        }, pkg);
    }

    private void saveCurrentLangVoice() {
        try {
            int lPos = spinnerVoiceLang.getSelectedItemPosition();
            String code = LANGUAGES[lPos][0];
            int ePos = spinnerVoiceEngine.getSelectedItemPosition();
            String pkg = ePos > 0 ? installedEngines.get(ePos - 1).packageName : "disabled";
            String engName = ePos > 0 ? installedEngines.get(ePos - 1).label : "Disabled";
            JSONObject o = new JSONObject();
            o.put("engine_pkg", pkg); o.put("engine_label", engName);
            o.put("voice_variant", spinnerVoiceVariant.getSelectedItem() != null ? spinnerVoiceVariant.getSelectedItem().toString() : "Default Voice");
            o.put("rate", 0.25f + seekRate.getProgress() * 0.05f);
            o.put("pitch", 0.25f + seekPitch.getProgress() * 0.05f);
            o.put("volume", seekVolume.getProgress());
            Set<String> keys = new HashSet<>(prefs.getStringSet("configured_lang_keys", new HashSet<>()));
            keys.add("lang_map_" + code);
            prefs.edit().putString("lang_map_" + code, o.toString()).putStringSet("configured_lang_keys", keys).apply();
            Toast.makeText(this, "Saved settings for " + LANGUAGES[lPos][1], Toast.LENGTH_SHORT).show();
            refreshMappingsSummary();
        } catch (Exception e) { Toast.makeText(this, "Save error: " + e.getMessage(), Toast.LENGTH_SHORT).show(); }
    }

    private void refreshMappingsSummary() {
        StringBuilder sb = new StringBuilder();
        for (String k : prefs.getStringSet("configured_lang_keys", new HashSet<>())) {
            try {
                JSONObject o = new JSONObject(prefs.getString(k, "{}"));
                sb.append("• ").append(k.replace("lang_map_", "").toUpperCase(Locale.US))
                  .append(" → ").append(o.optString("engine_label", "Disabled"))
                  .append(String.format(Locale.US, " (%.2fx)\n", o.optDouble("rate", 1.0)));
            } catch (Exception ignored) {}
        }
        tvConfiguredMappings.setText(sb.length() > 0 ? sb.toString().trim() : "No custom language mappings saved yet.");
    }

    private void setupAdvancedTab() {
        bindCb(R.id.cbForceRate, "force_rate", false);
        bindCb(R.id.cbForcePitch, "force_pitch", false);
        bindCb(R.id.cbVolumeBoost, "volume_boost", false);
        bindCb(R.id.cbKeepAlive, "keep_alive", true);
        bindCb(R.id.cbWarmupGuard, "warmup_guard", true);
        bindCb(R.id.cbLegacySafe, "legacy_safe", true);

        findViewById(R.id.btnBatteryUnrestricted).setOnClickListener(v -> {
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                    PowerManager pm = (PowerManager) getSystemService(POWER_SERVICE);
                    if (pm != null && !pm.isIgnoringBatteryOptimizations(getPackageName())) {
                        startActivity(new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:" + getPackageName())));
                        return;
                    }
                }
                startActivity(new Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS));
            } catch (Exception e) { Toast.makeText(this, "Battery settings unavailable", Toast.LENGTH_SHORT).show(); }
        });

        spinnerPunctuation = findViewById(R.id.spinnerPunctuation);
        spinnerNumberLang = findViewById(R.id.spinnerNumberLang);
        spinnerNumberFormat = findViewById(R.id.spinnerNumberFormat);
        bindSpinner(spinnerPunctuation, new String[]{"None", "Some (Default)", "Most", "All"}, "punctuation_level", 1);
        bindSpinner(spinnerNumberLang, new String[]{"Default (Match Sentence Language)", "Always Primary (English)", "Always Secondary (Hindi)"}, "number_lang", 0);
        bindSpinner(spinnerNumberFormat, new String[]{"Default (Full Number)", "Digit by Digit (1 2 3 4)", "Pairs (12 34)", "Triplets (123 456)", "Mixed (Smart Pairs & Triplets)"}, "number_format", 0);
    }

    private void bindCb(int id, String key, boolean def) {
        CheckBox cb = findViewById(id);
        cb.setChecked(prefs.getBoolean(key, def));
        cb.setOnCheckedChangeListener((b, c) -> prefs.edit().putBoolean(key, c).apply());
    }

    private void bindSpinner(Spinner sp, String[] items, String key, int def) {
        sp.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, items));
        sp.setSelection(Math.min(items.length - 1, prefs.getInt(key, def)));
        sp.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            public void onNothingSelected(AdapterView<?> p) {}
            public void onItemSelected(AdapterView<?> p, View v, int pos, long id) { prefs.edit().putInt(key, pos).apply(); }
        });
    }

    private void setupMoreTab() {
        findViewById(R.id.btnOpenTtsSettings).setOnClickListener(v -> {
            try { startActivity(new Intent("com.android.settings.TTS_SETTINGS")); }
            catch (Exception e) { Toast.makeText(this, "Unable to open TTS settings", Toast.LENGTH_SHORT).show(); }
        });
        findViewById(R.id.btnCheckUpdatesMain).setOnClickListener(v -> {
            Intent i = new Intent(this, AboutActivity.class);
            i.putExtra("auto_check_update", true);
            startActivity(i);
        });
        findViewById(R.id.btnOpenCommunity).setOnClickListener(v -> startActivity(new Intent(this, AboutActivity.class)));

        View card = findViewById(R.id.llAppInfoCard);
        findViewById(R.id.btnToggleAppInfo).setOnClickListener(v -> card.setVisibility(card.getVisibility() == View.VISIBLE ? View.GONE : View.VISIBLE));
        TextView tvVer = findViewById(R.id.tvAppVersionInfo);
        tvVer.setText("Version: v" + BuildConfig.VERSION_NAME + " (Code " + BuildConfig.VERSION_CODE + ")\nDeveloper: Paras Yadav (ITFB Community)");
    }

    private void showNotificationDialog() {
        new Thread(() -> {
            String title = "Notifications", msg = "No new announcements right now.";
            try {
                HttpURLConnection c = (HttpURLConnection) new URL("https://raw.githubusercontent.com/parasyadav75963-eng/Speech-Plus-tts/main/notification.json").openConnection();
                c.setConnectTimeout(8000); c.setReadTimeout(8000);
                if (c.getResponseCode() == 200) {
                    Scanner s = new Scanner(c.getInputStream()).useDelimiter("\\A");
                    JSONObject j = new JSONObject(s.hasNext() ? s.next() : "{}");
                    title = j.optString("title", title);
                    msg = j.optString("message", msg);
                }
            } catch (Exception ignored) {}
            final String fT = title, fM = msg;
            runOnUiThread(() -> new AlertDialog.Builder(this).setTitle(fT).setMessage(fM).setPositiveButton("OK", null).show());
        }).start();
    }

    private void speakTest(String pkg, String text, float rate, float pitch, String variant) {
        if (testTts != null) { try { testTts.stop(); testTts.shutdown(); } catch (Exception ignored) {} }
        testTts = new TextToSpeech(this, status -> {
            if (status == TextToSpeech.SUCCESS) {
                testTts.setSpeechRate(rate); testTts.setPitch(pitch);
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP && variant != null && !variant.startsWith("Default")) {
                    try { for (Voice v : testTts.getVoices()) if (variant.equals(v.getName())) { testTts.setVoice(v); break; } } catch (Throwable ignored) {}
                }
                testTts.speak(text, TextToSpeech.QUEUE_FLUSH, null, "SP_TEST");
            }
        }, pkg);
    }

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (req == REQ_VOICE_SEARCH && res == RESULT_OK && data != null) {
            ArrayList<String> r = data.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS);
            if (r != null && !r.isEmpty()) etSearch.setText(r.get(0));
        }
    }

    @Override
    protected void onDestroy() {
        if (testTts != null) { try { testTts.stop(); testTts.shutdown(); } catch (Exception ignored) {} }
        super.onDestroy();
    }
}
