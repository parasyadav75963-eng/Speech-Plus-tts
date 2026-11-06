package com.speechplus.tts;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.speech.tts.TextToSpeech;
import android.speech.tts.UtteranceProgressListener;
import android.widget.Button;
import android.widget.ImageButton;
import android.widget.PopupMenu;
import android.widget.TextView;
import android.widget.Toast;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

public class SmartPlayerActivity extends Activity {

    private TextToSpeech tts;
    private TextView tvPlayerText, tvPageIndicator;
    private Button btnPlayPause;
    
    private String fullText = "";
    private List<String> pages = new ArrayList<>();
    private int currentPageIndex = 0;
    private boolean isPlaying = false;
    private float currentSpeechRate = 1.0f;
    
    private Handler sleepTimerHandler = new Handler(Looper.getMainLooper());
    private Runnable sleepTimerRunnable;
    private SharedPreferences prefs;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_smart_player);

        prefs = getSharedPreferences("SmartReaderPrefs", MODE_PRIVATE);

        tvPlayerText = findViewById(R.id.tvPlayerText);
        tvPageIndicator = findViewById(R.id.tvPageIndicator);
        btnPlayPause = findViewById(R.id.btnPlayPause);

        fullText = getIntent().getStringExtra("SMART_READING_TEXT");
        if (fullText == null || fullText.isEmpty()) {
            fullText = "No text found to read.";
        }

        processTextIntoPages(fullText);
        updateDisplay();

        // Initialize TTS
        tts = new TextToSpeech(this, status -> {
            if (status == TextToSpeech.SUCCESS) {
                tts.setLanguage(Locale.ENGLISH);
                tts.setOnUtteranceProgressListener(new UtteranceProgressListener() {
                    @Override
                    public void onStart(String utteranceId) {}

                    @Override
                    public void onDone(String utteranceId) {
                        if (utteranceId.startsWith("PAGE_")) {
                            runOnUiThread(() -> autoNextPage());
                        }
                    }

                    @Override
                    public void onError(String utteranceId) {}
                });
            }
        });

        // Cancel Reading Dialog on Back Button
        findViewById(R.id.btnBackFromPlayer).setOnClickListener(v -> showCancelDialog());

        // Play/Pause Button
        btnPlayPause.setOnClickListener(v -> togglePlayPause());

        // Navigation Buttons
        findViewById(R.id.btnNextPage).setOnClickListener(v -> jumpToPage(currentPageIndex + 1));
        findViewById(R.id.btnPrevPage).setOnClickListener(v -> jumpToPage(currentPageIndex - 1));
        
        // Fast Forward & Rewind (Simulated by jumping sentences/paragraphs)
        findViewById(R.id.btnForward).setOnClickListener(v -> {
            Toast.makeText(this, "Fast Forwarding...", Toast.LENGTH_SHORT).show();
            jumpToPage(currentPageIndex + 1);
        });
        
        findViewById(R.id.btnRewind).setOnClickListener(v -> {
            Toast.makeText(this, "Rewinding...", Toast.LENGTH_SHORT).show();
            jumpToPage(currentPageIndex - 1);
        });

        // More Options Menu
        ImageButton btnMoreOptions = findViewById(R.id.btnMoreOptionsPlayer);
        btnMoreOptions.setOnClickListener(v -> showMoreOptionsMenu(v));
    }

    private void processTextIntoPages(String text) {
        pages.clear();
        String[] chunks = text.split("\n\n");
        for (String chunk : chunks) {
            if (!chunk.trim().isEmpty()) {
                pages.add(chunk.trim());
            }
        }
        if (pages.isEmpty()) {
            pages.add(text);
        }
    }

    private void updateDisplay() {
        if (pages.isEmpty()) return;
        tvPlayerText.setText(pages.get(currentPageIndex));
        tvPageIndicator.setText("Page " + (currentPageIndex + 1) + " of " + pages.size() + " | Status: " + (isPlaying ? "Playing" : "Paused"));
    }

    private void togglePlayPause() {
        if (isPlaying) {
            tts.stop();
            isPlaying = false;
            btnPlayPause.setText("PLAY");
            updateDisplay();
        } else {
            isPlaying = true;
            btnPlayPause.setText("PAUSE");
            updateDisplay();
            playCurrentPage(false);
        }
    }

    private void playCurrentPage(boolean announcePageNumber) {
        if (pages.isEmpty() || !isPlaying) return;
        
        if (announcePageNumber) {
            tts.speak("Page " + (currentPageIndex + 1), TextToSpeech.QUEUE_FLUSH, null, "ANNOUNCE_" + currentPageIndex);
            tts.speak(pages.get(currentPageIndex), TextToSpeech.QUEUE_ADD, null, "PAGE_" + currentPageIndex);
        } else {
            tts.speak(pages.get(currentPageIndex), TextToSpeech.QUEUE_FLUSH, null, "PAGE_" + currentPageIndex);
        }
    }

    private void autoNextPage() {
        if (currentPageIndex < pages.size() - 1 && isPlaying) {
            currentPageIndex++;
            updateDisplay();
            playCurrentPage(true);
        } else {
            isPlaying = false;
            btnPlayPause.setText("PLAY");
            tvPageIndicator.setText("Reading Completed");
        }
    }

    private void jumpToPage(int newIndex) {
        if (newIndex >= 0 && newIndex < pages.size()) {
            currentPageIndex = newIndex;
            if (isPlaying) {
                playCurrentPage(true);
            }
            updateDisplay();
        } else {
            Toast.makeText(this, "No more pages.", Toast.LENGTH_SHORT).show();
        }
    }

    private void showCancelDialog() {
        new AlertDialog.Builder(this)
            .setTitle("Cancel Reading")
            .setMessage("Do you want to cancel reading?")
            .setPositiveButton("Yes", (dialog, which) -> finish())
            .setNegativeButton("No", null)
            .show();
    }

    @Override
    public void onBackPressed() {
        showCancelDialog();
    }

    private void showMoreOptionsMenu(android.view.View view) {
        PopupMenu popup = new PopupMenu(this, view);
        popup.getMenu().add("TTS Settings (Speed)");
        popup.getMenu().add("Add to Bookmark");
        popup.getMenu().add("Share Text");
        popup.getMenu().add("Sleep Timer");
        
        popup.setOnMenuItemClickListener(item -> {
            switch (item.getTitle().toString()) {
                case "TTS Settings (Speed)":
                    showSpeedDialog();
                    break;
                case "Add to Bookmark":
                    saveBookmark();
                    break;
                case "Share Text":
                    shareText();
                    break;
                case "Sleep Timer":
                    showSleepTimerDialog();
                    break;
            }
            return true;
        });
        popup.show();
    }

    private void showSpeedDialog() {
        String[] speeds = {"0.5x Slow", "1.0x Normal", "1.5x Fast", "2.0x Very Fast"};
        new AlertDialog.Builder(this)
            .setTitle("Select Playback Speed")
            .setItems(speeds, (dialog, which) -> {
                if (which == 0) currentSpeechRate = 0.5f;
                else if (which == 1) currentSpeechRate = 1.0f;
                else if (which == 2) currentSpeechRate = 1.5f;
                else if (which == 3) currentSpeechRate = 2.0f;
                
                tts.setSpeechRate(currentSpeechRate);
                Toast.makeText(this, "Speed updated!", Toast.LENGTH_SHORT).show();
                if (isPlaying) playCurrentPage(false);
            }).show();
    }

    private void saveBookmark() {
        Set<String> bookmarks = prefs.getStringSet("bookmarks", new HashSet<>());
        Set<String> newBookmarks = new HashSet<>(bookmarks);
        
        String preview = pages.get(0);
        if(preview.length() > 30) preview = preview.substring(0, 30) + "...";
        newBookmarks.add("Bookmark: " + preview);
        
        prefs.edit().putStringSet("bookmarks", newBookmarks).apply();
        Toast.makeText(this, "Saved to Bookmarks Library!", Toast.LENGTH_SHORT).show();
    }

    private void shareText() {
        Intent shareIntent = new Intent(Intent.ACTION_SEND);
        shareIntent.setType("text/plain");
        shareIntent.putExtra(Intent.EXTRA_TEXT, fullText);
        startActivity(Intent.createChooser(shareIntent, "Share text via"));
    }

    private void showSleepTimerDialog() {
        String[] timers = {"25 Minutes", "30 Minutes", "45 Minutes", "1 Hour", "90 Minutes", "Cancel Timer"};
        new AlertDialog.Builder(this)
            .setTitle("Set Sleep Timer")
            .setItems(timers, (dialog, which) -> {
                if (sleepTimerRunnable != null) {
                    sleepTimerHandler.removeCallbacks(sleepTimerRunnable);
                }
                if (which == 5) {
                    Toast.makeText(this, "Sleep timer cancelled.", Toast.LENGTH_SHORT).show();
                    return;
                }
                
                int minutes = 0;
                if (which == 0) minutes = 25;
                if (which == 1) minutes = 30;
                if (which == 2) minutes = 45;
                if (which == 3) minutes = 60;
                if (which == 4) minutes = 90;
                
                long delay = (long) minutes * 60 * 1000;
                sleepTimerRunnable = () -> {
                    if (tts != null) tts.stop();
                    finish();
                };
                sleepTimerHandler.postDelayed(sleepTimerRunnable, delay);
                Toast.makeText(this, "Sleep timer set for " + minutes + " minutes.", Toast.LENGTH_SHORT).show();
            }).show();
    }

    @Override
    protected void onDestroy() {
        if (tts != null) {
            tts.stop();
            tts.shutdown();
        }
        if (sleepTimerRunnable != null) {
            sleepTimerHandler.removeCallbacks(sleepTimerRunnable);
        }
        super.onDestroy();
    }
}
