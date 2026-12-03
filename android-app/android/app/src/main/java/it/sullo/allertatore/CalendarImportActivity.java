package it.sullo.allertatore;

import android.content.ContentUris;
import android.content.Intent;
import android.database.Cursor;
import android.net.Uri;
import android.os.Bundle;
import android.provider.CalendarContract;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;

import org.json.JSONObject;

import java.util.Date;
import java.util.TimeZone;

public class CalendarImportActivity extends AppCompatActivity {
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_calendar_import);
        findViewById(R.id.backButton).setOnClickListener(v -> finish());
        if (!Permissions.hasCalendar(this)) {
            Permissions.requestCalendar(this);
        } else {
            render();
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions, @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        render();
    }

    private void render() {
        LinearLayout list = findViewById(R.id.eventList);
        list.removeAllViews();
        if (!Permissions.hasCalendar(this)) {
            findViewById(R.id.empty).setVisibility(View.VISIBLE);
            return;
        }
        long now = System.currentTimeMillis();
        long end = now + 180L * 24L * 60L * 60L * 1000L;
        Uri.Builder builder = CalendarContract.Instances.CONTENT_URI.buildUpon();
        ContentUris.appendId(builder, now);
        ContentUris.appendId(builder, end);
        String[] projection = new String[] {
            CalendarContract.Instances.EVENT_ID,
            CalendarContract.Instances.TITLE,
            CalendarContract.Instances.BEGIN,
            CalendarContract.Instances.EVENT_TIMEZONE,
            CalendarContract.Instances.DESCRIPTION
        };
        int count = 0;
        LayoutInflater inflater = LayoutInflater.from(this);
        try (Cursor cursor = getContentResolver().query(
            builder.build(),
            projection,
            null,
            null,
            CalendarContract.Instances.BEGIN + " ASC"
        )) {
            if (cursor != null) {
                while (cursor.moveToNext() && count < 80) {
                    String title = cursor.getString(1);
                    long begin = cursor.getLong(2);
                    String timezone = cursor.getString(3);
                    if (timezone == null || timezone.isEmpty()) {
                        timezone = TimeZone.getDefault().getID();
                    }
                    String note = cursor.getString(4);
                    View row = inflater.inflate(R.layout.item_event, list, false);
                    ((TextView) row.findViewById(R.id.eventTitle)).setText(
                        title == null || title.isEmpty() ? "Senza titolo" : title
                    );
                    ((TextView) row.findViewById(R.id.eventWhen)).setText(
                        SmsFormatter.formatDateTime(new Date(begin), timezone)
                    );
                    row.findViewById(R.id.eventNext).setVisibility(View.GONE);
                    String eventTitle = title;
                    String eventNote = note;
                    String eventTz = timezone;
                    long eventBegin = begin;
                    row.setOnClickListener(v -> importEvent(eventTitle, eventNote, eventTz, eventBegin));
                    list.addView(row);
                    count++;
                }
            }
        }
        findViewById(R.id.empty).setVisibility(count == 0 ? View.VISIBLE : View.GONE);
    }

    private void importEvent(String title, String note, String timezone, long begin) {
        JSONObject event = Events.newEvent();
        try {
            event.put("title", title == null ? "" : title);
            event.put("note", note == null ? "" : note);
            event.put("timezone", timezone);
            event.put("eventDate", SmsFormatter.toDateTimeLocal(begin, timezone));
        } catch (Exception ignored) {
        }
        Intent intent = new Intent(this, EventEditActivity.class);
        intent.putExtra("eventJson", event.toString());
        intent.putExtra("isNew", true);
        startActivity(intent);
        finish();
    }
}
