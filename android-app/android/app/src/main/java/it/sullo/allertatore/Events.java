package it.sullo.allertatore;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.Calendar;
import java.util.TimeZone;
import java.util.UUID;

public final class Events {
    private Events() {}

    public static JSONObject newReminder(int offsetMinutes) {
        return newReminder(offsetMinutes, false);
    }

    public static JSONObject newReminder(int offsetMinutes, boolean autoEveningBefore) {
        try {
            JSONObject reminder = new JSONObject();
            reminder.put("id", UUID.randomUUID().toString());
            reminder.put("offsetMinutes", offsetMinutes);
            reminder.put("enabled", true);
            reminder.put("autoEveningBefore", autoEveningBefore);
            reminder.put("lastStatus", JSONObject.NULL);
            reminder.put("lastError", JSONObject.NULL);
            reminder.put("lastAt", JSONObject.NULL);
            return reminder;
        } catch (JSONException e) {
            throw new RuntimeException(e);
        }
    }

    public static JSONObject newEvent() {
        try {
            JSONObject event = new JSONObject();
            event.put("id", UUID.randomUUID().toString());
            event.put("title", "");
            event.put("eventDate", "");
            event.put("timezone", TimeZone.getDefault().getID());
            event.put("note", "");
            event.put("enabled", true);
            event.put("reminders", new JSONArray());
            return event;
        } catch (JSONException e) {
            throw new RuntimeException(e);
        }
    }

    public static int eveningBeforeOffsetMinutes(JSONObject event) {
        java.util.Date when = SmsFormatter.eventDate(event);
        if (when == null) {
            return -1;
        }
        String tzId = event.optString("timezone", "Europe/Rome");
        TimeZone tz = TimeZone.getTimeZone(tzId == null || tzId.isEmpty() ? "Europe/Rome" : tzId);
        Calendar eventCal = Calendar.getInstance(tz);
        eventCal.setTime(when);
        Calendar alert = (Calendar) eventCal.clone();
        alert.add(Calendar.DAY_OF_MONTH, -1);
        alert.set(Calendar.HOUR_OF_DAY, 18);
        alert.set(Calendar.MINUTE, 0);
        alert.set(Calendar.SECOND, 0);
        alert.set(Calendar.MILLISECOND, 0);
        long minutes = (eventCal.getTimeInMillis() - alert.getTimeInMillis()) / 60_000L;
        if (minutes <= 0 || minutes > Integer.MAX_VALUE) {
            return -1;
        }
        int hours = (int) Math.round(minutes / 60.0);
        if (hours < 1) {
            hours = 1;
        }
        return hours * 60;
    }

    public static void proposeEveningBefore(JSONObject event) {
        if (event == null) {
            return;
        }
        int offset = eveningBeforeOffsetMinutes(event);
        if (offset <= 0) {
            return;
        }
        try {
            JSONArray reminders = event.optJSONArray("reminders");
            if (reminders == null) {
                reminders = new JSONArray();
                event.put("reminders", reminders);
            }
            JSONObject auto = null;
            for (int i = 0; i < reminders.length(); i++) {
                JSONObject item = reminders.optJSONObject(i);
                if (item != null && item.optBoolean("autoEveningBefore")) {
                    auto = item;
                    break;
                }
            }
            if (auto != null) {
                auto.put("offsetMinutes", offset);
                return;
            }
            if (reminders.length() == 0) {
                reminders.put(newReminder(offset, true));
            }
        } catch (JSONException e) {
            throw new RuntimeException(e);
        }
    }

    public static JSONObject find(JSONObject state, String id) {
        JSONArray events = state.optJSONArray("events");
        if (events == null || id == null) {
            return null;
        }
        for (int i = 0; i < events.length(); i++) {
            JSONObject event = events.optJSONObject(i);
            if (event != null && id.equals(event.optString("id"))) {
                return event;
            }
        }
        return null;
    }

    public static void upsert(JSONObject state, JSONObject event) {
        try {
            JSONArray events = state.optJSONArray("events");
            if (events == null) {
                events = new JSONArray();
                state.put("events", events);
            }
            String id = event.optString("id");
            for (int i = 0; i < events.length(); i++) {
                JSONObject current = events.optJSONObject(i);
                if (current != null && id.equals(current.optString("id"))) {
                    events.put(i, event);
                    return;
                }
            }
            events.put(event);
        } catch (JSONException e) {
            throw new RuntimeException(e);
        }
    }

    public static void delete(JSONObject state, String id) {
        JSONArray events = state.optJSONArray("events");
        if (events == null) {
            return;
        }
        JSONArray next = new JSONArray();
        for (int i = 0; i < events.length(); i++) {
            JSONObject event = events.optJSONObject(i);
            if (event != null && !id.equals(event.optString("id"))) {
                next.put(event);
            }
        }
        try {
            state.put("events", next);
        } catch (JSONException e) {
            throw new RuntimeException(e);
        }
    }

    public static JSONObject nextReminder(JSONObject event) {
        if (event == null || !event.optBoolean("enabled", true)) {
            return null;
        }
        JSONArray reminders = event.optJSONArray("reminders");
        if (reminders == null) {
            return null;
        }
        long now = System.currentTimeMillis();
        JSONObject best = null;
        long bestAt = Long.MAX_VALUE;
        for (int i = 0; i < reminders.length(); i++) {
            JSONObject reminder = reminders.optJSONObject(i);
            if (reminder == null || !reminder.optBoolean("enabled", true)) {
                continue;
            }
            java.util.Date fireAt = SmsFormatter.fireAt(event, reminder.optInt("offsetMinutes", 0));
            if (fireAt != null && fireAt.getTime() > now && fireAt.getTime() < bestAt) {
                bestAt = fireAt.getTime();
                best = reminder;
            }
        }
        return best;
    }

    public static int[] splitOffset(int offsetMinutes) {
        if (offsetMinutes >= 1440 && offsetMinutes % 1440 == 0) {
            return new int[] { offsetMinutes / 1440, 2 };
        }
        if (offsetMinutes >= 60 && offsetMinutes % 60 == 0) {
            return new int[] { offsetMinutes / 60, 1 };
        }
        return new int[] { offsetMinutes, 0 };
    }

    public static int joinOffset(int amount, int unitIndex) {
        int n = Math.max(0, amount);
        if (unitIndex == 2) {
            return n * 1440;
        }
        if (unitIndex == 1) {
            return n * 60;
        }
        return n;
    }

    public static String offsetLabel(int offsetMinutes) {
        return SmsFormatter.offsetLabel(offsetMinutes);
    }
}
