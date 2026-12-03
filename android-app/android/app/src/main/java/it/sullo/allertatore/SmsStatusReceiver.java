package it.sullo.allertatore;

import android.app.Activity;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

public class SmsStatusReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        if (intent == null) {
            return;
        }
        String eventId = intent.getStringExtra("eventId");
        String reminderId = intent.getStringExtra("reminderId");
        if (eventId == null || reminderId == null || eventId.isEmpty()) {
            return;
        }
        String status = getResultCode() == Activity.RESULT_OK ? "sent" : "failed";
        String error = getResultCode() == Activity.RESULT_OK ? null : String.valueOf(getResultCode());
        StateStore.updateReminderStatus(context, eventId, reminderId, status, error);
    }
}
