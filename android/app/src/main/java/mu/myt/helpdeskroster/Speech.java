package mu.myt.helpdeskroster;

import android.content.Context;
import android.content.SharedPreferences;
import android.speech.tts.TextToSpeech;
import android.util.Log;
import java.util.Locale;

/** Shared text-to-speech helpers: the read-aloud switch and picking an English voice the phone has. */
final class Speech {
    static final String TAG = "HelpdeskRoster";
    private static final String PREFS = "voice";

    private Speech() { }

    /** Whether reminders are read aloud; on unless the person switched it off in the app. */
    static boolean enabled(Context c) {
        return c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean("on", true);
    }

    static void setEnabled(Context c, boolean on) {
        SharedPreferences.Editor e = c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit();
        e.putBoolean("on", on).apply();
    }

    /** Sets the first English voice the engine can speak (UK, then US, then any English). Returns it, or null. */
    static Locale pickEnglish(TextToSpeech t) {
        Locale[] wanted = {Locale.UK, Locale.US, Locale.ENGLISH};
        for (Locale l : wanted) {
            try {
                if (t.isLanguageAvailable(l) >= TextToSpeech.LANG_AVAILABLE) {
                    int r = t.setLanguage(l);
                    if (r >= TextToSpeech.LANG_AVAILABLE) return l;
                }
            } catch (Exception e) {
                Log.w(TAG, "voice language check failed for " + l, e);
            }
        }
        return null;
    }
}
