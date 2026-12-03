package com.speechplus.tts;

import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.speech.tts.TextToSpeech;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class TtsScanner {
    public static class EngineItem {
        public final String packageName, label;
        public EngineItem(String p, String l) { packageName = p; label = l; }
        @Override public String toString() { return label; }
    }

    public static List<EngineItem> getInstalledEngines(Context ctx) {
        List<EngineItem> list = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        String self = ctx.getPackageName();
        try {
            PackageManager pm = ctx.getPackageManager();
            List<ResolveInfo> res = pm.queryIntentServices(new Intent(TextToSpeech.Engine.INTENT_ACTION_TTS_SERVICE), 0);
            if (res != null) {
                for (ResolveInfo ri : res) {
                    if (ri.serviceInfo == null) continue;
                    String pkg = ri.serviceInfo.packageName;
                    if (pkg == null || pkg.equals(self) || seen.contains(pkg)) continue;
                    seen.add(pkg);
                    CharSequence cs = ri.loadLabel(pm);
                    list.add(new EngineItem(pkg, (cs != null && cs.length() > 0) ? cs.toString().trim() : pkg));
                }
            }
        } catch (Throwable ignored) {}
        Collections.sort(list, (a, b) -> a.label.compareToIgnoreCase(b.label));
        return list;
    }
}
