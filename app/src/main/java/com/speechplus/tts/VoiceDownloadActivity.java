package com.speechplus.tts;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.Button;
import android.widget.ImageButton;
import android.widget.ListView;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;
import java.util.ArrayList;
import java.util.List;

public class VoiceDownloadActivity extends Activity {

    private String currentLanguage = "Selected Language";
    private ListView listVoices;
    private List<VoiceItem> voiceList;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_voice_download);

        Intent intent = getIntent();
        if (intent != null && intent.hasExtra("LANGUAGE_NAME")) {
            currentLanguage = intent.getStringExtra("LANGUAGE_NAME");
        }

        TextView tvTitle = findViewById(R.id.tvLanguageTitle);
        tvTitle.setText(currentLanguage);

        ImageButton btnBack = findViewById(R.id.btnBackToLangs);
        btnBack.setOnClickListener(v -> finish());

        listVoices = findViewById(R.id.listVoices);
        loadVoicesForLanguage(currentLanguage);
    }

    private void addVoice(String name, String gender) {
        voiceList.add(new VoiceItem(name, gender));
    }

    private void loadVoicesForLanguage(String lang) {
        voiceList = new ArrayList<>();
        
        if (lang.equals("Bengali (India)")) { addVoice("Anika", "Female"); addVoice("Ishita", "Female"); addVoice("Amit", "Male"); addVoice("Rahul", "Male"); }
        else if (lang.equals("Gujarati (India)")) { addVoice("Neha", "Female"); addVoice("Pooja", "Female"); addVoice("Parth", "Male"); addVoice("Sanjay", "Male"); }
        else if (lang.equals("Hindi (India)")) { addVoice("Kavya", "Female"); addVoice("Swara", "Female"); addVoice("Aarav", "Male"); addVoice("Kabir", "Male"); }
        else if (lang.equals("Kannada (India)")) { addVoice("Kavitha", "Female"); addVoice("Shilpa", "Female"); addVoice("Darshan", "Male"); addVoice("Kiran", "Male"); }
        else if (lang.equals("Malayalam (India)")) { addVoice("Anjali", "Female"); addVoice("Priya", "Female"); addVoice("Arjun", "Male"); addVoice("Vishnu", "Male"); }
        else if (lang.equals("Marathi (India)")) { addVoice("Aditi", "Female"); addVoice("Sneha", "Female"); addVoice("Rohan", "Male"); addVoice("Yash", "Male"); }
        else if (lang.equals("Nepali (Nepal)")) { addVoice("Sita", "Female"); addVoice("Nima", "Female"); addVoice("Hari", "Male"); addVoice("Sunil", "Male"); }
        else if (lang.equals("Punjabi (India)")) { addVoice("Jaspreet", "Female"); addVoice("Simran", "Female"); addVoice("Gurdeep", "Male"); addVoice("Harpreet", "Male"); }
        else if (lang.equals("Tamil (India)")) { addVoice("Kani", "Female"); addVoice("Nithya", "Female"); addVoice("Karthik", "Male"); addVoice("Surya", "Male"); }
        else if (lang.equals("Telugu (India)")) { addVoice("Harika", "Female"); addVoice("Sindhu", "Female"); addVoice("Charan", "Male"); addVoice("Ram", "Male"); }
        else if (lang.equals("Urdu (India)")) { addVoice("Sana", "Female"); addVoice("Zara", "Female"); addVoice("Ali", "Male"); addVoice("Zaid", "Male"); }
        else if (lang.equals("English (UK)")) { addVoice("Emma", "Female"); addVoice("Jenny", "Female"); addVoice("Arthur", "Male"); addVoice("Ryan", "Male"); }
        else if (lang.equals("English (US)")) { addVoice("Aria", "Female"); addVoice("Sarah", "Female"); addVoice("Christopher", "Male"); addVoice("Guy", "Male"); }
        else { addVoice("Voice 1", "Female"); addVoice("Voice 2", "Female"); addVoice("Voice 3", "Male"); addVoice("Voice 4", "Male"); }

        VoiceAdapter adapter = new VoiceAdapter();
        listVoices.setAdapter(adapter);
    }

    private class VoiceItem {
        String name, gender, status;
        boolean isDownloading;
        int progress;

        VoiceItem(String name, String gender) {
            this.name = name;
            this.gender = gender;
            this.status = "Ready to download";
            this.isDownloading = false;
            this.progress = 0;
        }
    }

    private class VoiceAdapter extends BaseAdapter {
        @Override public int getCount() { return voiceList.size(); }
        @Override public Object getItem(int pos) { return voiceList.get(pos); }
        @Override public long getItemId(int pos) { return pos; }

        @Override
        public View getView(int position, View convertView, ViewGroup parent) {
            if (convertView == null) {
                convertView = LayoutInflater.from(VoiceDownloadActivity.this).inflate(R.layout.item_voice_download, parent, false);
            }

            VoiceItem item = voiceList.get(position);

            TextView tvName = convertView.findViewById(R.id.tvVoiceName);
            TextView tvStatus = convertView.findViewById(R.id.tvVoiceStatus);
            ProgressBar progressBar = convertView.findViewById(R.id.progressDownload);
            Button btnPreview = convertView.findViewById(R.id.btnTestVoice);
            Button btnDownload = convertView.findViewById(R.id.btnDownloadVoice);

            tvName.setText(item.name + " (" + item.gender + ")");
            tvStatus.setText(item.status);

            if (item.isDownloading) {
                progressBar.setVisibility(View.VISIBLE);
                progressBar.setProgress(item.progress);
                btnDownload.setEnabled(false);
            } else {
                progressBar.setVisibility(View.GONE);
                btnDownload.setEnabled(true);
            }

            btnPreview.setOnClickListener(v -> Toast.makeText(VoiceDownloadActivity.this, "Previewing " + item.name, Toast.LENGTH_SHORT).show());
            
            btnDownload.setOnClickListener(v -> {
                item.isDownloading = true;
                item.status = "Downloading...";
                notifyDataSetChanged();
                Toast.makeText(VoiceDownloadActivity.this, "Download started for " + item.name, Toast.LENGTH_SHORT).show();
            });

            return convertView;
        }
    }
}
