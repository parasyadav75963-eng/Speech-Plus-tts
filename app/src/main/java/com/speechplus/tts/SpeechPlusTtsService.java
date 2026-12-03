package com.speechplus.tts;

import android.content.SharedPreferences;
import android.media.AudioDeviceInfo;
import android.media.AudioFormat;
import android.media.AudioManager;
import android.os.Build;
import android.os.Bundle;
import android.speech.tts.SynthesisCallback;
import android.speech.tts.SynthesisRequest;
import android.speech.tts.TextToSpeech;
import android.speech.tts.TextToSpeechService;
import android.speech.tts.UtteranceProgressListener;
import android.speech.tts.Voice;
import java.io.ByteArrayOutputStream;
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

    private SharedPreferences prefs;
    private AudioManager audioManager;
    private final ConcurrentHashMap<String, TextToSpeech> enginePool = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, Boolean> engineReady = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, CountDownLatch> pendingLatches = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, CachedPcm> pcmCache = new ConcurrentHashMap<>();
    private final AtomicLong activeGen = new AtomicLong(0);
    private final Pattern DEVANAGARI = Pattern.compile("[\\u0900-\\u097F]");
    private final Pattern REPEAT_CHARS = Pattern.compile("([.!?,\\-*_=~])\\1{2,}");

    private static class Chunk {
        final String text, lang;
        Chunk(String t, String l) { text = t; lang = l; }
    }

    private static class CachedPcm {
        final int sr;
        final byte[] pcm;
        CachedPcm(int sr, byte[] pcm) { this.sr = sr; this.pcm = pcm; }
    }

    @Override
    public void onCreate() {
        super.onCreate();
        prefs = getSharedPreferences("SpeechPlusPrefs", MODE_PRIVATE);
        audioManager = (AudioManager) getSystemService(AUDIO_SERVICE);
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
        try { initLatch.await(1500, TimeUnit.MILLISECONDS); } catch (InterruptedException ignored) {}
        return tts;
    }

    private void releaseLatch(String id) {
        if (id == null) return;
        CountDownLatch l = pendingLatches.remove(id);
        if (l != null) l.countDown();
    }

    private boolean isHeadsetConnected() {
        if (audioManager == null) return false;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            for (AudioDeviceInfo d : audioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS)) {
                int t = d.getType();
                if (t == AudioDeviceInfo.TYPE_WIRED_HEADSET || t == AudioDeviceInfo.TYPE_WIRED_HEADPHONES
                        || t == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP || t == AudioDeviceInfo.TYPE_USB_HEADSET) {
                    return true;
                }
            }
            return false;
        }
        return audioManager.isWiredHeadsetOn() || audioManager.isBluetoothA2dpOn();
    }

    @Override
    protected void onSynthesizeText(SynthesisRequest request, SynthesisCallback callback) {
        if (request == null || callback == null) return;
        long gen = activeGen.incrementAndGet();

        String raw = request.getCharSequenceText() != null ? request.getCharSequenceText().toString() : "";
        String text = preprocessText(raw);
        if (text.isEmpty()) {
            callback.start(22050, AudioFormat.ENCODING_PCM_16BIT, 1);
            callback.done();
            return;
        }

        int mode = prefs.getInt("tts_mode", 2);
        boolean headsetBoost = prefs.getBoolean("headset_boost", true) && isHeadsetConnected();
        String cacheKey = (text.length() <= 24) ? (text + "|" + mode + "|" + request.getSpeechRate() + "|" + request.getPitch() + "|" + headsetBoost) : null;

        if (cacheKey != null) {
            CachedPcm hit = pcmCache.get(cacheKey);
            if (hit != null && activeGen.get() == gen) {
                callback.start(hit.sr, AudioFormat.ENCODING_PCM_16BIT, 1);
                int off = 0;
                while (off < hit.pcm.length && activeGen.get() == gen) {
                    int n = Math.min(4096, hit.pcm.length - off);
                    callback.audioAvailable(hit.pcm, off, n);
                    off += n;
                }
                callback.done();
                return;
            }
        }

        List<Chunk> chunks = buildChunks(text, mode);
        boolean warmupGuard = prefs.getBoolean("warmup_guard", true);
        boolean volBoost = prefs.getBoolean("volume_boost", false);
        int[] activeSr = new int[]{0};
        ByteArrayOutputStream rec = (cacheKey != null) ? new ByteArrayOutputStream() : null;

        try {
            for (Chunk ch : chunks) {
                if (activeGen.get() != gen) break;
                synthesizeChunk(ch, request, callback, gen, volBoost, warmupGuard, headsetBoost, activeSr, rec);
            }
            if (activeSr[0] > 0 && warmupGuard && activeGen.get() == gen) {
                writeSilence(callback, activeSr[0], 12);
            }
            if (rec != null && activeSr[0] > 0 && activeGen.get() == gen && rec.size() > 0 && rec.size() < 200000) {
                if (pcmCache.size() > 40) pcmCache.clear();
                pcmCache.put(cacheKey, new CachedPcm(activeSr[0], rec.toByteArray()));
            }
        } catch (Throwable t) {
            if (activeSr[0] == 0) callback.error();
        } finally {
            if (activeSr[0] == 0) callback.start(22050, AudioFormat.ENCODING_PCM_16BIT, 1);
            callback.done();
        }
    }

    private String preprocessText(String s) {
        if (s == null) return "";
        s = REPEAT_CHARS.matcher(s).replaceAll("$1");

        int punct = prefs.getInt("punctuation_level", 1);
        if (punct == 0) {
            s = s.replaceAll("[\\p{Punct}।]", " ");
        } else if (punct == 2) {
            s = s.replace("@", " at ").replace("#", " hash ").replace("%", " percent ")
                 .replace("&", " and ").replace("/", " slash ").replace("+", " plus ")
                 .replace("=", " equals ").replace("*", " star ").replace("$", " dollar ").replace("₹", " rupees ");
        } else if (punct == 3) {
            s = s.replace("@", " at ").replace("#", " hash ").replace("%", " percent ")
                 .replace("&", " and ").replace("/", " slash ").replace("+", " plus ")
                 .replace("=", " equals ").replace("*", " star ").replace("$", " dollar ").replace("₹", " rupees ")
                 .replace(".", " dot ").replace(",", " comma ").replace("?", " question mark ")
                 .replace("!", " exclamation ").replace(":", " colon ").replace(";", " semicolon ")
                 .replace("-", " dash ").replace("(", " open paren ").replace(")", " close paren ");
        }

        int numFmt = prefs.getInt("number_format", 0);
        if (numFmt > 0) {
            Matcher m = Pattern.compile("\\d{2,}").matcher(s);
            StringBuffer sb = new StringBuffer();
            while (m.find()) m.appendReplacement(sb, formatNumber(m.group(), numFmt));
            m.appendTail(sb);
            s = sb.toString();
        }
        return s.replaceAll("\\s+", " ").trim();
    }

    private String formatNumber(String num, int fmt) {
        int len = num.length();
        if (fmt == 1) return num.replaceAll("(.)", "$1 ").trim();
        if (fmt == 2) return num.replaceAll("(\\d{2})(?=\\d)", "$1 ").trim();
        if (fmt == 3) return num.replaceAll("(\\d{3})(?=\\d)", "$1 ").trim();
        if (fmt == 4) {
            if (len == 10) return num.substring(0, 3) + " " + num.substring(3, 6) + " " + num.substring(6);
            if (len == 4) return num.substring(0, 2) + " " + num.substring(2);
            if (len >= 5) return num.replaceAll("(\\d{3})(?=\\d)", "$1 ").trim();
        }
        return num;
    }

    private List<Chunk> buildChunks(String text, int mode) {
        List<Chunk> list = new ArrayList<>();
        String prefLatin = prefs.getString("pref_latin_lang", "en");
        if (mode == 0) { list.add(new Chunk(text, prefLatin)); return list; }
        if (mode == 1) { list.add(new Chunk(text, DEVANAGARI.matcher(text).find() ? "hi" : prefLatin)); return list; }
        int numLang = prefs.getInt("number_lang", 0);
        StringBuilder cur = new StringBuilder();
        String curLang = null;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            String cLang;
            if (c >= '\u0900' && c <= '\u097F') cLang = "hi";
            else if (Character.isDigit(c)) cLang = (numLang == 1) ? prefLatin : (numLang == 2 ? "hi" : (curLang != null ? curLang : prefLatin));
            else if (Character.isLetter(c)) cLang = prefLatin;
            else cLang = (curLang != null) ? curLang : prefLatin;

            if (curLang != null && !cLang.equals(curLang) && cur.length() > 0) {
                list.add(new Chunk(cur.toString().trim(), curLang));
                cur.setLength(0);
            }
            curLang = cLang;
            cur.append(c);
        }
        if (cur.length() > 0) list.add(new Chunk(cur.toString().trim(), curLang != null ? curLang : prefLatin));
        return list;
    }

    private void synthesizeChunk(Chunk ch, SynthesisRequest req, SynthesisCallback cb, long gen,
                                 boolean volBoost, boolean warmupGuard, boolean headsetBoost,
                                 int[] activeSr, ByteArrayOutputStream rec) {
        if (ch.text == null || ch.text.isEmpty() || activeGen.get() != gen) return;

        String pkg = "", variant = "Default Voice";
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

        if (headsetBoost) rate *= 1.15f;

        TextToSpeech tts = getOrInitEngine(pkg);
        if (tts == null || !Boolean.TRUE.equals(engineReady.get(pkg))) return;

        tts.setSpeechRate(Math.max(0.25f, Math.min(4.0f, rate)));
        tts.setPitch(Math.max(0.25f, Math.min(2.0f, pitch)));
        tts.setLanguage("hi".equals(ch.lang) ? new Locale("hi", "IN") : Locale.US);

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP && variant != null && !variant.startsWith("Default")) {
            try {
                Set<Voice> vs = tts.getVoices();
                if (vs != null) for (Voice v : vs) if (variant.equals(v.getName())) { tts.setVoice(v); break; }
            } catch (Throwable ignored) {}
        }

        File outFile = new File(getCacheDir(), "sp_" + gen + "_" + System.nanoTime() + ".wav");
        String uttId = "sp_" + gen + "_" + System.nanoTime();
        CountDownLatch latch = new CountDownLatch(1);
        pendingLatches.put(uttId, latch);

        try {
            if (tts.synthesizeToFile(ch.text, new Bundle(), outFile, uttId) == TextToSpeech.SUCCESS) {
                latch.await(8000, TimeUnit.MILLISECONDS);
                if (activeGen.get() == gen && outFile.exists() && outFile.length() > 44) {
                    streamWavClean(outFile, cb, gen, vol * (volBoost ? 1.35f : 1.0f), warmupGuard, activeSr, rec);
                }
            }
        } catch (Exception ignored) {
        } finally {
            pendingLatches.remove(uttId);
            try { outFile.delete(); } catch (Exception ignored) {}
        }
    }

    private short applySoftLimit(double sample, float gain) {
        double v = (sample / 32768.0) * gain;
        if (gain > 1.0f) v = Math.tanh(v);
        int out = (int) Math.round(v * 32767.0);
        return (short) Math.max(-32768, Math.min(32767, out));
    }

    private void streamWavClean(File wav, SynthesisCallback cb, long gen, float gain,
                                boolean warmupGuard, int[] activeSr, ByteArrayOutputStream rec) {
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

            if (activeSr[0] == 0) {
                activeSr[0] = srcSr;
                cb.start(srcSr, AudioFormat.ENCODING_PCM_16BIT, 1);
                if (warmupGuard) writeSilence(cb, srcSr, 8);
            }

            int offset = 44;
            int dataBytes = read - 44;
            for (int i = 12; i < Math.min(read - 8, 512); i++) {
                if (data[i] == 'd' && data[i+1] == 'a' && data[i+2] == 't' && data[i+3] == 'a') {
                    int sz = (data[i+4] & 0xFF) | ((data[i+5] & 0xFF) << 8) | ((data[i+6] & 0xFF) << 16) | ((data[i+7] & 0xFF) << 24);
                    offset = i + 8;
                    if (sz > 0 && offset + sz <= read) dataBytes = sz;
                    else dataBytes = read - offset;
                    break;
                }
            }

            int frameBytes = 2 * channels;
            int srcSamples = dataBytes / frameBytes;
            if (srcSamples <= 0) return;

            int targetSr = activeSr[0];
            byte[] outBuf = new byte[4096];
            int outIdx = 0;

            if (srcSr == targetSr) {
                for (int i = 0; i < srcSamples; i++) {
                    if (activeGen.get() != gen) return;
                    int pos = offset + i * frameBytes;
                    short s = (short) ((data[pos] & 0xFF) | (data[pos + 1] << 8));
                    short sc = (gain == 1.0f) ? s : applySoftLimit(s, gain);
                    outBuf[outIdx++] = (byte) (sc & 0xFF);
                    outBuf[outIdx++] = (byte) ((sc >> 8) & 0xFF);
                    if (outIdx >= outBuf.length) {
                        cb.audioAvailable(outBuf, 0, outIdx);
                        if (rec != null) rec.write(outBuf, 0, outIdx);
                        outIdx = 0;
                    }
                }
            } else {
                int dstSamples = (int) ((long) srcSamples * targetSr / srcSr);
                double ratio = (double) srcSr / targetSr;
                for (int i = 0; i < dstSamples; i++) {
                    if (activeGen.get() != gen) return;
                    double srcPos = i * ratio;
                    int idx0 = Math.min(srcSamples - 1, (int) srcPos);
                    int idx1 = Math.min(srcSamples - 1, idx0 + 1);
                    double frac = srcPos - idx0;
                    int p0 = offset + idx0 * frameBytes, p1 = offset + idx1 * frameBytes;
                    short s0 = (short) ((data[p0] & 0xFF) | (data[p0 + 1] << 8));
                    short s1 = (short) ((data[p1] & 0xFF) | (data[p1 + 1] << 8));
                    short sc = applySoftLimit(s0 + (s1 - s0) * frac, gain);
                    outBuf[outIdx++] = (byte) (sc & 0xFF);
                    outBuf[outIdx++] = (byte) ((sc >> 8) & 0xFF);
                    if (outIdx >= outBuf.length) {
                        cb.audioAvailable(outBuf, 0, outIdx);
                        if (rec != null) rec.write(outBuf, 0, outIdx);
                        outIdx = 0;
                    }
                }
            }
            if (outIdx > 0 && activeGen.get() == gen) {
                cb.audioAvailable(outBuf, 0, outIdx);
                if (rec != null) rec.write(outBuf, 0, outIdx);
            }
        } catch (Throwable ignored) {}
    }

    private void writeSilence(SynthesisCallback cb, int sr, int ms) {
        int bytes = (sr * 2 * ms) / 1000;
        if (bytes % 2 != 0) bytes++;
        cb.audioAvailable(new byte[bytes], 0, bytes);
    }

    @Override
    protected void onStop() {
        activeGen.incrementAndGet();
        for (CountDownLatch l : pendingLatches.values()) l.countDown();
        pendingLatches.clear();
        for (TextToSpeech tts : enginePool.values()) { try { tts.stop(); } catch (Exception ignored) {} }
    }

    @Override protected int onIsLanguageAvailable(String l, String c, String v) { return TextToSpeech.LANG_AVAILABLE; }
    @Override protected String[] onGetLanguage() { return new String[]{"eng", "USA", ""}; }
    @Override protected int onLoadLanguage(String l, String c, String v) { return TextToSpeech.LANG_AVAILABLE; }

    @Override
    public void onDestroy() {
        onStop();
        pcmCache.clear();
        for (TextToSpeech tts : enginePool.values()) { try { tts.shutdown(); } catch (Exception ignored) {} }
        enginePool.clear();
        engineReady.clear();
        super.onDestroy();
    }
}
