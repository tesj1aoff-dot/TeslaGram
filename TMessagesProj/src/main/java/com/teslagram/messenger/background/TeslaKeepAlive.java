/*
 TeslaGram — a fork of exteraGram (https://github.com/exteraSquad/exteraGram).
 Licensed under the GNU GPL v. 3 or later.
*/

package com.teslagram.messenger.background;

import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.os.Build;
import android.provider.Settings;

import androidx.core.app.NotificationCompat;
import androidx.core.app.ServiceCompat;
import androidx.core.content.ContextCompat;

import com.teslagram.messenger.TeslaConfig;

import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.FileLog;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.NotificationsService;
import org.telegram.messenger.R;

/**
 * "Work in background": keeps TeslaGram's connection alive with a foreground service,
 * so messages and notifications arrive without Google push.
 */
public final class TeslaKeepAlive {

    private static final String CHANNEL_ID = "teslagram_background";
    private static final int NOTIFICATION_ID = 0x7E51A;

    private TeslaKeepAlive() {
    }

    public static boolean isEnabled() {
        return TeslaConfig.getTgBackgroundWork();
    }

    /** Called from NotificationsService.onStartCommand. */
    public static void startForeground(Service service) {
        try {
            NotificationManager nm = (NotificationManager) service.getSystemService(Context.NOTIFICATION_SERVICE);
            if (Build.VERSION.SDK_INT >= 26 && nm != null && nm.getNotificationChannel(CHANNEL_ID) == null) {
                NotificationChannel channel = new NotificationChannel(CHANNEL_ID,
                        LocaleController.getString(R.string.TGBackgroundWork), NotificationManager.IMPORTANCE_MIN);
                channel.setShowBadge(false);
                channel.enableVibration(false);
                channel.setSound(null, null);
                nm.createNotificationChannel(channel);
            }
            PendingIntent hideIntent = null;
            if (Build.VERSION.SDK_INT >= 26) {
                Intent intent = new Intent(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS)
                        .putExtra(Settings.EXTRA_APP_PACKAGE, service.getPackageName())
                        .putExtra(Settings.EXTRA_CHANNEL_ID, CHANNEL_ID);
                hideIntent = PendingIntent.getActivity(service, 0, intent, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
            }
            NotificationCompat.Builder builder = new NotificationCompat.Builder(service, CHANNEL_ID)
                    .setSmallIcon(R.drawable.notification)
                    .setContentTitle(LocaleController.getString(R.string.TGBackgroundWorkNotification))
                    .setContentText(LocaleController.getString(R.string.TGBackgroundWorkNotificationHint))
                    .setPriority(NotificationCompat.PRIORITY_MIN)
                    .setOngoing(true)
                    .setShowWhen(false)
                    .setCategory(NotificationCompat.CATEGORY_SERVICE);
            if (hideIntent != null) builder.setContentIntent(hideIntent);
            int type = Build.VERSION.SDK_INT >= 29 ? ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC : 0;
            ServiceCompat.startForeground(service, NOTIFICATION_ID, builder.build(), type);
        } catch (Throwable e) {
            FileLog.e(e);
        }
    }

    /** Applies the current setting: starts or stops the service. */
    public static void apply() {
        Context context = ApplicationLoader.applicationContext;
        Intent intent = new Intent(context, NotificationsService.class);
        try {
            if (isEnabled()) {
                ContextCompat.startForegroundService(context, intent);
            } else {
                context.stopService(intent);
                ApplicationLoader.startPushService();
            }
        } catch (Throwable e) {
            FileLog.e(e);
        }
    }
}
