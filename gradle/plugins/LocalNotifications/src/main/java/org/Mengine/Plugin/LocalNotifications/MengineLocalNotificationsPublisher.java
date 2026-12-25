package org.Mengine.Plugin.LocalNotifications;

import android.app.Notification;
import android.app.NotificationManager;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

import org.Mengine.Base.MengineUtils;

public class MengineLocalNotificationsPublisher extends BroadcastReceiver {
    public static final String NOTIFICATION_ID = "NOTIFICATION_ID";
    public static final String NOTIFICATION = "notification";

    @Override
    public void onReceive(Context _context, Intent _intent) {
        NotificationManager notificationManager = _context.getSystemService(NotificationManager.class);

        if (notificationManager == null) {
            return;
        }

        Notification notification = MengineUtils.getParcelableExtra(_intent, NOTIFICATION);

        int id = _intent.getIntExtra(NOTIFICATION_ID, 0);
        notificationManager.notify(MengineLocalNotificationsPlugin.NOTIFICATION_TAG, id, notification);
    }
}
