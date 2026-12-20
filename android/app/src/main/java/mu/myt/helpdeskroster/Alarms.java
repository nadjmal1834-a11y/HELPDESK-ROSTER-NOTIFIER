package mu.myt.helpdeskroster;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Build;
import org.json.JSONArray;
import org.json.JSONObject;

/** Keeps the phone's alarms in step with the list the page sends: [{at, title, text, alarm}]. */
final class Alarms {
    private static final String PREFS = "alarms";

    static synchronized void replace(Context c, String json) {
        SharedPreferences p = c.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        int old = p.getInt("count", 0);
        for (int i = 0; i < old; i++) am.cancel(intent(c, i, null));
        int n = 0;
        try {
            JSONArray a = new JSONArray(json);
            long now = System.currentTimeMillis();
            for (int i = 0; i < a.length(); i++) {
                JSONObject o = a.getJSONObject(i);
                long at = o.getLong("at");
                if (at <= now) continue;
                PendingIntent pi = intent(c, n++, o);
                boolean exact = Build.VERSION.SDK_INT < 31 || am.canScheduleExactAlarms();
                if (exact && o.optBoolean("alarm")) am.setAlarmClock(new AlarmManager.AlarmClockInfo(at, pi), pi);
                else if (exact) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi);
                else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi);
            }
        } catch (Exception e) {
            n = 0; // a malformed list schedules nothing rather than half of it
        }
        p.edit().putInt("count", n).putString("json", json).apply();
    }

    static void restore(Context c) {
        replace(c, c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString("json", "[]"));
    }

    private static PendingIntent intent(Context c, int id, JSONObject o) {
        Intent i = new Intent(c, AlarmReceiver.class).setAction("duty." + id);
        if (o != null) i.putExtra("title", o.optString("title")).putExtra("text", o.optString("text")).putExtra("alarm", o.optBoolean("alarm")).putExtra("say", o.optString("say"));
        return PendingIntent.getBroadcast(c, id, i, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }
}
