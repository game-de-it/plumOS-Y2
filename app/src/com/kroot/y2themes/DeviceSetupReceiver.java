package com.kroot.y2themes;

import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;

/** Apply the standalone UI and USB policy when the Y2 APK has system privileges. */
public final class DeviceSetupReceiver extends BroadcastReceiver {
    static void apply(Context context) {
        if ((context.getApplicationInfo().flags & ApplicationInfo.FLAG_SYSTEM) == 0) return;
        if (standalone(context)) disableStockUi(context);
        try {
            if (!android.os.Environment.MEDIA_SHARED.equals(android.os.Environment.getExternalStorageState()))
                setUsbFunction(context, "adb", true);
            android.util.Log.i("Y2Setup", "idle USB is adb");
        } catch (Exception error) {
            android.util.Log.e("Y2Setup", "cannot apply standalone policy", error);
        }
    }
    static boolean standalone(Context context) {
        return context.getSharedPreferences("MainActivity", 0).getBoolean("standalone", true);
    }
    static void restoreStockUi(Context context) {
        PackageManager manager = context.getPackageManager();
        String stock = "com.innioasis.y2";
        for (String name : new String[]{
                "com.innioasis.y1.activity.SplashActivity",
                "com.innioasis.y1.activity.MainActivity",
                "com.innioasis.y1.service.StateBarService"}) {
            try {
                ComponentName component = new ComponentName(stock, name);
                manager.setComponentEnabledSetting(component,
                        PackageManager.COMPONENT_ENABLED_STATE_DEFAULT, PackageManager.DONT_KILL_APP);
                android.util.Log.i("Y2Setup", "restored stock UI component " + name);
            } catch (Exception error) {
                android.util.Log.e("Y2Setup", "cannot restore stock UI component " + name, error);
            }
        }
    }
    private static void disableStockUi(Context context) {
        if (context.checkCallingOrSelfPermission("android.permission.CHANGE_COMPONENT_ENABLED_STATE") !=
                PackageManager.PERMISSION_GRANTED) return;
        PackageManager manager = context.getPackageManager();
        String stock = "com.innioasis.y2";
        for (String name : new String[]{
                "com.innioasis.y1.activity.SplashActivity",
                "com.innioasis.y1.activity.MainActivity",
                "com.innioasis.y1.service.StateBarService"}) {
            try {
                ComponentName component = new ComponentName(stock, name);
                if (manager.getComponentEnabledSetting(component) !=
                        PackageManager.COMPONENT_ENABLED_STATE_DISABLED) {
                    manager.setComponentEnabledSetting(component,
                            PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                            name.endsWith("StateBarService") ? 0 : PackageManager.DONT_KILL_APP);
                    android.util.Log.i("Y2Setup", "disabled stock UI component " + name);
                }
            } catch (Exception error) {
                android.util.Log.e("Y2Setup", "cannot disable stock UI component " + name, error);
            }
        }
    }
    static void setUsbFunction(Context context, String function, boolean makeDefault) throws Exception {
        Object usb = context.getSystemService("usb");
        usb.getClass().getMethod("setCurrentFunction", String.class, boolean.class)
                .invoke(usb, function, makeDefault);
    }
    @Override public void onReceive(Context context, Intent intent) {
        apply(context);
        if (Intent.ACTION_BOOT_COMPLETED.equals(intent.getAction()) && standalone(context) &&
                context.checkCallingOrSelfPermission("android.permission.CHANGE_COMPONENT_ENABLED_STATE") ==
                PackageManager.PERMISSION_GRANTED) {
            context.startActivity(new Intent(context, MainActivity.class)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP));
        }
        if (Intent.ACTION_MY_PACKAGE_REPLACED.equals(intent.getAction()) &&
                context.getSharedPreferences("MainActivity", 0).getBoolean("apkUpdatePending", false)) {
            context.startActivity(new Intent(context, MainActivity.class)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP));
        }
    }
}
