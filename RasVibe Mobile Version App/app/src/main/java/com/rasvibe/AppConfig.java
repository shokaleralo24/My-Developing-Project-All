package com.rasvibe;

import android.content.Context;
import android.content.SharedPreferences;
import android.util.Log;

import org.json.JSONObject;

import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;

/**
 * Manages remote and fallback URLs for RasVibe (Mobile & Android TV).
 * Dynamic remote URLs are synced from Firebase Realtime Database.
 */
public final class AppConfig {

    private static final String TAG = "RasVibe_AppConfig";
    private static final String PREFS_NAME = "rasvibe_app_config";

    // SharedPreferences Keys
    private static final String KEY_HOME_UI_URL = "key_home_ui_url";
    private static final String KEY_TV_HOME_UI_URL = "key_tv_home_ui_url";
    private static final String KEY_PLAYLIST_URL = "key_playlist_url";
    private static final String KEY_TV_PLAYLIST_URL = "key_tv_playlist_url";
    private static final String KEY_BASE_URL = "key_base_url";
    private static final String KEY_APP_VERSION = "key_app_version";
    private static final String KEY_APK_URL = "key_apk_url";
    private static final String KEY_FACEBOOK_URL = "key_facebook_url";
    private static final String KEY_TELEGRAM_URL = "key_telegram_url";
    private static final String KEY_WHATSAPP_URL = "key_whatsapp_url";

    // Minimum supported version enforcement (anti-downgrade & version lock)
    public static final String MIN_SUPPORTED_VERSION_NAME = "2.0.1";
    public static final int MIN_SUPPORTED_VERSION_CODE = 20001;

    public static final String FIREBASE_DATABASE_URL =
            "https://rasvibe-76ab2-default-rtdb.firebaseio.com/.json";

    // Default Fallback URLs (Mobile & TV)
    public static final String DEFAULT_HOME_UI_URL =
            "https://raw.githubusercontent.com/shokaleralo24/RasVibe-App-All-Data/main/RasVibe%20Home%20UI.html";

    public static final String DEFAULT_TV_HOME_UI_URL =
            "https://raw.githubusercontent.com/shokaleralo24/RasVibe-App-All-Data/main/RasVibe%20TV%20UI.html";

    public static final String DEFAULT_PLAYLIST_URL =
            "https://raw.githubusercontent.com/shokaleralo24/RasVibe-App-All-Data/main/Playlist.html";

    public static final String DEFAULT_TV_PLAYLIST_URL =
            "https://raw.githubusercontent.com/shokaleralo24/RasVibe-App-All-Data/main/Playlist%20TV%20UI.html";

    public static final String DEFAULT_BASE_URL = "https://sntt.local/";

    public static final String DEFAULT_FACEBOOK_URL =
            "https://www.facebook.com/share/191Zd3duwV/";

    public static final String DEFAULT_TELEGRAM_URL =
            "https://t.me/Top_Sports_Live";

    public static final String DEFAULT_WHATSAPP_URL =
            "https://whatsapp.com/channel/0029VbEZov4KAwEqeHBqS53g";

    private AppConfig() {}

    private static SharedPreferences getPrefs(Context context) {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
    }

    /**
     * Sync dynamic remote URLs from Firebase Realtime Database.
     */
    public static void syncFromFirebase(Context context, OkHttpClient client) {
        if (context == null || client == null) return;

        try {
            Request request = new Request.Builder()
                    .url(FIREBASE_DATABASE_URL)
                    .get()
                    .build();

            try (Response response = client.newCall(request).execute()) {
                if (response.isSuccessful() && response.body() != null) {
                    String jsonStr = response.body().string();
                    if (jsonStr != null && !jsonStr.trim().isEmpty() && !jsonStr.equals("null")) {
                        JSONObject json = new JSONObject(jsonStr);
                        SharedPreferences.Editor editor = getPrefs(context).edit();

                        // Mobile Home UI
                        if (json.has("RasVibe Home UI")) {
                            editor.putString(KEY_HOME_UI_URL, json.optString("RasVibe Home UI"));
                        } else if (json.has("home_ui_url")) {
                            editor.putString(KEY_HOME_UI_URL, json.optString("home_ui_url"));
                        } else if (json.has("event_html_url")) {
                            editor.putString(KEY_HOME_UI_URL, json.optString("event_html_url"));
                        }

                        // TV Home UI
                        if (json.has("RasVibe TV UI")) {
                            editor.putString(KEY_TV_HOME_UI_URL, json.optString("RasVibe TV UI"));
                        } else if (json.has("tv_home_ui_url")) {
                            editor.putString(KEY_TV_HOME_UI_URL, json.optString("tv_home_ui_url"));
                        }

                        // Mobile Playlist UI
                        if (json.has("Playlist")) {
                            editor.putString(KEY_PLAYLIST_URL, json.optString("Playlist"));
                        } else if (json.has("playlist_url")) {
                            editor.putString(KEY_PLAYLIST_URL, json.optString("playlist_url"));
                        }

                        // TV Playlist UI
                        if (json.has("Playlist TV UI")) {
                            editor.putString(KEY_TV_PLAYLIST_URL, json.optString("Playlist TV UI"));
                        } else if (json.has("tv_playlist_url")) {
                            editor.putString(KEY_TV_PLAYLIST_URL, json.optString("tv_playlist_url"));
                        }

                        if (json.has("base_url")) {
                            editor.putString(KEY_BASE_URL, json.optString("base_url"));
                        } else if (json.has("content_base_url")) {
                            editor.putString(KEY_BASE_URL, json.optString("content_base_url"));
                        }

                        if (json.has("app_version")) {
                            editor.putString(KEY_APP_VERSION, json.optString("app_version"));
                        } else if (json.has("version")) {
                            editor.putString(KEY_APP_VERSION, json.optString("version"));
                        } else if (json.has("version_code")) {
                            editor.putString(KEY_APP_VERSION, json.optString("version_code"));
                        }

                        if (json.has("apk_url")) {
                            editor.putString(KEY_APK_URL, json.optString("apk_url"));
                        } else if (json.has("update_url")) {
                            editor.putString(KEY_APK_URL, json.optString("update_url"));
                        } else if (json.has("download_url")) {
                            editor.putString(KEY_APK_URL, json.optString("download_url"));
                        }

                        // Social Media Links
                        if (json.has("Facebook")) {
                            editor.putString(KEY_FACEBOOK_URL, json.optString("Facebook"));
                        } else if (json.has("facebook")) {
                            editor.putString(KEY_FACEBOOK_URL, json.optString("facebook"));
                        } else if (json.has("facebook_url")) {
                            editor.putString(KEY_FACEBOOK_URL, json.optString("facebook_url"));
                        }

                        if (json.has("Telegram")) {
                            editor.putString(KEY_TELEGRAM_URL, json.optString("Telegram"));
                        } else if (json.has("telegram")) {
                            editor.putString(KEY_TELEGRAM_URL, json.optString("telegram"));
                        } else if (json.has("telegram_url")) {
                            editor.putString(KEY_TELEGRAM_URL, json.optString("telegram_url"));
                        }

                        if (json.has("WhatsApp")) {
                            editor.putString(KEY_WHATSAPP_URL, json.optString("WhatsApp"));
                        } else if (json.has("whatsapp")) {
                            editor.putString(KEY_WHATSAPP_URL, json.optString("whatsapp"));
                        } else if (json.has("whatsapp_url")) {
                            editor.putString(KEY_WHATSAPP_URL, json.optString("whatsapp_url"));
                        }

                        editor.apply();
                        Log.d(TAG, "Firebase configuration synced successfully: " + jsonStr);
                    }
                }
            }
        } catch (Exception e) {
            Log.w(TAG, "Firebase sync failed, using cached or default URLs: " + e.getMessage());
        }
    }

    public static String getHomeUiUrl(Context context) {
        return getPrefs(context).getString(KEY_HOME_UI_URL, DEFAULT_HOME_UI_URL);
    }

    public static String getTvHomeUiUrl(Context context) {
        return getPrefs(context).getString(KEY_TV_HOME_UI_URL, DEFAULT_TV_HOME_UI_URL);
    }

    public static String getPlaylistUrl(Context context) {
        return getPrefs(context).getString(KEY_PLAYLIST_URL, DEFAULT_PLAYLIST_URL);
    }

    public static String getTvPlaylistUrl(Context context) {
        return getPrefs(context).getString(KEY_TV_PLAYLIST_URL, DEFAULT_TV_PLAYLIST_URL);
    }

    public static String getBaseUrl(Context context) {
        return getPrefs(context).getString(KEY_BASE_URL, DEFAULT_BASE_URL);
    }

    public static void updateUrls(Context context, String homeUiUrl, String playlistUrl, String baseUrl) {
        SharedPreferences.Editor editor = getPrefs(context).edit();
        if (homeUiUrl != null) editor.putString(KEY_HOME_UI_URL, homeUiUrl);
        if (playlistUrl != null) editor.putString(KEY_PLAYLIST_URL, playlistUrl);
        if (baseUrl != null) editor.putString(KEY_BASE_URL, baseUrl);
        editor.apply();
    }

    public static String getAppVersion(Context context) {
        return getPrefs(context).getString(KEY_APP_VERSION, null);
    }

    public static String getApkUrl(Context context) {
        return getPrefs(context).getString(KEY_APK_URL, null);
    }

    public static String getFacebookUrl(Context context) {
        return getPrefs(context).getString(KEY_FACEBOOK_URL, DEFAULT_FACEBOOK_URL);
    }

    public static String getTelegramUrl(Context context) {
        return getPrefs(context).getString(KEY_TELEGRAM_URL, DEFAULT_TELEGRAM_URL);
    }

    public static String getWhatsappUrl(Context context) {
        return getPrefs(context).getString(KEY_WHATSAPP_URL, DEFAULT_WHATSAPP_URL);
    }
}
