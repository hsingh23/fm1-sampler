package com.ferluht.fm1sampler;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.os.IBinder;

/**
 * Keeps the app's process (engine, Xkey → FM-1 pass-through, Bluetooth link, sampler audio) alive while the app is in the background or
 * swiped away from recents. A notification shows it runs; its QUIT action stops everything.
 */
public class LinkService extends Service {
    static final String CHANNEL = "link", QUIT = "com.ferluht.fm1sampler.QUIT";

    static void start(Context c) {
        Intent i = new Intent(c, LinkService.class);
        if (Build.VERSION.SDK_INT >= 26) c.startForegroundService(i); else c.startService(i);
    }

    @Override public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent != null && QUIT.equals(intent.getAction())) {
            Backend.get(this).stop();
            stopForeground(true);
            stopSelf();
            android.os.Process.killProcess(android.os.Process.myPid());   // the activity, if open, goes too: QUIT means everything
            return START_NOT_STICKY;
        }
        NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        if (Build.VERSION.SDK_INT >= 26 && nm.getNotificationChannel(CHANNEL) == null)
            nm.createNotificationChannel(new NotificationChannel(CHANNEL, "Keyboard link", NotificationManager.IMPORTANCE_LOW));
        final int pf = Build.VERSION.SDK_INT >= 23 ? PendingIntent.FLAG_IMMUTABLE : 0;
        PendingIntent open = PendingIntent.getActivity(this, 0, new Intent(this, SamplerActivity.class).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP), pf);
        PendingIntent quit = PendingIntent.getService(this, 1, new Intent(this, LinkService.class).setAction(QUIT), pf);
        Notification.Builder b = Build.VERSION.SDK_INT >= 26 ? new Notification.Builder(this, CHANNEL) : new Notification.Builder(this);
        Notification n = b.setSmallIcon(R.drawable.ic_launcher_monochrome)
            .setContentTitle("Tape is running")
            .setContentText("Keyboards stay linked to the FM-1 and the sampler")
            .setContentIntent(open)
            .setOngoing(true)
            .addAction(new Notification.Action.Builder(null, "Quit", quit).build())
            .build();
        startForeground(1, n);
        return START_STICKY;
    }

    @Override public IBinder onBind(Intent i) { return null; }
}
