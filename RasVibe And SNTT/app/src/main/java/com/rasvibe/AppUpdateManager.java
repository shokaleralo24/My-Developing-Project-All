package com.rasvibe;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.NetworkInfo;
import android.net.Uri;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.util.Log;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.core.content.FileProvider;

import org.json.JSONObject;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.IOException;
import java.util.Locale;
import java.util.concurrent.TimeUnit;

import okhttp3.Call;
import okhttp3.Callback;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;
import okhttp3.ResponseBody;

public final class AppUpdateManager {

    private static final String TAG = "RasVibe_Update";

    private static volatile boolean isUpdateBlocking = false;
    private static FrameLayout updateOverlay = null;

    private static TextView tvTitle = null;
    private static TextView tvVersions = null;
    private static TextView tvMessage = null;
    private static TextView tvStatus = null;
    private static ProgressBar progressBar = null;
    private static TextView tvProgressDetails = null;
    private static Button btnAction = null;

    private static String currentRemoteVersion = null;
    private static String currentApkUrl = null;
    private static File downloadedApkFile = null;
    private static boolean isDownloading = false;

    private AppUpdateManager() {}

    public static boolean isUpdateBlocking() {
        return isUpdateBlocking && updateOverlay != null && updateOverlay.getVisibility() == View.VISIBLE;
    }

    public static boolean isNetworkAvailable(Context context) {
        if (context == null) return false;
        try {
            ConnectivityManager cm = (ConnectivityManager) context.getSystemService(Context.CONNECTIVITY_SERVICE);
            if (cm == null) return false;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                Network net = cm.getActiveNetwork();
                if (net == null) return false;
                NetworkCapabilities caps = cm.getNetworkCapabilities(net);
                return caps != null && caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET);
            } else {
                NetworkInfo ni = cm.getActiveNetworkInfo();
                return ni != null && ni.isConnected();
            }
        } catch (Exception e) {
            return false;
        }
    }

    private static int dp(Context context, int val) {
        return (int) TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP,
                val,
                context.getResources().getDisplayMetrics()
        );
    }

    public static void attachToContainer(Activity activity, FrameLayout container) {
        if (activity == null || container == null) return;

        updateOverlay = new FrameLayout(activity);
        updateOverlay.setLayoutParams(new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
        ));
        updateOverlay.setBackgroundColor(RasTheme.c(Color.parseColor("#0D1117")));
        updateOverlay.setClickable(true);
        updateOverlay.setFocusable(true);
        updateOverlay.setVisibility(View.GONE);

        // Center card container
        LinearLayout card = new LinearLayout(activity);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setGravity(Gravity.CENTER_HORIZONTAL);
        int pad = dp(activity, 24);
        card.setPadding(pad, pad, pad, pad);

        GradientDrawable cardBg = new GradientDrawable();
        cardBg.setColor(RasTheme.c(Color.parseColor("#161B22")));
        cardBg.setCornerRadius(dp(activity, 16));
        cardBg.setStroke(dp(activity, 1), RasTheme.c(Color.parseColor("#30363D")));
        card.setBackground(cardBg);

        FrameLayout.LayoutParams cardParams = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.WRAP_CONTENT
        );
        cardParams.gravity = Gravity.CENTER;
        int margin = dp(activity, 24);
        cardParams.setMargins(margin, margin, margin, margin);

        // 1. Icon container
        LinearLayout iconWrap = new LinearLayout(activity);
        iconWrap.setGravity(Gravity.CENTER);
        int iconSize = dp(activity, 64);
        LinearLayout.LayoutParams iconWrapParams = new LinearLayout.LayoutParams(iconSize, iconSize);
        iconWrapParams.bottomMargin = dp(activity, 16);

        GradientDrawable iconBg = new GradientDrawable();
        iconBg.setShape(GradientDrawable.OVAL);
        iconBg.setColor(RasTheme.c(Color.parseColor("#21262D")));
        iconBg.setStroke(dp(activity, 2), RasTheme.c(Color.parseColor("#FF7A00")));
        iconWrap.setBackground(iconBg);

        ImageView ivIcon = new ImageView(activity);
        ivIcon.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        int dlResId = activity.getResources().getIdentifier("ic_download", "drawable", activity.getPackageName());
        if (dlResId != 0) {
            ivIcon.setImageResource(dlResId);
        } else {
            ivIcon.setImageResource(android.R.drawable.stat_sys_download);
        }
        ivIcon.setColorFilter(RasTheme.c(Color.parseColor("#FF7A00")));
        int ivPad = dp(activity, 16);
        ivIcon.setPadding(ivPad, ivPad, ivPad, ivPad);
        iconWrap.addView(ivIcon, new LinearLayout.LayoutParams(iconSize, iconSize));
        card.addView(iconWrap, iconWrapParams);

        // 2. Title
        tvTitle = new TextView(activity);
        tvTitle.setText("New update available!");
        tvTitle.setTextColor(RasTheme.c(Color.WHITE));
        tvTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 20);
        tvTitle.setTypeface(Typeface.DEFAULT_BOLD);
        tvTitle.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams titleParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
        );
        titleParams.bottomMargin = dp(activity, 8);
        card.addView(tvTitle, titleParams);

        // 3. Version badge
        tvVersions = new TextView(activity);
        tvVersions.setTextColor(RasTheme.c(Color.parseColor("#FF9800")));
        tvVersions.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        tvVersions.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        tvVersions.setGravity(Gravity.CENTER);
        tvVersions.setPadding(dp(activity, 12), dp(activity, 4), dp(activity, 12), dp(activity, 4));
        GradientDrawable badgeBg = new GradientDrawable();
        badgeBg.setColor(RasTheme.c(Color.parseColor("#261D15")));
        badgeBg.setCornerRadius(dp(activity, 8));
        badgeBg.setStroke(dp(activity, 1), RasTheme.c(Color.parseColor("#663B08")));
        tvVersions.setBackground(badgeBg);
        LinearLayout.LayoutParams verParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
        );
        verParams.bottomMargin = dp(activity, 14);
        card.addView(tvVersions, verParams);

        // 4. Message
        tvMessage = new TextView(activity);
        tvMessage.setText("Please update to the latest version to keep the app running smoothly and get new features.");
        tvMessage.setTextColor(RasTheme.c(Color.parseColor("#8B949E")));
        tvMessage.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        tvMessage.setGravity(Gravity.CENTER);
        tvMessage.setLineSpacing(dp(activity, 2), 1.15f);
        LinearLayout.LayoutParams msgParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
        );
        msgParams.bottomMargin = dp(activity, 16);
        card.addView(tvMessage, msgParams);

        // 5. Progress Bar
        progressBar = new ProgressBar(activity, null, android.R.attr.progressBarStyleHorizontal);
        progressBar.setMax(100);
        progressBar.setProgress(0);
        progressBar.setVisibility(View.GONE);
        LinearLayout.LayoutParams pbParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                dp(activity, 8)
        );
        pbParams.bottomMargin = dp(activity, 6);
        card.addView(progressBar, pbParams);

        // 6. Progress Details Text
        tvProgressDetails = new TextView(activity);
        tvProgressDetails.setTextColor(RasTheme.c(Color.parseColor("#58A6FF")));
        tvProgressDetails.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        tvProgressDetails.setGravity(Gravity.CENTER);
        tvProgressDetails.setVisibility(View.GONE);
        LinearLayout.LayoutParams pdParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
        );
        pdParams.bottomMargin = dp(activity, 12);
        card.addView(tvProgressDetails, pdParams);

        // 7. Status Text
        tvStatus = new TextView(activity);
        tvStatus.setTextColor(RasTheme.c(Color.parseColor("#C9D1D9")));
        tvStatus.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        tvStatus.setGravity(Gravity.CENTER);
        tvStatus.setText("Tap the button below to update");
        LinearLayout.LayoutParams statusParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
        );
        statusParams.bottomMargin = dp(activity, 16);
        card.addView(tvStatus, statusParams);

        // 8. Action Button
        btnAction = new Button(activity);
        btnAction.setText("Update & Install");
        btnAction.setTextColor(RasTheme.c(Color.WHITE));
        btnAction.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        btnAction.setTypeface(Typeface.DEFAULT_BOLD);
        btnAction.setAllCaps(false);

        GradientDrawable btnBg = new GradientDrawable();
        btnBg.setColor(RasTheme.c(Color.parseColor("#FF7A00")));
        btnBg.setCornerRadius(dp(activity, 10));
        btnAction.setBackground(btnBg);

        LinearLayout.LayoutParams btnParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                dp(activity, 48)
        );
        card.addView(btnAction, btnParams);

        btnAction.setOnClickListener(v -> handleActionClick(activity));

        updateOverlay.addView(card, cardParams);
        container.addView(updateOverlay);
    }

    public static void checkForUpdate(Activity activity) {
        if (activity == null || activity.isFinishing()) return;

        // Condition 1: If offline, do NOT run update check. Let the user use the app normally!
        if (!isNetworkAvailable(activity)) {
            Log.d(TAG, "Device is offline. Skipping update check to ensure uninterrupted offline usage.");
            return;
        }

        // Run network check in background thread
        new Thread(() -> {
            try {
                OkHttpClient client = new OkHttpClient.Builder()
                        .connectTimeout(5, TimeUnit.SECONDS)
                        .readTimeout(8, TimeUnit.SECONDS)
                        .build();

                Request request = new Request.Builder()
                        .url(AppConfig.FIREBASE_DATABASE_URL)
                        .get()
                        .build();

                try (Response response = client.newCall(request).execute()) {
                    if (response.isSuccessful() && response.body() != null) {
                        String jsonStr = response.body().string();
                        if (jsonStr != null && !jsonStr.trim().isEmpty() && !jsonStr.equals("null")) {
                            JSONObject json = new JSONObject(jsonStr);

                            String remoteVersion = null;
                            if (json.has("app_version")) {
                                remoteVersion = json.optString("app_version");
                            } else if (json.has("version")) {
                                remoteVersion = json.optString("version");
                            } else if (json.has("version_code")) {
                                remoteVersion = json.optString("version_code");
                            }

                            String apkUrl = null;
                            if (json.has("apk_url")) {
                                apkUrl = json.optString("apk_url");
                            } else if (json.has("update_url")) {
                                apkUrl = json.optString("update_url");
                            } else if (json.has("download_url")) {
                                apkUrl = json.optString("download_url");
                            }

                            if (apkUrl == null || apkUrl.trim().isEmpty()) {
                                Log.d(TAG, "No valid apk_url configured in Firebase, skipping update prompt.");
                                return;
                            }

                            if (remoteVersion == null || remoteVersion.trim().isEmpty()) {
                                return;
                            }

                            // Read local version
                            PackageInfo pInfo = activity.getPackageManager().getPackageInfo(activity.getPackageName(), 0);
                            int localVersionCode;
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                                localVersionCode = (int) pInfo.getLongVersionCode();
                            } else {
                                localVersionCode = pInfo.versionCode;
                            }
                            String localVersionName = pInfo.versionName != null ? pInfo.versionName : "1.0.0";

                            boolean updateAvailable = false;

                            // 1. Check if remoteVersion is an integer > localVersionCode
                            try {
                                int rCode = Integer.parseInt(remoteVersion.trim());
                                if (rCode > localVersionCode) {
                                    updateAvailable = true;
                                }
                            } catch (NumberFormatException ignored) {}

                            // 2. Semantic version comparison (e.g. 2.0.1 vs 1.0.34)
                            if (!updateAvailable) {
                                if (compareVersions(remoteVersion.trim(), localVersionName.trim()) > 0) {
                                    updateAvailable = true;
                                }
                            }

                            if (updateAvailable) {
                                final String fRemoteVer = remoteVersion.trim();
                                final String fLocalVer = localVersionName.trim();
                                final String fApkUrl = apkUrl.trim();
                                activity.runOnUiThread(() -> showUpdateScreen(activity, fRemoteVer, fLocalVer, fApkUrl));
                            } else {
                                Log.d(TAG, "App is already up to date (Local: " + localVersionName + " [" + localVersionCode + "], Remote: " + remoteVersion + ")");
                            }
                        }
                    }
                }
            } catch (Exception e) {
                // If offline or network error, silently ignore to ensure normal offline usage
                Log.w(TAG, "Update check failed or offline: " + e.getMessage());
            }
        }, "app-update-checker").start();
    }

    private static void showUpdateScreen(Activity activity, String remoteVer, String localVer, String apkUrl) {
        if (activity == null || activity.isFinishing()) return;
        if (updateOverlay == null) return;

        currentRemoteVersion = remoteVer;
        currentApkUrl = apkUrl;
        isUpdateBlocking = true;

        if (tvVersions != null) {
            tvVersions.setText("v" + localVer + "  ➔  v" + remoteVer);
        }
        if (tvStatus != null) {
            tvStatus.setText("Tap the button below to update");
            tvStatus.setTextColor(RasTheme.c(Color.parseColor("#C9D1D9")));
        }
        if (progressBar != null) {
            progressBar.setVisibility(View.GONE);
            progressBar.setProgress(0);
        }
        if (tvProgressDetails != null) {
            tvProgressDetails.setVisibility(View.GONE);
        }
        if (btnAction != null) {
            btnAction.setText("Update & Install");
            btnAction.setEnabled(true);
        }

        updateOverlay.setVisibility(View.VISIBLE);
        updateOverlay.bringToFront();

        // If activity has dismissSplashScreen or stop video methods
        if (activity instanceof MainActivity) {
            try {
                MainActivity main = (MainActivity) activity;
                main.dismissSplashScreen();
            } catch (Exception ignored) {}
        }
    }

    private static volatile boolean isWaitingForInstallPermission = false;
    private static Thread permissionPollingThread = null;

    private static void handleActionClick(Activity activity) {
        if (activity == null || activity.isFinishing()) return;

        // If already downloaded and file exists, trigger install directly
        if (downloadedApkFile != null && downloadedApkFile.exists() && !isDownloading) {
            installApk(activity, downloadedApkFile);
            return;
        }

        if (isDownloading) return;

        // Check Unknown App Sources permission on Android 8.0+
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            if (!activity.getPackageManager().canRequestPackageInstalls()) {
                requestInstallPermission(activity);
                return;
            }
        }

        // Start download
        startDownload(activity, currentApkUrl);
    }

    private static void requestInstallPermission(Activity activity) {
        if (activity == null || activity.isFinishing()) return;
        isWaitingForInstallPermission = true;

        Toast.makeText(activity, "Allow the permission and the download will start automatically", Toast.LENGTH_LONG).show();

        try {
            Intent intent = new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES);
            intent.setData(Uri.parse("package:" + activity.getPackageName()));
            activity.startActivity(intent);
        } catch (Exception e) {
            try {
                Intent intent = new Intent(Settings.ACTION_SECURITY_SETTINGS);
                activity.startActivity(intent);
            } catch (Exception ignored) {}
        }

        startPermissionWatcher(activity);
    }

    private static void startPermissionWatcher(Activity activity) {
        if (permissionPollingThread != null && permissionPollingThread.isAlive()) {
            return;
        }

        permissionPollingThread = new Thread(() -> {
            int elapsedMs = 0;
            while (isWaitingForInstallPermission && elapsedMs < 120000) {
                try {
                    Thread.sleep(350);
                    elapsedMs += 350;
                } catch (InterruptedException e) {
                    break;
                }

                if (activity == null || activity.isFinishing()) break;

                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    try {
                        if (activity.getPackageManager().canRequestPackageInstalls()) {
                            isWaitingForInstallPermission = false;

                            activity.runOnUiThread(() -> {
                                if (!isDownloading && currentApkUrl != null && !currentApkUrl.trim().isEmpty()) {
                                    startDownload(activity, currentApkUrl);
                                }

                                try {
                                    Intent bringToFront = new Intent(activity, activity.getClass());
                                    bringToFront.setFlags(Intent.FLAG_ACTIVITY_REORDER_TO_FRONT | Intent.FLAG_ACTIVITY_SINGLE_TOP);
                                    activity.startActivity(bringToFront);
                                } catch (Exception ignored) {}
                            });
                            break;
                        }
                    } catch (Exception ignored) {}
                }
            }
        });
        permissionPollingThread.setDaemon(true);
        permissionPollingThread.start();
    }

    public static void onResume(Activity activity) {
        if (activity == null || activity.isFinishing()) return;

        if (isWaitingForInstallPermission) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                if (activity.getPackageManager().canRequestPackageInstalls()) {
                    isWaitingForInstallPermission = false;
                    if (!isDownloading && currentApkUrl != null && !currentApkUrl.trim().isEmpty()) {
                        startDownload(activity, currentApkUrl);
                    }
                }
            }
        }
    }

    private static void startDownload(Activity activity, String apkUrl) {
        isWaitingForInstallPermission = false;
        if (apkUrl == null || apkUrl.trim().isEmpty()) {
            Toast.makeText(activity, "APK download link not found", Toast.LENGTH_SHORT).show();
            return;
        }

        isDownloading = true;

        if (btnAction != null) {
            btnAction.setEnabled(false);
            btnAction.setText("Downloading...");
        }
        if (progressBar != null) {
            progressBar.setVisibility(View.VISIBLE);
            progressBar.setProgress(0);
        }
        if (tvProgressDetails != null) {
            tvProgressDetails.setVisibility(View.VISIBLE);
            tvProgressDetails.setText("Starting...");
        }
        if (tvStatus != null) {
            tvStatus.setText("Downloading the new APK, please wait...");
            tvStatus.setTextColor(RasTheme.c(Color.parseColor("#58A6FF")));
        }

        File cacheDir = activity.getExternalCacheDir();
        if (cacheDir == null) {
            cacheDir = activity.getCacheDir();
        }
        final File destFile = new File(cacheDir, "rasvibe_update.apk");
        if (destFile.exists()) {
            destFile.delete();
        }

        OkHttpClient client = new OkHttpClient.Builder()
                .connectTimeout(15, TimeUnit.SECONDS)
                .readTimeout(60, TimeUnit.SECONDS)
                .build();

        Request request = new Request.Builder().url(apkUrl).build();

        client.newCall(request).enqueue(new Callback() {
            @Override
            public void onFailure(Call call, IOException e) {
                isDownloading = false;
                activity.runOnUiThread(() -> {
                    if (tvStatus != null) {
                        tvStatus.setText("Download failed: " + e.getMessage());
                        tvStatus.setTextColor(RasTheme.c(Color.parseColor("#F85149")));
                    }
                    if (btnAction != null) {
                        btnAction.setEnabled(true);
                        btnAction.setText("Retry");
                    }
                });
            }

            @Override
            public void onResponse(Call call, Response response) throws IOException {
                if (!response.isSuccessful()) {
                    isDownloading = false;
                    activity.runOnUiThread(() -> {
                        if (tvStatus != null) {
                            tvStatus.setText("Server error (HTTP " + response.code() + ")");
                            tvStatus.setTextColor(RasTheme.c(Color.parseColor("#F85149")));
                        }
                        if (btnAction != null) {
                            btnAction.setEnabled(true);
                            btnAction.setText("Retry");
                        }
                    });
                    return;
                }

                ResponseBody body = response.body();
                if (body == null) {
                    isDownloading = false;
                    return;
                }

                long totalBytes = body.contentLength();
                InputStream is = body.byteStream();
                FileOutputStream fos = new FileOutputStream(destFile);
                byte[] buffer = new byte[8192];
                int read;
                long downloadedBytes = 0;
                long lastUiUpdate = 0;

                try {
                    while ((read = is.read(buffer)) != -1) {
                        fos.write(buffer, 0, read);
                        downloadedBytes += read;

                        long now = System.currentTimeMillis();
                        if (now - lastUiUpdate > 100 || downloadedBytes == totalBytes) {
                            lastUiUpdate = now;
                            final long cur = downloadedBytes;
                            final long tot = totalBytes;
                            final int percent = tot > 0 ? (int) ((cur * 100) / tot) : -1;
                            activity.runOnUiThread(() -> {
                                if (progressBar != null) {
                                    if (percent >= 0) {
                                        progressBar.setIndeterminate(false);
                                        progressBar.setProgress(percent);
                                    } else {
                                        progressBar.setIndeterminate(true);
                                    }
                                }
                                if (tvProgressDetails != null) {
                                    if (tot > 0) {
                                        float curMb = cur / (1024f * 1024f);
                                        float totMb = tot / (1024f * 1024f);
                                        tvProgressDetails.setText(String.format(Locale.US, "%.1f MB / %.1f MB (%d%%)", curMb, totMb, percent));
                                    } else {
                                        float curMb = cur / (1024f * 1024f);
                                        tvProgressDetails.setText(String.format(Locale.US, "%.1f MB downloaded", curMb));
                                    }
                                }
                            });
                        }
                    }
                    fos.flush();
                } finally {
                    try { fos.close(); } catch (Exception ignored) {}
                    try { is.close(); } catch (Exception ignored) {}
                }

                downloadedApkFile = destFile;
                isDownloading = false;

                activity.runOnUiThread(() -> {
                    if (tvStatus != null) {
                        tvStatus.setText("Download complete! Opening installer...");
                        tvStatus.setTextColor(RasTheme.c(Color.parseColor("#3FB950")));
                    }
                    if (btnAction != null) {
                        btnAction.setEnabled(true);
                        btnAction.setText("Install");
                    }
                    installApk(activity, destFile);
                });
            }
        });
    }

    private static void installApk(Activity activity, File apkFile) {
        if (activity == null || apkFile == null || !apkFile.exists()) return;
        try {
            Uri apkUri = FileProvider.getUriForFile(
                    activity,
                    activity.getPackageName() + ".fileprovider",
                    apkFile
            );
            Intent intent = new Intent(Intent.ACTION_VIEW);
            intent.setDataAndType(apkUri, "application/vnd.android.package-archive");
            intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NEW_TASK);
            activity.startActivity(intent);
        } catch (Exception e) {
            Log.e(TAG, "Failed to start APK installation", e);
            Toast.makeText(activity, "Could not open the installer: " + e.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    public static int compareVersions(String v1, String v2) {
        if (v1 == null) v1 = "0";
        if (v2 == null) v2 = "0";
        String[] parts1 = v1.replaceAll("[^0-9.]", "").split("\\.");
        String[] parts2 = v2.replaceAll("[^0-9.]", "").split("\\.");
        int length = Math.max(parts1.length, parts2.length);
        for (int i = 0; i < length; i++) {
            int n1 = 0;
            int n2 = 0;
            if (i < parts1.length && !parts1[i].trim().isEmpty()) {
                try { n1 = Integer.parseInt(parts1[i].trim()); } catch (Exception ignored) {}
            }
            if (i < parts2.length && !parts2[i].trim().isEmpty()) {
                try { n2 = Integer.parseInt(parts2[i].trim()); } catch (Exception ignored) {}
            }
            if (n1 != n2) {
                return n1 - n2;
            }
        }
        return 0;
    }
}
