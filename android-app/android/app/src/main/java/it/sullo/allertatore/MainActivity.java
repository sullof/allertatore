package it.sullo.allertatore;

import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.Date;
import java.util.List;

public class MainActivity extends AppCompatActivity {
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);
        findViewById(R.id.settingsButton).setOnClickListener(v ->
            startActivity(new Intent(this, SettingsActivity.class))
        );
        findViewById(R.id.newEventButton).setOnClickListener(v -> {
            JSONObject event = Events.newEvent();
            Intent intent = new Intent(this, EventEditActivity.class);
            intent.putExtra("eventJson", event.toString());
            intent.putExtra("isNew", true);
            startActivity(intent);
        });
        findViewById(R.id.importButton).setOnClickListener(v ->
            startActivity(new Intent(this, CalendarImportActivity.class))
        );
    }

    @Override
    protected void onResume() {
        super.onResume();
        render();
    }

    private void render() {
        JSONObject state = StateStore.load(this);
        TextView banner = findViewById(R.id.banner);
        List<String> issues = Permissions.missing(this);
        if (issues.isEmpty()) {
            banner.setVisibility(View.GONE);
        } else {
            banner.setVisibility(View.VISIBLE);
            banner.setText(String.join(" ", issues) + " Apri Impostazioni.");
            banner.setOnClickListener(v -> startActivity(new Intent(this, SettingsActivity.class)));
        }

        LinearLayout list = findViewById(R.id.eventList);
        list.removeAllViews();
        JSONArray events = state.optJSONArray("events");
        boolean empty = events == null || events.length() == 0;
        findViewById(R.id.empty).setVisibility(empty ? View.VISIBLE : View.GONE);
        if (empty) {
            return;
        }
        LayoutInflater inflater = LayoutInflater.from(this);
        for (int i = 0; i < events.length(); i++) {
            JSONObject event = events.optJSONObject(i);
            if (event == null) {
                continue;
            }
            View row = inflater.inflate(R.layout.item_event, list, false);
            ((TextView) row.findViewById(R.id.eventTitle)).setText(
                event.optString("title", "").isEmpty() ? "Senza titolo" : event.optString("title")
            );
            Date when = SmsFormatter.eventDate(event);
            ((TextView) row.findViewById(R.id.eventWhen)).setText(
                SmsFormatter.formatDateTime(when, event.optString("timezone", "Europe/Rome"))
            );
            JSONObject next = Events.nextReminder(event);
            TextView nextView = row.findViewById(R.id.eventNext);
            if (next == null) {
                nextView.setText("Nessun SMS futuro");
            } else {
                Date fireAt = SmsFormatter.fireAt(event, next.optInt("offsetMinutes", 0));
                nextView.setText(
                    "Prossimo SMS " + SmsFormatter.formatDateTime(fireAt, event.optString("timezone"))
                        + " · " + Events.offsetLabel(next.optInt("offsetMinutes", 0))
                );
            }
            String id = event.optString("id");
            row.setOnClickListener(v -> {
                Intent intent = new Intent(this, EventEditActivity.class);
                intent.putExtra("eventId", id);
                startActivity(intent);
            });
            list.addView(row);
        }
    }
}
