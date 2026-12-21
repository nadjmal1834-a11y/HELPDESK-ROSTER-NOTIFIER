package mu.myt.helpdeskroster;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.media.AudioAttributes;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.speech.tts.TextToSpeech;
import android.speech.tts.UtteranceProgressListener;
import android.util.Log;

/**
 * Reads a reminder aloud. A broadcast receiver only has about 10 seconds, which a cold speech
 * engine plus a long sentence can run past, so the speaking happens in a short foreground service.
 */
public class SpeakService extends Service {
    private static final String CHANNEL = "duty_voice";
    private static final int NOTE_ID = 4242;
    private final Handler h = new Handler(Looper.getMainLooper());
    private TextToSpeech tts;

    /** Starts the service; returns false when the phone does not allow it, so the caller can speak itself. */
    static boolean start(Context c, String say, boolean alarm) {
        Intent i = new Intent(c, SpeakService.class).putExtra("say", say).putExtra("alarm", alarm);
        try {
            if (Build.VERSION.SDK_INT >= 26) c.startForegroundService(i); else c.startService(i);
            return true;
        } catch (Exception e) {
            Log.w(Speech.TAG, "voice service not allowed to start, speaking from the alarm instead", e);
            return false;
        }
    }

    @Override public int onStartCommand(Intent in, int flags, int startId) {
        goForeground();
        String say = in == null ? null : in.getStringExtra("say");
        boolean alarm = in != null && in.getBooleanExtra("alarm", false);
        if (say == null || say.isEmpty()) { stopSelf(); return START_NOT_STICKY; }
        h.removeCallbacksAndMessages(null);
        h.postDelayed(() -> { Log.w(Speech.TAG, "reminder speech stopped after 60 s"); stopSelf(); }, 60000);
        if (tts != null) tts.shutdown();
        final TextToSpeech[] t = new TextToSpeech[1];
        t[0] = new TextToSpeech(getApplicationContext(), st -> {
            if (st != TextToSpeech.SUCCESS) { Log.w(Speech.TAG, "reminder voice could not start: " + st); stopSelf(); return; }
            if (Speech.pickEnglish(t[0]) == null) Log.w(Speech.TAG, "no English voice installed; using the engine default");
            t[0].setAudioAttributes(new AudioAttributes.Builder()
                    .setUsage(alarm ? AudioAttributes.USAGE_ALARM : AudioAttributes.USAGE_NOTIFICATION)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build());
            t[0].setOnUtteranceProgressListener(new UtteranceProgressListener() {
                @Override public void onStart(String id) { Log.i(Speech.TAG, "reading reminder aloud"); }
                @Override public void onDone(String id) { Log.i(Speech.TAG, "reminder read aloud"); h.post(SpeakService.this::stopSelf); }
                @Override public void onError(String id) { Log.w(Speech.TAG, "reminder speech failed"); h.post(SpeakService.this::stopSelf); }
            });
            // let the notification tone play first; the alarm tone is longer than the reminder chime
            h.postDelayed(() -> t[0].speak(say, TextToSpeech.QUEUE_FLUSH, null, "duty"), alarm ? 1800 : 1000);
        });
        tts = t[0];
        return START_NOT_STICKY;
    }

    private void goForeground() {
        NotificationManager nm = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
        if (Build.VERSION.SDK_INT >= 26 && nm.getNotificationChannel(CHANNEL) == null) {
            NotificationChannel nc = new NotificationChannel(CHANNEL, "Reading reminders aloud", NotificationManager.IMPORTANCE_LOW);
            nc.setSound(null, null);
            nm.createNotificationChannel(nc);
        }
        Notification.Builder b = Build.VERSION.SDK_INT >= 26 ? new Notification.Builder(this, CHANNEL) : new Notification.Builder(this);
        Notification n = b.setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
                .setContentTitle("Reading your duty reminder").setOngoing(true).build();
        if (Build.VERSION.SDK_INT >= 29) startForeground(NOTE_ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK);
        else startForeground(NOTE_ID, n);
    }

    @Override public void onDestroy() {
        h.removeCallbacksAndMessages(null);
        if (tts != null) { tts.stop(); tts.shutdown(); tts = null; }
        super.onDestroy();
    }

    @Override public IBinder onBind(Intent i) { return null; }
}
