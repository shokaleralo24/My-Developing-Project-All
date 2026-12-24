package com.rasvibe;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.PackageInfo;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;

import org.json.JSONObject;

import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;

/**
 * Anonymous usage stats for RasVibe.
 * Sends a random device ID (no name, phone number or account) to stats.rasvibe.xyz:
 *  - "open" when the app comes to the foreground
 *  - "hb" (heartbeat) every 5 minutes while the app stays open, for the "online now" count.
 * Failures are ignored silently; the app never waits for this.
 */
public final class RasStats {

    private static final String PING_URL = "https://stats.rasvibe.xyz/ping";
    private static final String PREFS = "rasvibe_stats";
    private static final String KEY_ID = "device_id";
    private static final long HEARTBEAT_MS = 5 * 60 * 1000L;
    private static final MediaType JSON_TYPE = MediaType.get("application/json; charset=utf-8");

    private static final ExecutorService EXECUTOR = Executors.newSingleThreadExecutor();
    private static final Handler HANDLER = new Handler(Looper.getMainLooper());
    private static OkHttpClient client;
    private static boolean foreground = false;
    private static boolean isTv = false;
    private static Context appContext;

    private static final Runnable HEARTBEAT = new Runnable() {
        @Override public void run() {
            if (!foreground || appContext == null) return;
            send(appContext, "hb", isTv);
            HANDLER.postDelayed(this, HEARTBEAT_MS);
        }
    };

    private RasStats() {}

    /** Call from Activity.onResume(). Safe to call many times. */
    public static void onForeground(Context context, boolean television) {
        if (context == null) return;
        appContext = context.getApplicationContext();
        isTv = television;
        if (foreground) return;
        foreground = true;
        send(appContext, "open", isTv);
        HANDLER.removeCallbacks(HEARTBEAT);
        HANDLER.postDelayed(HEARTBEAT, HEARTBEAT_MS);
    }

    /** Call from Activity.onStop(). */
    public static void onBackground() {
        foreground = false;
        HANDLER.removeCallbacks(HEARTBEAT);
    }

    private static synchronized OkHttpClient http() {
        if (client == null) {
            client = new OkHttpClient.Builder()
                    .connectTimeout(10, TimeUnit.SECONDS)
                    .readTimeout(10, TimeUnit.SECONDS)
                    .writeTimeout(10, TimeUnit.SECONDS)
                    .build();
        }
        return client;
    }

    private static String deviceId(Context ctx) {
        SharedPreferences p = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        String id = p.getString(KEY_ID, null);
        if (id == null || id.length() < 16) {
            id = UUID.randomUUID().toString();
            p.edit().putString(KEY_ID, id).apply();
        }
        return id;
    }

    private static String versionName(Context ctx) {
        try {
            PackageInfo pi = ctx.getPackageManager().getPackageInfo(ctx.getPackageName(), 0);
            return pi.versionName;
        } catch (Throwable t) {
            return null;
        }
    }

    private static void send(final Context ctx, final String event, final boolean tv) {
        try {
            EXECUTOR.execute(() -> {
                try {
                    JSONObject body = new JSONObject();
                    body.put("id", deviceId(ctx));
                    body.put("ev", event);
                    body.put("tv", tv);
                    body.put("v", versionName(ctx));
                    body.put("model", Build.MANUFACTURER + " " + Build.MODEL);
                    body.put("sdk", Build.VERSION.SDK_INT);
                    Request req = new Request.Builder()
                            .url(PING_URL)
                            .post(RequestBody.create(body.toString(), JSON_TYPE))
                            .build();
                    try (Response r = http().newCall(req).execute()) {
                        // response ignored
                    }
                } catch (Throwable ignored) {}
            });
        } catch (Throwable ignored) {}
    }
}
