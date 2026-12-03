package com.speechplus.tts;

import android.content.Intent;
import android.content.SharedPreferences;
import android.media.AudioAttributes;
import android.media.AudioFormat;
import android.media.AudioManager;
import android.media.AudioTrack;
import android.os.Build;
import android.os.Bundle;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import androidx.appcompat.app.AppCompatActivity;

public class WelcomeActivity extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        ScrollView sv = new ScrollView(this);
        sv.setBackgroundColor(0xFF121212);

        LinearLayout ll = new LinearLayout(this);
        ll.setOrientation(LinearLayout.VERTICAL);
        ll.setPadding(48, 72, 48, 48);

        TextView t1 = new TextView(this);
        t1.setText("Welcome to Speech Plus TTS");
        t1.setTextSize(26);
        t1.setTextColor(0xFF00E676);
        t1.setTypeface(null, android.graphics.Typeface.BOLD);
        ll.addView(t1);

        TextView t2 = new TextView(this);
        t2.setText("Zero-Lag Multilingual Text-to-Speech Engine");
        t2.setTextSize(15);
        t2.setTextColor(0xFF80CBC4);
        t2.setPadding(0, 10, 0, 24);
        ll.addView(t2);

        TextView tInfo = new TextView(this);
        tInfo.setText(
            "Designed for blind and visually impaired users with speed and clarity:\n\n" +
            "• 100% Locked Accessibility Volume (Direct PCM Streaming)\n" +
            "• Instant Multi-Language Switching (Mode 0, Mode 1 & Dual Mode)\n" +
            "• Full A-Z Device Languages & Voice Variants\n" +
            "• Warm-Up & Tail Guard — Zero Cut Words\n" +
            "• Developed by Paras Yadav (Interested Technology for Blind)"
        );
        tInfo.setTextSize(15);
        tInfo.setTextColor(0xFFE0E0E0);
        tInfo.setLineSpacing(8f, 1f);
        tInfo.setPadding(0, 0, 0, 36);
        ll.addView(tInfo);

        Button btnStart = new Button(this);
        btnStart.setText("OK, Let's Start");
        btnStart.setTextSize(16);
        btnStart.setTextColor(0xFF000000);
        btnStart.setBackgroundColor(0xFF00E676);
        btnStart.setPadding(32, 28, 32, 28);
        btnStart.setOnClickListener(v -> {
            SharedPreferences p = getSharedPreferences("SpeechPlusPrefs", MODE_PRIVATE);
            p.edit().putBoolean("welcome_shown", true).apply();
            startActivity(new Intent(this, MainActivity.class));
            finish();
        });
        ll.addView(btnStart);

        sv.addView(ll);
        setContentView(sv);
        playWelcomeSound();
    }

    private void playWelcomeSound() {
        new Thread(() -> {
            try {
                int sr = 22050;
                double[] notes = {523.25, 659.25, 783.99, 1046.50};
                int step = sr / 6;
                short[] pcm = new short[step * notes.length];
                for (int n = 0; n < notes.length; n++) {
                    for (int i = 0; i < step; i++) {
                        double env = Math.sin(Math.PI * i / step);
                        double s = Math.sin(2.0 * Math.PI * notes[n] * i / sr) * env * 0.35;
                        pcm[n * step + i] = (short) (s * Short.MAX_VALUE);
                    }
                }
                AudioTrack at = (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP)
                    ? new AudioTrack.Builder()
                        .setAudioAttributes(new AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_ASSISTANCE_ACCESSIBILITY)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build())
                        .setAudioFormat(new AudioFormat.Builder().setSampleRate(sr)
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
                        .setBufferSizeInBytes(pcm.length * 2)
                        .setTransferMode(AudioTrack.MODE_STATIC).build()
                    : new AudioTrack(AudioManager.STREAM_MUSIC, sr, AudioFormat.CHANNEL_OUT_MONO,
                        AudioFormat.ENCODING_PCM_16BIT, pcm.length * 2, AudioTrack.MODE_STATIC);
                at.write(pcm, 0, pcm.length);
                at.play();
                Thread.sleep(750);
                at.release();
            } catch (Throwable ignored) {}
        }).start();
    }
}
