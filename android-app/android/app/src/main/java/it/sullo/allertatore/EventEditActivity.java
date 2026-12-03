package it.sullo.allertatore;

import android.app.DatePickerDialog;
import android.app.TimePickerDialog;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.TimeZone;

public class EventEditActivity extends AppCompatActivity {
    private static final String[] UNITS = { "minuti", "ore", "giorni" };
    private JSONObject event;
    private boolean saved;
    private boolean isNew;
    private boolean bindingReminders;
    private boolean ignoreTimezoneCallback;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_event_edit);
        isNew = getIntent().getBooleanExtra("isNew", false);
        try {
            if (getIntent().hasExtra("eventJson")) {
                event = new JSONObject(getIntent().getStringExtra("eventJson"));
            } else {
                event = Events.find(StateStore.load(this), getIntent().getStringExtra("eventId"));
            }
        } catch (Exception e) {
            event = null;
        }
        if (event == null) {
            finish();
            return;
        }

        findViewById(R.id.backButton).setOnClickListener(v -> finish());
        ((EditText) findViewById(R.id.titleInput)).setText(event.optString("title"));
        ((EditText) findViewById(R.id.noteInput)).setText(event.optString("note"));
        ((CheckBox) findViewById(R.id.enabledCheck)).setChecked(event.optBoolean("enabled", true));
        updateDateButton();
        setupTimezone();
        Events.proposeEveningBefore(event);
        renderReminders();

        findViewById(R.id.dateButton).setOnClickListener(v -> pickDateTime());
        findViewById(R.id.addReminderButton).setOnClickListener(v -> {
            collect();
            JSONArray reminders = event.optJSONArray("reminders");
            if (reminders == null) {
                reminders = new JSONArray();
                try {
                    event.put("reminders", reminders);
                } catch (Exception ignored) {
                }
            }
            reminders.put(Events.newReminder(60));
            renderReminders();
        });
        findViewById(R.id.saveButton).setOnClickListener(v -> save());
        View deleteButton = findViewById(R.id.deleteButton);
        if (isNew) {
            deleteButton.setVisibility(View.GONE);
        } else {
            deleteButton.setOnClickListener(v -> {
                JSONObject current = StateStore.load(this);
                Events.delete(current, event.optString("id"));
                persist(current);
                saved = true;
                finish();
            });
        }
    }

    private void pickDateTime() {
        String raw = event.optString("eventDate", "");
        Calendar cal = Calendar.getInstance();
        if (raw.length() >= 16) {
            try {
                cal.set(Calendar.YEAR, Integer.parseInt(raw.substring(0, 4)));
                cal.set(Calendar.MONTH, Integer.parseInt(raw.substring(5, 7)) - 1);
                cal.set(Calendar.DAY_OF_MONTH, Integer.parseInt(raw.substring(8, 10)));
                cal.set(Calendar.HOUR_OF_DAY, Integer.parseInt(raw.substring(11, 13)));
                cal.set(Calendar.MINUTE, Integer.parseInt(raw.substring(14, 16)));
            } catch (Exception ignored) {
            }
        }
        new DatePickerDialog(this, (view, year, month, day) -> {
            new TimePickerDialog(this, (v, hour, minute) -> {
                String eventDate = String.format(
                    java.util.Locale.US,
                    "%04d-%02d-%02dT%02d:%02d",
                    year,
                    month + 1,
                    day,
                    hour,
                    minute
                );
                try {
                    event.put("eventDate", eventDate);
                    event.put("timezone", ((Spinner) findViewById(R.id.timezoneSpinner)).getSelectedItem().toString());
                } catch (Exception ignored) {
                }
                Events.proposeEveningBefore(event);
                updateDateButton();
                renderReminders();
            }, cal.get(Calendar.HOUR_OF_DAY), cal.get(Calendar.MINUTE), true).show();
        }, cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH)).show();
    }

    private void setupTimezone() {
        Spinner spinner = findViewById(R.id.timezoneSpinner);
        List<String> zones = new ArrayList<>(Arrays.asList(
            "Europe/Rome",
            "Europe/London",
            "America/New_York",
            "America/Los_Angeles",
            "America/Chicago",
            "UTC"
        ));
        String current = event.optString("timezone", TimeZone.getDefault().getID());
        if (!zones.contains(current)) {
            zones.add(0, current);
        }
        spinner.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, zones));
        spinner.setSelection(Math.max(0, zones.indexOf(current)));
        ignoreTimezoneCallback = true;
        spinner.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                if (ignoreTimezoneCallback) {
                    return;
                }
                collectForm();
                Events.proposeEveningBefore(event);
                updateDateButton();
                renderReminders();
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {}
        });
        spinner.post(() -> ignoreTimezoneCallback = false);
    }

    private void updateDateButton() {
        Date when = SmsFormatter.eventDate(event);
        String timezone = event.optString("timezone", "Europe/Rome");
        ((Button) findViewById(R.id.dateButton)).setText(
            when == null ? "Scegli data e ora" : SmsFormatter.formatDateTime(when, timezone)
        );
    }

    private void renderReminders() {
        collectForm();
        LinearLayout list = findViewById(R.id.reminderList);
        list.removeAllViews();
        JSONArray reminders = event.optJSONArray("reminders");
        if (reminders == null) {
            return;
        }
        LayoutInflater inflater = LayoutInflater.from(this);
        for (int i = 0; i < reminders.length(); i++) {
            JSONObject reminder = reminders.optJSONObject(i);
            if (reminder == null) {
                continue;
            }
            View row = inflater.inflate(R.layout.item_reminder, list, false);
            bindReminder(row, reminder);
            list.addView(row);
        }
    }

    private void bindReminder(View row, JSONObject reminder) {
        int offset = reminder.optInt("offsetMinutes", 0);
        int[] split = Events.splitOffset(offset);
        EditText amount = row.findViewById(R.id.amountInput);
        Spinner unit = row.findViewById(R.id.unitSpinner);
        CheckBox enabled = row.findViewById(R.id.enabledCheck);
        TextView preview = row.findViewById(R.id.preview);
        bindingReminders = true;
        amount.setText(String.valueOf(split[0]));
        ArrayAdapter<String> units = new ArrayAdapter<>(this, R.layout.spinner_unit_item, UNITS);
        units.setDropDownViewResource(R.layout.spinner_unit_dropdown);
        unit.setAdapter(units);
        unit.setSelection(split[1]);
        enabled.setChecked(reminder.optBoolean("enabled", true));
        updatePreview(preview, reminder);
        row.setTag(reminder);
        bindingReminders = false;
        TextWatcher watcher = new SimpleWatcher() {
            @Override
            public void afterTextChanged(Editable s) {
                applyRow(row);
                updatePreview(preview, reminder);
            }
        };
        amount.addTextChangedListener(watcher);
        unit.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                applyRow(row);
                updatePreview(preview, reminder);
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {}
        });
        enabled.setOnCheckedChangeListener((button, isChecked) -> applyRow(row));
        row.findViewById(R.id.removeButton).setOnClickListener(v -> {
            collect();
            JSONArray reminders = event.optJSONArray("reminders");
            JSONArray next = new JSONArray();
            String id = reminder.optString("id");
            if (reminders != null) {
                for (int i = 0; i < reminders.length(); i++) {
                    JSONObject item = reminders.optJSONObject(i);
                    if (item != null && !id.equals(item.optString("id"))) {
                        next.put(item);
                    }
                }
            }
            try {
                event.put("reminders", next);
            } catch (Exception ignored) {
            }
            renderReminders();
        });
    }

    private void applyRow(View row) {
        if (bindingReminders) {
            return;
        }
        JSONObject reminder = (JSONObject) row.getTag();
        if (reminder == null) {
            return;
        }
        EditText amount = row.findViewById(R.id.amountInput);
        Spinner unit = row.findViewById(R.id.unitSpinner);
        CheckBox enabled = row.findViewById(R.id.enabledCheck);
        int value = 0;
        try {
            value = Integer.parseInt(amount.getText().toString().trim());
        } catch (Exception ignored) {
        }
        try {
            reminder.put("enabled", enabled.isChecked());
            int nextOffset = Events.joinOffset(value, unit.getSelectedItemPosition());
            if (reminder.optBoolean("autoEveningBefore")
                && nextOffset == reminder.optInt("offsetMinutes", 0)) {
                return;
            }
            reminder.put("autoEveningBefore", false);
            reminder.put("offsetMinutes", nextOffset);
        } catch (Exception ignored) {
        }
    }

    private void updatePreview(TextView preview, JSONObject reminder) {
        int offset = reminder.optInt("offsetMinutes", 0);
        Date fireAt = SmsFormatter.fireAt(event, offset);
        String timezone = event.optString("timezone", "Europe/Rome");
        String status = reminder.optString("lastStatus", "");
        String text = "SMS " + SmsFormatter.formatDateTime(fireAt, timezone)
            + " · " + Events.offsetLabel(offset)
            + (status.isEmpty() || "null".equals(status) ? "" : " · " + status)
            + "\n" + SmsFormatter.body(event, offset);
        preview.setText(text);
    }

    private void collectForm() {
        try {
            event.put("title", ((EditText) findViewById(R.id.titleInput)).getText().toString().trim());
            event.put("note", ((EditText) findViewById(R.id.noteInput)).getText().toString().trim());
            event.put("enabled", ((CheckBox) findViewById(R.id.enabledCheck)).isChecked());
            event.put("timezone", ((Spinner) findViewById(R.id.timezoneSpinner)).getSelectedItem().toString());
        } catch (Exception ignored) {
        }
    }

    private void collect() {
        collectForm();
        LinearLayout list = findViewById(R.id.reminderList);
        for (int i = 0; i < list.getChildCount(); i++) {
            applyRow(list.getChildAt(i));
        }
    }

    private void save() {
        collect();
        if (event.optString("title").trim().isEmpty() || event.optString("eventDate").isEmpty()) {
            Toast.makeText(this, "Titolo e data sono obbligatori.", Toast.LENGTH_LONG).show();
            return;
        }
        JSONObject state = StateStore.load(this);
        Events.upsert(state, event);
        int scheduled = persist(state);
        saved = true;
        Toast.makeText(this, "Salvato. SMS pianificati: " + scheduled, Toast.LENGTH_LONG).show();
        finish();
    }

    private int persist(JSONObject state) {
        StateStore.save(this, state);
        return Scheduler.scheduleAll(this, state);
    }

    private abstract static class SimpleWatcher implements TextWatcher {
        @Override
        public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

        @Override
        public void onTextChanged(CharSequence s, int start, int before, int count) {}
    }
}
