package com.speechplus.tts;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.speech.tts.TextToSpeech;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.Spinner;
import android.widget.Toast;
import java.util.ArrayList;
import java.util.List;

public class MainActivity extends Activity {
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);
        
        checkAndRequestPermissions();
        setupTabs();
        setupDashboardButtons();
        setupAutoTtsSpinners();
    }

    private void checkAndRequestPermissions() {
        List<String> perms = new ArrayList<>();
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            if (checkSelfPermission(Manifest.permission.READ_PHONE_STATE) != PackageManager.PERMISSION_GRANTED)
                perms.add(Manifest.permission.READ_PHONE_STATE);
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED)
                perms.add(Manifest.permission.POST_NOTIFICATIONS);
            if (!perms.isEmpty()) requestPermissions(perms.toArray(new String[0]), 101);
        }
    }

    private void setupTabs() {
        final View tHome = findViewById(R.id.tabHome), tModes = findViewById(R.id.tabModes), tLangs = findViewById(R.id.tabLanguages);
        final View tVoices = findViewById(R.id.tabVoices), tAdv = findViewById(R.id.tabAdvanced), tMore = findViewById(R.id.tabMore);

        findViewById(R.id.btnTabHome).setOnClickListener(v -> switchTab(tHome, tModes, tLangs, tVoices, tAdv, tMore));
        findViewById(R.id.btnTabModes).setOnClickListener(v -> switchTab(tModes, tHome, tLangs, tVoices, tAdv, tMore));
        findViewById(R.id.btnTabLanguages).setOnClickListener(v -> switchTab(tLangs, tHome, tModes, tVoices, tAdv, tMore));
        findViewById(R.id.btnTabVoices).setOnClickListener(v -> switchTab(tVoices, tHome, tModes, tLangs, tAdv, tMore));
        findViewById(R.id.btnTabAdvanced).setOnClickListener(v -> switchTab(tAdv, tHome, tModes, tLangs, tVoices, tMore));
        findViewById(R.id.btnTabMore).setOnClickListener(v -> switchTab(tMore, tHome, tModes, tLangs, tVoices, tAdv));
    }

    private void switchTab(View active, View... others) {
        if (active != null) active.setVisibility(View.VISIBLE);
        for (View v : others) if (v != null) v.setVisibility(View.GONE);
    }

    private void setupDashboardButtons() {
        Button b1 = findViewById(R.id.btnCardTextToAudio);
        Button b2 = findViewById(R.id.btnCardSmartReader);
        Button b3 = findViewById(R.id.btnCardUtility);
        Button b4 = findViewById(R.id.btnCardNativeVoices);

        // Placeholder for Text-to-Audio (Will build this later if needed)
        if (b1 != null) b1.setOnClickListener(v -> Toast.makeText(this, "Opening Text-to-Audio...", Toast.LENGTH_SHORT).show());
        
        // 100% Functional Link to Smart Reader
        if (b2 != null) b2.setOnClickListener(v -> startActivity(new Intent(this, SmartReaderActivity.class)));
        
        // 100% Functional Link to Utility Toolbox
        if (b3 != null) b3.setOnClickListener(v -> startActivity(new Intent(this, UtilityToolboxActivity.class)));
        
        // 100% Functional Link to HD Voices
        if (b4 != null) b4.setOnClickListener(v -> startActivity(new Intent(this, HdVoicesActivity.class)));
    }

    private void setupAutoTtsSpinners() {
        Spinner spinnerEngine = findViewById(R.id.spinnerVoiceEngine);
        if (spinnerEngine == null) return;

        List<String> engineNames = new ArrayList<>();
        engineNames.add("Speech Plus HD (Built-in)");

        List<TextToSpeech.EngineInfo> engines = TtsScanner.getAvailableEngines(this);
        for (TextToSpeech.EngineInfo info : engines) {
            engineNames.add(info.label);
        }

        ArrayAdapter<String> adapter = new ArrayAdapter<>(this, android.R.layout.simple_spinner_item, engineNames);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinnerEngine.setAdapter(adapter);
    }
}
