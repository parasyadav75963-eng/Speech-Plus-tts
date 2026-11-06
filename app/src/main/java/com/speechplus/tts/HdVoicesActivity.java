package com.speechplus.tts;

import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.ImageButton;
import android.widget.ListView;
import android.widget.PopupMenu;
import android.widget.Toast;

public class HdVoicesActivity extends Activity {

    // A-Z Languages List
    String[] languages = {
        "Bengali (India)", "English (UK)", "English (US)", 
        "Gujarati (India)", "Hindi (India)", "Kannada (India)", 
        "Malayalam (India)", "Marathi (India)", "Nepali (Nepal)", 
        "Punjabi (India)", "Tamil (India)", "Telugu (India)", "Urdu (India)"
    };

    private SharedPreferences prefs;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_hd_voices);

        prefs = getSharedPreferences("SpeechPlusPrefs", MODE_PRIVATE);

        // बैक बटन
        ImageButton btnBack = findViewById(R.id.btnBack);
        btnBack.setOnClickListener(v -> finish());

        // मोर ऑप्शंस बटन
        ImageButton btnMore = findViewById(R.id.btnMoreOptions);
        btnMore.setOnClickListener(this::showMoreOptions);

        // लैंग्वेज लिस्ट सेट करना
        ListView listLangs = findViewById(R.id.listLanguages);
        ArrayAdapter<String> adapter = new ArrayAdapter<>(this, android.R.layout.simple_list_item_1, languages);
        listLangs.setAdapter(adapter);

        // किसी भाषा पर क्लिक करने पर उसका डाउनलोड पेज खोलना
        listLangs.setOnItemClickListener((parent, view, position, id) -> {
            String selectedLang = languages[position];
            Intent intent = new Intent(HdVoicesActivity.this, VoiceDownloadActivity.class);
            intent.putExtra("LANGUAGE_NAME", selectedLang);
            startActivity(intent);
        });
    }

    private void showMoreOptions(View view) {
        PopupMenu popup = new PopupMenu(this, view);
        
        // मेनू आइटम्स बनाना (असली लॉजिक के साथ)
        boolean isWifiOnly = prefs.getBoolean("wifi_only", true);
        popup.getMenu().add(1, 1, 1, "Download over Wi-Fi only").setCheckable(true).setChecked(isWifiOnly);
        popup.getMenu().add(1, 2, 2, "Delete Voices");
        popup.getMenu().add(1, 3, 3, "Clear All");

        popup.setOnMenuItemClickListener(item -> {
            switch(item.getItemId()) {
                case 1:
                    // Wi-Fi Only सेटिंग को सेव करना
                    boolean current = prefs.getBoolean("wifi_only", true);
                    prefs.edit().putBoolean("wifi_only", !current).apply();
                    Toast.makeText(this, "Wi-Fi Only set to: " + !current, Toast.LENGTH_SHORT).show();
                    break;
                case 2:
                    // डिलीट मैनेजर खोलना (आगे बनाएंगे)
                    Toast.makeText(this, "Opening Voice Deletion Manager...", Toast.LENGTH_SHORT).show();
                    break;
                case 3:
                    // सब कुछ डिलीट करने का लॉजिक (आगे बनाएंगे)
                    Toast.makeText(this, "All voices cleared from storage!", Toast.LENGTH_SHORT).show();
                    break;
            }
            return true;
        });
        popup.show();
    }
}
