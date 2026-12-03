package it.sullo.allertatore;

import android.Manifest;
import android.app.Activity;
import android.app.AlarmManager;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.PowerManager;
import android.provider.Settings;
import android.telephony.SubscriptionInfo;
import android.telephony.SubscriptionManager;

import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

import java.util.ArrayList;
import java.util.List;

public final class Permissions {
    public static final int REQ_SMS = 41;
    public static final int REQ_CALENDAR = 42;

    private Permissions() {}

    public static boolean has(Activity activity, String permission) {
        return ContextCompat.checkSelfPermission(activity, permission) == PackageManager.PERMISSION_GRANTED;
    }

    public static boolean hasSms(Activity activity) {
        return has(activity, Manifest.permission.SEND_SMS);
    }

    public static boolean hasPhone(Activity activity) {
        return has(activity, Manifest.permission.READ_PHONE_STATE);
    }

    public static boolean hasCalendar(Activity activity) {
        return has(activity, Manifest.permission.READ_CALENDAR);
    }

    public static boolean canExactAlarms(Activity activity) {
        if (Build.VERSION.SDK_INT < 31) {
            return true;
        }
        AlarmManager am = activity.getSystemService(AlarmManager.class);
        return am != null && am.canScheduleExactAlarms();
    }

    public static boolean ignoresBattery(Activity activity) {
        PowerManager pm = (PowerManager) activity.getSystemService(Activity.POWER_SERVICE);
        return pm != null && pm.isIgnoringBatteryOptimizations(activity.getPackageName());
    }

    public static void requestSms(Activity activity) {
        ArrayList<String> perms = new ArrayList<>();
        perms.add(Manifest.permission.SEND_SMS);
        perms.add(Manifest.permission.READ_PHONE_STATE);
        if (Build.VERSION.SDK_INT >= 33) {
            perms.add(Manifest.permission.POST_NOTIFICATIONS);
        }
        ActivityCompat.requestPermissions(activity, perms.toArray(new String[0]), REQ_SMS);
    }

    public static void requestCalendar(Activity activity) {
        ActivityCompat.requestPermissions(
            activity,
            new String[] { Manifest.permission.READ_CALENDAR },
            REQ_CALENDAR
        );
    }

    public static void openExactAlarmSettings(Activity activity) {
        if (Build.VERSION.SDK_INT >= 31) {
            Intent intent = new Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM);
            intent.setData(Uri.parse("package:" + activity.getPackageName()));
            activity.startActivity(intent);
        }
    }

    public static void openBatterySettings(Activity activity) {
        Intent intent = new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS);
        intent.setData(Uri.parse("package:" + activity.getPackageName()));
        activity.startActivity(intent);
    }

    public static List<SubscriptionInfo> sims(Activity activity) {
        if (!hasPhone(activity)) {
            return new ArrayList<>();
        }
        SubscriptionManager manager = activity.getSystemService(SubscriptionManager.class);
        if (manager == null) {
            return new ArrayList<>();
        }
        List<SubscriptionInfo> infos = manager.getActiveSubscriptionInfoList();
        return infos == null ? new ArrayList<>() : infos;
    }

    public static List<String> missing(Activity activity) {
        List<String> issues = new ArrayList<>();
        String destination = StateStore.load(activity).optJSONObject("settings") == null
            ? ""
            : StateStore.load(activity).optJSONObject("settings").optString("destinationNumber", "").trim();
        if (destination.isEmpty()) {
            issues.add("Manca il numero iPhone.");
        }
        if (!hasSms(activity)) {
            issues.add("Serve il permesso SMS.");
        }
        if (!canExactAlarms(activity)) {
            issues.add("Servono gli allarmi exact.");
        }
        if (!ignoresBattery(activity)) {
            issues.add("Disattiva l’ottimizzazione batteria per Allertatore.");
        }
        return issues;
    }
}
