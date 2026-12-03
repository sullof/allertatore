package it.sullo.allertatore;

import android.content.Context;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;

public final class StateStore {
    private static final String FILE = "allertatore-state.json";

    private StateStore() {}

    public static JSONObject empty() {
        try {
            JSONObject settings = new JSONObject();
            settings.put("destinationNumber", "");
            settings.put("subscriptionId", JSONObject.NULL);
            JSONObject state = new JSONObject();
            state.put("settings", settings);
            state.put("events", new JSONArray());
            return state;
        } catch (Exception e) {
            return new JSONObject();
        }
    }

    public static JSONObject load(Context context) {
        File file = new File(context.getFilesDir(), FILE);
        if (!file.exists()) {
            return empty();
        }
        try (FileInputStream in = new FileInputStream(file)) {
            byte[] bytes = new byte[(int) file.length()];
            int read = in.read(bytes);
            String json = new String(bytes, 0, Math.max(read, 0), StandardCharsets.UTF_8);
            return new JSONObject(json);
        } catch (Exception e) {
            return empty();
        }
    }

    public static void save(Context context, JSONObject state) {
        File file = new File(context.getFilesDir(), FILE);
        try (FileOutputStream out = new FileOutputStream(file)) {
            out.write(state.toString().getBytes(StandardCharsets.UTF_8));
        } catch (Exception ignored) {
        }
    }

    public static void updateReminderStatus(
        Context context,
        String eventId,
        String reminderId,
        String status,
        String error
    ) {
        JSONObject state = load(context);
        JSONArray events = state.optJSONArray("events");
        if (events == null) {
            return;
        }
        try {
            for (int i = 0; i < events.length(); i++) {
                JSONObject event = events.optJSONObject(i);
                if (event == null || !eventId.equals(event.optString("id"))) {
                    continue;
                }
                JSONArray reminders = event.optJSONArray("reminders");
                if (reminders == null) {
                    continue;
                }
                for (int j = 0; j < reminders.length(); j++) {
                    JSONObject reminder = reminders.optJSONObject(j);
                    if (reminder != null && reminderId.equals(reminder.optString("id"))) {
                        reminder.put("lastStatus", status);
                        reminder.put("lastError", error == null ? JSONObject.NULL : error);
                        reminder.put("lastAt", System.currentTimeMillis());
                    }
                }
            }
            save(context, state);
        } catch (Exception ignored) {
        }
    }
}
