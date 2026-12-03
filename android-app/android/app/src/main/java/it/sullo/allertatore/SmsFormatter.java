package it.sullo.allertatore;

import org.json.JSONObject;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.TimeZone;

public final class SmsFormatter {
    private static final String[] MONTHS = {
        "gen", "feb", "mar", "apr", "mag", "giu",
        "lug", "ago", "set", "ott", "nov", "dic"
    };

    private SmsFormatter() {}

    public static String body(JSONObject event, int offsetMinutes) {
        String title = event.optString("title", "evento").trim();
        if (title.isEmpty()) {
            title = "evento";
        }
        Date when = eventDate(event);
        String whenLabel = formatDateTime(when, event.optString("timezone", "Europe/Rome"));
        String body = "Allertatore: \"" + title + "\" " + offsetPhrase(offsetMinutes) + " (" + whenLabel + ").";
        String note = event.optString("note", "").trim();
        if (!note.isEmpty()) {
            body += " " + note;
        }
        return body;
    }

    public static Date eventDate(JSONObject event) {
        return parseLocal(event.optString("eventDate"), event.optString("timezone", "Europe/Rome"));
    }

    public static Date fireAt(JSONObject event, int offsetMinutes) {
        Date when = eventDate(event);
        if (when == null) {
            return null;
        }
        return new Date(when.getTime() - offsetMinutes * 60_000L);
    }

    public static Date parseLocal(String eventDate, String timezone) {
        if (eventDate == null || eventDate.length() < 16) {
            return null;
        }
        try {
            SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm", Locale.US);
            sdf.setTimeZone(TimeZone.getTimeZone(timezone == null || timezone.isEmpty() ? "Europe/Rome" : timezone));
            sdf.setLenient(false);
            return sdf.parse(eventDate.substring(0, 16));
        } catch (Exception e) {
            return null;
        }
    }

    public static String toDateTimeLocal(long millis, String timezone) {
        SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm", Locale.US);
        sdf.setTimeZone(TimeZone.getTimeZone(timezone == null || timezone.isEmpty() ? "Europe/Rome" : timezone));
        return sdf.format(new Date(millis));
    }

    public static String formatDateTime(Date date, String timezone) {
        if (date == null) {
            return "—";
        }
        Calendar cal = Calendar.getInstance(TimeZone.getTimeZone(timezone));
        cal.setTime(date);
        int month = cal.get(Calendar.MONTH);
        String monthLabel = month >= 0 && month < MONTHS.length ? MONTHS[month] : "";
        return cal.get(Calendar.DAY_OF_MONTH) + " " + monthLabel + " " + cal.get(Calendar.YEAR)
            + ", " + pad(cal.get(Calendar.HOUR_OF_DAY)) + ":" + pad(cal.get(Calendar.MINUTE));
    }

    public static String offsetPhrase(int offsetMinutes) {
        return "tra " + formatOffsetParts(offsetMinutes);
    }

    public static String offsetLabel(int offsetMinutes) {
        return formatOffsetParts(offsetMinutes) + " prima";
    }

    private static String formatOffsetParts(int offsetMinutes) {
        if (offsetMinutes <= 0) {
            return "0 minuti";
        }
        int days = offsetMinutes / 1440;
        int hours = (offsetMinutes % 1440) / 60;
        int minutes = offsetMinutes % 60;
        List<String> parts = new ArrayList<>();
        if (days > 0) {
            parts.add(days == 1 ? "1 giorno" : days + " giorni");
        }
        if (hours > 0) {
            parts.add(hours == 1 ? "1 ora" : hours + " ore");
        }
        if (minutes > 0) {
            parts.add(minutes == 1 ? "1 minuto" : minutes + " minuti");
        }
        if (parts.isEmpty()) {
            return "0 minuti";
        }
        if (parts.size() == 1) {
            return parts.get(0);
        }
        if (parts.size() == 2) {
            return parts.get(0) + " e " + parts.get(1);
        }
        return parts.get(0) + ", " + parts.get(1) + " e " + parts.get(2);
    }

    private static String pad(int value) {
        return value < 10 ? "0" + value : String.valueOf(value);
    }
}
