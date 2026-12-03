package it.sullo.allertatore;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Build;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.Date;

public final class Scheduler {
    private static final String PREFS = "allertatore-alarms";
    private static final String CODES = "codes";

    private Scheduler() {}

    public static int scheduleAll(Context context, JSONObject state) {
        cancelAll(context);
        JSONArray events = state.optJSONArray("events");
        if (events == null) {
            return 0;
        }
        long now = System.currentTimeMillis();
        JSONArray codes = new JSONArray();
        int scheduled = 0;
        for (int i = 0; i < events.length(); i++) {
            JSONObject event = events.optJSONObject(i);
            if (event == null || !event.optBoolean("enabled", true)) {
                continue;
            }
            JSONArray reminders = event.optJSONArray("reminders");
            if (reminders == null) {
                continue;
            }
            String eventId = event.optString("id");
            for (int j = 0; j < reminders.length(); j++) {
                JSONObject reminder = reminders.optJSONObject(j);
                if (reminder == null || !reminder.optBoolean("enabled", true)) {
                    continue;
                }
                int offset = reminder.optInt("offsetMinutes", 0);
                Date fireAt = SmsFormatter.fireAt(event, offset);
                if (fireAt == null || fireAt.getTime() <= now) {
                    continue;
                }
                String reminderId = reminder.optString("id");
                int code = codeFor(eventId, reminderId);
                setAlarm(context, fireAt.getTime(), eventId, reminderId, code);
                codes.put(code);
                scheduled++;
            }
        }
        prefs(context).edit().putString(CODES, codes.toString()).apply();
        return scheduled;
    }

    public static void cancelAll(Context context) {
        SharedPreferences prefs = prefs(context);
        AlarmManager am = context.getSystemService(AlarmManager.class);
        try {
            JSONArray codes = new JSONArray(prefs.getString(CODES, "[]"));
            for (int i = 0; i < codes.length(); i++) {
                int code = codes.optInt(i, -1);
                if (code < 0 || am == null) {
                    continue;
                }
                PendingIntent pi = pending(context, code, "", "");
                am.cancel(pi);
                pi.cancel();
            }
        } catch (Exception ignored) {
        }
        prefs.edit().putString(CODES, "[]").apply();
    }

    private static void setAlarm(Context context, long triggerAt, String eventId, String reminderId, int code) {
        AlarmManager am = context.getSystemService(AlarmManager.class);
        if (am == null) {
            return;
        }
        Intent show = new Intent(context, MainActivity.class);
        PendingIntent showPi = PendingIntent.getActivity(
            context,
            0,
            show,
            PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT
        );
        PendingIntent alarmPi = pending(context, code, eventId, reminderId);
        AlarmManager.AlarmClockInfo info = new AlarmManager.AlarmClockInfo(triggerAt, showPi);
        if (Build.VERSION.SDK_INT >= 31 && !am.canScheduleExactAlarms()) {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, alarmPi);
            return;
        }
        am.setAlarmClock(info, alarmPi);
    }

    private static PendingIntent pending(Context context, int code, String eventId, String reminderId) {
        Intent intent = new Intent(context, AlarmReceiver.class);
        intent.setAction("it.sullo.allertatore.REMINDER");
        intent.putExtra("eventId", eventId);
        intent.putExtra("reminderId", reminderId);
        return PendingIntent.getBroadcast(
            context,
            code,
            intent,
            PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT
        );
    }

    private static int codeFor(String eventId, String reminderId) {
        return Math.abs((eventId + ":" + reminderId).hashCode() & 0x7fffffff);
    }

    private static SharedPreferences prefs(Context context) {
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }
}
