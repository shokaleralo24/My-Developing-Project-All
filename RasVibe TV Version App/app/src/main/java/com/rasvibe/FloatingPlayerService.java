package com.rasvibe;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.os.Build;
import android.os.IBinder;

import androidx.media3.common.Player;

import java.lang.ref.WeakReference;

/**
 * Keeps RasVibe alive while the floating video window is on screen,
 * so the phone does not stop the video in the background.
 * The notification doubles as a media control: Play/Pause and Close.
 */
public class FloatingPlayerService extends Service {

    private static final String CHANNEL_ID = "rasvibe_floating_player";
    private static final int NOTIFICATION_ID = 7341;
    private static final String EXTRA_TITLE = "title";

    private static final String ACTION_TOGGLE = "com.rasvibe.FLOATING_TOGGLE";
    private static final String ACTION_CLOSE = "com.rasvibe.FLOATING_CLOSE";

    private static WeakReference<Player> sPlayer = new WeakReference<>(null);
    private static WeakReference<FloatingPlayerOverlay> sOverlay = new WeakReference<>(null);

    private String currentTitle = "Video";
    private Player listenedPlayer;
    private boolean foregroundStarted = false;

    private final Player.Listener playerListener = new Player.Listener() {
        @Override
        public void onIsPlayingChanged(boolean isPlaying) {
            refreshNotification();
        }

        @Override
        public void onPlayWhenReadyChanged(boolean playWhenReady, int reason) {
            refreshNotification();
        }

        @Override
        public void onPlaybackStateChanged(int state) {
            refreshNotification();
        }
    };

    public static void start(Context context, String title) {
        start(context, title, null, null);
    }

    public static void start(Context context, String title, Player player, FloatingPlayerOverlay overlay) {
        sPlayer = new WeakReference<>(player);
        sOverlay = new WeakReference<>(overlay);
        try {
            Intent i = new Intent(context, FloatingPlayerService.class);
            i.putExtra(EXTRA_TITLE, title);
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(i);
            } else {
                context.startService(i);
            }
        } catch (Throwable ignored) {
            // The floating window still works; only the background guard is missing
        }
    }

    public static void stop(Context context) {
        try {
            context.stopService(new Intent(context, FloatingPlayerService.class));
        } catch (Throwable ignored) {}
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        String action = intent != null ? intent.getAction() : null;

        if (ACTION_TOGGLE.equals(action)) {
            handleToggle();
            ensureForeground();
            refreshNotification();
            return START_NOT_STICKY;
        }
        if (ACTION_CLOSE.equals(action)) {
            ensureForeground();
            handleClose();
            return START_NOT_STICKY;
        }

        String title = intent != null ? intent.getStringExtra(EXTRA_TITLE) : null;
        if (title != null && !title.trim().isEmpty()) currentTitle = title.trim();
        attachPlayer(sPlayer.get());
        ensureForeground();
        refreshNotification();
        return START_NOT_STICKY;
    }

    private void ensureForeground() {
        if (foregroundStarted) return;
        try {
            Notification n = buildNotification();
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                startForeground(NOTIFICATION_ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK);
            } else {
                startForeground(NOTIFICATION_ID, n);
            }
            foregroundStarted = true;
        } catch (Throwable t) {
            stopSelf();
        }
    }

    private void attachPlayer(Player p) {
        if (listenedPlayer == p) return;
        detachPlayer();
        listenedPlayer = p;
        if (p != null) {
            try { p.addListener(playerListener); } catch (Throwable ignored) {}
        }
    }

    private void detachPlayer() {
        if (listenedPlayer != null) {
            try { listenedPlayer.removeListener(playerListener); } catch (Throwable ignored) {}
            listenedPlayer = null;
        }
    }

    private void handleToggle() {
        Player p = sPlayer.get();
        if (p == null) return;
        try {
            if (p.isPlaying() || (p.getPlayWhenReady() && p.getPlaybackState() == Player.STATE_BUFFERING)) {
                p.pause();
            } else {
                if (p.getPlaybackState() == Player.STATE_IDLE) p.prepare();
                if (p.getPlaybackState() == Player.STATE_ENDED) p.seekToDefaultPosition();
                p.play();
            }
        } catch (Throwable ignored) {}
    }

    private void handleClose() {
        FloatingPlayerOverlay overlay = sOverlay.get();
        boolean handled = false;
        if (overlay != null) {
            try {
                overlay.requestClose();   // same as the X button on the floating window
                handled = true;
            } catch (Throwable ignored) {}
        }
        if (!handled) {
            Player p = sPlayer.get();
            if (p != null) {
                try { p.pause(); } catch (Throwable ignored) {}
            }
        }
        stopSelf();
    }

    private boolean isPlayingNow() {
        Player p = listenedPlayer != null ? listenedPlayer : sPlayer.get();
        if (p == null) return true;
        try {
            return p.getPlayWhenReady() && p.getPlaybackState() != Player.STATE_ENDED
                    && p.getPlaybackState() != Player.STATE_IDLE;
        } catch (Throwable t) {
            return true;
        }
    }

    private void refreshNotification() {
        if (!foregroundStarted) return;
        try {
            NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
            if (nm != null) nm.notify(NOTIFICATION_ID, buildNotification());
        } catch (Throwable ignored) {}
    }

    private PendingIntent servicePending(String action, int requestCode) {
        Intent i = new Intent(this, FloatingPlayerService.class);
        i.setAction(action);
        int piFlags = PendingIntent.FLAG_UPDATE_CURRENT
                | (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M ? PendingIntent.FLAG_IMMUTABLE : 0);
        return PendingIntent.getService(this, requestCode, i, piFlags);
    }

    @SuppressWarnings("deprecation")
    private Notification buildNotification() {
        NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && nm != null) {
            NotificationChannel ch = new NotificationChannel(CHANNEL_ID, "Floating player", NotificationManager.IMPORTANCE_LOW);
            ch.setShowBadge(false);
            ch.setSound(null, null);
            ch.enableVibration(false);
            nm.createNotificationChannel(ch);
        }
        Intent open = new Intent(this, MainActivity.class);
        open.setAction(MainActivity.ACTION_OVERLAY_OPEN);
        open.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_REORDER_TO_FRONT | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        int piFlags = PendingIntent.FLAG_UPDATE_CURRENT
                | (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M ? PendingIntent.FLAG_IMMUTABLE : 0);
        PendingIntent pi = PendingIntent.getActivity(this, 0, open, piFlags);

        int icon = getResources().getIdentifier("ic_stat_rasvibe", "drawable", getPackageName());
        if (icon == 0) icon = android.R.drawable.ic_media_play;

        boolean playing = isPlayingNow();

        Notification.Builder b = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
                ? new Notification.Builder(this, CHANNEL_ID)
                : new Notification.Builder(this);
        b.setSmallIcon(icon)
                .setContentTitle(currentTitle)
                .setContentText(playing ? "RasVibe • Playing" : "RasVibe • Paused")
                .setContentIntent(pi)
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .setShowWhen(false)
                .setVisibility(Notification.VISIBILITY_PUBLIC)
                .setCategory(Notification.CATEGORY_TRANSPORT);

        b.addAction(new Notification.Action.Builder(
                playing ? android.R.drawable.ic_media_pause : android.R.drawable.ic_media_play,
                playing ? "Pause" : "Play",
                servicePending(ACTION_TOGGLE, 1)).build());
        b.addAction(new Notification.Action.Builder(
                android.R.drawable.ic_menu_close_clear_cancel,
                "Close",
                servicePending(ACTION_CLOSE, 2)).build());

        try {
            b.setStyle(new Notification.MediaStyle().setShowActionsInCompactView(0, 1));
        } catch (Throwable ignored) {}

        return b.build();
    }

    @Override
    public void onDestroy() {
        detachPlayer();
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                stopForeground(STOP_FOREGROUND_REMOVE);
            } else {
                stopForeground(true);
            }
        } catch (Throwable ignored) {}
        foregroundStarted = false;
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}
