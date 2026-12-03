package com.speechplus.tts;

import android.content.SharedPreferences;
import android.media.AudioFormat;
import android.os.Build;
import android.os.Bundle;
import android.speech.tts.SynthesisCallback;
import android.speech.tts.SynthesisRequest;
import android.speech.tts.TextToSpeech;
import android.speech.tts.TextToSpeechService;
import android.speech.tts.UtteranceProgressListener;
import android.speech.tts.Voice;
import java.io.File;
import java.io.FileInputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.json.JSONObject;

public class SpeechPlusTtsService extends TextToSpeechService {

    private static final int TARGET_SR = 22050;
    private SharedPreferences prefs;
    private final ConcurrentHashMap<String, TextToSpeech> enginePool = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, Boolean> engineReady = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, CountDownLatch> pendingLatches = new ConcurrentHashMap<>();
    private final AtomicLong activeGen = new AtomicLong(0);
    private final Pattern DEVANAGARI = Pattern.compile("[\\u0900-\\u097F]");

    private static class Chunk {
        final String text, lang;
        Chunk(String t, String l) { text = t; lang = l; }
    }

    @Override
    public void onCreate() {
        super.onCreate();
        prefs = getSharedPreferences("SpeechPlusPrefs", MODE_PRIVATE);
        prewarmConfiguredEngines();
    }

    private void prewarmConfiguredEngines() {
        String p1 = prefs.getString("primary_engine", "");
        String p2 = prefs.getString("secondary_engine", "");
        if (!p1.isEmpty()) getOrInitEngine(p1);
        if (!p2.isEmpty()) getOrInitEngine(p2);
        if (p1.isEmpty() && p2.isEmpty()) getOrInitEngine("");
    }

    private TextToSpeech getOrInitEngine(String pkg) {
        final String key = (pkg == null) ? "" : pkg;
        TextToSpeech existing = enginePool.get(key);
        if (existing != null) return existing;

        final CountDownLatch initLatch = new CountDownLatch(1);
        TextToSpeech.OnInitListener listener = status -> {
            engineReady.put(key, status == TextToSpeech.SUCCESS);
            initLatch.countDown();
        };
        TextToSpeech tts = key.isEmpty() ? new TextToSpeech(this, listener) : new TextToSpeech(this, listener, key);
        tts.setOnUtteranceProgressListener(new UtteranceProgressListener() {
            @Override public void onStart(String id) {}
            @Override public void onDone(String id) { releaseLatch(id); }
            @Override public void onError(String id) { releaseLatch(id); }
            @Override public void onError(String id, int code) { releaseLatch(id); }
            @Override public void onStop(String id, boolean inter) { releaseLatch(id); }
        });
        enginePool.put(key, tts);
        try { initLatch.await(1800, TimeUnit.MILLISECONDS); } catch (InterruptedException ignored) {}
        return tts;
    }

    private void releaseLatch(String id) {
        if (id == null) return;
        CountDownLatch l = pendingLatches.remove(id);
        if (l != null) l.countDown();
    }

    @Override
    protected void onSynthesizeText(SynthesisRequest request, SynthesisCallback callback) {
        if (request == null || callback == null) return;
        long gen = activeGen.incrementAndGet();

        String raw = request.getCharSequenceText() != null ? request.getCharSequenceText().toString() : "";
        String text = preprocessText(raw);
        if (text.isEmpty()) {
            callback.start(TARGET_SR, AudioFormat.ENCODING_PCM_16BIT, 1);
            callback.done();
            return;
        }

        int mode = prefs.getInt("tts_mode", 2);
        List<Chunk> chunks = buildChunks(text, mode);
        boolean started = false;
        boolean warmupGuard = prefs.getBoolean("warmup_guard", true);
        boolean volBoost = prefs.getBoolean("volume_boost", false);

        try {
            callback.start(TARGET_SR, AudioFormat.ENCODING_PCM_16BIT, 1);
            started = true;
            if (warmupGuard) writeSilence(callback, 12);

            for (Chunk ch : chunks) {
                if (activeGen.get() != gen) break;
                synthesizeChunkToPcm(ch, request, callback, gen, volBoost);
            }
            if (warmupGuard && activeGen.get() == gen) writeSilence(callback, 20);
        } catch (Throwable t) {
            if (!started) callback.error();
        } finally {
            if (started) callback.done();
        }
    }

    private String preprocessText(String s) {
        if (s == null) return "";
        int punct = prefs.getInt("punctuation_level", 1);
        if (punct == 0) {
            s = s.replaceAll("[\\p{Punct}।]", " ");
        } else if (punct == 2) {
            s = s.replace("@", " at ").replace("#", " hash ").replace("%", " percent ")
                 .replace("&", " and ").replace("/", " slash ").replace("+", " plus ");
        }
        int numFmt = prefs.getInt("number_format", 0);
        if (numFmt == 1) {
            Matcher m = Pattern.compile("\\d{2,}").matcher(s);
            StringBuffer sb = new StringBuffer();
            while (m.find()) {
                m.appendReplacement(sb, m.group().replaceAll("(.)", "$1 ").trim());
            }
            m.appendTail(sb);
            s = sb.toString();
        }
        return s.replaceAll("\\s+", " ").trim();
    }

    private List<Chunk> buildChunks(String text, int mode) {
        List<Chunk> list = new ArrayList<>();
        if (mode == 0) {
            list.add(new Chunk(text, "en"));
            return list;
        }
        if (mode == 1) {
            list.add(new Chunk(text, DEVANAGARI.matcher(text).find() ? "hi" : "en"));
            return list;
        }
        int numLang = prefs.getInt("number_lang", 0);
        StringBuilder cur = new StringBuilder();
        String curLang = null;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            String cLang;
            if (c >= '\u0900' && c <= '\u097F') cLang = "hi";
            else if (Character.isDigit(c)) cLang = (numLang == 1) ? "en" : (numLang == 2 ? "hi" : (curLang != null ? curLang : "en"));
            else if (Character.isLetter(c)) cLang = "en";
            else cLang = (curLang != null) ? curLang : "en";

            if (curLang != null && !cLang.equals(curLang) && cur.length() > 0) {
                list.add(new Chunk(cur.toString().trim(), curLang));
                cur.setLength(0);
            }
            curLang = cLang;
            cur.append(c);
        }
        if (cur.length() > 0) list.add(new Chunk(cur.toString().trim(), curLang != null ? curLang : "en"));
        return list;
    }

    private void synthesizeChunkToPcm(Chunk ch, SynthesisRequest req, SynthesisCallback cb, long gen, boolean volBoost) {
        if (ch.text == null || ch.text.isEmpty() || activeGen.get() != gen) return;

        String pkg = "";
        String variant = "Default Voice";
        float rate = req.getSpeechRate() / 100.0f;
        float pitch = req.getPitch() / 100.0f;
        float vol = 1.0f;

        boolean forceRate = prefs.getBoolean("force_rate", false);
        boolean forcePitch = prefs.getBoolean("force_pitch", false);

        try {
            String rawMap = prefs.getString("lang_map_" + ch.lang, "");
            if (!rawMap.isEmpty()) {
                JSONObject o = new JSONObject(rawMap);
                String mp = o.optString("engine_pkg", "disabled");
                if (!"disabled".equals(mp) && !mp.isEmpty()) {
                    pkg = mp;
                    variant = o.optString("voice_variant", "Default Voice");
                    if (forceRate) rate = (float) o.optDouble("rate", rate);
                    if (forcePitch) pitch = (float) o.optDouble("pitch", pitch);
                    vol = o.optInt("volume", 100) / 100.0f;
                }
            }
        } catch (Exception ignored) {}

        if (pkg.isEmpty()) {
            pkg = "hi".equals(ch.lang) ? prefs.getString("secondary_engine", "") : prefs.getString("primary_engine", "");
            if (pkg.isEmpty()) pkg = prefs.getString("primary_engine", "");
        }

        TextToSpeech tts = getOrInitEngine(pkg);
        if (tts == null || !Boolean.TRUE.equals(engineReady.get(pkg))) return;

        tts.setSpeechRate(Math.max(0.25f, Math.min(4.0f, rate)));
        tts.setPitch(Math.max(0.25f, Math.min(2.0f, pitch)));
        tts.setLanguage("hi".equals(ch.lang) ? new Locale("hi", "IN") : Locale.US);

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP && variant != null && !variant.startsWith("Default")) {
            try {
                Set<Voice> vs = tts.getVoices();
                if (vs != null) {
                    for (Voice v : vs) {
                        if (variant.equals(v.getName())) { tts.setVoice(v); break; }
                    }
                }
            } catch (Throwable ignored) {}
        }

        File outFile = new File(getCacheDir(), "sp_" + gen + "_" + System.nanoTime() + ".wav");
        String uttId = "sp_" + gen + "_" + System.nanoTime();
        CountDownLatch latch = new CountDownLatch(1);
        pendingLatches.put(uttId, latch);

        try {
            Bundle b = new Bundle();
            int res = tts.synthesizeToFile(ch.text, b, outFile, uttId);
            if (res == TextToSpeech.SUCCESS) {
                latch.await(10000, TimeUnit.MILLISECONDS);
                if (activeGen.get() == gen && outFile.exists() && outFile.length() > 44) {
                    streamWavToCallback(outFile, cb, gen, vol * (volBoost ? 1.45f : 1.0f));
                }
            }
        } catch (Exception ignored) {
        } finally {
            pendingLatches.remove(uttId);
            try { outFile.delete(); } catch (Exception ignored) {}
        }
    }

    private void streamWavToCallback(File wav, SynthesisCallback cb, long gen, float gain) {
        try (FileInputStream fis = new FileInputStream(wav)) {
            int len = (int) wav.length();
            byte[] data = new byte[len];
            int read = 0;
            while (read < len) {
                int r = fis.read(data, read, len - read);
                if (r <= 0) break;
                read += r;
            }
            if (read <= 44) return;

            int channels = (data[22] & 0xFF) | ((data[23] & 0xFF) << 8);
            int srcSr = (data[24] & 0xFF) | ((data[25] & 0xFF) << 8) | ((data[26] & 0xFF) << 16) | ((data[27] & 0xFF) << 24);
            if (channels < 1) channels = 1;
            if (srcSr < 8000 || srcSr > 48000) srcSr = 22050;

            int offset = 44;
            for (int i = 12; i < Math.min(read - 8, 256); i++) {
                if (data[i] == 'd' && data[i+1] == 'a' && data[i+2] == 't' && data[i+3] == 'a') {
                    offset = i + 8;
                    break;
                }
            }

            int frameBytes = 2 * channels;
            int srcSamples = (read - offset) / frameBytes;
            if (srcSamples <= 0) return;

            int dstSamples = (int) ((long) srcSamples * TARGET_SR / srcSr);
            byte[] outBuf = new byte[4096];
            int outIdx = 0;
            double ratio = (double) srcSr / TARGET_SR;

            for (int i = 0; i < dstSamples; i++) {
                if (activeGen.get() != gen) return;
                int sIdx = Math.min(srcSamples - 1, (int) (i * ratio));
                int pos = offset + sIdx * frameBytes;
                short sample = (short) ((data[pos] & 0xFF) | (data[pos + 1] << 8));
                int scaled = Math.round(sample * gain);
                if (scaled > 32767) scaled = 32767;
                else if (scaled < -32768) scaled = -32768;

                outBuf[outIdx++] = (byte) (scaled & 0xFF);
                outBuf[outIdx++] = (byte) ((scaled >> 8) & 0xFF);
                if (outIdx >= outBuf.length) {
                    cb.audioAvailable(outBuf, 0, outIdx);
                    outIdx = 0;
                }
            }
            if (outIdx > 0 && activeGen.get() == gen) {
                cb.audioAvailable(outBuf, 0, outIdx);
            }
        } catch (Throwable ignored) {}
    }

    private void writeSilence(SynthesisCallback cb, int ms) {
        int bytes = (TARGET_SR * 2 * ms) / 1000;
        if (bytes % 2 != 0) bytes++;
        cb.audioAvailable(new byte[bytes], 0, bytes);
    }

    @Override
    protected void onStop() {
        activeGen.incrementAndGet();
        for (CountDownLatch l : pendingLatches.values()) l.countDown();
        pendingLatches.clear();
        for (TextToSpeech tts : enginePool.values()) {
            try { tts.stop(); } catch (Exception ignored) {}
        }
    }

    @Override protected int onIsLanguageAvailable(String l, String c, String v) { return TextToSpeech.LANG_AVAILABLE; }
    @Override protected String[] onGetLanguage() { return new String[]{"eng", "USA", ""}; }
    @Override protected int onLoadLanguage(String l, String c, String v) { return TextToSpeech.LANG_AVAILABLE; }

    @Override
    public void onDestroy() {
        onStop();
        for (TextToSpeech tts : enginePool.values()) {
            try { tts.shutdown(); } catch (Exception ignored) {}
        }
        enginePool.clear();
        engineReady.clear();
        super.onDestroy();
    }
}
