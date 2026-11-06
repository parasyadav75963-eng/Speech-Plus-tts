package com.speechplus.tts;

import android.app.Activity;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.speech.tts.TextToSpeech;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.SeekBar;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;
import java.util.ArrayList;
import java.util.List;

public class MasterSettingsActivity extends Activity {

    private SharedPreferences prefs;
    private Spinner spinEnglish, spinHindi;
    private SeekBar seekVol, seekSpeed, seekPitch;
    private TextView tvVol, tvSpeed, tvPitch;
    
    private int volVal = 100, speedVal = 100, pitchVal = 100;
    private List<String> engineNames = new ArrayList<>();
    private List<String> enginePackages = new ArrayList<>();
    private TextToSpeech tempTts;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_master_settings);

        prefs = getSharedPreferences("SpeechPlusMasterPrefs", MODE_PRIVATE);

        // Bind UI Elements
        spinEnglish = findViewById(R.id.spinnerEngEnglish);
        spinHindi = findViewById(R.id.spinnerEngHindi);
        seekVol = findViewById(R.id.seekVolume);
        seekSpeed = findViewById(R.id.seekSpeed);
        seekPitch = findViewById(R.id.seekPitch);
        tvVol = findViewById(R.id.tvVolValue);
        tvSpeed = findViewById(R.id.tvSpeedValue);
        tvPitch = findViewById(R.id.tvPitchValue);

        findViewById(R.id.btnBackFromMasterSettings).setOnClickListener(v -> finish());

        loadAvailableEngines();
    }

    private void loadAvailableEngines() {
        tempTts = new TextToSpeech(this, status -> {
            // Always add our internal engine at the top
            engineNames.add("Speech Plus HD (Default)");
            enginePackages.add("com.google.android.tts"); // Fallback safety

            if (status == TextToSpeech.SUCCESS) {
                for (TextToSpeech.EngineInfo info : tempTts.getEngines()) {
                    engineNames.add(info.label);
                    enginePackages.add(info.name);
                }
            }
            
            runOnUiThread(() -> {
                ArrayAdapter<String> adapter = new ArrayAdapter<>(MasterSettingsActivity.this, android.R.layout.simple_spinner_item, engineNames);
                adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
                spinEnglish.setAdapter(adapter);
                spinHindi.setAdapter(adapter);
                
                loadSavedSettings();
                setupControls();
            });
        });
    }

    private void loadSavedSettings() {
        volVal = prefs.getInt("master_volume", 100);
        speedVal = prefs.getInt("master_speed", 100);
        pitchVal = prefs.getInt("master_pitch", 100);

        seekVol.setProgress(volVal);
        seekSpeed.setProgress(speedVal);
        seekPitch.setProgress(pitchVal);

        tvVol.setText(volVal + "%");
        tvSpeed.setText(speedVal + "%");
        tvPitch.setText(pitchVal + "%");

        String savedEng = prefs.getString("engine_english", "com.google.android.tts");
        String savedHin = prefs.getString("engine_hindi", "com.google.android.tts");

        int idxEng = enginePackages.indexOf(savedEng);
        int idxHin = enginePackages.indexOf(savedHin);
        
        if(idxEng >= 0) spinEnglish.setSelection(idxEng);
        if(idxHin >= 0) spinHindi.setSelection(idxHin);
    }

    private void setupControls() {
        // SeekBars setup
        setupSeekBar(seekVol, tvVol, 1);
        setupSeekBar(seekSpeed, tvSpeed, 2);
        setupSeekBar(seekPitch, tvPitch, 3);

        // Minus / Plus Buttons (Accurate 1% step increment/decrement)
        findViewById(R.id.btnVolMinus).setOnClickListener(v -> adjustValue(seekVol, tvVol, -1, 1));
        findViewById(R.id.btnVolPlus).setOnClickListener(v -> adjustValue(seekVol, tvVol, 1, 1));
        
        findViewById(R.id.btnSpeedMinus).setOnClickListener(v -> adjustValue(seekSpeed, tvSpeed, -1, 2));
        findViewById(R.id.btnSpeedPlus).setOnClickListener(v -> adjustValue(seekSpeed, tvSpeed, 1, 2));
        
        findViewById(R.id.btnPitchMinus).setOnClickListener(v -> adjustValue(seekPitch, tvPitch, -1, 3));
        findViewById(R.id.btnPitchPlus).setOnClickListener(v -> adjustValue(seekPitch, tvPitch, 1, 3));

        // Action Buttons
        findViewById(R.id.btnDefaultSettings).setOnClickListener(v -> resetToDefault());
        findViewById(R.id.btnSaveSettings).setOnClickListener(v -> saveSettings());
    }

    private void setupSeekBar(SeekBar seekBar, TextView tv, int type) {
        seekBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                tv.setText(progress + "%");
                if (type == 1) volVal = progress;
                if (type == 2) speedVal = progress;
                if (type == 3) pitchVal = progress;
            }
            @Override public void onStartTrackingTouch(SeekBar seekBar) {}
            @Override public void onStopTrackingTouch(SeekBar seekBar) {}
        });
    }

    private void adjustValue(SeekBar seekBar, TextView tv, int change, int type) {
        int current = seekBar.getProgress();
        int newVal = current + change;
        if (newVal < 0) newVal = 0;
        if (newVal > 200) newVal = 200; // Max allowed is 200%
        seekBar.setProgress(newVal);
    }

    private void resetToDefault() {
        seekVol.setProgress(100);
        seekSpeed.setProgress(100);
        seekPitch.setProgress(100);
        spinEnglish.setSelection(0);
        spinHindi.setSelection(0);
        Toast.makeText(this, "Reset to Default Options!", Toast.LENGTH_SHORT).show();
    }

    private void saveSettings() {
        int posEng = spinEnglish.getSelectedItemPosition();
        int posHin = spinHindi.getSelectedItemPosition();
        
        String pkgEng = enginePackages.get(posEng);
        String pkgHin = enginePackages.get(posHin);
        String nameEng = engineNames.get(posEng);
        String nameHin = engineNames.get(posHin);

        // Save everything to SharedPreferences
        prefs.edit()
            .putInt("master_volume", volVal)
            .putInt("master_speed", speedVal)
            .putInt("master_pitch", pitchVal)
            .putString("engine_english", pkgEng)
            .putString("engine_hindi", pkgHin)
            .apply();

        // Exact Live Notification User Requested
        String message = "Settings Saved Successfully!\n" +
                         "English Engine: " + nameEng + "\n" +
                         "Hindi/Regional Engine: " + nameHin;
        
        Toast.makeText(this, message, Toast.LENGTH_LONG).show();
        finish();
    }

    @Override
    protected void onDestroy() {
        if (tempTts != null) {
            tempTts.stop();
            tempTts.shutdown();
        }
        super.onDestroy();
    }
}
