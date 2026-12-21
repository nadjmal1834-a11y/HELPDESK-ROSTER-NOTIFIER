package mu.myt.helpdeskroster;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.media.AudioAttributes;
import android.media.RingtoneManager;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.speech.tts.TextToSpeech;
import android.speech.tts.UtteranceProgressListener;
import android.util.Log;

/** Shows the duty notification: alarm sound for the before-shift alert, normal sound for the evening one. */
public class AlarmReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context c, Intent in) {
        boolean alarm = in.getBooleanExtra("alarm", false);
        String ch = alarm ? "duty_alarm" : "duty_eve";
        NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
        if (Build.VERSION.SDK_INT >= 26 && nm.getNotificationChannel(ch) == null) {
            NotificationChannel nc = new NotificationChannel(ch, alarm ? "Before-shift alarm" : "Evening reminder",
                    alarm ? NotificationManager.IMPORTANCE_HIGH : NotificationManager.IMPORTANCE_DEFAULT);
            if (alarm) {
                nc.setSound(RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM),
                        new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).build());
                nc.enableVibration(true);
                nc.setVibrationPattern(new long[]{0, 600, 300, 600, 300, 600});
            }
            nm.createNotificationChannel(nc);
        }
        PendingIntent open = PendingIntent.getActivity(c, 0, new Intent(c, MainActivity.class), PendingIntent.FLAG_IMMUTABLE);
        Notification.Builder b = Build.VERSION.SDK_INT >= 26 ? new Notification.Builder(c, ch) : new Notification.Builder(c);
        b.setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
                .setContentTitle(in.getStringExtra("title"))
                .setContentText(in.getStringExtra("text"))
                .setContentIntent(open)
                .setAutoCancel(true)
                .setCategory(alarm ? Notification.CATEGORY_ALARM : Notification.CATEGORY_REMINDER);
        try { nm.notify((int) (System.currentTimeMillis() % 100000), b.build()); } catch (SecurityException ignored) { }
        String say = in.getStringExtra("say");
        boolean test = in.getBooleanExtra("test", false);
        // the in-app switch is checked here too, so alarms set before it was turned off stay quiet
        if (say != null && !say.isEmpty() && (test || Speech.enabled(c))) {
            if (!SpeakService.start(c, say, alarm)) speakAfterTone(c.getApplicationContext(), say, alarm, goAsync());
        }
    }

    /** Fallback when the voice service may not start: reads the alert aloud within the receiver's ~10 s. */
    private static void speakAfterTone(Context c, String say, boolean alarm, PendingResult done) {
        final TextToSpeech[] t = new TextToSpeech[1];
        final boolean[] over = {false};
        final Runnable finish = () -> { // runs once: after speech, on error, or at the time limit
            if (over[0]) return;
            over[0] = true;
            if (t[0] != null) t[0].shutdown();
            done.finish();
        };
        Handler h = new Handler(Looper.getMainLooper());
        h.postDelayed(() -> { Log.w(Speech.TAG, "reminder speech cut off at the 9.5 s limit"); finish.run(); }, 9500); // broadcasts may only run ~10 s
        t[0] = new TextToSpeech(c, st -> {
            if (st != TextToSpeech.SUCCESS) { Log.w(Speech.TAG, "reminder voice could not start: " + st); return; }
            if (Speech.pickEnglish(t[0]) == null) Log.w(Speech.TAG, "no English voice installed; using the engine default");
            t[0].setAudioAttributes(new AudioAttributes.Builder()
                    .setUsage(alarm ? AudioAttributes.USAGE_ALARM : AudioAttributes.USAGE_NOTIFICATION)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build());
            t[0].setOnUtteranceProgressListener(new UtteranceProgressListener() {
                @Override public void onStart(String id) { Log.i(Speech.TAG, "reading reminder aloud"); }
                @Override public void onDone(String id) { Log.i(Speech.TAG, "reminder read aloud"); h.removeCallbacksAndMessages(null); h.post(finish); }
                @Override public void onError(String id) { Log.w(Speech.TAG, "reminder speech failed"); h.removeCallbacksAndMessages(null); h.post(finish); }
            });
            // let the notification tone play first; the alarm tone is longer than the reminder chime
            h.postDelayed(() -> t[0].speak(say, TextToSpeech.QUEUE_FLUSH, null, "duty"), alarm ? 1800 : 1000);
        });
    }
}
