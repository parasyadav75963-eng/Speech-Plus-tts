package com.speechplus.tts;

import android.content.Context;
import android.speech.tts.TextToSpeech;
import java.util.ArrayList;
import java.util.List;

public class TtsScanner {
    
    // यह फंक्शन फोन के सारे इंजनों को स्कैन करेगा
    public static List<TextToSpeech.EngineInfo> getAvailableEngines(Context context) {
        // हम चुपचाप बैकग्राउंड में एक टेम्पररी TTS ऑब्जेक्ट बनाकर इंजनों की लिस्ट निकालेंगे
        TextToSpeech tempTts = new TextToSpeech(context, status -> {});
        List<TextToSpeech.EngineInfo> allEngines = tempTts.getEngines();
        List<TextToSpeech.EngineInfo> realEngines = new ArrayList<>();
        
        if (allEngines != null) {
            for (TextToSpeech.EngineInfo engine : allEngines) {
                // मास्टर स्ट्रोक: अगर इंजन का नाम हमारा अपना पैकेज नेम है, तो उसे लिस्ट में मत जोड़ो!
                if (!engine.name.equals(context.getPackageName())) {
                    realEngines.add(engine);
                }
            }
        }
        
        // स्कैनिंग के तुरंत बाद टेम्पररी TTS को बंद कर देंगे ताकि बैटरी और मेमोरी बचे
        tempTts.shutdown();
        
        return realEngines;
    }
}
