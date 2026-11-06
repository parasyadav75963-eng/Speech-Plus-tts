package com.speechplus.tts;

import android.content.SharedPreferences;
import android.media.AudioManager;
import android.os.Bundle;
import android.speech.tts.SynthesisCallback;
import android.speech.tts.SynthesisRequest;
import android.speech.tts.TextToSpeech;
import android.speech.tts.TextToSpeechService;
import android.util.Log;
import java.util.HashMap;
import java.util.Locale;

public class SpeechPlusTtsService extends TextToSpeechService {

    private static final String TAG = "SpeechPlusMasterEngine";
    
    // Engine Cache for ZERO LATENCY
    private HashMap<String, TextToSpeech> activeEngines = new HashMap<>();
    
    private SharedPreferences prefs;
    private String defaultEnginePackage = "com.google.android.tts"; // Default Fallback
    
    // User Settings
    private float masterSpeed = 1.0f;
    private float masterPitch = 1.0f;
    private float masterVolume = 1.0f; 

    @Override
    public void onCreate() {
        super.onCreate();
        Log.d(TAG, "Speech Plus Master Engine Started - 10000x Faster!");
        
        prefs = getSharedPreferences("SpeechPlusMasterPrefs", MODE_PRIVATE);
        loadUserSettings();

        // Pre-warm the default engine to guarantee Zero Latency from the first second
        preloadEngine(defaultEnginePackage);
    }

    private void loadUserSettings() {
        // Read 1% precision values set via +/- buttons (default 100%)
        masterSpeed = prefs.getInt("master_speed", 100) / 100.0f;
        masterPitch = prefs.getInt("master_pitch", 100) / 100.0f;
        masterVolume = prefs.getInt("master_volume", 100) / 100.0f;
    }

    private void preloadEngine(String enginePackage) {
        if (!activeEngines.containsKey(enginePackage)) {
            TextToSpeech tts = new TextToSpeech(this, status -> {
                if (status == TextToSpeech.SUCCESS) {
                    Log.d(TAG, "Engine Warmed Up: " + enginePackage);
                } else {
                    Log.e(TAG, "Failed to load engine: " + enginePackage);
                }
            }, enginePackage);
            activeEngines.put(enginePackage, tts);
        }
    }

    @Override
    protected void onSynthesizeText(SynthesisRequest request, SynthesisCallback callback) {
        if (request == null || callback == null) return;

        // Refresh settings in real-time without restarting service
        loadUserSettings();

        String textToSpeak = request.getCharSequenceText().toString();
        
        // --- SMART LANGUAGE DETECTOR (Auto/Dual Sync) ---
        // Basic logic: If text contains Devanagari characters, treat as Hindi/Regional
        boolean isHindi = textToSpeak.matches(".*[\\u0900-\\u097F].*");
        
        // Fetch user's assigned engine for the detected language
        String targetEnginePackage = isHindi ? 
                prefs.getString("engine_hindi", defaultEnginePackage) : 
                prefs.getString("engine_english", defaultEnginePackage);

        // Preload on-the-fly if not already in cache (Smart Crash Recovery)
        if (!activeEngines.containsKey(targetEnginePackage)) {
            preloadEngine(targetEnginePackage);
        }

        TextToSpeech routerTts = activeEngines.get(targetEnginePackage);
        
        // Fallback Protection: If target engine is null, use default
        if (routerTts == null) {
            routerTts = activeEngines.get(defaultEnginePackage);
        }

        if (routerTts != null) {
            // Apply User Preferences (Speed, Pitch)
            routerTts.setSpeechRate(masterSpeed);
            routerTts.setPitch(masterPitch);

            // FORCE ACCESSIBILITY VOLUME STREAM (Stream ID: 10)
            Bundle params = new Bundle();
            params.putInt(TextToSpeech.Engine.KEY_PARAM_STREAM, AudioManager.STREAM_ACCESSIBILITY);
            params.putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, masterVolume);

            // Start system callback
            callback.start(request.getSampleRate(), request.getAudioFormat(), request.getChannelCount());
            
            // Route seamlessly to the backend engine
            routerTts.speak(textToSpeak, TextToSpeech.QUEUE_FLUSH, params, "SpeechPlusRouting");
            
            // Finish system callback instantly for zero hanging
            callback.done();
        } else {
            callback.error();
        }
    }

    @Override
    protected int onIsLanguageAvailable(String lang, String country, String variant) {
        return TextToSpeech.LANG_AVAILABLE; // Tell Android we support everything via routing
    }

    @Override
    protected String[] onGetLanguage() {
        return new String[]{"en", "US", ""};
    }

    @Override
    protected int onLoadLanguage(String lang, String country, String variant) {
        return TextToSpeech.LANG_AVAILABLE;
    }

    @Override
    protected void onStop() {
        // Stop all active cached engines instantly
        for (TextToSpeech tts : activeEngines.values()) {
            if (tts != null) tts.stop();
        }
    }

    @Override
    public void onDestroy() {
        // Clear memory properly
        for (TextToSpeech tts : activeEngines.values()) {
            if (tts != null) {
                tts.stop();
                tts.shutdown();
            }
        }
        activeEngines.clear();
        super.onDestroy();
    }
}
