package it.sullo.allertatore;

import android.app.Activity;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.telephony.SmsManager;

import java.util.ArrayList;

public final class SmsSender {
    public static final String ACTION_SENT = "it.sullo.allertatore.SMS_SENT";

    private SmsSender() {}

    public static void send(
        Context context,
        String destination,
        int subscriptionId,
        String body,
        String eventId,
        String reminderId
    ) {
        SmsManager smsManager = manager(context, subscriptionId);
        ArrayList<String> parts = smsManager.divideMessage(body);
        ArrayList<PendingIntent> sent = new ArrayList<>();
        int flags = PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT;
        for (int i = 0; i < parts.size(); i++) {
            Intent intent = new Intent(context, SmsStatusReceiver.class);
            intent.setAction(ACTION_SENT);
            intent.putExtra("eventId", eventId);
            intent.putExtra("reminderId", reminderId);
            int code = requestCode(eventId, reminderId, i);
            sent.add(PendingIntent.getBroadcast(context, code, intent, flags));
        }
        smsManager.sendMultipartTextMessage(destination, null, parts, sent, null);
    }

    public static void sendScheduled(Context context, String eventId, String reminderId) {
        org.json.JSONObject state = StateStore.load(context);
        org.json.JSONObject settings = state.optJSONObject("settings");
        String destination = settings == null ? "" : settings.optString("destinationNumber", "").trim();
        int subscriptionId = settings == null ? -1 : settings.optInt("subscriptionId", -1);
        org.json.JSONArray events = state.optJSONArray("events");
        if (destination.isEmpty() || events == null) {
            return;
        }
        for (int i = 0; i < events.length(); i++) {
            org.json.JSONObject event = events.optJSONObject(i);
            if (event == null || !eventId.equals(event.optString("id")) || !event.optBoolean("enabled", true)) {
                continue;
            }
            org.json.JSONArray reminders = event.optJSONArray("reminders");
            if (reminders == null) {
                continue;
            }
            for (int j = 0; j < reminders.length(); j++) {
                org.json.JSONObject reminder = reminders.optJSONObject(j);
                if (reminder == null || !reminderId.equals(reminder.optString("id"))) {
                    continue;
                }
                if (!reminder.optBoolean("enabled", true)) {
                    return;
                }
                String last = reminder.optString("lastStatus", "");
                if ("sent".equals(last) || "delivered".equals(last)) {
                    return;
                }
                int offset = reminder.optInt("offsetMinutes", 0);
                String body = SmsFormatter.body(event, offset);
                send(context, destination, subscriptionId, body, eventId, reminderId);
                StateStore.updateReminderStatus(context, eventId, reminderId, "queued", null);
                return;
            }
        }
    }

    @SuppressWarnings("deprecation")
    private static SmsManager manager(Context context, int subscriptionId) {
        if (subscriptionId >= 0) {
            if (Build.VERSION.SDK_INT >= 31) {
                SmsManager base = context.getSystemService(SmsManager.class);
                return base.createForSubscriptionId(subscriptionId);
            }
            return SmsManager.getSmsManagerForSubscriptionId(subscriptionId);
        }
        if (Build.VERSION.SDK_INT >= 23) {
            return context.getSystemService(SmsManager.class);
        }
        return SmsManager.getDefault();
    }

    private static int requestCode(String eventId, String reminderId, int part) {
        String key = String.valueOf(eventId) + ":" + reminderId + ":" + part;
        return key.hashCode();
    }

    public static String resultLabel(int resultCode) {
        if (resultCode == Activity.RESULT_OK) {
            return "sent";
        }
        return "failed";
    }
}
