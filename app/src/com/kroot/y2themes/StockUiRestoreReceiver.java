package com.kroot.y2themes;

import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;

/** Recover the vendor frontend before restoring stock system firmware. */
public final class StockUiRestoreReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context context, Intent intent) {
        if (!"com.kroot.y2themes.RESTORE_STOCK_UI".equals(intent.getAction())) return;
        if (context.checkCallingOrSelfPermission("android.permission.CHANGE_COMPONENT_ENABLED_STATE") !=
                PackageManager.PERMISSION_GRANTED) {
            android.util.Log.e("Y2Setup", "stock UI recovery needs privileged firmware");
            return;
        }
        context.getSharedPreferences("MainActivity", 0).edit().putBoolean("standalone", false).commit();
        try {
            DeviceSetupReceiver.restoreStockUi(context);
            Intent open = new Intent();
            open.setComponent(new ComponentName("com.innioasis.y2",
                    "com.innioasis.y1.activity.SplashActivity"));
            open.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            context.startActivity(open);
        } catch (Exception error) {
            android.util.Log.e("Y2Setup", "stock UI recovery failed", error);
        }
    }
}
