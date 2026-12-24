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
        tvStatus.setText("Tap the button below to download the update in Chrome");
        LinearLayout.LayoutParams statusParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
        );
        statusParams.bottomMargin = dp(activity, 16);
        card.addView(tvStatus, statusParams);

        // 8. Action Button
        btnAction = new Button(activity);
        btnAction.setText("Download Update");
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

        // Condition 0: Local minimum version enforcement (anti-downgrade & version lock)
        try {
            PackageInfo pInfo = activity.getPackageManager().getPackageInfo(activity.getPackageName(), 0);
            String localVer = pInfo.versionName != null ? pInfo.versionName : "1.0.0";
            if (compareVersions(AppConfig.MIN_SUPPORTED_VERSION_NAME, localVer) > 0) {
                String downloadUrl = AppConfig.getApkUrl(activity);
                if (downloadUrl == null || downloadUrl.trim().isEmpty()) {
                    downloadUrl = AppConfig.DEFAULT_HOME_UI_URL;
                }
                final String fUrl = downloadUrl;
                activity.runOnUiThread(() -> showUpdateScreen(activity, AppConfig.MIN_SUPPORTED_VERSION_NAME, localVer, fUrl));
                return;
            }
        } catch (Exception ignored) {}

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

                            // TV edition: download the TV APK, never the mobile one
                            if (json.has("tv_apk_url") && !json.optString("tv_apk_url").trim().isEmpty()) {
                                apkUrl = json.optString("tv_apk_url");
                            } else if (apkUrl != null && apkUrl.trim().endsWith("/RasVibe.apk")) {
                                apkUrl = apkUrl.trim().replaceAll("/RasVibe\\.apk$", "/RasVibe-TV.apk");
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
            tvStatus.setText("Tap the button below to download the update in Chrome");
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
            btnAction.setText("Download Update");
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

    private static void handleActionClick(Activity activity) {
        if (activity == null || activity.isFinishing()) return;
        openDownloadInBrowser(activity, currentApkUrl);
    }

    /**
     * The update APK is downloaded by Chrome (or another browser), not by the app.
     * The app no longer needs the "install unknown apps" permission, which is what
     * made Play Protect flag it as harmful.
     */
    private static void openDownloadInBrowser(Activity activity, String apkUrl) {
        if (apkUrl == null || apkUrl.trim().isEmpty()) {
            Toast.makeText(activity, "Update link is not available right now", Toast.LENGTH_LONG).show();
            return;
        }
        Uri uri = Uri.parse(apkUrl.trim());
        boolean opened = false;
        try {
            Intent chrome = new Intent(Intent.ACTION_VIEW, uri);
            chrome.setPackage("com.android.chrome");
            chrome.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            activity.startActivity(chrome);
            opened = true;
        } catch (Exception ignored) {}
        if (!opened) {
            try {
                Intent any = new Intent(Intent.ACTION_VIEW, uri);
                any.addCategory(Intent.CATEGORY_BROWSABLE);
                any.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                activity.startActivity(any);
                opened = true;
            } catch (Exception e) {
                Log.e(TAG, "No browser available to open the update link", e);
            }
        }
        if (opened) {
            if (tvStatus != null) {
                tvStatus.setText("Download started in your browser. Open the downloaded file to install the update.");
            }
        } else {
            Toast.makeText(activity, "Please install Chrome or another browser to download the update", Toast.LENGTH_LONG).show();
        }
    }

    public static void onResume(Activity activity) {
        // Nothing to do: the browser handles download and install.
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
