package it.sullo.allertatore;

import android.os.Bundle;
import android.view.View;
import android.widget.EditText;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;

import android.telephony.SubscriptionInfo;

import org.json.JSONObject;

import java.util.List;

public class SettingsActivity extends AppCompatActivity {
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_settings);
        findViewById(R.id.backButton).setOnClickListener(v -> finish());
        findViewById(R.id.saveButton).setOnClickListener(v -> save(true));
        findViewById(R.id.smsPermissionButton).setOnClickListener(v -> Permissions.requestSms(this));
        findViewById(R.id.alarmPermissionButton).setOnClickListener(v -> Permissions.openExactAlarmSettings(this));
        findViewById(R.id.batteryPermissionButton).setOnClickListener(v -> Permissions.openBatterySettings(this));
        findViewById(R.id.calendarPermissionButton).setOnClickListener(v -> Permissions.requestCalendar(this));
        findViewById(R.id.testSmsButton).setOnClickListener(v -> sendTest());
        JSONObject settings = settings();
        ((EditText) findViewById(R.id.destinationInput)).setText(settings.optString("destinationNumber"));
        render();
    }

    @Override
    protected void onResume() {
        super.onResume();
        render();
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions, @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        render();
    }

    private void render() {
        setPerm(R.id.permSms, "SMS", Permissions.hasSms(this));
        setPerm(R.id.permPhone, "Lettura SIM", Permissions.hasPhone(this));
        setPerm(R.id.permAlarm, "Allarmi exact", Permissions.canExactAlarms(this));
        setPerm(R.id.permBattery, "Batteria non ottimizzata", Permissions.ignoresBattery(this));
        setPerm(R.id.permCalendar, "Calendario", Permissions.hasCalendar(this));

        RadioGroup group = findViewById(R.id.simGroup);
        group.removeAllViews();
        List<SubscriptionInfo> sims = Permissions.sims(this);
        findViewById(R.id.simEmpty).setVisibility(sims.isEmpty() ? View.VISIBLE : View.GONE);
        int selected = settings().optInt("subscriptionId", -1);
        for (SubscriptionInfo sim : sims) {
            RadioButton button = new RadioButton(this);
            String label = String.valueOf(sim.getDisplayName());
            if (sim.getCarrierName() != null) {
                label += " · " + sim.getCarrierName();
            }
            if (sim.getNumber() != null && !sim.getNumber().isEmpty()) {
                label += " · " + sim.getNumber();
            }
            button.setText(label);
            button.setId(View.generateViewId());
            button.setTag(sim.getSubscriptionId());
            button.setChecked(sim.getSubscriptionId() == selected);
            group.addView(button);
        }
    }

    private void setPerm(int id, String label, boolean ok) {
        ((TextView) findViewById(id)).setText(label + " — " + (ok ? "ok" : "manca"));
    }

    private void save(boolean toast) {
        JSONObject state = StateStore.load(this);
        JSONObject settings = state.optJSONObject("settings");
        if (settings == null) {
            settings = new JSONObject();
            try {
                state.put("settings", settings);
            } catch (Exception ignored) {
            }
        }
        try {
            settings.put("destinationNumber", ((EditText) findViewById(R.id.destinationInput)).getText().toString().trim());
            RadioGroup group = findViewById(R.id.simGroup);
            int checkedId = group.getCheckedRadioButtonId();
            View checked = group.findViewById(checkedId);
            if (checked != null && checked.getTag() instanceof Integer) {
                settings.put("subscriptionId", (Integer) checked.getTag());
            }
        } catch (Exception ignored) {
        }
        StateStore.save(this, state);
        Scheduler.scheduleAll(this, state);
        if (toast) {
            Toast.makeText(this, "Impostazioni salvate.", Toast.LENGTH_SHORT).show();
        }
    }

    private void sendTest() {
        save(false);
        JSONObject settings = settings();
        String destination = settings.optString("destinationNumber", "").trim();
        if (destination.isEmpty()) {
            Toast.makeText(this, "Imposta il numero iPhone.", Toast.LENGTH_LONG).show();
            return;
        }
        if (!Permissions.hasSms(this)) {
            Toast.makeText(this, "Manca il permesso SMS.", Toast.LENGTH_LONG).show();
            Permissions.requestSms(this);
            return;
        }
        try {
            SmsSender.send(
                this,
                destination,
                settings.optInt("subscriptionId", -1),
                "Allertatore: SMS di prova. Se leggi questo, il canale funziona.",
                "test",
                "test"
            );
            Toast.makeText(this, "SMS di prova inviato.", Toast.LENGTH_LONG).show();
        } catch (Exception e) {
            Toast.makeText(this, e.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    private JSONObject settings() {
        JSONObject settings = StateStore.load(this).optJSONObject("settings");
        return settings == null ? new JSONObject() : settings;
    }
}
