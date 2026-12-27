package com.rasvibe;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.os.Handler;
import android.os.Looper;
import android.util.LruCache;
import android.widget.ImageView;

import java.io.File;
import java.io.FileOutputStream;
import java.security.MessageDigest;
import java.util.Arrays;
import java.util.Comparator;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;

/**
 * TV Home images (logos, posters). Only pictures are kept on disk so they are not downloaded again;
 * the lists themselves (matches, movies, channels) are never stored.
 */
final class TvImageLoader {
    private static final long DISK_LIMIT = 150L * 1024 * 1024;
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static final ExecutorService POOL = Executors.newFixedThreadPool(4);
    private static OkHttpClient client;
    private static File dir;
    private static LruCache<String, Bitmap> memory;
    private static long lastTrim = 0;

    private TvImageLoader() {}

    private static synchronized void init(Context c) {
        if (memory != null) return;
        int max = (int) Math.min(Runtime.getRuntime().maxMemory() / 8, 48L * 1024 * 1024);
        memory = new LruCache<String, Bitmap>(max) {
            @Override protected int sizeOf(String k, Bitmap b) { return b.getByteCount(); }
        };
        dir = new File(c.getApplicationContext().getCacheDir(), "tv_images");
        //noinspection ResultOfMethodCallIgnored
        dir.mkdirs();
        client = new OkHttpClient.Builder()
                .connectTimeout(10, TimeUnit.SECONDS)
                .readTimeout(15, TimeUnit.SECONDS)
                .followRedirects(true)
                .build();
    }

    /** Shows url in view; maxPx is the longest side needed (keeps memory small). */
    static void load(ImageView view, String url, int maxPx) {
        if (view == null) return;
        init(view.getContext());
        final String u = url == null ? "" : url.trim();
        view.setTag(u);
        if (u.isEmpty() || !u.startsWith("http") || u.toLowerCase().contains(".svg")) {
            view.setImageDrawable(null);
            return;
        }
        final String key = u + "#" + maxPx;
        Bitmap hit = memory.get(key);
        if (hit != null) { view.setImageBitmap(hit); return; }
        view.setImageDrawable(null);
        POOL.execute(() -> {
            Bitmap b = fetch(u, maxPx);
            if (b == null) return;
            memory.put(key, b);
            MAIN.post(() -> {
                if (u.equals(view.getTag())) view.setImageBitmap(b);
            });
        });
    }


    private static Bitmap fetch(String url, int maxPx) {
        File f = new File(dir, md5(url));
        try {
            if (!f.exists() || f.length() == 0) {
                Request req = new Request.Builder().url(url)
                        .header("User-Agent", "Mozilla/5.0 (Linux; Android 11) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0 Safari/537.36")
                        .build();
                try (Response r = client.newCall(req).execute()) {
                    if (!r.isSuccessful() || r.body() == null) return null;
                    byte[] data = r.body().bytes();
                    if (data.length == 0) return null;
                    File tmp = new File(dir, f.getName() + ".tmp");
                    try (FileOutputStream out = new FileOutputStream(tmp)) { out.write(data); }
                    //noinspection ResultOfMethodCallIgnored
                    tmp.renameTo(f);
                }
                trimSoon();
            } else {
                //noinspection ResultOfMethodCallIgnored
                f.setLastModified(System.currentTimeMillis());
            }
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inJustDecodeBounds = true;
            BitmapFactory.decodeFile(f.getAbsolutePath(), o);
            if (o.outWidth <= 0 || o.outHeight <= 0) { //noinspection ResultOfMethodCallIgnored
                f.delete(); return null; }
            int sample = 1;
            int longest = Math.max(o.outWidth, o.outHeight);
            while (longest / (sample * 2) >= maxPx) sample *= 2;
            BitmapFactory.Options o2 = new BitmapFactory.Options();
            o2.inSampleSize = sample;
            o2.inPreferredConfig = Bitmap.Config.ARGB_8888;
            return BitmapFactory.decodeFile(f.getAbsolutePath(), o2);
        } catch (Throwable t) {
            return null;
        }
    }

    private static synchronized void trimSoon() {
        long now = System.currentTimeMillis();
        if (now - lastTrim < 60000) return;
        lastTrim = now;
        File[] files = dir.listFiles();
        if (files == null) return;
        long total = 0;
        for (File x : files) total += x.length();
        if (total <= DISK_LIMIT) return;
        Arrays.sort(files, Comparator.comparingLong(File::lastModified));
        for (File x : files) {
            if (total <= DISK_LIMIT * 8 / 10) break;
            total -= x.length();
            //noinspection ResultOfMethodCallIgnored
            x.delete();
        }
    }

    private static String md5(String s) {
        try {
            byte[] d = MessageDigest.getInstance("MD5").digest(s.getBytes("UTF-8"));
            StringBuilder sb = new StringBuilder();
            for (byte b : d) sb.append(String.format("%02x", b));
            return sb.toString();
        } catch (Exception e) {
            return Integer.toHexString(s.hashCode());
        }
    }
}
