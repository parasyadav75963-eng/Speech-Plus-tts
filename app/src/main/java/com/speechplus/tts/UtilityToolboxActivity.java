package com.speechplus.tts;

import android.app.Activity;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.speech.tts.TextToSpeech;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.ImageButton;
import android.widget.Spinner;
import android.widget.Toast;
import java.util.Locale;

public class UtilityToolboxActivity extends Activity {

    private SharedPreferences prefs;
    private TextToSpeech tts;
    private CheckBox chkCall, chkBattery;
    private Spinner spinnerBatteryInterval, spinnerTimeInterval, spinnerTimeFormat;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_utility);

        prefs = getSharedPreferences("SpeechPlusPrefs", MODE_PRIVATE);

        // Back Button
        ImageButton btnBack = findViewById(R.id.btnBackFromUtility);
        btnBack.setOnClickListener(v -> finish());

        // Checkboxes & Spinners
        chkCall = findViewById(R.id.chkCallAnnouncer);
        chkBattery = findViewById(R.id.chkBatteryAnnouncer);
        spinnerBatteryInterval = findViewById(R.id.spinnerBatteryInterval);
        spinnerTimeInterval = findViewById(R.id.spinnerTimeInterval);
        spinnerTimeFormat = findViewById(R.id.spinnerTimeFormat);

        // Setup Spinners Adapters
        setupSpinners();

        // Load saved preferences
        loadSavedPreferences();

        // Initialize TTS for test button
        tts = new TextToSpeech(this, status -> {
            if (status == TextToSpeech.SUCCESS) {
                tts.setLanguage(Locale.ENGLISH);
            }
        });

        // Test Announcer Audio Button
        Button btnTest = findViewById(R.id.btnTestAnnouncer);
        btnTest.setOnClickListener(v -> {
            String testText = "Speech Plus Announcer test audio is working perfectly.";
            if (tts != null) {
                tts.speak(testText, TextToSpeech.QUEUE_FLUSH, null, null);
            }
            Toast.makeText(this, "Playing test audio...", Toast.LENGTH_SHORT).show();
        });

        // Save Settings Button (Fully Functional)
        Button btnSave = findViewById(R.id.btnSaveUtility);
        btnSave.setOnClickListener(v -> {
            SharedPreferences.Editor editor = prefs.edit();
            editor.putBoolean("call_announcer", chkCall.isChecked());
            editor.putBoolean("battery_announcer", chkBattery.isChecked());
            editor.putInt("battery_interval_pos", spinnerBatteryInterval.getSelectedItemPosition());
            editor.putInt("time_interval_pos", spinnerTimeInterval.getSelectedItemPosition());
            editor.putInt("time_format_pos", spinnerTimeFormat.getSelectedItemPosition());
            editor.apply();

            Toast.makeText(this, "All Utility Settings Saved Successfully!", Toast.LENGTH_SHORT).show();
        });
    }

    private void setupSpinners() {
        // Battery Interval Options
        String[] batteryIntervals = {"Every 5%", "Every 10%", "Every 15%", "Full / Low Only", "Charging Connected / Completed"};
        ArrayAdapter<String> adapterBattery = new ArrayAdapter<>(this, android.R.layout.simple_spinner_item, batteryIntervals);
        adapterBattery.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinnerBatteryInterval.setAdapter(adapterBattery);

        // Time/Duration Interval Options
        String[] timeIntervals = {"Disabled", "Every 5 Minutes", "Every 10 Minutes", "Every 15 Minutes", "Every 30 Minutes", "Every 45 Minutes", "Every 1 Hour"};
        ArrayAdapter<String> adapterTime = new ArrayAdapter<>(this, android.R.layout.simple_spinner_item, timeIntervals);
        adapterTime.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinnerTimeInterval.setAdapter(adapterTime);

        // Time Format Options
        String[] timeFormats = {"12-Hour Format (AM / PM)", "24-Hour Format"};
        ArrayAdapter<String> adapterFormat = new ArrayAdapter<>(this, android.R.layout.simple_spinner_item, timeFormats);
        adapterFormat.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinnerTimeFormat.setAdapter(adapterFormat);
    }

    private void loadSavedPreferences() {
        chkCall.setChecked(prefs.getBoolean("call_announcer", true));
        chkBattery.setChecked(prefs.getBoolean("battery_announcer", true));
        spinnerBatteryInterval.setSelection(prefs.getInt("battery_interval_pos", 1));
        spinnerTimeInterval.setSelection(prefs.getInt("time_interval_pos", 0));
        spinnerTimeFormat.setSelection(prefs.getInt("time_format_pos", 0));
    }

    @Override
    protected void onDestroy() {
        if (tts != null) {
            tts.stop();
            tts.shutdown();
        }
        super.onDestroy();
    }
}
