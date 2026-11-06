package com.speechplus.tts;

import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.widget.ArrayAdapter;
import android.widget.ListView;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class SmartReaderActivity extends Activity {

    private SharedPreferences prefs;
    private ListView listRecent, listBookmarks;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_smart_reader);

        prefs = getSharedPreferences("SmartReaderPrefs", MODE_PRIVATE);

        // Back Button
        findViewById(R.id.btnBackFromSmartReader).setOnClickListener(v -> finish());

        // Read New Button (Navigates to Import Screen)
        findViewById(R.id.btnReadNew).setOnClickListener(v -> {
            startActivity(new Intent(this, SmartImportActivity.class));
        });

        listRecent = findViewById(R.id.listRecentHistory);
        listBookmarks = findViewById(R.id.listBookmarks);
    }

    @Override
    protected void onResume() {
        super.onResume();
        loadLibraryLists();
    }

    private void loadLibraryLists() {
        // Load completely functional lists from SharedPreferences
        Set<String> recentSet = prefs.getStringSet("recent_history", new HashSet<>());
        Set<String> bookmarkSet = prefs.getStringSet("bookmarks", new HashSet<>());

        List<String> recentList = new ArrayList<>(recentSet);
        List<String> bookmarkList = new ArrayList<>(bookmarkSet);

        if(recentList.isEmpty()) recentList.add("No recent files in last 7 days.");
        if(bookmarkList.isEmpty()) bookmarkList.add("No bookmarks added yet.");

        listRecent.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_list_item_1, recentList));
        listBookmarks.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_list_item_1, bookmarkList));
    }
}
