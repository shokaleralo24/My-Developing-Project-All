package com.rasvibe;

import android.app.UiModeManager;
import android.view.KeyEvent;

import android.graphics.Path;
import android.widget.AdapterView;
import android.content.Context;
import android.content.SharedPreferences;
import java.text.SimpleDateFormat;
import java.util.Date;
import org.json.JSONException;
import org.json.JSONArray;
import org.json.JSONObject;
import android.content.Intent;
import android.graphics.Typeface;
import android.graphics.Outline;
import android.view.ViewOutlineProvider;

import android.provider.Settings;
import android.media.AudioManager;
import android.media.audiofx.LoudnessEnhancer;
import android.view.MotionEvent;
import android.view.ScaleGestureDetector;
import android.view.GestureDetector;
import android.app.AlertDialog;
import android.app.Dialog;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import android.app.PictureInPictureParams;
import android.content.pm.ActivityInfo;
import android.content.res.ColorStateList;
import android.content.res.Configuration;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.ColorFilter;
import android.graphics.PixelFormat;
import android.graphics.Color;
import android.graphics.Rect;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.ColorDrawable;
import android.net.Uri;
import android.os.Build;
import com.google.firebase.messaging.FirebaseMessaging;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.Base64;
import android.util.DisplayMetrics;
import android.util.Rational;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewParent;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.view.Window;
import android.webkit.JavascriptInterface;
import android.webkit.WebChromeClient;
import android.webkit.WebView;
import android.webkit.WebSettings;
import android.webkit.WebViewClient;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.text.TextUtils;
import android.text.InputType;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ScrollView;
import android.widget.ImageView;
import java.util.ArrayList;
import java.util.List;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;
import android.widget.Spinner;
import android.widget.ArrayAdapter;
import androidx.annotation.Nullable;
import androidx.activity.ComponentActivity;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsControllerCompat;
import androidx.media3.common.VideoSize;
import androidx.media3.common.TrackSelectionOverride;
import androidx.media3.common.TrackSelectionParameters;
import androidx.media3.common.Tracks;
import androidx.activity.OnBackPressedCallback;
import androidx.media3.common.C;
import androidx.media3.common.Format;
import androidx.media3.common.MediaItem;
import androidx.media3.common.PlaybackException;
import androidx.media3.common.Player;
import androidx.media3.common.audio.AudioProcessor;
import androidx.media3.common.audio.ChannelMixingAudioProcessor;
import androidx.media3.common.audio.ChannelMixingMatrix;
import androidx.media3.common.util.UnstableApi;
import androidx.media3.common.Effect;
import androidx.media3.common.VideoFrameProcessor;
import androidx.media3.datasource.okhttp.OkHttpDataSource;
import androidx.media3.exoplayer.offline.Download;
import androidx.media3.exoplayer.offline.DownloadManager;
import androidx.media3.exoplayer.offline.DownloadService;
import android.content.pm.PackageManager;
import android.net.ConnectivityManager;
import android.net.NetworkCapabilities;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.exoplayer.DefaultRenderersFactory;
import androidx.media3.exoplayer.DefaultLoadControl;
import androidx.media3.exoplayer.audio.AudioSink;
import androidx.media3.exoplayer.audio.DefaultAudioSink;
import androidx.media3.exoplayer.drm.DefaultDrmSessionManager;
import androidx.media3.exoplayer.drm.DefaultDrmSessionManagerProvider;
import androidx.media3.exoplayer.drm.DrmSessionManager;
import androidx.media3.exoplayer.drm.FrameworkMediaDrm;
import androidx.media3.exoplayer.drm.LocalMediaDrmCallback;
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory;
import androidx.media3.ui.AspectRatioFrameLayout;
import androidx.media3.ui.PlayerView;
import androidx.media3.ui.TrackSelectionDialogBuilder;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.util.concurrent.TimeUnit;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Collections;
import java.util.HashMap;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;

@UnstableApi
public class MainActivity extends ComponentActivity {

    // ==========================================
    // ANDROID TV DETECTION
    // ==========================================
    private Boolean cachedIsTelevision = null;

    /** True on Android TV / Google TV / TV boxes; Settings > UI Mode can force TV or Mobile. */
    public boolean isTelevision() {
        if (cachedIsTelevision == null) cachedIsTelevision = detectTelevision();
        return cachedIsTelevision;
    }

    private boolean detectTelevision() {
        // RasVibe TV edition: always the TV layout (the phone layout lives in the separate mobile app)
        if (true) return true;
        try {
            int modePref = getSharedPreferences("RasVibePrefs", MODE_PRIVATE).getInt("pref_setting_ui_mode", 0);
            if (modePref == 1) return true;
            if (modePref == 2) return false;
            UiModeManager ui = (UiModeManager) getSystemService(Context.UI_MODE_SERVICE);
            if (ui != null && ui.getCurrentModeType() == Configuration.UI_MODE_TYPE_TELEVISION) return true;
            PackageManager pm = getPackageManager();
            if (pm != null) {
                if (pm.hasSystemFeature(PackageManager.FEATURE_LEANBACK)
                        || pm.hasSystemFeature("android.hardware.type.television")) return true;
                // Many cheap TV boxes report as plain Android: no touchscreen and no phone radio
                if (!pm.hasSystemFeature(PackageManager.FEATURE_TOUCHSCREEN)
                        && !pm.hasSystemFeature(PackageManager.FEATURE_TELEPHONY)) return true;
            }
        } catch (Throwable ignored) {}
        return false;
    }

    private static final ExecutorService FAV_THUMB_EXECUTOR = Executors.newFixedThreadPool(4);

    private boolean isActivityAlive() {
        if (isFinishing()) return false;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.JELLY_BEAN_MR1 && isDestroyed()) return false;
        return true;
    }

    private void safeShowDialog(Dialog dialog) {
        if (dialog == null || !isActivityAlive()) return;
        try {
            dialog.show();
        } catch (Exception ignored) {}
    }

    // Settings persistence keys
    private static final String PREF_SETTING_SEEK_STEP = "setting_seek_step_ms";
    private static final String PREF_SETTING_AUTO_HIDE = "setting_auto_hide_delay_ms";
    private static final String PREF_SETTING_AUTO_PIP = "setting_auto_pip";
    private static final String PREF_SETTING_FLOATING_OVERLAY = "setting_floating_overlay";
    public static final String ACTION_OVERLAY_OPEN = "com.rasvibe.OVERLAY_OPEN";
    private static final String EXTRA_OVERLAY_FULLSCREEN = "overlay_fullscreen";
    private static final String PREF_SETTING_SPEED_BTN = "setting_speed_button";
    private static final String PREF_SETTING_RESIZE_MODE = "setting_resize_mode";
    private static final String PREF_SETTING_KEEP_SCREEN = "setting_keep_screen_on";
    private static final String PREF_SETTING_DEFAULT_SPEED = "setting_default_speed";
    private static final String PREF_SETTING_RESUME = "setting_resume_playback";
    private static final String PREF_SETTING_DOUBLE_TAP = "setting_double_tap_seek";
    private static final String PREF_SETTING_SWIPE_SEEK = "setting_swipe_seek";
    private static final String PREF_SETTING_SWIPE_BRIGHTNESS = "setting_swipe_brightness";
    private static final String PREF_SETTING_SWIPE_VOLUME = "setting_swipe_volume";
    private static final String PREF_SETTING_FS_ORIENTATION = "setting_fullscreen_orientation";
    private static final String PREF_SETTING_SUBTITLES_DEFAULT = "setting_subtitles_default";
    // Read by FloatingPlayerOverlay too (same "RasVibePrefs" file)
    static final String PREF_SETTING_FLOAT_SIZE = "setting_float_size";
    static final String PREF_SETTING_FLOAT_POSITION = "setting_float_position";
    static final String PREF_SETTING_FLOAT_REMEMBER = "setting_float_remember";
    // Phase 2 settings
    private static final String PREF_SETTING_SHOW_SEEK_BTNS = "setting_show_seek_buttons";
    private static final String PREF_SETTING_SWIPE_SEEK_RANGE = "setting_swipe_seek_range";
    private static final String PREF_SETTING_PINCH_ZOOM = "setting_pinch_zoom";
    private static final String PREF_SETTING_MAX_BOOST = "setting_max_audio_boost";
    private static final String PREF_SETTING_MULTILINK_AUTO = "setting_multilink_auto_switch";
    private static final String PREF_SETTING_USER_AGENT = "setting_user_agent";
    private static final String PREF_SETTING_CUSTOM_UA = "setting_custom_user_agent";
    private static final String PREF_SETTING_NET_TIMEOUT = "setting_network_timeout";
    private static final String PREF_SETTING_BUFFER = "setting_buffer_mode";
    private static final String PREF_SETTING_DECODER = "setting_decoder_mode";
    // Read by RasDownloads too (same "RasVibePrefs" file)
    static final String PREF_SETTING_DL_PARALLEL = "setting_download_parallel";
    static final String PREF_SETTING_DL_WIFI_ONLY = "setting_download_wifi_only";
    static final String PREF_SETTING_DL_NOTIFY = "setting_download_notify";

    // Video Player Screen Lock
    private boolean isScreenLocked = false;
    private FrameLayout lockButtonCard;
    private ImageView lockButtonIcon;

    // Video Player Download Button with circular progress and percentage
    private FrameLayout downloadControlWrapper;
    private CircularProgressView downloadProgressRing;
    private TextView downloadPercentText;

    // Home UI Loading Screen (for first open / script loading)
    private LinearLayout homeLoadingView;



    private ExoPlayer player;
    private PlayerView playerView;

    private LinearLayout rootLayout;
    private LinearLayout topBarLayout;
    private TextView titleBar;
    private EditText searchEditText;
    private FrameLayout searchToggleBtn;
    // Native Favorites UI
    private FrameLayout favoritePageOverlay;
    private LinearLayout favoriteListContainer;
    private TextView favoriteHeaderCount;
    private static final String PREFS_FAVORITES = "RasVibeFavorites";
    private static final String KEY_FAVORITES_DATA = "favorite_movies_json";

    // Native Watch History UI (সর্বোচ্চ ১০০ আইটেম)
    private FrameLayout watchHistoryOverlay;
    private LinearLayout watchHistoryListContainer;
    private TextView watchHistoryHeaderCount;
    private static final String PREFS_WATCH_HISTORY = "RasVibeWatchHistory";
    private static final String KEY_WATCH_HISTORY_ITEMS = "watch_history_items";
    private static final int MAX_WATCH_HISTORY_ITEMS = 100;

    private FrameLayout favoriteTopBtnView;
    private ImageView favoriteTopIcon;
    private boolean isFavoritesFilterActive = false;
    private ImageView lockButtonInBar;
    private ImageView searchToggleIcon;
    private TextView searchToggleClose;
    private FrameLayout sideMenuOverlay;
    private ScrollView sideMenuScroll;
    private LinearLayout sideMenuDrawer;
    private LinearLayout sideMenuPanel;
    private TextView menuDisplayValue, menuPipValue, menuSpeedValue;
    private TextView menuSeekValue, menuHideValue, menuKeepOnValue;
    private TextView menuDefaultSpeedValue, menuResumeValue, menuDoubleTapValue, menuSwipeSeekValue;
    private TextView menuSwipeBrightnessValue, menuSwipeVolumeValue, menuOrientationValue, menuSubtitlesValue;
    private TextView menuFloatSizeValue, menuFloatPositionValue, menuFloatRememberValue;
    private float defaultPlaybackSpeed = 1f;
    private boolean resumePlaybackEnabled = true;
    private boolean doubleTapSeekEnabled = true;
    private boolean swipeSeekEnabled = true;
    private boolean swipeBrightnessEnabled = true;
    private boolean swipeVolumeEnabled = true;
    private int fullscreenOrientationMode = 0;   // 0 auto landscape, 1 fixed landscape, 2 auto rotate
    private boolean subtitlesDefaultOn = false;
    private FrameLayout settingsPageOverlay;
    private LinearLayout menuRowTarget;          // where addSideMenuRow puts new rows (side menu or Settings page)
    private int seekStepMs = 10000;          // Rewind/Forward step (10s or 30s)
    private int autoHideDelayMs = 4000;      // Controls auto-hide delay
    private boolean keepScreenOn = false;
    private boolean downloadPageWasVisibleBeforePip = false;
    private static final long SEEK_SWIPE_FULL_WIDTH_MS = 120000L; // default: one full screen width = 2 minutes
    private boolean showSeekButtons = true;
    private int swipeSeekRangeIndex = 1;
    private boolean pinchZoomEnabled = true;
    private int maxBoostIndex = 2;
    private boolean multiLinkAutoSwitch = true;
    private int userAgentIndex = 0;
    private String customUserAgent = "";
    private int networkTimeoutIndex = 1;
    private int bufferModeIndex = 1;
    private int decoderModeIndex = 0;
    private TextView rewindButtonView, forwardButtonView;
    private TextView menuShowSeekBtnsValue, menuSwipeRangeValue, menuPinchValue, menuMaxBoostValue;
    private TextView menuMultiLinkValue, menuUserAgentValue, menuTimeoutValue, menuBufferValue, menuDecoderValue;
    private TextView menuDlParallelValue, menuDlWifiValue, menuDlNotifyValue;
    private boolean isSeekSwipe = false;
    private long seekSwipeStartMs = 0;
    private long seekSwipeTargetMs = 0;

    // ===== Downloads (movies & series only) =====
    private ImageView downloadControlButton;
    private LinearLayout downloadPageOverlay;
    // ===== Network Stream Player Page =====
    private LinearLayout networkStreamOverlay;
    private LinearLayout networkStreamHistoryOverlay;
    private LinearLayout networkStreamHistoryListContainer;
    private List<EpisodeItem> currentActiveEpisodes = null;
    private int currentActiveEpisodeIndex = -1;
    private EditText netStreamUrlInput;
    private EditText netCookieInput;
    private EditText netRefererInput;
    private EditText netOriginInput;
    private EditText netDrmLicenseInput;
    private Spinner netUserAgentSpinner;
    private Spinner netDrmSchemeSpinner;
    private LinearLayout downloadListContainer;
    private StreamConfig currentConfig;
    private boolean isOfflinePlayback = false;
    private boolean canDownloadNow = false;
    // Refreshes the Downloads page once a second while it is open, so progress keeps moving
    private final Handler downloadTicker = new Handler(Looper.getMainLooper());
    private final Runnable downloadTickRunnable = new Runnable() {
        @Override
        public void run() {
            if (downloadPageOverlay != null && downloadPageOverlay.getVisibility() == View.VISIBLE) {
                refreshDownloadPage();
                downloadTicker.postDelayed(this, 1000L);
            }
        }
    };
    private final DownloadManager.Listener downloadListener = new DownloadManager.Listener() {
        @Override
        public void onInitialized(DownloadManager downloadManager) {
            refreshDownloadPageLater();
        }

        @Override
        public void onDownloadChanged(DownloadManager downloadManager, Download download, @Nullable Exception finalException) {
            refreshDownloadPageLater();
            runOnUiThread(MainActivity.this::updateDownloadControlProgress);
        }

        @Override
        public void onDownloadRemoved(DownloadManager downloadManager, Download download) {
            refreshDownloadPageLater();
        }
    };
    private ImageView speedButton;
    private boolean speedButtonVisible = true;
    private boolean autoPipEnabled = true;
    // RasVibe's own floating window (instead of Android PiP when switched on)
    private boolean floatingOverlayEnabled = false;
    private FloatingPlayerOverlay floatingOverlay;
    private boolean floatingPermissionPending = false;
    private boolean pendingOverlayFullscreen = false;
    // Floating window shown INSTEAD of the in-app mini player (Overlay switched on)
    private boolean overlayFromInApp = false;
    // Playback reliability: a broken player is replaced by a fresh one instead of needing an app restart
    private boolean playerNeedsRebuild = false;
    private boolean firstFrameRendered = false;
    private int streamStartToken = 0;
    private boolean streamAutoRetried = false;
    private String lastStartedStreamUrl = "";
    private android.widget.RadioButton floatingOverlayRadio;
    private int settingsTab = 0;
    private boolean isSearchOpen = false;
    private LinearLayout inputScroll;
    private WebView eventWebView;
    /** Android TV Home: native views (no WebView). The old eventWebView stays hidden and empty. */
    private TvHomeView tvHomeView;
    private WebView playlistWebView;
    private FrameLayout webContentContainer;
    private volatile String cachedPlaylistTemplate = null;
    private volatile boolean isPlaylistViewActive = false;
    private Thread playlistLoadThread = null;
    private Thread htmlLoadThread;

    private static final String CACHED_EVENT_HTML_FILE = "cached_movie_ui.html";
    private static final String CACHED_PLAYLIST_HTML_FILE = "cached_playlist.html";
    private boolean isEventHtmlLoaded = false;

    private String currentMovieTitle = "";
    // Title shown at the top of the video (kept apart from currentMovieTitle so downloads are not affected)
    private String playerOverlayTitle = "";
    // Page title from the web (movie/live/channel). Stays put while multi-link buttons change the episode
    private String pageOverlayTitle = "";
    private TextView playerTitleView;
    private String currentMovieThumbnailUrl = "";
    // Video URL the web page sent together with title + thumbnail (the movie/series marker)
    private String metaVideoUrl = "";

    private FrameLayout playerContainer;
    private FrameLayout customControlsOverlay;
    private LinearLayout bottomPanel;
    private LinearLayout buttonsRow;
    private TextView btnPlayPause;
    private ImageView pipButtonView;
    private ImageView fullscreenButton;
    private SeekBar customSeekBar;
    private TextView timeCurrent;
    private TextView timeDuration;
    private ProgressBar bufferingProgress;
    // Hidden capture browser for links ending with <Capture> (no links / statuses shown)
    private HiddenCapture hiddenCapture;
    private FrameLayout captureHolder;
    private LinearLayout captureHud;
    private boolean deliveringCapture = false;
    private View reloadIconView;

    private FrameLayout reloadBtnView;

    // Double tap back to exit
    private long backPressedTime = 0;
    private Toast backToast;

    // Splash Screen & Deep Link
    // In-App Miniplayer (Floating PiP inside app)
    private FrameLayout mainAppContainer;
    private FrameLayout miniControlsOverlay;
    private LinearLayout miniTopBar;
    private TextView btnMiniExpand;
    private TextView btnMiniClose;
    private TextView btnMiniPlayPause;
    private Drawable miniVignetteDrawable;
    private boolean isMiniPlayerActive = false;
    private VideoFillHelper miniFill; // mini player: picture fills the whole card, burned-in bars cropped
    private boolean isMiniControlsVisible = true;
    private boolean wasMiniPlayerBeforePip = false;
    private boolean wasFullscreenBeforePip = false;
    private final Runnable miniAutoHideRunnable = this::hideMiniControls;

    private FrameLayout splashLayout;
    private boolean isSplashDismissed = false;
    private long splashStartTime = 0;
    private final Runnable splashDismissRunnable = this::dismissSplashScreen;

    // Deep link (rasvibe://open?id=<movie id>): the movie plays after the home screen finishes loading
    private static final String EXTRA_DEEPLINK_CONSUMED = "rv_deeplink_consumed";
    private static final long DEEPLINK_TIMEOUT_MS = 120000;
    private String pendingDeepLinkMovieId = null;
    private long pendingDeepLinkSince = 0;
    private int deepLinkMissingCount = 0;
    private boolean deepLinkReloadedFromCache = false;
    private final Runnable deepLinkDeliverRunnable = this::deliverPendingDeepLink;

    // Gesture detection & Center HUD
    private GestureDetector gestureDetector;
    private ScaleGestureDetector scaleGestureDetector;
    private float currentScaleX = 1.0f;
    private float currentScaleY = 1.0f;
    private int scaleDirection = 0; // 0 = none, 1 = horizontal, 2 = vertical
    private FrameLayout gestureHudCard;
    private TextView gestureHudIcon;
    private TextView gestureHudText;
    private ProgressBar gestureHudProgress;
    private final Handler gestureHudHandler = new Handler(Looper.getMainLooper());
    private final Runnable hideGestureHudRunnable = () -> {
        if (gestureHudCard != null) {
            gestureHudCard.animate()
                    .alpha(0f)
                    .setDuration(220)
                    .withEndAction(() -> {
                        gestureHudCard.setVisibility(View.GONE);
                        gestureHudCard.setAlpha(1f);
                    })
                    .start();
        }
    };

    // Tracking swipe for Volume & Brightness
    private boolean isSwipeGestureActive = false;
    private boolean isSwipeVolume = false;
    // Swipe zones across the player: 0 = left third (phone brightness),
    // 1 = middle third (video-only brightness), 2 = right third (volume)
    private int swipeZone = 0;
    private static final int ZONE_SCREEN_BRIGHTNESS = 0;
    private static final int ZONE_VIDEO_BRIGHTNESS = 1;
    private static final int ZONE_VOLUME = 2;
    private long swipeDownTime = 0L;
    // Two-finger zoom: once a second finger touches, volume/brightness stay locked until all fingers lift
    private boolean multiTouchInProgress = false;
    private boolean swipeChangedSomething = false;
    private int touchStartStreamVolume = -1;
    private int touchStartBoostPercent = 0;
    private float touchStartScreenBrightnessRaw = -1f;
    private float swipeStartY = 0f;
    private float swipeStartX = 0f;
    private int initialVolume = 0;
    private int initialVolumePercent = 0;
    private float initialBrightness = 0.5f;

    // Video-only brightness (the phone screen and the app UI are not changed).
    // 0 = the video's own brightness (middle of the bar), -1 darker .. +1 brighter.
    private final VideoBrightnessEffect videoBrightnessEffect = new VideoBrightnessEffect();
    private boolean videoBrightnessApplied = false;
    private boolean videoBrightnessUnsupported = false; // phone cannot run video effects
    private boolean videoEffectsOffForThisVideo = false; // e.g. DRM-protected video
    private boolean videoEffectsRetried = false;
    private float initialVideoBrightness = 0f;

    // Loudness Enhancer (Audio Boost up to 200%)
    private LoudnessEnhancer loudnessEnhancer;
    private int currentAudioSessionId = C.AUDIO_SESSION_ID_UNSET;
    private int currentBoostPercent = 0; // 0 to 100 (% above 100% normal volume)
    private static final int MAX_AUDIO_BOOST_MB = 2000; // +20dB boost in millibels

    private EditText urlInput;
    private TextView statusText;

    private HorizontalScrollView episodesScroll;
    private LinearLayout episodesContainer;
    private final List<TextView> episodeButtonViews = new ArrayList<>();

    private boolean fullscreen = false;
    private int navBottomInset = 0;
    private int resizeMode = 1; // default: FILL so video covers the whole player

    private boolean isControlsVisible = true;
    private boolean isUserSeeking = false;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private static final String PLAYBACK_PREFS = "ras_playback_positions";
    private static final String PLAYBACK_POSITION_PREFIX = "position_";
    private String activeResumePositionKey = null;
    private final Runnable savePlaybackPositionRunnable = new Runnable() {
        @Override
        public void run() {
            saveCurrentPlaybackPosition();
            if (activeResumePositionKey != null) {
                handler.postDelayed(this, 1500L);
            }
        }
    };

    private final Runnable autoHideRunnable = this::hideControls;

    private final Runnable updateProgressRunnable = new Runnable() {
        @Override
        public void run() {
            if (player != null && !isUserSeeking) {
                long pos = Math.max(0, player.getCurrentPosition());
                long dur = Math.max(0, player.getDuration());

                if (dur > 0) {
                    customSeekBar.setMax((int) dur);
                    customSeekBar.setProgress((int) pos);
                    long buffered = Math.max(0, Math.min(dur, player.getBufferedPosition()));
                    customSeekBar.setSecondaryProgress((int) buffered);
                    timeCurrent.setText(formatTime(pos));
                    timeDuration.setText(formatTime(dur));
                } else {
                    timeCurrent.setText(formatTime(pos));
                    timeDuration.setText("LIVE");
                }

                if (btnPlayPause != null) {
                    btnPlayPause.setText(player.isPlaying() ? "❚❚" : "▶");
                }
                updateDownloadControlProgress();
                if (btnMiniPlayPause != null) {
                    btnMiniPlayPause.setText(player.isPlaying() ? "❚❚" : "▶");
                }
            }
            handler.postDelayed(this, 800);
        }
    };

    private static final int BG_COLOR = Color.rgb(18, 24, 38);
    private static final int PRIMARY_COLOR = Color.rgb(41, 128, 255);
    private static final int SEEK_GOLD_COLOR = Color.rgb(255, 193, 7);
    private static final int BUTTON_COLOR = Color.rgb(33, 44, 61);

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    // ==========================================
    // LIFECYCLE
    // ==========================================

    // Lock font scale so text keeps the same size whatever the phone's font setting is
    @Override
    protected void attachBaseContext(Context newBase) {
        Configuration config = new Configuration(newBase.getResources().getConfiguration());
        config.fontScale = 1.0f;
        // Same dp scale on every phone: the short side is always 360dp wide
        DisplayMetrics dm = newBase.getResources().getDisplayMetrics();
        int shortSidePx = Math.min(dm.widthPixels, dm.heightPixels);
        if (shortSidePx > 0) {
            config.densityDpi = Math.max(120, Math.round(shortSidePx * 160f / 360f));
        }
        super.attachBaseContext(newBase.createConfigurationContext(config));
    }

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        // Light / Dark theme chosen from the side menu (must be applied before the UI is built)
        RasTheme.load(this);
        if (RasTheme.isLight()) {
            setTheme(R.style.AppTheme_Light);
        }
        super.onCreate(savedInstanceState);
        if (!AppSecurityGuard.checkIntegrity(this)) {
            return;
        }
        loadSavedVideoSettings();

        // Edge-to-edge: bars are transparent and the app draws behind them
        androidx.core.view.WindowCompat.setDecorFitsSystemWindows(getWindow(), false);
        getWindow().setStatusBarColor(Color.TRANSPARENT);
        getWindow().setNavigationBarColor(Color.TRANSPARENT);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            getWindow().setNavigationBarContrastEnforced(false);
            getWindow().setStatusBarContrastEnforced(false);
        }
        getWindow().setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(RasTheme.c(BG_COLOR)));
        WindowInsetsControllerCompat barIcons =
                new WindowInsetsControllerCompat(getWindow(), getWindow().getDecorView());
        barIcons.setAppearanceLightStatusBars(RasTheme.isLight());
        barIcons.setAppearanceLightNavigationBars(RasTheme.isLight());
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            WindowManager.LayoutParams cutoutAttrs = getWindow().getAttributes();
            cutoutAttrs.layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
            getWindow().setAttributes(cutoutAttrs);
        }

        int initialFlags = View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION;
        getWindow().getDecorView().setSystemUiVisibility(initialFlags);

        getWindow().setStatusBarColor(Color.TRANSPARENT);
        getWindow().setNavigationBarColor(Color.TRANSPARENT);

        getWindow().addFlags(
                WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
        );

        getWindow().setSoftInputMode(
                WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
        );

        initGestureDetectors();
        buildScreen();
        initializePlayer();

        // Any page, menu or player mode change re-checks where the multi-link buttons may show
        try {
            getWindow().getDecorView().getViewTreeObserver().addOnGlobalLayoutListener(() -> {
                try { applyEpisodesRowVisibility(); } catch (Throwable ignored) {}
            });
        } catch (Throwable ignored) {}

        handler.post(updateProgressRunnable);

        // Downloads: start the shared download store and resume unfinished ones
        RasDownloads.init(this);
        RasDownloads.getManager().addListener(downloadListener);
        // Ask for notification permission on every launch until it is granted.
        // Overlay permission is never asked here; only from the side-menu toggle.
        requestNotificationPermissionIfNeeded();
        setupAnnouncements();
        if (RasDownloads.hasUnfinished(this)) {
            DownloadService.sendResumeDownloads(this, RasDownloadService.class, false);
        }

        handleIncomingIntent(getIntent());

        // Opened without internet: show a card with a Downloads button
        if (!isNetworkAvailable()) {
            showOfflineChoice();
        }

        getOnBackPressedDispatcher().addCallback(
                this,
                new OnBackPressedCallback(true) {
                    @Override
                    public void handleOnBackPressed() {
                        if (AppUpdateManager.isUpdateBlocking()) {
                            finishAffinity();
                            return;
                        }
                        // Android TV: Back while searching empties the search box and ends the search
                        if (isTvSearchBarShowing() && !fullscreen && tvTopNativePage() == null
                                && (sideMenuOverlay == null || sideMenuOverlay.getVisibility() != View.VISIBLE)) {
                            closeTvSearchBar(true);
                            return;
                        }
                        if (sideMenuOverlay != null && sideMenuOverlay.getVisibility() == View.VISIBLE) {
                            closeSideMenu();
                        } else if (isSettingsPageShowing()) {
                            hideSettingsPage();
                        } else if (watchHistoryOverlay != null && watchHistoryOverlay.getVisibility() == View.VISIBLE) {
                            hideWatchHistoryPage();
                        } else if (networkStreamHistoryOverlay != null && networkStreamHistoryOverlay.getVisibility() == View.VISIBLE) {
                            hideNetworkStreamHistory();
                        } else if (networkStreamOverlay != null && networkStreamOverlay.getVisibility() == View.VISIBLE) {
                            hideNetworkStreamPage();
                        } else if (isOfflineChoiceShowing()) {
                            hideOfflineChoice();
                        } else if (isScreenLocked) {
                            showLockButtonBriefly();
                        } else if (downloadPageOverlay != null && downloadPageOverlay.getVisibility() == View.VISIBLE) {
                            hideDownloadPage();
                        } else if (splashLayout != null && splashLayout.getVisibility() == View.VISIBLE && !isSplashDismissed) {
                            dismissSplashScreen();
                        } else if (isSearchOpen) {
                            closeSearch();
                        } else if (isFavoritePageVisible() || isFavoritesFilterActive) {
                            hideFavoritePage();
                        } else if (fullscreen && isTelevision() && bottomPanel != null
                                && bottomPanel.getVisibility() == View.VISIBLE && !isScreenLocked
                                && playerContainer != null && playerContainer.getVisibility() == View.VISIBLE) {
                            hideControls();
                        } else if (fullscreen && isTelevision()) {
                            // Android TV: Back leaves the video and returns to the TV page (no mini player on TV)
                            if (player != null) player.stop();
                            toggleFullscreen();
                            hideEpisodeButtons();
                            if (playerContainer != null) playerContainer.setVisibility(View.GONE);
                            tvReturnToPageWithoutKeyboard();
                        } else if (fullscreen) {
                            toggleFullscreen();
                        } else if (!isMiniPlayerActive && player != null && playerContainer != null
                                && playerContainer.getVisibility() == View.VISIBLE
                                && (player.isPlaying() || player.getPlayWhenReady())) {
                            // YouTube-style In-App Miniplayer: Back shrinks video to floating miniplayer without minimizing the app!
                            enterInAppMiniPlayer();
                        } else if (isPlaylistViewActive) {
                            // Close playlist tab and return to Home (mini player stays playing if active!)
                            closePlaylistTab();
                        } else if (isMiniPlayerActive) {
                            // Back while in miniplayer on Home -> close the miniplayer
                            closeMiniPlayer();
                        } else if (playerContainer != null && playerContainer.getVisibility() == View.VISIBLE) {
                            if (player != null) {
                                player.stop();
                            }
                            playerContainer.setVisibility(View.GONE);
                            updatePipParams();
                            hideEpisodeButtons();
                        } else if (tvHomeView != null && isHomeShowing()) {
                            // TV Home: Back first closes its page (playlist, movies...) / goes up; exit only from Home
                            if (!tvHomeView.handleBack()) handleRootBackExit();
                        } else {
                            handleRootBackExit();
                        }
                    }
                }
        );
    }


    // Root / Home UI screen: Double tap back to exit instead of reloading WebView
    private void handleRootBackExit() {
        if (backPressedTime + 2000 > System.currentTimeMillis()) {
            if (backToast != null) {
                backToast.cancel();
            }
            finish();
        } else {
            backToast = Toast.makeText(MainActivity.this, "Press back again to exit", Toast.LENGTH_SHORT);
            backToast.show();
            backPressedTime = System.currentTimeMillis();
        }
    }

    @Override
    public boolean dispatchKeyEvent(KeyEvent event) {
        // TV Home (native): if nothing has the remote's focus, give it to the Home page
        if (tvHomeView != null && isHomeShowing() && event.getAction() == KeyEvent.ACTION_DOWN
                && tvTopNativePage() == null
                && (sideMenuOverlay == null || sideMenuOverlay.getVisibility() != View.VISIBLE)
                && !(playerContainer != null && playerContainer.getVisibility() == View.VISIBLE && fullscreen)) {
            int hk = event.getKeyCode();
            if (hk == KeyEvent.KEYCODE_DPAD_UP || hk == KeyEvent.KEYCODE_DPAD_DOWN || hk == KeyEvent.KEYCODE_DPAD_LEFT
                    || hk == KeyEvent.KEYCODE_DPAD_RIGHT || hk == KeyEvent.KEYCODE_DPAD_CENTER || hk == KeyEvent.KEYCODE_ENTER) {
                View hf = getCurrentFocus();
                if (hf == null || !hf.isShown()) {
                    tvHomeView.focusHome();
                    return true;
                }
            }
        }
        // Android TV side menu: the remote must move between the menu buttons, never stay on the page behind it
        if (isTelevision() && sideMenuOverlay != null && sideMenuDrawer != null
                && sideMenuOverlay.getVisibility() == View.VISIBLE) {
            int k = event.getKeyCode();
            boolean dpadKey = k == KeyEvent.KEYCODE_DPAD_UP || k == KeyEvent.KEYCODE_DPAD_DOWN
                    || k == KeyEvent.KEYCODE_DPAD_LEFT || k == KeyEvent.KEYCODE_DPAD_RIGHT
                    || k == KeyEvent.KEYCODE_DPAD_CENTER || k == KeyEvent.KEYCODE_ENTER
                    || k == KeyEvent.KEYCODE_NUMPAD_ENTER;
            if (dpadKey) {
                View f = getCurrentFocus();
                if (f == null || f == sideMenuDrawer || !isInside(f, sideMenuDrawer)) {
                    if (event.getAction() == KeyEvent.ACTION_DOWN) {
                        applyRemoteFocusRing(sideMenuDrawer);
                        focusFirstIn(sideMenuDrawer);
                    }
                    return true;
                }
                if (tvHandleArrow(sideMenuDrawer, f, event)) return true;
            }
        }
        // Android TV native pages: the remote always works inside the page that is on top
        if (isTelevision() && (sideMenuOverlay == null || sideMenuOverlay.getVisibility() != View.VISIBLE)) {
            View page = tvTopNativePage();
            boolean playerOnTop = fullscreen && playerContainer != null && playerContainer.getVisibility() == View.VISIBLE;
            if (page != null && (!playerOnTop || page == settingsPageOverlay)) {
                int k = event.getKeyCode();
                boolean dpadKey = k == KeyEvent.KEYCODE_DPAD_UP || k == KeyEvent.KEYCODE_DPAD_DOWN
                        || k == KeyEvent.KEYCODE_DPAD_LEFT || k == KeyEvent.KEYCODE_DPAD_RIGHT
                        || k == KeyEvent.KEYCODE_DPAD_CENTER || k == KeyEvent.KEYCODE_ENTER
                        || k == KeyEvent.KEYCODE_NUMPAD_ENTER;
                if (dpadKey) {
                    View f = getCurrentFocus();
                    if (event.getAction() == KeyEvent.ACTION_DOWN) applyRemoteFocusRing(page);
                    if (f == null || f == page || !isInside(f, page) || !f.isShown()) {
                        if (event.getAction() == KeyEvent.ACTION_DOWN) focusFirstNow(page);
                        return true;
                    }
                    if (tvHandleArrow(page, f, event)) return true;
                }
            }
        }
        // Android TV remote while the video is on screen (fullscreen):
        //  - controls hidden: OK = play/pause + show controls, Left/Right = seek, Up/Down = show controls
        //  - controls showing: the remote moves between the player buttons (focus ring shows the selected one)
        if (isTelevision() && fullscreen && player != null
                && playerContainer != null && playerContainer.getVisibility() == View.VISIBLE
                && !isSettingsPageShowing()
                && (sideMenuOverlay == null || sideMenuOverlay.getVisibility() != View.VISIBLE)) {
            int keyCode = event.getKeyCode();
            boolean down = event.getAction() == KeyEvent.ACTION_DOWN;
            boolean controlsShowing = bottomPanel != null && bottomPanel.getVisibility() == View.VISIBLE;
            if (keyCode == KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE || keyCode == KeyEvent.KEYCODE_MEDIA_PLAY
                    || keyCode == KeyEvent.KEYCODE_MEDIA_PAUSE) {
                if (down) togglePlayPause();
                return true;
            }
            if (keyCode == KeyEvent.KEYCODE_MEDIA_REWIND || keyCode == KeyEvent.KEYCODE_MEDIA_FAST_FORWARD) {
                if (down) tvSeek(keyCode == KeyEvent.KEYCODE_MEDIA_FAST_FORWARD);
                return true;
            }
            boolean dpad = keyCode == KeyEvent.KEYCODE_DPAD_CENTER || keyCode == KeyEvent.KEYCODE_ENTER
                    || keyCode == KeyEvent.KEYCODE_NUMPAD_ENTER || keyCode == KeyEvent.KEYCODE_DPAD_LEFT
                    || keyCode == KeyEvent.KEYCODE_DPAD_RIGHT || keyCode == KeyEvent.KEYCODE_DPAD_UP
                    || keyCode == KeyEvent.KEYCODE_DPAD_DOWN;
            if (dpad) {
                if (isScreenLocked) {
                    // There is no lock on TV; if one is somehow active, release it
                    if (down) unlockScreen();
                    return true;
                }
                if (!controlsShowing) {
                    if (down) {
                        switch (keyCode) {
                            case KeyEvent.KEYCODE_DPAD_LEFT:
                                tvSeek(false);
                                break;
                            case KeyEvent.KEYCODE_DPAD_RIGHT:
                                tvSeek(true);
                                break;
                            case KeyEvent.KEYCODE_DPAD_CENTER:
                            case KeyEvent.KEYCODE_ENTER:
                            case KeyEvent.KEYCODE_NUMPAD_ENTER:
                                togglePlayPause();
                                showTvPlayerControls();
                                break;
                            default:
                                showTvPlayerControls();
                                break;
                        }
                    }
                    return true; // also swallow the matching key-up
                }
                // Controls showing: keep them up while the user moves around
                if (down) {
                    resetAutoHide();
                    View f = getCurrentFocus();
                    if (f == null || !isInside(f, playerContainer)) {
                        focusTvPlayerDefault();
                        return true;
                    }
                }
            }
        }
        return super.dispatchKeyEvent(event);
    }

    private void tvSeek(boolean forward) {
        if (player == null) return;
        if (!player.isCurrentMediaItemSeekable() || player.isCurrentMediaItemLive() && player.getDuration() <= 0) {
            showGestureHud("🔴", "Live", -1);
            return;
        }
        if (forward) forward10s(); else rewind10s();
        long pos = player.getCurrentPosition();
        long dur = player.getDuration();
        String where = formatTime(pos) + (dur > 0 ? " / " + formatTime(dur) : "");
        showGestureHud(forward ? "⏩" : "⏪", (forward ? "+" : "-") + (seekStepMs / 1000) + "s   " + where, -1);
    }

    private static void detachFromParent(View v) {
        if (v == null) return;
        v.setVisibility(View.GONE);
        if (v.getParent() instanceof ViewGroup) ((ViewGroup) v.getParent()).removeView(v);
    }

    private static boolean isInside(View v, View parent) {
        if (v == null || parent == null) return false;
        android.view.ViewParent p = v.getParent();
        if (v == parent) return true;
        while (p instanceof View) {
            if (p == parent) return true;
            p = p.getParent();
        }
        return false;
    }

    /** TV: show the player buttons with remote focus rings and put focus on Play/Pause. */
    private void showTvPlayerControls() {
        showControls();
        prepareTvPlayerControls();
        focusTvPlayerDefault();
    }

    private void focusTvPlayerDefault() {
        if (btnPlayPause != null && btnPlayPause.isShown()) {
            btnPlayPause.requestFocus();
        } else if (bottomPanel != null) {
            focusFirstIn(bottomPanel);
        }
    }

    /** TV: hide buttons that make no sense with a remote and give every other player button a focus ring. */
    private void prepareTvPlayerControls() {
        if (!isTelevision()) return;
        if (pipButtonView != null) pipButtonView.setVisibility(View.GONE);
        if (fullscreenButton != null) fullscreenButton.setVisibility(View.GONE);
        if (lockButtonInBar != null) lockButtonInBar.setVisibility(View.GONE);
        if (lockButtonCard != null) lockButtonCard.setVisibility(View.GONE);
        if (customSeekBar != null) prepareTvSeekBar();
        applyRemoteFocusRing(playerContainer);
    }

    private boolean tvSeekBarReady = false;

    /** TV: the time bar can be selected; Left/Right on it moves the video back/forward. */
    private void prepareTvSeekBar() {
        customSeekBar.setFocusable(true);
        if (tvSeekBarReady) return;
        tvSeekBarReady = true;
        GradientDrawable ring = new GradientDrawable();
        ring.setColor(Color.argb(40, 255, 255, 255));
        ring.setCornerRadius(dp(10));
        ring.setStroke(dp(2), Color.WHITE);
        android.graphics.drawable.StateListDrawable states = new android.graphics.drawable.StateListDrawable();
        states.addState(new int[]{android.R.attr.state_focused}, ring);
        states.addState(new int[]{}, new ColorDrawable(Color.TRANSPARENT));
        customSeekBar.setBackground(states);
        customSeekBar.setOnKeyListener((v, keyCode, event) -> {
            if (keyCode != KeyEvent.KEYCODE_DPAD_LEFT && keyCode != KeyEvent.KEYCODE_DPAD_RIGHT) return false;
            if (event.getAction() == KeyEvent.ACTION_DOWN) {
                tvSeek(keyCode == KeyEvent.KEYCODE_DPAD_RIGHT);
                if (player != null) {
                    long pos = player.getCurrentPosition();
                    if (pos >= 0 && pos <= Integer.MAX_VALUE) customSeekBar.setProgress((int) pos);
                }
                resetAutoHide();
            }
            return true;
        });
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        // Opened from the floating window or its notification: just come back to the video
        if (intent != null && ACTION_OVERLAY_OPEN.equals(intent.getAction())) {
            // Fullscreen icon on the floating window: go back to the app's player exactly as it was
            // (no forced landscape fullscreen)
            pendingOverlayFullscreen = false;
            if (overlayFromInApp) restoreFromInAppFloating();
            return;
        }
        setIntent(intent);
        handleIncomingIntent(intent);
    }

    // ==========================================
    // BUILD USER INTERFACE
    // ==========================================

    private void buildScreen() {

        rootLayout = new LinearLayout(this);
        rootLayout.setOrientation(LinearLayout.VERTICAL);
        rootLayout.setBackgroundColor(RasTheme.c(BG_COLOR));
        rootLayout.setFitsSystemWindows(false);

        // Top Bar (Horizontal: App Title / Search Input + Reload + Search/Close Toggle Button)
        topBarLayout = new LinearLayout(this);
        topBarLayout.setOrientation(LinearLayout.HORIZONTAL);
        topBarLayout.setGravity(Gravity.CENTER_VERTICAL);
        topBarLayout.setPadding(dp(12), dp(2), dp(12), dp(2));

        // 0. Side menu button (menu.png) at the far left of the header
        ImageView menuBtn = new ImageView(this);
        menuBtn.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        menuBtn.setColorFilter(RasTheme.textOn(RasTheme.c(Color.argb(160, 35, 48, 67))));
        menuBtn.setPadding(dp(7), dp(7), dp(7), dp(7));
        int menuResId = getResources().getIdentifier("menu", "drawable", getPackageName());
        if (menuResId != 0) {
            menuBtn.setImageResource(menuResId);
        }
        menuBtn.setContentDescription("Menu");
        menuBtn.setFocusable(true);
        menuBtn.setClickable(true);
        GradientDrawable menuBg = new GradientDrawable();
        menuBg.setColor(RasTheme.c(Color.argb(160, 35, 48, 67)));
        menuBg.setCornerRadius(dp(8));
        menuBtn.setBackground(menuBg);
        LinearLayout.LayoutParams menuParams = new LinearLayout.LayoutParams(dp(34), dp(34));
        menuParams.rightMargin = dp(8);
        topBarLayout.addView(menuBtn, menuParams);
        menuBtn.setOnClickListener(v -> openSideMenu());

        // 1. App Title (RasVibe)
        titleBar = new TextView(this);
        titleBar.setText("RasVibe");
        titleBar.setTextColor(RasTheme.c(Color.WHITE));
        titleBar.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 16);
        titleBar.setGravity(Gravity.CENTER_VERTICAL);
        titleBar.setTypeface(null, android.graphics.Typeface.BOLD);
        LinearLayout.LayoutParams titleParams = new LinearLayout.LayoutParams(0, -2, 1f);
        topBarLayout.addView(titleBar, titleParams);

        // 2. Search EditText (Hidden by default, shown when search toggle is clicked)
        searchEditText = new EditText(this);
        searchEditText.setHint("Search movies, matches...");
        searchEditText.setHintTextColor(RasTheme.c(Color.argb(130, 255, 255, 255)));
        searchEditText.setTextColor(RasTheme.textOn(RasTheme.c(Color.argb(160, 30, 42, 58))));
        searchEditText.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 14);
        searchEditText.setSingleLine(true);
        searchEditText.setVisibility(View.GONE);

        GradientDrawable searchBg = new GradientDrawable();
        searchBg.setColor(RasTheme.c(Color.argb(160, 30, 42, 58)));
        searchBg.setCornerRadius(dp(8));
        searchBg.setStroke(dp(1), RasTheme.c(Color.argb(50, 255, 255, 255)));
        searchEditText.setBackground(searchBg);
        searchEditText.setPadding(dp(12), 0, dp(12), 0);

        LinearLayout.LayoutParams searchParams = new LinearLayout.LayoutParams(0, dp(34), 1f);
        searchParams.rightMargin = dp(8);
        topBarLayout.addView(searchEditText, searchParams);

        // Realtime Web Search as user types
        searchEditText.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                filterWebView(s != null ? s.toString() : "");
            }

            @Override
            public void afterTextChanged(Editable s) {}
        });

        // 2.5 Reload Button (immediately to the left of the search button)
        FrameLayout reloadBtn = new FrameLayout(this);
        reloadBtn.setFocusable(true);
        reloadBtn.setClickable(true);
        GradientDrawable reloadBg = new GradientDrawable();
        reloadBg.setColor(RasTheme.c(Color.argb(160, 35, 48, 67)));
        reloadBg.setCornerRadius(dp(8));
        reloadBtn.setBackground(reloadBg);

        int reloadResId = getResources().getIdentifier("ic_refresh", "drawable", getPackageName());
        if (reloadResId != 0) {
            ImageView reloadIcon = new ImageView(this);
            reloadIcon.setScaleType(ImageView.ScaleType.FIT_CENTER);
            reloadIcon.setColorFilter(RasTheme.c(Color.WHITE));
            reloadIcon.setPadding(dp(8), dp(8), dp(8), dp(8));
            reloadIcon.setImageResource(reloadResId);
            reloadBtn.addView(reloadIcon, new FrameLayout.LayoutParams(-1, -1));
            reloadIconView = reloadIcon;
        } else {
            TextView reloadFallback = new TextView(this);
            reloadFallback.setText("\u21BB");
            reloadFallback.setTextColor(RasTheme.c(Color.WHITE));
            reloadFallback.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 16);
            reloadFallback.setGravity(Gravity.CENTER);
            reloadBtn.addView(reloadFallback, new FrameLayout.LayoutParams(-1, -1));
            reloadIconView = reloadFallback;
        }
        reloadBtn.setContentDescription("Reload Web Content");
        LinearLayout.LayoutParams reloadParams = new LinearLayout.LayoutParams(dp(34), dp(34));
        reloadParams.rightMargin = dp(8);
        topBarLayout.addView(reloadBtn, reloadParams);
        reloadBtn.setOnClickListener(v -> reloadWebView());
        reloadBtnView = reloadBtn;

        // 2.7 Favorites Star Button (immediately to the left of the search button)
        FrameLayout favoriteBtn = new FrameLayout(this);
        favoriteBtn.setFocusable(true);
        favoriteBtn.setClickable(true);
        GradientDrawable favBg = new GradientDrawable();
        favBg.setColor(RasTheme.c(Color.argb(160, 35, 48, 67)));
        favBg.setCornerRadius(dp(8));
        favoriteBtn.setBackground(favBg);

        favoriteTopIcon = new ImageView(this);
        favoriteTopIcon.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        favoriteTopIcon.setColorFilter(RasTheme.c(Color.WHITE));
        favoriteTopIcon.setPadding(dp(7), dp(7), dp(7), dp(7));
        int starResId = getResources().getIdentifier("ic_star", "drawable", getPackageName());
        if (starResId != 0) {
            favoriteTopIcon.setImageResource(starResId);
        } else {
            favoriteTopIcon.setImageResource(android.R.drawable.btn_star_big_on);
        }
        favoriteBtn.addView(favoriteTopIcon, new FrameLayout.LayoutParams(-1, -1));
        favoriteBtn.setContentDescription("Favorites Filter");
        LinearLayout.LayoutParams favParams = new LinearLayout.LayoutParams(dp(34), dp(34));
        favParams.rightMargin = dp(8);
        topBarLayout.addView(favoriteBtn, favParams);
        favoriteBtn.setOnClickListener(v -> toggleFavoritesFilter());
        favoriteTopBtnView = favoriteBtn;

        // 3. Search / Close Toggle Button on the far right
        searchToggleBtn = new FrameLayout(this);
        searchToggleBtn.setFocusable(true);
        searchToggleBtn.setClickable(true);

        GradientDrawable toggleBg = new GradientDrawable();
        toggleBg.setColor(RasTheme.c(Color.argb(160, 35, 48, 67)));
        toggleBg.setCornerRadius(dp(8));
        searchToggleBtn.setBackground(toggleBg);

        searchToggleIcon = new ImageView(this);
        searchToggleIcon.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        searchToggleIcon.setColorFilter(RasTheme.c(Color.WHITE));
        searchToggleIcon.setPadding(dp(7), dp(7), dp(7), dp(7));
        int searchResId = getResources().getIdentifier("search", "drawable", getPackageName());
        if (searchResId != 0) {
            searchToggleIcon.setImageResource(searchResId);
        }
        searchToggleBtn.addView(searchToggleIcon, new FrameLayout.LayoutParams(-1, -1));

        searchToggleClose = new TextView(this);
        searchToggleClose.setText("\u2715");
        searchToggleClose.setTextColor(RasTheme.c(Color.WHITE));
        searchToggleClose.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 14);
        searchToggleClose.setGravity(Gravity.CENTER);
        searchToggleClose.setVisibility(View.GONE);
        searchToggleBtn.addView(searchToggleClose, new FrameLayout.LayoutParams(-1, -1));

        LinearLayout.LayoutParams toggleParams = new LinearLayout.LayoutParams(dp(34), dp(34));
        topBarLayout.addView(searchToggleBtn, toggleParams);

        searchToggleBtn.setOnClickListener(v -> toggleSearch());

        rootLayout.addView(topBarLayout, new LinearLayout.LayoutParams(-1, dp(42)));

        // Player Container (Initially hidden until a video link is selected)
        playerContainer = new FrameLayout(this);
        playerContainer.setBackgroundColor(Color.BLACK);
        playerContainer.setClickable(true);
        playerContainer.setOnClickListener(v -> toggleControls());
        playerContainer.setVisibility(View.GONE);
        // Top bar hides while the big (non-mini) player is on screen, shows again otherwise
        rootLayout.getViewTreeObserver().addOnGlobalLayoutListener(this::syncTopBarVisibility);
        updatePipParams();

        playerView = new PlayerView(this);
        // Disable ExoPlayer default built-in controls completely
        playerView.setUseController(false);
        playerView.setResizeMode(AspectRatioFrameLayout.RESIZE_MODE_FILL);
        applyKeepScreenOn();
        playerView.setBackgroundColor(Color.BLACK);
        playerView.setClickable(true);
        playerView.setOnClickListener(v -> toggleControls());
        playerContainer.addView(playerView, new FrameLayout.LayoutParams(-1, -1));
        // Hidden capture page sits behind the video, never visible
        captureHolder = new FrameLayout(this);
        playerContainer.addView(captureHolder, 0, new FrameLayout.LayoutParams(-1, -1));
        applyResizeMode();

        // Buffering Indicator in center
        bufferingProgress = new ProgressBar(this);
        bufferingProgress.setIndeterminate(true);
        bufferingProgress.setVisibility(View.GONE);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            bufferingProgress.setIndeterminateTintList(
                    ColorStateList.valueOf(RasTheme.c(Color.rgb(85, 194, 255)))
            );
        }
        FrameLayout.LayoutParams bufferParams = new FrameLayout.LayoutParams(
                dp(48), dp(48), Gravity.CENTER
        );
        playerContainer.addView(bufferingProgress, bufferParams);

        // Custom Controller Overlay
        buildCustomControls();
        playerContainer.addView(customControlsOverlay, new FrameLayout.LayoutParams(-1, -1));

        // In-App Miniplayer Controls Overlay
        buildMiniControls();

        // Center Gesture Notification HUD
        buildGestureHud();
        playerContainer.addView(gestureHudCard, new FrameLayout.LayoutParams(-2, -2, Gravity.CENTER));

        buildPlayerTitle();
        playerContainer.addView(playerTitleView, new FrameLayout.LayoutParams(-1, -2, Gravity.TOP));

        rootLayout.addView(playerContainer, new LinearLayout.LayoutParams(-1, 0, 0.25f));

        // Bottom Section: URL input + Play button + Web content
        inputScroll = new LinearLayout(this);
        inputScroll.setOrientation(LinearLayout.VERTICAL);
        inputScroll.setBackgroundColor(RasTheme.c(BG_COLOR));

        // Dynamic Episode / Multi-Link Buttons Horizontal Row
        episodesScroll = new HorizontalScrollView(this);
        episodesScroll.setHorizontalScrollBarEnabled(false);
        episodesScroll.setPadding(dp(14), dp(8), dp(14), dp(4));
        episodesScroll.setVisibility(View.GONE);

        episodesContainer = new LinearLayout(this);
        episodesContainer.setOrientation(LinearLayout.HORIZONTAL);
        episodesScroll.addView(episodesContainer, new FrameLayout.LayoutParams(-2, -2));

        inputScroll.addView(episodesScroll, new LinearLayout.LayoutParams(-1, -2));
        episodesScroll.addOnLayoutChangeListener((lv, ll, lt, lr, lb, lo, lp, lq, lx) -> syncPlayerTitleLayout());

        // Header container for Input & Status (Permanently hidden per user requirement)
        LinearLayout inputHeader = new LinearLayout(this);
        inputHeader.setOrientation(LinearLayout.VERTICAL);
        inputHeader.setPadding(dp(14), dp(8), dp(14), dp(6));
        inputHeader.setVisibility(View.GONE);

        inputHeader.addView(sectionTitle("STREAM / DRM / REQUEST SETTINGS"),
                new LinearLayout.LayoutParams(-1, -2));

        LinearLayout inputRow = new LinearLayout(this);
        inputRow.setOrientation(LinearLayout.HORIZONTAL);
        inputRow.setGravity(Gravity.CENTER_VERTICAL);

        urlInput = new EditText(this);
        urlInput.setSingleLine(false);
        urlInput.setMinLines(2);
        urlInput.setMaxLines(3);
        urlInput.setHint("Video URL | Referer=...&Cookie=...");
        urlInput.setTextColor(RasTheme.c(Color.WHITE));
        urlInput.setHintTextColor(Color.GRAY);
        urlInput.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 13);
        urlInput.setPadding(dp(12), dp(8), dp(10), dp(8));
        urlInput.setBackgroundTintList(android.content.res.ColorStateList.valueOf(RasTheme.c(Color.rgb(75, 95, 120))));
        LinearLayout.LayoutParams urlParams = new LinearLayout.LayoutParams(0, dp(72), 1f);
        urlParams.rightMargin = dp(8);
        inputRow.addView(urlInput, urlParams);

        TextView playButton = makeActionButton("▶ PLAY", true);
        playButton.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 13);
        playButton.setOnClickListener(v -> playStream());
        inputRow.addView(playButton, new LinearLayout.LayoutParams(dp(92), dp(52)));
        inputHeader.addView(inputRow, new LinearLayout.LayoutParams(-1, -2));

        statusText = new TextView(this);
        statusText.setText("Ready - Enter a stream URL or choose an item below");
        statusText.setTextColor(Color.LTGRAY);
        statusText.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 11);
        statusText.setPadding(dp(3), dp(4), dp(3), dp(4));
        inputHeader.addView(statusText, new LinearLayout.LayoutParams(-1, -2));

        inputScroll.addView(inputHeader, new LinearLayout.LayoutParams(-1, -2));

        // Separate in-memory WebViews act as Home and Playlist tabs.
        webContentContainer = new FrameLayout(this);
        LinearLayout.LayoutParams webContainerParams = new LinearLayout.LayoutParams(-1, 0, 1f);
        webContainerParams.setMargins(0, 0, 0, 0);
        HtmlItemBridge bridge = new HtmlItemBridge();

        eventWebView = new WebView(this);
        configureWebViewSettings(eventWebView);
        eventWebView.addJavascriptInterface(bridge, "CustomWebView");
        eventWebView.addJavascriptInterface(bridge, "AppInventor");
        eventWebView.addJavascriptInterface(new RasVibeAppBridge(), "RasVibeApp");
        webContentContainer.addView(eventWebView, new FrameLayout.LayoutParams(-1, -1));

        playlistWebView = new WebView(this);
        configureWebViewSettings(playlistWebView);
        playlistWebView.setVisibility(View.GONE);
        playlistWebView.addJavascriptInterface(bridge, "CustomWebView");
        playlistWebView.addJavascriptInterface(bridge, "AppInventor");
        webContentContainer.addView(playlistWebView, new FrameLayout.LayoutParams(-1, -1));

        // Native TV Home (replaces the HTML page). Every start reads Firebase and all its links again.
        eventWebView.setVisibility(View.GONE);
        tvHomeView = new TvHomeView(this, new TvHomeHost());
        webContentContainer.addView(tvHomeView, new FrameLayout.LayoutParams(-1, -1));

        buildDownloadPage(webContentContainer);
        buildFavoritePage(webContentContainer);
        buildWatchHistoryPage(webContentContainer);
        buildNetworkStreamPage(webContentContainer);
        buildNetworkStreamHistoryPage(webContentContainer);
        buildHomeLoadingView(webContentContainer);
        buildSettingsPage(webContentContainer);

        inputScroll.addView(webContentContainer, webContainerParams);

        // No saved copy of the Home is used any more: old saved pages are removed, data is always fresh.
        try {
            new File(getFilesDir(), CACHED_EVENT_HTML_FILE).delete();
            new File(getFilesDir(), CACHED_PLAYLIST_HTML_FILE).delete();
        } catch (Exception ignored) {}
        if (homeLoadingView != null) homeLoadingView.setVisibility(View.GONE);

        // Fetch and update templates in background during splash screen
        preloadHtmlTemplates();

        rootLayout.addView(inputScroll, new LinearLayout.LayoutParams(-1, 0, 0.75f));

        mainAppContainer = new FrameLayout(this);
        mainAppContainer.setFitsSystemWindows(false);
        mainAppContainer.setLayoutParams(new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
        ));
        mainAppContainer.addView(rootLayout, new FrameLayout.LayoutParams(-1, -1));

        buildSideMenu(mainAppContainer);
        buildOfflineChoice(mainAppContainer);
        buildSplashScreen(mainAppContainer);
        AppUpdateManager.attachToContainer(this, mainAppContainer);

        setContentView(mainAppContainer);

        // Pad the content away from system bars and cutouts in normal mode;
        // in fullscreen the player gets the whole screen, edge to edge.
        ViewCompat.setOnApplyWindowInsetsListener(mainAppContainer, (v, insets) -> {
            androidx.core.graphics.Insets bars = insets.getInsets(
                    WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.displayCutout());
            int imeBottom = insets.getInsets(WindowInsetsCompat.Type.ime()).bottom;
            if (fullscreen) {
                navBottomInset = 0;
                rootLayout.setPadding(0, 0, 0, 0);
                inputScroll.setPadding(0, 0, 0, 0);
            } else {
                navBottomInset = bars.bottom;
                // Top, left, right: keep clear of status bar and cutouts
                rootLayout.setPadding(bars.left, bars.top, bars.right, 0);
                // Bottom: no nav bar padding here so the web page runs down behind the transparent nav bar;
                // only the keyboard pushes the bottom area up.
                inputScroll.setPadding(0, 0, 0, imeBottom);
            }
            return insets;
        });
        scheduleSplashDismiss();
    }

    // ==========================================
    // CUSTOM CONTROLLER & TIMELINE OVERLAY
    // ==========================================

    
    // ----------------------------------------------------
    // Custom Circular Progress Ring for Download Icon
    // ----------------------------------------------------
    private static class CircularProgressView extends View {
        private final Paint bgPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint fgPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF oval = new RectF();
        private float progress = 0f;

        public CircularProgressView(Context context) {
            super(context);
            float density = context.getResources().getDisplayMetrics().density;
            float strokeW = 2.5f * density;

            bgPaint.setColor(RasTheme.c(Color.argb(80, 255, 255, 255)));
            bgPaint.setStyle(Paint.Style.STROKE);
            bgPaint.setStrokeWidth(strokeW);

            fgPaint.setColor(RasTheme.c(Color.rgb(56, 189, 248))); // #38BDF8 Sky Blue
            fgPaint.setStyle(Paint.Style.STROKE);
            fgPaint.setStrokeCap(Paint.Cap.ROUND);
            fgPaint.setStrokeWidth(strokeW);
        }

        public void setProgress(float p) {
            this.progress = Math.max(0f, Math.min(100f, p));
            invalidate();
        }

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            float pad = fgPaint.getStrokeWidth();
            oval.set(pad, pad, getWidth() - pad, getHeight() - pad);
            canvas.drawOval(oval, bgPaint);
            float sweep = (progress / 100f) * 360f;
            canvas.drawArc(oval, -90f, sweep, false, fgPaint);
        }
    }


    // ----------------------------------------------------
    // Video Settings Persistence
    // ----------------------------------------------------
    private void loadSavedVideoSettings() {
        SharedPreferences prefs = getSharedPreferences("RasVibePrefs", MODE_PRIVATE);
        seekStepMs = prefs.getInt(PREF_SETTING_SEEK_STEP, 10000);
        autoHideDelayMs = prefs.getInt(PREF_SETTING_AUTO_HIDE, 4000);
        autoPipEnabled = prefs.getBoolean(PREF_SETTING_AUTO_PIP, true);
        floatingOverlayEnabled = prefs.getBoolean(PREF_SETTING_FLOATING_OVERLAY, false);
        speedButtonVisible = prefs.getBoolean(PREF_SETTING_SPEED_BTN, true);
        resizeMode = clampIndex(prefs.getInt(PREF_SETTING_RESIZE_MODE, 1), RESIZE_LABELS.length, 1);
        applyResizeMode();
        keepScreenOn = prefs.getBoolean(PREF_SETTING_KEEP_SCREEN, false);
        defaultPlaybackSpeed = prefs.getFloat(PREF_SETTING_DEFAULT_SPEED, 1f);
        resumePlaybackEnabled = prefs.getBoolean(PREF_SETTING_RESUME, true);
        doubleTapSeekEnabled = prefs.getBoolean(PREF_SETTING_DOUBLE_TAP, true);
        swipeSeekEnabled = prefs.getBoolean(PREF_SETTING_SWIPE_SEEK, true);
        swipeBrightnessEnabled = prefs.getBoolean(PREF_SETTING_SWIPE_BRIGHTNESS, true);
        swipeVolumeEnabled = prefs.getBoolean(PREF_SETTING_SWIPE_VOLUME, true);
        fullscreenOrientationMode = prefs.getInt(PREF_SETTING_FS_ORIENTATION, 0);
        subtitlesDefaultOn = prefs.getBoolean(PREF_SETTING_SUBTITLES_DEFAULT, false);
        showSeekButtons = prefs.getBoolean(PREF_SETTING_SHOW_SEEK_BTNS, true);
        swipeSeekRangeIndex = clampIndex(prefs.getInt(PREF_SETTING_SWIPE_SEEK_RANGE, 1), SWIPE_RANGE_MS.length, 1);
        pinchZoomEnabled = prefs.getBoolean(PREF_SETTING_PINCH_ZOOM, true);
        if (isTelevision()) {
            // TV edition: phone touch gestures are always off
            doubleTapSeekEnabled = false; swipeSeekEnabled = false; swipeBrightnessEnabled = false;
            swipeVolumeEnabled = false; pinchZoomEnabled = false;
        }
        maxBoostIndex = clampIndex(prefs.getInt(PREF_SETTING_MAX_BOOST, 2), MAX_BOOST_VALUES.length, 2);
        multiLinkAutoSwitch = prefs.getBoolean(PREF_SETTING_MULTILINK_AUTO, true);
        userAgentIndex = clampIndex(prefs.getInt(PREF_SETTING_USER_AGENT, 0), USER_AGENT_LABELS.length, 0);
        customUserAgent = prefs.getString(PREF_SETTING_CUSTOM_UA, "");
        if (customUserAgent == null) customUserAgent = "";
        networkTimeoutIndex = clampIndex(prefs.getInt(PREF_SETTING_NET_TIMEOUT, 1), TIMEOUT_SECONDS.length, 1);
        bufferModeIndex = clampIndex(prefs.getInt(PREF_SETTING_BUFFER, 1), BUFFER_LABELS.length, 1);
        decoderModeIndex = clampIndex(prefs.getInt(PREF_SETTING_DECODER, 0), DECODER_LABELS.length, 0);
    }

    // ----------------------------------------------------
    // Home Loading View (Loading animation instead of black screen)
    // ----------------------------------------------------
    private void buildHomeLoadingView(FrameLayout parent) {
        homeLoadingView = new LinearLayout(this);
        homeLoadingView.setOrientation(LinearLayout.VERTICAL);
        homeLoadingView.setGravity(Gravity.CENTER);
        homeLoadingView.setBackgroundColor(RasTheme.c(BG_COLOR));

        ProgressBar spinner = new ProgressBar(this);
        spinner.setIndeterminate(true);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            spinner.setIndeterminateTintList(
                    ColorStateList.valueOf(RasTheme.c(Color.rgb(56, 189, 248)))
            );
        }
        LinearLayout.LayoutParams spParams = new LinearLayout.LayoutParams(dp(44), dp(44));
        spParams.bottomMargin = dp(14);
        homeLoadingView.addView(spinner, spParams);

        TextView label = new TextView(this);
        label.setText("Loading home page...");
        label.setTextColor(RasTheme.c(Color.WHITE));
        label.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 14);
        label.setTypeface(null, Typeface.BOLD);
        homeLoadingView.addView(label, new LinearLayout.LayoutParams(-2, -2));

        parent.addView(homeLoadingView, new FrameLayout.LayoutParams(-1, -1));
        homeLoadingView.setVisibility(View.GONE);
    }

    private void hideHomeLoadingView() {
        if (homeLoadingView != null && homeLoadingView.getVisibility() == View.VISIBLE) {
            homeLoadingView.animate().alpha(0f).setDuration(250).withEndAction(() -> {
                if (homeLoadingView != null) {
                    homeLoadingView.setVisibility(View.GONE);
                    homeLoadingView.setAlpha(1f);
                }
            }).start();
        }
    }

    // ----------------------------------------------------
    // Video Player Download Button with Circular Progress & Percentage
    // ----------------------------------------------------
    private void buildDownloadControlButton(LinearLayout parent) {
        downloadControlWrapper = new FrameLayout(this);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(dp(42), dp(40));
        params.leftMargin = dp(4);
        params.rightMargin = dp(4);
        downloadControlWrapper.setLayoutParams(params);

        GradientDrawable bg = new GradientDrawable();
        bg.setColor(RasTheme.v(Color.argb(180, 35, 48, 67)));
        bg.setCornerRadius(dp(12));
        downloadControlWrapper.setBackground(bg);
        downloadControlWrapper.setFocusable(true);
        downloadControlWrapper.setClickable(true);
        downloadControlWrapper.setContentDescription("Download");
        downloadControlWrapper.setOnClickListener(v -> handleDownloadControlClick());

        // 1. Download icon (same size & padding)
        downloadControlButton = new ImageView(this);
        int resId = getResources().getIdentifier("ic_download", "drawable", getPackageName());
        if (resId != 0) {
            downloadControlButton.setImageResource(resId);
        }
        downloadControlButton.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        downloadControlButton.setColorFilter(RasTheme.v(Color.WHITE));
        downloadControlButton.setPadding(dp(8), dp(8), dp(8), dp(8));
        downloadControlWrapper.addView(downloadControlButton, new FrameLayout.LayoutParams(-1, -1, Gravity.CENTER));

        // 2. Circular progress ring
        downloadProgressRing = new CircularProgressView(this);
        FrameLayout.LayoutParams ringParams = new FrameLayout.LayoutParams(dp(34), dp(34), Gravity.CENTER);
        downloadProgressRing.setVisibility(View.GONE);
        downloadControlWrapper.addView(downloadProgressRing, ringParams);

        // 3. Percentage text badge/overlay
        downloadPercentText = new TextView(this);
        downloadPercentText.setTextColor(RasTheme.v(Color.WHITE));
        downloadPercentText.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 9);
        downloadPercentText.setTypeface(null, Typeface.BOLD);
        downloadPercentText.setGravity(Gravity.CENTER);
        downloadPercentText.setShadowLayer(dp(2), 0, 0, Color.BLACK);
        downloadPercentText.setVisibility(View.GONE);
        downloadControlWrapper.addView(downloadPercentText, new FrameLayout.LayoutParams(-2, -2, Gravity.CENTER));

        downloadControlWrapper.setVisibility(View.GONE);
        parent.addView(downloadControlWrapper, 0);
    }

    private void handleDownloadControlClick() {
        if (!canDownloadNow || currentConfig == null) {
            toast("This link cannot be downloaded");
            return;
        }
        Download d = RasDownloads.getDownload(this, currentConfig.url);
        if (d != null) {
            if (d.state == Download.STATE_DOWNLOADING || d.state == Download.STATE_RESTARTING || d.state == Download.STATE_QUEUED) {
                int percent = RasDownloads.percentOf(d);
                toast("Downloading: " + (percent >= 0 ? percent + "%" : "Waiting"));
                return;
            } else if (d.state == Download.STATE_COMPLETED) {
                toast("This video has already been downloaded");
                return;
            }
        }
        startDownloadForCurrentStream();
    }

    private void updateDownloadControlProgress() {
        if (downloadControlWrapper == null || currentConfig == null) return;
        Download d = RasDownloads.getDownload(this, currentConfig.url);
        if (d != null && (d.state == Download.STATE_DOWNLOADING || d.state == Download.STATE_RESTARTING || d.state == Download.STATE_QUEUED)) {
            int percent = RasDownloads.percentOf(d);
            if (downloadProgressRing != null) {
                downloadProgressRing.setVisibility(View.VISIBLE);
                downloadProgressRing.setProgress(percent >= 0 ? percent : 0);
            }
            if (downloadPercentText != null) {
                downloadPercentText.setVisibility(View.VISIBLE);
                downloadPercentText.setText(percent >= 0 ? (percent + "%") : "...");
            }
            if (downloadControlButton != null) {
                downloadControlButton.setColorFilter(RasTheme.v(Color.rgb(56, 189, 248)));
                downloadControlButton.setAlpha(0.35f);
            }
        } else if (d != null && d.state == Download.STATE_COMPLETED) {
            if (downloadProgressRing != null) downloadProgressRing.setVisibility(View.GONE);
            if (downloadPercentText != null) downloadPercentText.setVisibility(View.GONE);
            if (downloadControlButton != null) {
                downloadControlButton.setColorFilter(RasTheme.v(Color.rgb(74, 222, 128)));
                downloadControlButton.setAlpha(1.0f);
            }
        } else {
            if (downloadProgressRing != null) downloadProgressRing.setVisibility(View.GONE);
            if (downloadPercentText != null) downloadPercentText.setVisibility(View.GONE);
            if (downloadControlButton != null) {
                downloadControlButton.setColorFilter(RasTheme.v(Color.WHITE));
                downloadControlButton.setAlpha(1.0f);
            }
        }
    }

    // ----------------------------------------------------
    // Video Player Screen Lock Controller
    // ----------------------------------------------------
    private final Runnable hideLockButtonRunnable = () -> {
        if (isScreenLocked && lockButtonCard != null) {
            lockButtonCard.animate().alpha(0f).setDuration(250).withEndAction(() -> {
                if (lockButtonCard != null && isScreenLocked) {
                    lockButtonCard.setVisibility(View.GONE);
                }
            }).start();
        }
    };

    private void buildLockButton() {
        lockButtonCard = new FrameLayout(this);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(RasTheme.v(Color.argb(190, 20, 28, 42)));
        bg.setCornerRadius(dp(21));
        bg.setStroke(dp(1), RasTheme.v(Color.argb(120, 255, 255, 255)));
        lockButtonCard.setBackground(bg);
        lockButtonCard.setFocusable(true);
        lockButtonCard.setClickable(true);
        lockButtonCard.setOnClickListener(v -> toggleScreenLock());

        lockButtonIcon = new ImageView(this);
        int resId = getResources().getIdentifier("ic_lock_open", "drawable", getPackageName());
        if (resId != 0) {
            lockButtonIcon.setImageResource(resId);
        }
        lockButtonIcon.setColorFilter(RasTheme.v(Color.WHITE));
        lockButtonIcon.setPadding(dp(9), dp(9), dp(9), dp(9));
        lockButtonIcon.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        lockButtonCard.addView(lockButtonIcon, new FrameLayout.LayoutParams(-1, -1));

        FrameLayout.LayoutParams params = new FrameLayout.LayoutParams(
                dp(44), dp(44), Gravity.START | Gravity.BOTTOM
        );
        params.leftMargin = dp(20);
        params.bottomMargin = dp(20);
        customControlsOverlay.addView(lockButtonCard, params);
        lockButtonCard.setVisibility(View.GONE);
    }

    private void showLockButtonBriefly() {
        if (lockButtonCard == null || !isScreenLocked) return;
        handler.removeCallbacks(hideLockButtonRunnable);
        lockButtonCard.animate().cancel();
        lockButtonCard.setAlpha(1f);
        lockButtonCard.setVisibility(View.VISIBLE);
        handler.postDelayed(hideLockButtonRunnable, 3000);
    }

    private void toggleScreenLock() {
        if (isScreenLocked) {
            unlockScreen();
        } else {
            lockScreen();
        }
    }

    private void lockScreen() {
        isScreenLocked = true;
        isControlsVisible = false;
        if (bottomPanel != null) bottomPanel.setVisibility(View.GONE);
        syncEpisodesRowVisibility();
        if (playerTitleView != null) playerTitleView.setVisibility(View.GONE);
        applyDownloadButtonVisibility();
        updateLockIcon();
        showLockButtonBriefly();
    }

    private void unlockScreen() {
        isScreenLocked = false;
        if (lockButtonCard != null) {
            handler.removeCallbacks(hideLockButtonRunnable);
            lockButtonCard.setVisibility(View.GONE);
        }
        updateLockIcon();
        showControls();
    }

    private void updateLockIcon() {
        if (lockButtonIcon == null) return;
        int resId = getResources().getIdentifier(
                isScreenLocked ? "ic_lock" : "ic_lock_open",
                "drawable",
                getPackageName()
        );
        if (resId != 0) {
            lockButtonIcon.setImageResource(resId);
        }
        if (isScreenLocked) {
            lockButtonIcon.setColorFilter(RasTheme.v(Color.rgb(250, 204, 21))); // Gold when locked
        } else {
            lockButtonIcon.setColorFilter(RasTheme.v(Color.WHITE));
        }
    }

private void buildCustomControls() {
        customControlsOverlay = new FrameLayout(this);
        customControlsOverlay.setLayoutParams(new FrameLayout.LayoutParams(-1, -1));
        customControlsOverlay.setClickable(true);
        customControlsOverlay.setFocusable(true);

        // Setup gestures (Single-tap, Double-tap seek, Swipe Volume/Brightness, Two-finger Zoom)
        setupOverlayGestures();

        bottomPanel = new LinearLayout(this);
        bottomPanel.setOrientation(LinearLayout.VERTICAL);

        GradientDrawable shadowGradient = new GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{Color.TRANSPARENT, RasTheme.v(Color.argb(140, 0, 0, 0)), RasTheme.v(Color.argb(220, 0, 0, 0))}
        );
        bottomPanel.setBackground(shadowGradient);
        bottomPanel.setPadding(dp(12), dp(10), dp(12), dp(8));
        bottomPanel.setClickable(true);
        bottomPanel.setOnClickListener(v -> resetAutoHide());

        FrameLayout.LayoutParams bottomParams = new FrameLayout.LayoutParams(
                -1, -2, Gravity.BOTTOM
        );
        customControlsOverlay.addView(bottomPanel, bottomParams);


        // ------------------------------------------
        // ROW 1: BUTTONS ROW (ALL HORIZONTAL)
        // ------------------------------------------
        buttonsRow = new LinearLayout(this);
        buttonsRow.setOrientation(LinearLayout.HORIZONTAL);
        buttonsRow.setGravity(Gravity.CENTER);
        buttonsRow.setLayoutParams(new LinearLayout.LayoutParams(-1, -2));

        // 1. Picture in Picture (PiP) Mode Icon (using picture_in_picture.png)
        pipButtonView = addControllerIconButton(buttonsRow, "picture_in_picture", "▣", "Picture in Picture", this::onPipButtonPressed);

        // 1b. Playback speed (using speed.png), placed between PiP and Rewind
        speedButton = addControllerIconButton(buttonsRow, "speed", "⏱", "Playback speed", this::showSpeedDialog);
        speedButton.setVisibility(speedButtonVisible ? View.VISIBLE : View.GONE);

        // 2. Rewind 10s
        rewindButtonView = addControllerButton(buttonsRow, "◀◀", "Rewind", this::rewind10s);

        // 3. Play / Pause Button (highlighted)
        btnPlayPause = addControllerButton(buttonsRow, "▶", "Play/Pause", this::togglePlayPause);
        btnPlayPause.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 21);

        // 4. Forward 10s
        forwardButtonView = addControllerButton(buttonsRow, "▶▶", "Forward", this::forward10s);
        applySeekButtonsVisibility();

        // 5. Settings (Gear) icon (using video_settings.png)
        addControllerIconButton(buttonsRow, "video_settings", "⚙", "Settings", this::showPlayerSettings);

        // 5.1 Resize (Fit / Fill / Zoom / Smart Fill / ...)
        addControllerIconButton(buttonsRow, "ic_resize", "⛶", "Resize", this::showResizeDialog);

        // 5.5 Player Lock Controller (immediately to the left of Fullscreen button, only visible in fullscreen)
        lockButtonInBar = addControllerIconButton(buttonsRow, "ic_lock", "🔒", "Lock controls", this::lockScreen);
        if (lockButtonInBar != null) {
            android.graphics.drawable.Drawable lockD = androidx.core.content.ContextCompat.getDrawable(this, R.drawable.ic_lock);
            if (lockD != null) {
                lockButtonInBar.setImageDrawable(lockD);
            }
            lockButtonInBar.setColorFilter(RasTheme.v(Color.WHITE));
            lockButtonInBar.setVisibility(fullscreen ? View.VISIBLE : View.GONE);
        }

        // 6. Fullscreen Toggle (using fullscreen_enter.png / fullscreen_exit.png)
        fullscreenButton = addControllerIconButton(buttonsRow, "fullscreen_enter", "⤢", "Enter fullscreen", this::toggleFullscreen);

        // 7. Download (movies & series only) - with circular progress and percentage
        buildDownloadControlButton(buttonsRow);

        // 8. Screen Lock Controller (floating on left edge of the player)
        buildLockButton();

        // Android TV: no Picture-in-Picture, fullscreen toggle or lock; take them out of the layout entirely
        if (isTelevision()) {
            detachFromParent(pipButtonView);
            detachFromParent(fullscreenButton);
            detachFromParent(lockButtonInBar);
            detachFromParent(lockButtonCard);
        }

        bottomPanel.addView(buttonsRow);

        // ------------------------------------------
        // ROW 2: TIMELINE / PROGRESS BAR ROW (HORIZONTAL)
        // ------------------------------------------
        LinearLayout timelineRow = new LinearLayout(this);
        timelineRow.setOrientation(LinearLayout.HORIZONTAL);
        timelineRow.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams timelineParams = new LinearLayout.LayoutParams(-1, -2);
        timelineParams.topMargin = dp(4);
        timelineRow.setLayoutParams(timelineParams);

        timeCurrent = new TextView(this);
        timeCurrent.setText("00:00");
        timeCurrent.setTextColor(RasTheme.onVideo(Color.WHITE));
        timeCurrent.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 12);
        timeCurrent.setTypeface(null, android.graphics.Typeface.BOLD);
        timelineRow.addView(timeCurrent, new LinearLayout.LayoutParams(-2, -2));

        customSeekBar = new SeekBar(this);
        customSeekBar.setMax(100);
        customSeekBar.setProgress(0);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            customSeekBar.setProgressTintList(ColorStateList.valueOf(RasTheme.onVideo(SEEK_GOLD_COLOR)));
            customSeekBar.setThumbTintList(ColorStateList.valueOf(RasTheme.onVideo(Color.WHITE)));
            customSeekBar.setSecondaryProgressTintList(ColorStateList.valueOf(RasTheme.onVideo(Color.argb(120, 255, 255, 255))));
            customSeekBar.setProgressBackgroundTintList(ColorStateList.valueOf(RasTheme.onVideo(Color.argb(60, 255, 255, 255))));
        }
        LinearLayout.LayoutParams seekParams = new LinearLayout.LayoutParams(0, -2, 1f);
        seekParams.leftMargin = dp(8);
        seekParams.rightMargin = dp(8);
        timelineRow.addView(customSeekBar, seekParams);

        timeDuration = new TextView(this);
        timeDuration.setText("00:00");
        timeDuration.setTextColor(RasTheme.onVideo(Color.WHITE));
        timeDuration.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 12);
        timeDuration.setTypeface(null, android.graphics.Typeface.BOLD);
        timelineRow.addView(timeDuration, new LinearLayout.LayoutParams(-2, -2));

        customSeekBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                if (fromUser && player != null) {
                    timeCurrent.setText(formatTime(progress));
                }
            }

            @Override
            public void onStartTrackingTouch(SeekBar seekBar) {
                isUserSeeking = true;
                handler.removeCallbacks(autoHideRunnable);
            }

            @Override
            public void onStopTrackingTouch(SeekBar seekBar) {
                if (player != null) {
                    player.seekTo(seekBar.getProgress());
                }
                isUserSeeking = false;
                resetAutoHide();
            }
        });

        bottomPanel.addView(timelineRow);
        updateControllerLayoutSizes(fullscreen);
    }

    private TextView addControllerButton(
            LinearLayout parent,
            String symbol,
            String description,
            Runnable action
    ) {
        TextView button = new TextView(this);
        button.setText(symbol);
        button.setTextColor(RasTheme.textOn(RasTheme.v(Color.argb(180, 35, 48, 67))));
        button.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 18);
        button.setGravity(Gravity.CENTER);
        button.setContentDescription(description);
        button.setFocusable(true);
        button.setClickable(true);

        GradientDrawable bg = new GradientDrawable();
        bg.setColor(RasTheme.v(Color.argb(180, 35, 48, 67)));
        bg.setCornerRadius(dp(12));
        button.setBackground(bg);

        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(dp(42), dp(40));
        params.leftMargin = dp(2);
        params.rightMargin = dp(2);
        parent.addView(button, params);

        button.setOnClickListener(v -> {
            action.run();
            resetAutoHide();
        });
        return button;
    }

    private ImageView addControllerIconButton(
            LinearLayout parent,
            String drawableName,
            String fallbackSymbol,
            String description,
            Runnable action
    ) {
        ImageView button = new ImageView(this);
        int resId = getResources().getIdentifier(drawableName, "drawable", getPackageName());
        if (resId != 0) {
            android.graphics.drawable.Drawable d = androidx.core.content.ContextCompat.getDrawable(this, resId);
            if (d != null) {
                button.setImageDrawable(d);
            } else {
                button.setImageResource(resId);
            }
        }
        button.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        button.setColorFilter(RasTheme.textOn(RasTheme.v(Color.argb(180, 35, 48, 67))));
        button.setPadding(dp(8), dp(8), dp(8), dp(8));
        button.setContentDescription(description);
        button.setFocusable(true);
        button.setClickable(true);

        GradientDrawable bg = new GradientDrawable();
        bg.setColor(RasTheme.v(Color.argb(180, 35, 48, 67)));
        bg.setCornerRadius(dp(12));
        button.setBackground(bg);

        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(dp(42), dp(40));
        params.leftMargin = dp(2);
        params.rightMargin = dp(2);
        parent.addView(button, params);

        button.setOnClickListener(v -> {
            action.run();
            resetAutoHide();
        });
        return button;
    }

    // ==========================================
    // GESTURE & HUD NOTIFICATION SYSTEM
    // ==========================================

    private void buildGestureHud() {
        gestureHudCard = new FrameLayout(this);
        gestureHudCard.setVisibility(View.GONE);

        GradientDrawable cardBg = new GradientDrawable();
        cardBg.setShape(GradientDrawable.RECTANGLE);
        cardBg.setColor(RasTheme.v(Color.argb(220, 18, 22, 28)));
        cardBg.setCornerRadius(dp(16));
        cardBg.setStroke(dp(1), RasTheme.v(Color.argb(60, 255, 255, 255)));
        gestureHudCard.setBackground(cardBg);
        gestureHudCard.setPadding(dp(20), dp(14), dp(20), dp(14));

        LinearLayout contentLayout = new LinearLayout(this);
        contentLayout.setOrientation(LinearLayout.VERTICAL);
        contentLayout.setGravity(Gravity.CENTER);

        gestureHudIcon = new TextView(this);
        gestureHudIcon.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 28);
        gestureHudIcon.setTextColor(RasTheme.v(Color.WHITE));
        gestureHudIcon.setGravity(Gravity.CENTER);
        contentLayout.addView(gestureHudIcon, new LinearLayout.LayoutParams(-2, -2));

        gestureHudText = new TextView(this);
        gestureHudText.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 14);
        gestureHudText.setTextColor(RasTheme.v(Color.WHITE));
        gestureHudText.setTypeface(null, android.graphics.Typeface.BOLD);
        gestureHudText.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams textParams = new LinearLayout.LayoutParams(-2, -2);
        textParams.topMargin = dp(4);
        contentLayout.addView(gestureHudText, textParams);

        gestureHudProgress = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        gestureHudProgress.setMax(100);
        LinearLayout.LayoutParams progressParams = new LinearLayout.LayoutParams(dp(110), dp(6));
        progressParams.topMargin = dp(8);
        gestureHudProgress.setLayoutParams(progressParams);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            gestureHudProgress.setProgressTintList(ColorStateList.valueOf(RasTheme.v(Color.rgb(85, 194, 255))));
            gestureHudProgress.setProgressBackgroundTintList(ColorStateList.valueOf(RasTheme.v(Color.argb(80, 255, 255, 255))));
        }
        contentLayout.addView(gestureHudProgress);

        gestureHudCard.setClickable(true);
        gestureHudCard.setOnClickListener(v -> hideErrorHud());
        gestureHudCard.addView(contentLayout, new FrameLayout.LayoutParams(-2, -2, Gravity.CENTER));
    }

        // ==========================================
    // AUDIO BOOST (LOUDNESS ENHANCER)
    // ==========================================

    private void initOrUpdateLoudnessEnhancer(int sessionId) {
        if (sessionId <= 0 || sessionId == C.AUDIO_SESSION_ID_UNSET) {
            return;
        }
        if (loudnessEnhancer != null && currentAudioSessionId == sessionId) {
            return;
        }
        try {
            releaseLoudnessEnhancer();
            loudnessEnhancer = new LoudnessEnhancer(sessionId);
            currentAudioSessionId = sessionId;
            applyCurrentBoost();
        } catch (Exception ignored) {
            loudnessEnhancer = null;
            currentAudioSessionId = C.AUDIO_SESSION_ID_UNSET;
        }
    }

    private void setAudioBoostPercent(int boostPercent) {
        currentBoostPercent = Math.max(0, Math.min(100, boostPercent));
        applyCurrentBoost();
    }

    private void applyCurrentBoost() {
        if (loudnessEnhancer == null && player != null) {
            try {
                int sid = player.getAudioSessionId();
                if (sid > 0 && sid != C.AUDIO_SESSION_ID_UNSET) {
                    initOrUpdateLoudnessEnhancer(sid);
                }
            } catch (Exception ignored) {}
        }
        if (loudnessEnhancer == null) return;
        try {
            if (currentBoostPercent > 0) {
                int targetGainmB = Math.round((currentBoostPercent / 100f) * MAX_AUDIO_BOOST_MB);
                loudnessEnhancer.setTargetGain(targetGainmB);
                if (!loudnessEnhancer.getEnabled()) {
                    loudnessEnhancer.setEnabled(true);
                }
            } else {
                loudnessEnhancer.setTargetGain(0);
                loudnessEnhancer.setEnabled(false);
            }
        } catch (Exception ignored) {}
    }

    private void releaseLoudnessEnhancer() {
        if (loudnessEnhancer != null) {
            try {
                loudnessEnhancer.setEnabled(false);
                loudnessEnhancer.release();
            } catch (Exception ignored) {}
            loudnessEnhancer = null;
        }
        currentAudioSessionId = C.AUDIO_SESSION_ID_UNSET;
    }

    // Video effects must be set up BEFORE player.prepare(), otherwise Media3 never builds
    // the effect pipeline and the brightness change does nothing. Call this right before every prepare().
    private void prepareVideoEffectsForNextVideo(boolean drmProtected) {
        if (player == null) return;
        videoEffectsRetried = false;
        videoEffectsOffForThisVideo = drmProtected || videoBrightnessUnsupported;
        try {
            if (videoEffectsOffForThisVideo) {
                player.setVideoEffects(new ArrayList<>());
                videoBrightnessApplied = false;
            } else {
                List<Effect> effects = new ArrayList<>();
                effects.add(videoBrightnessEffect);
                player.setVideoEffects(effects);
                videoBrightnessApplied = true;
            }
        } catch (Throwable t) {
            videoBrightnessUnsupported = true;
            videoEffectsOffForThisVideo = true;
            videoBrightnessApplied = false;
        }
    }

    private boolean isVideoBrightnessAvailable() {
        return videoBrightnessApplied && !videoEffectsOffForThisVideo && !videoBrightnessUnsupported;
    }

    private void setVideoBrightness(float level) {
        videoBrightnessEffect.setLevel(level);
        redrawPausedVideoFrame();
    }

    // When the video is paused no new frame is drawn, so ask the pipeline to redraw the current one
    private void redrawPausedVideoFrame() {
        try {
            if (player != null && isVideoBrightnessAvailable() && !player.isPlaying()
                    && player.getPlaybackState() == Player.STATE_READY) {
                player.setVideoEffects(VideoFrameProcessor.REDRAW);
            }
        } catch (Throwable ignored) {}
    }

    // If the video cannot play with the effect (phone GPU problem or DRM video),
    // play it again without the effect so the video never breaks.
    private boolean handleVideoEffectError(PlaybackException error) {
        if (error == null || player == null || !videoBrightnessApplied || videoEffectsRetried) return false;
        int code = error.errorCode;
        boolean effectError = code == PlaybackException.ERROR_CODE_VIDEO_FRAME_PROCESSOR_INIT_FAILED
                || code == PlaybackException.ERROR_CODE_VIDEO_FRAME_PROCESSING_FAILED;
        boolean decoderOrDrmError = (code >= 4000 && code < 5000) || (code >= 6000 && code < 7000);
        if (!effectError && !decoderOrDrmError) return false;
        if (effectError) videoBrightnessUnsupported = true;
        videoEffectsRetried = true;
        videoEffectsOffForThisVideo = true;
        videoBrightnessApplied = false;
        try {
            long pos = player.getCurrentPosition();
            boolean live = player.isCurrentMediaItemLive();
            player.setVideoEffects(new ArrayList<>());
            player.prepare();
            if (!live && pos > 0) player.seekTo(pos);
            player.play();
        } catch (Throwable ignored) {}
        return true;
    }

    // Undo any volume/brightness change made by the first finger before the second finger touched
    private void revertSwipeChanges() {
        if (!swipeChangedSomething) return;
        swipeChangedSomething = false;
        try {
            if (swipeZone == ZONE_VOLUME) {
                AudioManager am = (AudioManager) getSystemService(Context.AUDIO_SERVICE);
                if (am != null && touchStartStreamVolume >= 0) {
                    am.setStreamVolume(AudioManager.STREAM_MUSIC, touchStartStreamVolume, 0);
                }
                setAudioBoostPercent(touchStartBoostPercent);
            } else if (swipeZone == ZONE_VIDEO_BRIGHTNESS) {
                setVideoBrightness(initialVideoBrightness);
            } else {
                WindowManager.LayoutParams lp = getWindow().getAttributes();
                lp.screenBrightness = touchStartScreenBrightnessRaw;
                getWindow().setAttributes(lp);
            }
        } catch (Exception ignored) {}
    }

    private void showGestureHud(String icon, String text, int progress) {
        if (gestureHudCard == null || isInPipMode()) return;
        gestureHudHandler.removeCallbacks(hideGestureHudRunnable);
        gestureHudIcon.setText(icon);
        gestureHudText.setText(text);
        if (progress >= 0) {
            gestureHudProgress.setVisibility(View.VISIBLE);
            if (progress > 100) {
                gestureHudProgress.setProgressTintList(ColorStateList.valueOf(RasTheme.v(Color.rgb(255, 140, 0))));
                gestureHudProgress.setProgress(Math.max(0, Math.min(100, progress - 100)));
            } else {
                gestureHudProgress.setProgressTintList(ColorStateList.valueOf(RasTheme.v(Color.rgb(85, 194, 255))));
                gestureHudProgress.setProgress(Math.max(0, Math.min(100, progress)));
            }
        } else {
            gestureHudProgress.setVisibility(View.GONE);
        }
        gestureHudCard.setAlpha(1f);
        gestureHudCard.setVisibility(View.VISIBLE);
        gestureHudHandler.postDelayed(hideGestureHudRunnable, 1200);
    }

    // Double-tap seek: uses the same "Seek step" chosen in Settings, and the HUD shows that same number
    private void fastForward15s() {
        if (player == null) return;
        long dur = player.getDuration();
        long pos = player.getCurrentPosition() + seekStepMs;
        if (dur > 0 && pos > dur) pos = dur;
        player.seekTo(pos);
        updateSeekViews(pos);
        showGestureHud("⏩", "+" + (seekStepMs / 1000) + "s Forward", -1);
    }

    private void rewind15s() {
        if (player == null) return;
        long pos = Math.max(0, player.getCurrentPosition() - seekStepMs);
        player.seekTo(pos);
        updateSeekViews(pos);
        showGestureHud("⏪", "-" + (seekStepMs / 1000) + "s Rewind", -1);
    }

    private void initGestureDetectors() {
        gestureDetector = new GestureDetector(this, new GestureDetector.SimpleOnGestureListener() {
            @Override
            public boolean onDown(MotionEvent e) {
                return true;
            }

            @Override
            public boolean onSingleTapConfirmed(MotionEvent e) {
                toggleControls();
                return true;
            }

            @Override
            public boolean onDoubleTap(MotionEvent e) {
                if (!doubleTapSeekEnabled) return true;   // turned off in Settings
                if (customControlsOverlay == null || customControlsOverlay.getWidth() == 0) {
                    return false;
                }
                float x = e.getX();
                float halfWidth = customControlsOverlay.getWidth() / 2f;

                if (x > halfWidth) {
                    fastForward15s();
                } else {
                    rewind15s();
                }
                return true;
            }
        });

        scaleGestureDetector = new ScaleGestureDetector(this, new ScaleGestureDetector.SimpleOnScaleGestureListener() {
            @Override
            public boolean onScaleBegin(ScaleGestureDetector detector) {
                scaleDirection = 0;
                return true;
            }

            @Override
            public boolean onScale(ScaleGestureDetector detector) {
                float spanX = detector.getCurrentSpanX();
                float prevSpanX = detector.getPreviousSpanX();
                float spanY = detector.getCurrentSpanY();
                float prevSpanY = detector.getPreviousSpanY();

                float diffX = Math.abs(spanX - prevSpanX);
                float diffY = Math.abs(spanY - prevSpanY);

                if (scaleDirection == 0) {
                    if (diffX > diffY && diffX > dp(5)) {
                        scaleDirection = 1; // Horizontal gesture
                    } else if (diffY > diffX && diffY > dp(5)) {
                        scaleDirection = 2; // Vertical gesture
                    }
                }

                if (scaleDirection == 1) {
                    // Horizontal Zoom In / Zoom Out (width change only)
                    if (prevSpanX > 10f && spanX > 10f) {
                        float factorX = spanX / prevSpanX;
                        currentScaleX = Math.max(0.70f, Math.min(currentScaleX * factorX, 4.0f));
                        if (playerView != null) {
                            playerView.setScaleX(currentScaleX);
                        }
                        int percent = Math.round(currentScaleX * 100);
                        showGestureHud("↔️", "Horizontal: " + percent + "%", -1);
                    }
                } else if (scaleDirection == 2) {
                    // Vertical Zoom In / Zoom Out (height change only)
                    if (prevSpanY > 10f && spanY > 10f) {
                        float factorY = spanY / prevSpanY;
                        currentScaleY = Math.max(0.70f, Math.min(currentScaleY * factorY, 4.0f));
                        if (playerView != null) {
                            playerView.setScaleY(currentScaleY);
                        }
                        int percent = Math.round(currentScaleY * 100);
                        showGestureHud("↕️", "Vertical: " + percent + "%", -1);
                    }
                } else {
                    // Slight diagonal motion or fallback
                    float factor = detector.getScaleFactor();
                    if (diffX >= diffY) {
                        currentScaleX = Math.max(0.70f, Math.min(currentScaleX * factor, 4.0f));
                        if (playerView != null) playerView.setScaleX(currentScaleX);
                        showGestureHud("↔️", "Horizontal: " + Math.round(currentScaleX * 100) + "%", -1);
                    } else {
                        currentScaleY = Math.max(0.70f, Math.min(currentScaleY * factor, 4.0f));
                        if (playerView != null) playerView.setScaleY(currentScaleY);
                        showGestureHud("↕️", "Vertical: " + Math.round(currentScaleY * 100) + "%", -1);
                    }
                }
                return true;
            }

            @Override
            public void onScaleEnd(ScaleGestureDetector detector) {
                scaleDirection = 0;
                // Snap smoothly to 1.0 if close to original aspect ratio
                if (Math.abs(currentScaleX - 1.0f) < 0.08f) {
                    currentScaleX = 1.0f;
                    if (playerView != null) playerView.setScaleX(1.0f);
                }
                if (Math.abs(currentScaleY - 1.0f) < 0.08f) {
                    currentScaleY = 1.0f;
                    if (playerView != null) playerView.setScaleY(1.0f);
                }
                if (currentScaleX == 1.0f && currentScaleY == 1.0f) {
                    if (playerView != null) {
                        playerView.setScaleX(1.0f);
                        playerView.setScaleY(1.0f);
                        playerView.setTranslationX(0);
                        playerView.setTranslationY(0);
                    }
                    showGestureHud("🔍", "Fit to Screen (100%)", -1);
                }
            }
        });
    }

    private void setupOverlayGestures() {
        // TV edition: no finger gestures (swipe volume/brightness/seek, double-tap, two-finger zoom).
        // A tap or mouse click only shows/hides the controls; everything else is done with the remote.
        if (isTelevision()) {
            customControlsOverlay.setOnTouchListener((v, event) -> {
                if (event.getActionMasked() == MotionEvent.ACTION_UP) toggleControls();
                return true;
            });
            return;
        }
        customControlsOverlay.setOnTouchListener((v, event) -> {
            if (isInPipMode()) return false;

            if (isScreenLocked) {
                if (event.getActionMasked() == MotionEvent.ACTION_DOWN) {
                    showLockButtonBriefly();
                }
                return true;
            }

            // Two-finger Pinch to Zoom: lock volume/brightness/seek for the whole touch
            if (event.getPointerCount() >= 2) {
                if (!multiTouchInProgress) {
                    multiTouchInProgress = true;
                    if (isSwipeGestureActive) revertSwipeChanges();
                    isSwipeGestureActive = false;
                    isSeekSwipe = false;
                }
                if (!pinchZoomEnabled) return true;   // pinch zoom turned off in Settings
                return scaleGestureDetector.onTouchEvent(event);
            }
            if (multiTouchInProgress) {
                int a = event.getActionMasked();
                if (a == MotionEvent.ACTION_DOWN) {
                    multiTouchInProgress = false; // fresh touch, handle normally below
                } else {
                    if (a == MotionEvent.ACTION_UP || a == MotionEvent.ACTION_CANCEL) {
                        multiTouchInProgress = false;
                    }
                    return true; // one finger left after zoom: ignore it
                }
            }

            // Detect Single Tap and Double Tap (+/- seek step from Settings)
            boolean gestureHandled = gestureDetector.onTouchEvent(event);

            // Single finger swipe for Volume (Right half) and Brightness (Left half)
            int action = event.getActionMasked();
            float x = event.getX();
            float y = event.getY();
            float viewHeight = v.getHeight() > 0 ? (float) v.getHeight() : dp(220);

            switch (action) {
                case MotionEvent.ACTION_DOWN:
                    swipeStartX = x;
                    swipeStartY = y;
                    isSwipeGestureActive = false;
                    isSeekSwipe = false;
                    seekSwipeStartMs = (player != null) ? player.getCurrentPosition() : 0;
                    swipeDownTime = event.getEventTime();
                    swipeChangedSomething = false;
                    float w = Math.max(1f, (float) v.getWidth());
                    if (x < w / 3f) swipeZone = ZONE_SCREEN_BRIGHTNESS;
                    else if (x > w * 2f / 3f) swipeZone = ZONE_VOLUME;
                    else swipeZone = ZONE_VIDEO_BRIGHTNESS;
                    isSwipeVolume = (swipeZone == ZONE_VOLUME);
                    initialVideoBrightness = videoBrightnessEffect.getLevel();
                    touchStartBoostPercent = currentBoostPercent;
                    touchStartScreenBrightnessRaw = getWindow().getAttributes().screenBrightness;

                    if (isSwipeVolume) {
                        AudioManager am = (AudioManager) getSystemService(Context.AUDIO_SERVICE);
                        touchStartStreamVolume = (am != null) ? am.getStreamVolume(AudioManager.STREAM_MUSIC) : -1;
                        if (am != null) {
                            int sysVol = am.getStreamVolume(AudioManager.STREAM_MUSIC);
                            int maxVol = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC);
                            if (maxVol <= 0) maxVol = 15;
                            if (sysVol < maxVol) {
                                currentBoostPercent = 0;
                                applyCurrentBoost();
                                initialVolumePercent = Math.round(((float) sysVol / (float) maxVol) * 100);
                            } else {
                                initialVolumePercent = 100 + currentBoostPercent;
                            }
                        }
                    } else if (swipeZone == ZONE_VIDEO_BRIGHTNESS) {
                        initialVideoBrightness = videoBrightnessEffect.getLevel();
                    } else {
                        WindowManager.LayoutParams lp = getWindow().getAttributes();
                        initialBrightness = lp.screenBrightness;
                        if (initialBrightness < 0) {
                            try {
                                int sys = Settings.System.getInt(getContentResolver(), Settings.System.SCREEN_BRIGHTNESS);
                                initialBrightness = sys / 255.0f;
                            } catch (Exception ignored) {
                                initialBrightness = 0.5f;
                            }
                        }
                    }
                    break;

                case MotionEvent.ACTION_MOVE:
                    float deltaY = swipeStartY - y; // Upwards swipe increases value
                    float deltaX = x - swipeStartX;

                    // Horizontal swipe on the video = seek (right = forward, left = back)
                    boolean settled = (event.getEventTime() - swipeDownTime) >= 120L;
                    if (!isSwipeGestureActive && !isSeekSwipe && settled && swipeSeekEnabled
                            && Math.abs(deltaX) > dp(18) && Math.abs(deltaX) > Math.abs(deltaY) * 1.2f) {
                        isSeekSwipe = true;
                    }
                    if (isSeekSwipe) {
                        if (player != null) {
                            long dur = player.getDuration();
                            long target = seekSwipeStartMs
                                    + (long) ((deltaX / (float) Math.max(1, v.getWidth())) * SWIPE_RANGE_MS[clampIndex(swipeSeekRangeIndex, SWIPE_RANGE_MS.length, 1)]);
                            if (target < 0) target = 0;
                            if (dur > 0 && target > dur) target = dur;
                            seekSwipeTargetMs = target;
                            String icon = (target >= seekSwipeStartMs) ? "⏩" : "⏪";
                            showGestureHud(icon, formatTime(target) + " / " + formatTime(Math.max(0, dur)), -1);
                        }
                        return true;
                    }

                    if (!isSwipeGestureActive) {
                        if (settled && isSwipeZoneEnabled(swipeZone)
                                && Math.abs(deltaY) > dp(18) && Math.abs(deltaY) > Math.abs(deltaX) * 1.2f) {
                            isSwipeGestureActive = true;
                            // start counting from here so the value does not jump
                            swipeStartY = y;
                            deltaY = 0f;
                        }
                    }

                    if (isSwipeGestureActive) {
                        float deltaFraction = deltaY / viewHeight;
                        swipeChangedSomething = true;

                        if (isSwipeVolume) {
                            AudioManager am = (AudioManager) getSystemService(Context.AUDIO_SERVICE);
                            if (am != null) {
                                int maxVol = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC);
                                if (maxVol <= 0) maxVol = 15;

                                int targetPercent = Math.max(0, Math.min(100 + maxBoostPercent(), initialVolumePercent + Math.round(deltaFraction * 140)));

                                if (targetPercent <= 100) {
                                    setAudioBoostPercent(0);
                                    int targetVol = Math.round(((float) targetPercent / 100f) * maxVol);
                                    am.setStreamVolume(AudioManager.STREAM_MUSIC, targetVol, 0);

                                    String icon = (targetVol == 0) ? "🔇" : (targetPercent < 50 ? "🔉" : "🔊");
                                    showGestureHud(icon, "Volume: " + targetPercent + "%", targetPercent);
                                } else {
                                    am.setStreamVolume(AudioManager.STREAM_MUSIC, maxVol, 0);
                                    int boost = targetPercent - 100;
                                    setAudioBoostPercent(boost);

                                    showGestureHud("⚡", "Volume: " + targetPercent + "% (Boost)", targetPercent);
                                }
                            }
                        } else if (swipeZone == ZONE_VIDEO_BRIGHTNESS) {
                            if (!isVideoBrightnessAvailable()) {
                                showGestureHud("🎬", "Video brightness not available for this video", -1);
                                return true;
                            }
                            float target = Math.max(-1f, Math.min(1f, initialVideoBrightness + deltaFraction * 1.6f));
                            if (Math.abs(target) < 0.03f) target = 0f; // snap to the video's own brightness
                            setVideoBrightness(target);
                            // 100% = original video, down to 0% and up to 300%
                            int percent = Math.round(target >= 0f ? 100 + target * 200 : 100 + target * 100);
                            String icon = (percent < 100) ? "🔅" : "☀️";
                            showGestureHud(icon, "Video Brightness: " + percent + "%", percent);
                        } else {
                            float targetBrightness = Math.max(0.01f, Math.min(1.0f, initialBrightness + deltaFraction));
                            WindowManager.LayoutParams lp = getWindow().getAttributes();
                            lp.screenBrightness = targetBrightness;
                            getWindow().setAttributes(lp);

                            int percent = Math.round(targetBrightness * 100);
                            String icon = (percent < 35) ? "🔅" : "☀️";
                            showGestureHud(icon, "Brightness: " + percent + "%", percent);
                        }
                        return true;
                    }
                    break;

                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    if (isSeekSwipe) {
                        isSeekSwipe = false;
                        if (action == MotionEvent.ACTION_UP && player != null) {
                            player.seekTo(seekSwipeTargetMs);
                            updateSeekViews(seekSwipeTargetMs);
                        }
                        resetAutoHide();
                        return true;
                    }
                    if (isSwipeGestureActive) {
                        isSwipeGestureActive = false;
                        swipeChangedSomething = false;
                        return true;
                    }
                    break;
            }

            return gestureHandled;
        });
    }

    // Fullscreen: the multi-link row sits at the top of the player, like the controls.
    // Normal and mini mode: it stays above the page as before.
    private void refreshEpisodesRowPlacement() {
        if (episodesScroll == null || inputScroll == null) return;
        boolean overlayMode = fullscreen && customControlsOverlay != null && !isMiniPlayerActive;
        ViewGroup current = (ViewGroup) episodesScroll.getParent();
        if (overlayMode) {
            if (current != customControlsOverlay) {
                if (current != null) current.removeView(episodesScroll);
                customControlsOverlay.addView(episodesScroll,
                        new FrameLayout.LayoutParams(-1, -2, Gravity.TOP));
            }
            episodesScroll.setBackgroundColor(RasTheme.c(Color.argb(150, 0, 0, 0)));
        } else {
            if (current != inputScroll) {
                if (current != null) current.removeView(episodesScroll);
                inputScroll.addView(episodesScroll, 0, new LinearLayout.LayoutParams(-1, -2));
            }
            episodesScroll.setBackgroundColor(Color.TRANSPARENT);
        }
        syncEpisodesRowVisibility();
    }

    // Called whenever the controls show or hide: the row and the title follow them together
    private void syncEpisodesRowVisibility() {
        applyEpisodesRowVisibility();
        updatePlayerTitle();
    }

    private void applyEpisodesRowVisibility() {
        if (episodesScroll == null) return;
        int target = computeEpisodesRowVisibility();
        if (episodesScroll.getVisibility() != target) episodesScroll.setVisibility(target);
    }

    // Multi-link buttons show in only two places:
    //  1) portrait, big player in its normal spot on the page
    //  2) fullscreen, on top of the player (together with the controls)
    // Everywhere else (mini player, floating window, PiP, landscape without fullscreen,
    // or any other page/menu on top) they stay hidden and come back automatically later.
    private int computeEpisodesRowVisibility() {
        if (episodeButtonViews.isEmpty()) return View.GONE;
        boolean playerShown = playerContainer != null && playerContainer.getVisibility() == View.VISIBLE;
        boolean landscape = getResources().getConfiguration().orientation == Configuration.ORIENTATION_LANDSCAPE;
        if (!playerShown || isMiniPlayerActive || isInPipMode() || isFloatingOverlayShowing() || overlayFromInApp
                || isDownloadPageShowing() || isFavoritePageVisible()
                || isSettingsPageShowing() || isWatchHistoryVisible() || isOfflineChoiceShowing()
                || (sideMenuOverlay != null && sideMenuOverlay.getVisibility() == View.VISIBLE)
                || (networkStreamOverlay != null && networkStreamOverlay.getVisibility() == View.VISIBLE)
                || (networkStreamHistoryOverlay != null && networkStreamHistoryOverlay.getVisibility() == View.VISIBLE)) {
            return View.GONE;
        }
        if (fullscreen) {
            if (customControlsOverlay == null || episodesScroll.getParent() != customControlsOverlay) return View.GONE;
            boolean controlsShown = isControlsVisible && bottomPanel != null
                    && bottomPanel.getVisibility() == View.VISIBLE;
            return controlsShown ? View.VISIBLE : View.GONE;
        }
        if (landscape) return View.GONE;
        return episodesScroll.getParent() == inputScroll ? View.VISIBLE : View.GONE;
    }

    private void showControls() {
        if (isInPipMode() || isScreenLocked) return;
        // The touch overlay must be reachable, otherwise taps never reach the controls
        if (customControlsOverlay != null && !isMiniPlayerActive) {
            customControlsOverlay.setVisibility(View.VISIBLE);
        }
        bottomPanel.setVisibility(View.VISIBLE);
        isControlsVisible = true;
        applyDownloadButtonVisibility();
        syncEpisodesRowVisibility();
        if (lockButtonInBar != null) {
            lockButtonInBar.setVisibility(fullscreen ? View.VISIBLE : View.GONE);
        }
        if (!isScreenLocked && lockButtonCard != null) {
            lockButtonCard.setVisibility(View.GONE);
        }
        if (isTelevision()) prepareTvPlayerControls();
        resetAutoHide();
    }

    private void hideControls() {
        if (isUserSeeking || isInPipMode()) return;
        bottomPanel.setVisibility(View.GONE);
        isControlsVisible = false;
        applyDownloadButtonVisibility();
        syncEpisodesRowVisibility();
        if (!isScreenLocked && lockButtonCard != null) {
            lockButtonCard.setVisibility(View.GONE);
        }
    }

    private void toggleControls() {
        if (isInPipMode()) return;
        if (isScreenLocked) {
            showLockButtonBriefly();
            return;
        }
        // Decide from what is actually on screen, not from a flag that can go stale
        boolean onScreen = bottomPanel != null && bottomPanel.getVisibility() == View.VISIBLE;
        if (onScreen) {
            hideControls();
        } else {
            showControls();
        }
    }

    // Brings the touch overlay back after PiP, focus changes or resume, unless the mini card is showing
    private void refreshControlsVisibility() {
        if (isInPipMode() || isMiniPlayerActive || playerContainer == null) return;
        if (playerContainer.getVisibility() != View.VISIBLE) return;
        if (customControlsOverlay != null && customControlsOverlay.getVisibility() != View.VISIBLE) {
            customControlsOverlay.setVisibility(View.VISIBLE);
        }
        syncEpisodesRowVisibility();
    }

    private void resetAutoHide() {
        handler.removeCallbacks(autoHideRunnable);
        if (isControlsVisible && !isInPipMode() && !isScreenLocked) {
            handler.postDelayed(autoHideRunnable, autoHideDelayMs);
        }
    }

    private void togglePlayPause() {
        if (player == null) return;
        if (player.isPlaying()) {
            player.pause();
            btnPlayPause.setText("▶");
        } else {
            player.play();
            btnPlayPause.setText("❚❚");
        }
    }

    private void rewind10s() {
        if (player == null) return;
        long pos = Math.max(0, player.getCurrentPosition() - seekStepMs);
        player.seekTo(pos);
        updateSeekViews(pos);
    }

    private void forward10s() {
        if (player == null) return;
        long dur = player.getDuration();
        long pos = player.getCurrentPosition() + seekStepMs;
        if (dur > 0 && pos > dur) pos = dur;
        player.seekTo(pos);
        updateSeekViews(pos);
    }

    private void updateSeekViews(long pos) {
        customSeekBar.setProgress((int) pos);
        timeCurrent.setText(formatTime(pos));
    }

    private String formatTime(long ms) {
        if (ms <= 0) return "00:00";
        long totalSec = ms / 1000;
        long sec = totalSec % 60;
        long min = (totalSec / 60) % 60;
        long hours = totalSec / 3600;
        if (hours > 0) {
            return String.format(Locale.US, "%02d:%02d:%02d", hours, min, sec);
        }
        return String.format(Locale.US, "%02d:%02d", min, sec);
    }

    private TextView makeActionButton(
            String text,
            boolean primary
    ) {
        TextView button = new TextView(this);
        button.setText(text);
        button.setTextColor(RasTheme.textOn(primary ? RasTheme.c(PRIMARY_COLOR) : RasTheme.c(BUTTON_COLOR)));
        button.setTextSize(TypedValue.COMPLEX_UNIT_DIP, primary ? 15 : 12);
        button.setGravity(Gravity.CENTER);
        button.setTypeface(null, android.graphics.Typeface.BOLD);

        GradientDrawable background = new GradientDrawable();
        background.setColor(primary ? RasTheme.c(PRIMARY_COLOR) : RasTheme.c(BUTTON_COLOR));
        background.setCornerRadius(dp(10));
        button.setBackground(background);
        button.setClickable(true);
        return button;
    }

    private TextView sectionTitle(String text) {
        TextView view = new TextView(this);
        view.setText(text);
        view.setTextColor(RasTheme.c(Color.rgb(85, 194, 255)));
        view.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 12);
        view.setTypeface(null, android.graphics.Typeface.BOLD);
        view.setPadding(0, dp(4), 0, dp(6));
        return view;
    }

    // ==========================================
    // FFmpeg + AUDIO DOWNMIX + EXOPLAYER
    // ==========================================

    private void initializePlayer() {
        try {
            ChannelMixingAudioProcessor downmixProcessor =
                    new ChannelMixingAudioProcessor();

            // Mono to Stereo
            downmixProcessor.putChannelMixingMatrix(
                    ChannelMixingMatrix.createForConstantPower(1, 2)
            );

            // Stereo to Stereo
            downmixProcessor.putChannelMixingMatrix(
                    ChannelMixingMatrix.createForConstantPower(2, 2)
            );

            // 3.0 to Stereo
            downmixProcessor.putChannelMixingMatrix(
                    ChannelMixingMatrix.createForConstantPower(3, 2)
            );

            // 4.0 to Stereo
            downmixProcessor.putChannelMixingMatrix(
                    ChannelMixingMatrix.createForConstantPower(4, 2)
            );

            // 5.0 to Stereo
            downmixProcessor.putChannelMixingMatrix(
                    ChannelMixingMatrix.createForConstantPower(5, 2)
            );

            // 5.1 to Stereo
            downmixProcessor.putChannelMixingMatrix(
                    ChannelMixingMatrix.createForConstantPower(6, 2)
            );

            // Custom Renderers Factory
            DefaultRenderersFactory renderersFactory =
                    new DefaultRenderersFactory(this) {

                @Override
                protected AudioSink buildAudioSink(
                        android.content.Context context,
                        boolean enableFloatOutput,
                        boolean enableAudioOutputPlaybackParams) {

                    return new DefaultAudioSink.Builder(context)
                            .setAudioProcessors(
                                    new AudioProcessor[]{
                                            downmixProcessor
                                    }
                            )
                            .build();
                }
            };

            // Enable FFmpeg extension renderer
            renderersFactory.setExtensionRendererMode(decoderExtensionMode());

            // Allow decoder fallback
            renderersFactory.setEnableDecoderFallback(true);

            // Create ExoPlayer
            player = new ExoPlayer.Builder(
                    this,
                    renderersFactory
            ).setLoadControl(buildLoadControl()).build();

            // Subtitles disabled by default
            player.setTrackSelectionParameters(
                    player.getTrackSelectionParameters()
                            .buildUpon()
                            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, !subtitlesDefaultOn)
                            .build()
            );

            playerView.setPlayer(player);

            // New player: effects are set up again before the next video is prepared
            videoBrightnessApplied = false;

            player.addListener(new Player.Listener() {

                @Override
                public void onAudioSessionIdChanged(int audioSessionId) {
                    initOrUpdateLoudnessEnhancer(audioSessionId);
                }

                @Override
                public void onPlaybackStateChanged(int state) {
                    if (state == Player.STATE_BUFFERING || state == Player.STATE_READY) {
                        hideErrorHud();
                    }

                    if (state == Player.STATE_BUFFERING) {
                        if (bufferingProgress != null) bufferingProgress.setVisibility(View.VISIBLE);
                        setStatus("Buffering...");
                    } else if (state == Player.STATE_READY) {
                        if (bufferingProgress != null) bufferingProgress.setVisibility(View.GONE);
                        setStatus("Playing / Ready");
                        updateDownloadAvailability();
                        try {
                            if (player != null) {
                                initOrUpdateLoudnessEnhancer(player.getAudioSessionId());
                            }
                        } catch (Exception ignored) {}
                    } else if (state == Player.STATE_ENDED) {
                        if (bufferingProgress != null) bufferingProgress.setVisibility(View.GONE);
                        clearCurrentPlaybackPosition();
                        setStatus("Playback ended");
                    } else if (state == Player.STATE_IDLE) {
                        if (bufferingProgress != null) bufferingProgress.setVisibility(View.GONE);
                        setStatus("Ready");
                    }
                }

                @Override
                public void onIsPlayingChanged(boolean isPlaying) {
                    if (isPlaying) {
                        hideErrorHud();
                    }
                    updatePipParams();
                }

                @Override
                public void onVideoSizeChanged(VideoSize videoSize) {
                    updatePipParams();
                }

                @Override
                public void onRenderedFirstFrame() {
                    firstFrameRendered = true;
                }

                @Override
                public void onPlayerError(PlaybackException error) {
                    if (handleVideoEffectError(error)) return;
                    if (bufferingProgress != null) bufferingProgress.setVisibility(View.GONE);
                    setStatus(
                            "Playback error: "
                                    + error.getErrorCodeName()
                                    + " - "
                                    + error.getMessage()
                    );
                    // Multi-link auto fallback on error: automatically switch to next server link
                    runOnUiThread(() -> {
                        if (multiLinkAutoSwitch && currentActiveEpisodes != null && currentActiveEpisodeIndex >= 0
                                && (currentActiveEpisodeIndex + 1) < currentActiveEpisodes.size()) {
                            int nextIdx = currentActiveEpisodeIndex + 1;
                            // auto switch without notification
                            selectEpisode(currentActiveEpisodes, nextIdx);
                            return;
                        }
                        // The next video starts on a fresh player so a broken decoder/effect state never sticks
                        playerNeedsRebuild = true;
                        showErrorHud("Video link is not working");
                    });
                }
            });

        } catch (Exception e) {
            toast("Player initialization error: " + e.getMessage());
        }
    }

    // ==========================================
    // URL + PARAMETERS
    // ==========================================

    private static class StreamConfig {
        String url = "";
        String drmScheme = "";
        String drmLicense = "";

        Map<String, String> headers = new LinkedHashMap<>();
    }

    private StreamConfig parseStreamInput(String raw) {

        StreamConfig config = new StreamConfig();

        if (raw == null || raw.trim().isEmpty()) return config;

        int pipe = raw.indexOf('|');

        if (pipe < 0) {
            config.url = raw.trim();
            return config;
        }

        config.url = raw.substring(0, pipe).trim();
        if (config.url.endsWith("?")) {
            config.url = config.url.substring(0, config.url.length() - 1).trim();
        }

        String parameterText = raw.substring(pipe + 1).trim();
        if (parameterText.isEmpty()) return config;

        // Support NSPlayer style piped headers and parameters (& and | delimited)
        String[] pipeParts = parameterText.split(java.util.regex.Pattern.quote("|"));
        for (String pPart : pipeParts) {
            pPart = pPart.trim();
            if (pPart.isEmpty()) continue;

            String[] andParts = pPart.split("&(?=(?:drmScheme|drmType|drmLicense|drmKey|drm_scheme|drm_license|license|key|Referer|Referrer|User-Agent|UserAgent|ua|Cookie|Origin|Authorization|auth|[a-zA-Z0-9_-]+)\s*=)", -1);
            for (String part : andParts) {
                part = part.trim();
                int equals = part.indexOf('=');
                if (equals <= 0) continue;

                String rawKey = part.substring(0, equals).trim();
                String value = part.substring(equals + 1).trim();
                if (value.isEmpty()) continue;

                String normKey = rawKey.toLowerCase(Locale.US).replace("-", "").replace("_", "");

                switch (normKey) {

                    case "drmscheme":
                    case "drmtype":
                    case "scheme":
                        config.drmScheme = value.toLowerCase(Locale.US);
                        break;

                    case "drmlicense":
                    case "drmkey":
                    case "key":
                    case "license":
                    case "licensekey":
                    case "licenseurl":
                        config.drmLicense = value;
                        break;

                    case "cookie":
                        config.headers.put("Cookie", value);
                        break;

                    case "referer":
                    case "referrer":
                        config.headers.put("Referer", value);
                        break;

                    case "useragent":
                    case "ua":
                        config.headers.put("User-Agent", value);
                        break;

                    case "origin":
                        config.headers.put("Origin", value);
                        break;

                    case "authorization":
                    case "auth":
                        config.headers.put("Authorization", value);
                        break;

                    default:
                        config.headers.put(rawKey, value);
                        break;
                }
            }
        }

        // Auto-detect DRM type if omitted
        if (config.drmScheme.isEmpty()
                && !config.drmLicense.isEmpty()) {

            if (config.drmLicense.contains(":")
                    && !config.drmLicense.startsWith("http")) {
                config.drmScheme = "clearkey";
            } else {
                config.drmScheme = "widevine";
            }
        }

        return config;
    }

    // ==========================================
    // PLAY STREAM
    // ==========================================

    /**
     * Makes sure the player can start a new video. Fixes the "nothing plays until I reopen the app" bug:
     * a missing/broken player is rebuilt, the video surface is re-attached, a stale floating flag is
     * cleared and the old media is fully stopped before the new one is loaded.
     */
    private void ensurePlayerHealthy() {
        if (overlayFromInApp && !isFloatingOverlayShowing()) overlayFromInApp = false;
        if (player == null) {
            initializePlayer();
        } else if (playerNeedsRebuild && !isFloatingOverlayShowing()) {
            rebuildPlayer();
        } else if (player.getPlayerError() != null && !isFloatingOverlayShowing()) {
            rebuildPlayer();
        }
        if (player == null) return;
        if (!isFloatingOverlayShowing() && playerView != null && playerView.getPlayer() != player) {
            try { playerView.setPlayer(player); } catch (Throwable ignored) {}
        }
        try {
            player.stop();
            player.clearMediaItems();
        } catch (Throwable t) {
            if (!isFloatingOverlayShowing()) rebuildPlayer();
        }
        firstFrameRendered = false;
    }

    private void rebuildPlayer() {
        playerNeedsRebuild = false;
        try { saveCurrentPlaybackPosition(); } catch (Throwable ignored) {}
        try { if (playerView != null) playerView.setPlayer(null); } catch (Throwable ignored) {}
        try { if (player != null) player.release(); } catch (Throwable ignored) {}
        player = null;
        releaseLoudnessEnhancer();
        initializePlayer();
    }

    // If a stream never starts (player stuck idle or stalled without loading), retry once on a fresh player
    private void scheduleStreamStartWatchdog(final StreamConfig config) {
        final int token = ++streamStartToken;
        String url = config != null ? config.url : "";
        if (!url.equals(lastStartedStreamUrl)) streamAutoRetried = false;
        lastStartedStreamUrl = url;
        long netTimeoutMs = TIMEOUT_SECONDS[clampIndex(networkTimeoutIndex, TIMEOUT_SECONDS.length, 1)] * 1000L;
        long delay = Math.max(15000L, netTimeoutMs + 6000L);
        handler.postDelayed(() -> {
            if (token != streamStartToken || !isActivityAlive() || player == null) return;
            if (streamAutoRetried || firstFrameRendered || isFloatingOverlayShowing()) return;
            if (player.getPlayerError() != null || !player.getPlayWhenReady()) return;
            int st = player.getPlaybackState();
            boolean stuck = st == Player.STATE_IDLE
                    || (st == Player.STATE_BUFFERING && !player.isLoading());
            if (!stuck) return;
            streamAutoRetried = true;
            setStatus("Restarting player...");
            rebuildPlayer();
            playStreamWithConfig(config);
        }, delay);
    }

    private void playStream() {
        // A new tap/selection always gets its own automatic retry
        streamAutoRetried = false;
        lastStartedStreamUrl = "";
        hideErrorHud();
        updatePlayerTitle();

        String rawInput = value(urlInput);
        if (rawInput.contains("Playlist>")) {
            handleWebViewData(rawInput);
            return;
        }

        // Web page link with <Capture>: find the real video in the hidden browser, then play it
        if (HiddenCapture.hasCaptureMark(rawInput)) {
            startHiddenCapture(rawInput);
            return;
        }
        stopHiddenCapture();

        StreamConfig config = parseStreamInput(rawInput);
        playStreamWithConfig(config);
    }

    private void playStreamWithConfig(StreamConfig config) {
        // Another video started: a running capture must not take over later
        if (!deliveringCapture) stopHiddenCapture();
        hideErrorHud();
        updatePlayerTitle();

        if (config == null || config.url.isEmpty()) {
            toast("Enter a Video URL first");
            return;
        }

        ensurePlayerHealthy();
        if (player == null) {
            toast("Player is not ready");
            return;
        }

        currentConfig = config;
        isOfflinePlayback = false;
        canDownloadNow = false;
        applyDownloadButtonVisibility();

        if (isMiniPlayerActive) {
            exitInAppMiniPlayer();
        }
        if (playerContainer != null) {
            playerContainer.setVisibility(View.VISIBLE);
            updatePipParams();
        }
        if (inputScroll != null && !isMiniPlayerActive) {
            inputScroll.setLayoutParams(new LinearLayout.LayoutParams(-1, 0, 0.75f));
        }
        // Android TV: every stream opens straight in fullscreen
        if (isTelevision() && !fullscreen) {
            toggleFullscreen();
        }

        try {

            long netTimeoutMs = TIMEOUT_SECONDS[clampIndex(networkTimeoutIndex, TIMEOUT_SECONDS.length, 1)] * 1000L;
            OkHttpClient client =
                    new OkHttpClient.Builder()
                            .connectTimeout(netTimeoutMs, TimeUnit.MILLISECONDS)
                            .readTimeout(netTimeoutMs, TimeUnit.MILLISECONDS)
                            .followRedirects(true)
                            .followSslRedirects(true)
                            .build();

            OkHttpDataSource.Factory httpFactory =
                    new OkHttpDataSource.Factory(client);

            if (!config.headers.isEmpty()) {
                httpFactory.setDefaultRequestProperties(
                        config.headers
                );
            }
            // Default User-Agent from Settings (a User-Agent given with the link always wins)
            String settingUa = effectiveUserAgent();
            if (settingUa != null && !hasHeaderIgnoreCase(config.headers, "User-Agent")) {
                httpFactory.setUserAgent(settingUa);
            }

            DefaultMediaSourceFactory sourceFactory =
                    new DefaultMediaSourceFactory(this)
                            .setDataSourceFactory(httpFactory);

            MediaItem mediaItem =
                    buildMediaItem(config);

            // Local ClearKey manager
            if ("clearkey".equals(config.drmScheme)) {

                String keyResponse;
                String lic = config.drmLicense != null ? config.drmLicense.trim() : "";
                if (lic.startsWith("{")) {
                    keyResponse = lic;
                } else {
                    keyResponse = createClearKeyResponse(lic);
                }

                DrmSessionManager clearKeyManager =
                        new DefaultDrmSessionManager.Builder()
                                .setUuidAndExoMediaDrmProvider(
                                        C.CLEARKEY_UUID,
                                        FrameworkMediaDrm.DEFAULT_PROVIDER
                                )
                                .build(
                                        new LocalMediaDrmCallback(
                                                keyResponse.getBytes(
                                                        StandardCharsets.UTF_8
                                                )
                                        )
                                );

                sourceFactory.setDrmSessionManagerProvider(
                        mediaItem1 -> clearKeyManager
                );

            } else {

                // Default Widevine DRM manager
                DefaultDrmSessionManagerProvider drmProvider =
                        new DefaultDrmSessionManagerProvider();

                drmProvider.setDrmHttpDataSourceFactory(
                        httpFactory
                );

                sourceFactory.setDrmSessionManagerProvider(
                        drmProvider
                );
            }

            boolean resumeThisVideo = isMovieOrSeriesStream();
            long resumePositionMs = beginPlaybackPositionTracking(config.url, resumeThisVideo);

            player.setMediaSource(
                    sourceFactory.createMediaSource(mediaItem)
            );

            prepareVideoEffectsForNextVideo(
                    (config.drmScheme != null && !config.drmScheme.trim().isEmpty())
                            || (config.drmLicense != null && !config.drmLicense.trim().isEmpty())
            );
            player.prepare();
            applyPlaybackDefaults();
            if (resumePositionMs > 0L) {
                player.seekTo(resumePositionMs);
                setStatus("Resume playback");
            }
            player.play();

            btnPlayPause.setText("❚❚");
            resetAutoHide();
            setStatus("Loading stream...");
            scheduleStreamStartWatchdog(config);

        } catch (Exception e) {

            setStatus("Could not start: " + e.getMessage());
            if (!(e instanceof IllegalArgumentException) && !streamAutoRetried && !isFloatingOverlayShowing()) {
                streamAutoRetried = true;
                lastStartedStreamUrl = config.url;
                final StreamConfig retryConfig = config;
                playerNeedsRebuild = true;
                handler.post(() -> playStreamWithConfig(retryConfig));
                return;
            }
            runOnUiThread(() -> {
                if (multiLinkAutoSwitch && currentActiveEpisodes != null && currentActiveEpisodeIndex >= 0
                        && (currentActiveEpisodeIndex + 1) < currentActiveEpisodes.size()) {
                    int nextIdx = currentActiveEpisodeIndex + 1;
                    selectEpisode(currentActiveEpisodes, nextIdx);
                } else {
                    toast("Stream error: " + e.getMessage());
                    showErrorHud("Video link is not working");
                }
            });
        }
    }

    // ==========================================
    // MEDIA ITEM + DRM
    // ==========================================

    private MediaItem buildMediaItem(StreamConfig config) {

        MediaItem.Builder item =
                new MediaItem.Builder()
                        .setUri(Uri.parse(config.url));

        if ("clearkey".equals(config.drmScheme)) {

            item.setDrmConfiguration(
                    new MediaItem.DrmConfiguration.Builder(
                            C.CLEARKEY_UUID
                    ).build()
            );

        } else if ("widevine".equals(config.drmScheme)) {

            if (config.drmLicense.isEmpty()) {
                throw new IllegalArgumentException(
                        "Widevine drmLicense URL is missing"
                );
            }

            MediaItem.DrmConfiguration.Builder drm =
                    new MediaItem.DrmConfiguration.Builder(
                            C.WIDEVINE_UUID
                    )
                            .setLicenseUri(config.drmLicense);

            if (!config.headers.isEmpty()) {
                drm.setLicenseRequestHeaders(config.headers);
            }

            item.setDrmConfiguration(drm.build());

        } else if ("playready".equals(config.drmScheme)) {

            if (config.drmLicense.isEmpty()) {
                throw new IllegalArgumentException(
                        "PlayReady drmLicense URL is missing"
                );
            }

            MediaItem.DrmConfiguration.Builder drm =
                    new MediaItem.DrmConfiguration.Builder(
                            C.PLAYREADY_UUID
                    )
                            .setLicenseUri(config.drmLicense);

            if (!config.headers.isEmpty()) {
                drm.setLicenseRequestHeaders(config.headers);
            }

            item.setDrmConfiguration(drm.build());
        }

        return item.build();
    }

    // ==========================================
    // CLEARKEY JSON RESPONSE
    // ==========================================

    private String createClearKeyResponse(String license) {

        String[] parts = license.split(":", 2);

        if (parts.length != 2) {
            throw new IllegalArgumentException(
                    "ClearKey format must be KID:KEY"
            );
        }

        byte[] kid = hexToBytes(parts[0]);
        byte[] key = hexToBytes(parts[1]);

        if (kid.length != 16 || key.length != 16) {
            throw new IllegalArgumentException(
                    "ClearKey KID and KEY must be 32 hexadecimal characters"
            );
        }

        String encodedKid = Base64.encodeToString(
                kid,
                Base64.URL_SAFE | Base64.NO_PADDING | Base64.NO_WRAP
        );

        String encodedKey = Base64.encodeToString(
                key,
                Base64.URL_SAFE | Base64.NO_PADDING | Base64.NO_WRAP
        );

        return "{\"keys\":[{\"kty\":\"oct\",\"kid\":\""
                + encodedKid
                + "\",\"k\":\""
                + encodedKey
                + "\"}],\"type\":\"temporary\"}";
    }

    private byte[] hexToBytes(String hex) {

        String clean = hex.replace("-", "").trim();

        if (clean.length() % 2 != 0) {
            throw new IllegalArgumentException("Invalid hexadecimal key");
        }

        byte[] result = new byte[clean.length() / 2];

        for (int i = 0; i < result.length; i++) {

            int value = Integer.parseInt(
                    clean.substring(i * 2, i * 2 + 2),
                    16
            );

            result[i] = (byte) value;
        }

        return result;
    }

    // ==========================================
    // AUDIO / SUBTITLE / VIDEO TRACK SELECTION
    // ==========================================

    private void showTrackSelection(
            int trackType,
            String title
    ) {

        if (player == null) return;

        if (!isActivityAlive() || player == null) return;
        try {
            Dialog d = new TrackSelectionDialogBuilder(
                    this,
                    title,
                    player,
                    trackType
            )
                    .setShowDisableOption(true)
                    .setTrackNameProvider(
                            this::getTrackName
                    )
                    .build();
            safeShowDialog(d);
        } catch (Exception ignored) {}
    }

    private String getLanguageDisplayName(String langCode) {
        if (langCode == null || langCode.trim().isEmpty() || "und".equalsIgnoreCase(langCode.trim())) {
            return null;
        }
        String code = langCode.trim().toLowerCase(Locale.US);
        switch (code) {
            case "ben": case "beng": case "bn": return "Bangla";
            case "hin": case "hi": return "Hindi";
            case "eng": case "en": return "English";
            case "urd": case "ur": return "Urdu";
            case "ara": case "ar": return "Arabic";
            case "spa": case "es": return "Spanish";
            case "fra": case "fre": case "fr": return "French";
            case "deu": case "ger": case "de": return "German";
            case "por": case "pt": return "Portuguese";
            case "jpn": case "ja": return "Japanese";
            case "kor": case "ko": return "Korean";
            case "zho": case "chi": case "zh": return "Chinese";
            case "rus": case "ru": return "Russian";
            case "tam": case "ta": return "Tamil";
            case "tel": case "te": return "Telugu";
            case "mal": case "ml": return "Malayalam";
            case "kan": case "kn": return "Kannada";
            case "mar": case "mr": return "Marathi";
            case "pan": case "pa": return "Punjabi";
            case "guj": case "gu": return "Gujarati";
            case "tur": case "tr": return "Turkish";
            case "ita": case "it": return "Italian";
            case "ind": case "id": return "Indonesian";
            case "tha": case "th": return "Thai";
            case "vie": case "vi": return "Vietnamese";
            default:
                try {
                    Locale loc = Locale.forLanguageTag(code);
                    String display = loc.getDisplayLanguage(Locale.ENGLISH);
                    if (display != null && !display.trim().isEmpty() && !display.equalsIgnoreCase(code)) {
                        return display;
                    }
                } catch (Exception ignored) {}
                return code.toUpperCase(Locale.US);
        }
    }

    private boolean isGarbageLabel(String label) {
        if (label == null || label.trim().isEmpty()) return true;
        String lower = label.toLowerCase(Locale.US);
        return lower.contains("encoder") || lower.contains("encoded") ||
               lower.contains("http") || lower.contains("www.") ||
               lower.contains(".tv") || lower.contains(".com") ||
               lower.contains(".org") || lower.contains(".net") ||
               lower.contains(".xyz") || lower.contains("joya9");
    }

    private String getAudioChannelsDescription(int channelCount) {
        switch (channelCount) {
            case 1: return "Mono";
            case 2: return "Stereo";
            case 6: return "5.1 surround sound";
            case 8: return "7.1 surround sound";
            default: return channelCount > 0 ? channelCount + " channels" : "";
        }
    }

    private String getAudioCodecName(String mime) {
        if (mime == null) return "";
        switch (mime) {
            case "audio/ac3": return "AC-3";
            case "audio/eac3": return "E-AC3";
            case "audio/eac3-joc": return "E-AC3 (Dolby Atmos)";
            case "audio/vnd.dts": return "DTS";
            case "audio/vnd.dts.hd": return "DTS-HD";
            case "audio/true-hd": return "TrueHD";
            case "audio/mp4a-latm": return "AAC";
            case "audio/opus": return "Opus";
            case "audio/flac": return "FLAC";
            case "audio/mpeg": return "MP3";
            case "audio/vorbis": return "Vorbis";
            default:
                if (mime.startsWith("audio/")) {
                    return mime.substring("audio/".length()).toUpperCase(Locale.US);
                }
                return "";
        }
    }

    private String getTrackName(Format format) {
        // 1. Video Tracks
        if (format.height > 0) {
            StringBuilder sb = new StringBuilder();
            String resolution = format.height + "p";
            if (format.height >= 2160) resolution += " (4K UHD)";
            else if (format.height >= 1080) resolution += " (FHD)";
            else if (format.height >= 720) resolution += " (HD)";
            else if (format.height >= 480) resolution += " (SD)";
            sb.append(resolution);
            if (format.frameRate > 0) sb.append(" • ").append(Math.round(format.frameRate)).append(" fps");
            if (format.bitrate > 0) sb.append(" • ").append(Math.round(format.bitrate / 1000f)).append(" kbps");
            return sb.toString();
        }

        String mime = format.sampleMimeType;
        boolean isAudio = mime != null && mime.startsWith("audio/");
        boolean isText = mime != null && (mime.startsWith("text/") || mime.startsWith("application/"));

        // Language resolution
        String langName = getLanguageDisplayName(format.language);

        // Filter label if it is spam or encoder junk
        String cleanLabel = null;
        if (format.label != null && !format.label.trim().isEmpty() && !isGarbageLabel(format.label)) {
            cleanLabel = format.label.trim();
        }

        StringBuilder name = new StringBuilder();

        // Title / Name: Prioritize Language, fallback to clean label, fallback to generic
        if (langName != null) {
            name.append(langName);
            if (cleanLabel != null && !cleanLabel.equalsIgnoreCase(langName)) {
                name.append(" (").append(cleanLabel).append(")");
            }
        } else if (cleanLabel != null) {
            name.append(cleanLabel);
        } else {
            name.append(isAudio ? "Audio Track" : (isText ? "Subtitle" : "Track"));
        }

        // Audio details: Codec and Channels
        if (isAudio) {
            String codec = getAudioCodecName(mime);
            if (!codec.isEmpty()) {
                name.append(" • ").append(codec);
            }
            String channels = getAudioChannelsDescription(format.channelCount);
            if (!channels.isEmpty()) {
                name.append(" • ").append(channels);
            }
        }

        // Text details: Subtitle format
        if (isText) {
            if ("text/vtt".equals(mime)) name.append(" • WebVTT");
            else if ("application/ttml+xml".equals(mime)) name.append(" • TTML");
        }

        // Flags
        if ((format.selectionFlags & C.SELECTION_FLAG_FORCED) != 0) {
            name.append(" [Forced]");
        }
        if ((format.roleFlags & C.ROLE_FLAG_CAPTION) != 0) {
            name.append(" [CC]");
        }

        return name.toString();
    }

    // ==========================================
    // PLAYBACK SPEED
    // ==========================================

    private void showSpeedDialog() {

        if (player == null) return;

        String[] speeds = {
                "0.25x",
                "0.5x",
                "0.75x",
                "1.0x",
                "1.25x",
                "1.5x",
                "2.0x",
                "2.5x",
                "3.0x"
        };

        float[] values = {
                0.25f,
                0.5f,
                0.75f,
                1f,
                1.25f,
                1.5f,
                2f,
                2.5f,
                3f
        };

        if (!isActivityAlive() || player == null) return;
        try {
            new AlertDialog.Builder(this)
                    .setTitle("Playback Speed")
                    .setItems(speeds, (dialog, which) ->
                            player.setPlaybackSpeed(values[which])
                    )
                    .show();
        } catch (Exception ignored) {}
    }

    // ==========================================
    // VIDEO RESIZE
    // ==========================================

    // Resize modes (the saved number stays the same for 0-2, so old settings keep working)
    private static final String[] RESIZE_LABELS = {
            "Fit (original)",
            "Fill (stretch)",
            "Zoom (crop)",
            "Smart Fill – hide black bars",
            "Fit width",
            "Fit height",
            "16:9",
            "4:3"
    };
    private static final String[] RESIZE_SHORT = {"Fit", "Fill", "Zoom", "Smart Fill", "Fit width", "Fit height", "16:9", "4:3"};

    // Smart Fill on the big player: covers the screen and cuts away black bars burned into the video
    private VideoFillHelper bigFill;
    // 16:9 / 4:3: the picture box gets this aspect, centred on the screen (0 = off)
    private float forcedAspect = 0f;
    private final View.OnLayoutChangeListener forcedAspectBoxListener =
            (v, l, t, r, b, ol, ot, orr, ob) -> {
                if ((r - l) != (orr - ol) || (b - t) != (ob - ot)) v.post(this::layoutForcedAspect);
            };

    // PiP video scaling: FILL so the video covers the whole PiP window (the user's choice is kept)
    private void applyFillResizeMode() {
        stopBigResizeHelpers();
        if (playerView != null) {
            playerView.setResizeMode(AspectRatioFrameLayout.RESIZE_MODE_FILL);
        }
    }

    private void stopBigResizeHelpers() {
        if (bigFill != null) bigFill.stop();
        if (forcedAspect > 0f) {
            forcedAspect = 0f;
            if (playerView != null) {
                if (playerView.getParent() instanceof View) {
                    ((View) playerView.getParent()).removeOnLayoutChangeListener(forcedAspectBoxListener);
                }
                if (playerView.getParent() instanceof FrameLayout) {
                    playerView.setLayoutParams(new FrameLayout.LayoutParams(-1, -1));
                }
            }
        }
    }

    private void layoutForcedAspect() {
        if (forcedAspect <= 0f || playerView == null || !(playerView.getParent() instanceof FrameLayout)) return;
        View box = (View) playerView.getParent();
        int bw = box.getWidth(), bh = box.getHeight();
        if (bw <= 0 || bh <= 0) return;
        int w = bw, h = Math.round(bw / forcedAspect);
        if (h > bh) {
            h = bh;
            w = Math.round(bh * forcedAspect);
        }
        ViewGroup.LayoutParams cur = playerView.getLayoutParams();
        if (cur != null && cur.width == w && cur.height == h) return;
        playerView.setLayoutParams(new FrameLayout.LayoutParams(w, h, Gravity.CENTER));
    }

    /** Applies the saved resize mode to the big player (mini player and PiP use their own fill). */
    private void applyResizeMode() {
        if (playerView == null) return;
        if (isMiniPlayerActive || isInPipMode()) return;
        stopBigResizeHelpers();
        switch (resizeMode) {
            case 0:
                playerView.setResizeMode(AspectRatioFrameLayout.RESIZE_MODE_FIT);
                break;
            case 2:
                playerView.setResizeMode(AspectRatioFrameLayout.RESIZE_MODE_ZOOM);
                break;
            case 3:
                if (bigFill == null) bigFill = new VideoFillHelper(playerView, null);
                bigFill.start();
                break;
            case 4:
                playerView.setResizeMode(AspectRatioFrameLayout.RESIZE_MODE_FIXED_WIDTH);
                break;
            case 5:
                playerView.setResizeMode(AspectRatioFrameLayout.RESIZE_MODE_FIXED_HEIGHT);
                break;
            case 6:
            case 7:
                forcedAspect = resizeMode == 6 ? 16f / 9f : 4f / 3f;
                playerView.setResizeMode(AspectRatioFrameLayout.RESIZE_MODE_FILL);
                if (playerView.getParent() instanceof View) {
                    View box = (View) playerView.getParent();
                    box.removeOnLayoutChangeListener(forcedAspectBoxListener);
                    box.addOnLayoutChangeListener(forcedAspectBoxListener);
                    box.post(this::layoutForcedAspect);
                }
                layoutForcedAspect();
                break;
            default:
                playerView.setResizeMode(AspectRatioFrameLayout.RESIZE_MODE_FILL);
                break;
        }
    }

    private void setResizeModeChoice(int mode) {
        resizeMode = clampIndex(mode, RESIZE_LABELS.length, 1);
        getSharedPreferences("RasVibePrefs", MODE_PRIVATE)
                .edit()
                .putInt(PREF_SETTING_RESIZE_MODE, resizeMode)
                .apply();
        applyResizeMode();
        toast("Resize: " + RESIZE_SHORT[resizeMode]);
        refreshSideMenuValues();
    }

    private void cycleResizeMode() {
        setResizeModeChoice((resizeMode + 1) % RESIZE_LABELS.length);
    }

    /** Resize button on the control bar: a small list in the middle of the screen, remote-selectable. */
    private void showResizeDialog() {
        if (!isActivityAlive()) return;
        LinearLayout listArea = new LinearLayout(this);
        listArea.setOrientation(LinearLayout.VERTICAL);
        listArea.setPadding(dp(8), dp(4), dp(8), dp(8));
        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(RasTheme.c(BG_COLOR));
        scroll.addView(listArea);

        final AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle("Resize")
                .setView(scroll)
                .setPositiveButton("Close", null)
                .create();
        View selected = null;
        for (int i = 0; i < RESIZE_LABELS.length; i++) {
            final int index = i;
            addOptionRow(listArea, RESIZE_LABELS[i], i == resizeMode, () -> {
                setResizeModeChoice(index);
                try { dialog.dismiss(); } catch (Exception ignored) {}
                resetAutoHide();
            });
            if (i == resizeMode) selected = listArea.getChildAt(listArea.getChildCount() - 1);
        }
        safeShowDialog(dialog);
        if (dialog.getWindow() != null) {
            int screenW = getResources().getDisplayMetrics().widthPixels;
            int screenH = getResources().getDisplayMetrics().heightPixels;
            WindowManager.LayoutParams lp = dialog.getWindow().getAttributes();
            lp.width = Math.min(dp(400), Math.max((int) (screenW * 0.38f), dp(300)));
            lp.height = WindowManager.LayoutParams.WRAP_CONTENT;
            lp.gravity = Gravity.CENTER;
            dialog.getWindow().setAttributes(lp);
            ViewGroup.LayoutParams sp = scroll.getLayoutParams();
            if (sp != null) {
                sp.height = Math.min(dp(360), (int) (screenH * 0.6f));
                scroll.setLayoutParams(sp);
            }
        }
        final View focusRow = selected;
        if (focusRow != null) listArea.post(focusRow::requestFocus);
    }

    // ==========================================
    // FULLSCREEN (STATUS BAR & NAVIGATION BAR HIDE)
    // ==========================================

    private void toggleFullscreen() {
        fullscreen = !fullscreen;
        if (fullscreen) {
            setRequestedOrientation(fullscreenOrientation());
            if (topBarLayout != null) topBarLayout.setVisibility(View.GONE);
            inputScroll.setVisibility(View.GONE);
            playerContainer.setLayoutParams(new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
            ));
            applyFullscreenSystemUi(true);
            setStatus("Fullscreen Mode");
        } else {
            if (isTelevision()) {
                setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE);
            } else {
                setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED);
            }
            applyFullscreenSystemUi(false);
            syncTopBarVisibility();
            inputScroll.setVisibility(View.VISIBLE);
            inputScroll.setLayoutParams(new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    0,
                    0.75f
            ));
            playerContainer.setLayoutParams(new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    0,
                    0.25f
            ));
            setStatus("Normal Mode");
        }
        updateFullscreenButton();
        updateControllerLayoutSizes(fullscreen);
    }

    private void applyFullscreenSystemUi(boolean isFull) {
        try {
            if (rootLayout != null) {
                rootLayout.setFitsSystemWindows(false);
                if (isFull) rootLayout.setPadding(0, 0, 0, 0);
            }
            if (mainAppContainer != null) {
                mainAppContainer.setFitsSystemWindows(false);
            }
            WindowInsetsControllerCompat controller =
                    new WindowInsetsControllerCompat(getWindow(), getWindow().getDecorView());

            if (isFull) {
                // Completely hide both Status Bar and Navigation Bar
                controller.hide(WindowInsetsCompat.Type.statusBars() | WindowInsetsCompat.Type.navigationBars());
                controller.setSystemBarsBehavior(
                        WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                );

                // Legacy system UI flags for older Android / MIUI versions
                int flags = View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                        | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                        | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                        | View.SYSTEM_UI_FLAG_FULLSCREEN
                        | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                        | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY;
                getWindow().getDecorView().setSystemUiVisibility(flags);

                getWindow().setStatusBarColor(Color.TRANSPARENT);
                getWindow().setNavigationBarColor(Color.TRANSPARENT);

                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    getWindow().setNavigationBarContrastEnforced(false);
                    getWindow().setStatusBarContrastEnforced(false);
                }

                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    WindowManager.LayoutParams attrs = getWindow().getAttributes();
                    attrs.layoutInDisplayCutoutMode =
                            WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
                    getWindow().setAttributes(attrs);
                }
            } else {
                // Normal mode: restore system bars while strictly keeping edge-to-edge layout & transparent navigation bar
                androidx.core.view.WindowCompat.setDecorFitsSystemWindows(getWindow(), false);
                controller.show(WindowInsetsCompat.Type.statusBars() | WindowInsetsCompat.Type.navigationBars());

                int normalFlags = View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                        | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                        | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION;
                getWindow().getDecorView().setSystemUiVisibility(normalFlags);

                getWindow().setStatusBarColor(Color.TRANSPARENT);
                getWindow().setNavigationBarColor(Color.TRANSPARENT);

                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    getWindow().setNavigationBarContrastEnforced(false);
                    getWindow().setStatusBarContrastEnforced(false);
                }

                controller.setAppearanceLightStatusBars(RasTheme.isLight());
                controller.setAppearanceLightNavigationBars(RasTheme.isLight());

                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    WindowManager.LayoutParams attrs = getWindow().getAttributes();
                    attrs.layoutInDisplayCutoutMode =
                            WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
                    getWindow().setAttributes(attrs);
                }

                if (mainAppContainer != null) {
                    ViewCompat.requestApplyInsets(mainAppContainer);
                }
            }
        } catch (Exception ignored) {}
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (!AppSecurityGuard.checkIntegrity(this)) {
            return;
        }
        AppUpdateManager.onResume(this);
        RasStats.onForeground(this, isTelevision());
        if (isTelevision()) { if (tvHomeView == null) ensureTvRemoteSoon(eventWebView); ensureTvRemoteSoon(playlistWebView); startTvLayerWatchdog(); }
        onResumeFloatingOverlay();
        refreshControlsVisibility();
        if (fullscreen && !isInPipMode()) {
            applyFullscreenSystemUi(true);
        } else if (!isInPipMode()) {
            applyFullscreenSystemUi(false);
        }
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus && !isInPipMode()) {
            applyFullscreenSystemUi(fullscreen);
            refreshControlsVisibility();
        }
    }

    private void updateFullscreenButton() {
        if (lockButtonInBar != null) {
            lockButtonInBar.setVisibility(fullscreen ? View.VISIBLE : View.GONE);
        }
        if (fullscreenButton != null) {
            int iconRes = getResources().getIdentifier(
                    fullscreen ? "fullscreen_exit" : "fullscreen_enter",
                    "drawable",
                    getPackageName()
            );
            if (iconRes != 0) {
                fullscreenButton.setImageResource(iconRes);
            }
            fullscreenButton.setContentDescription(fullscreen ? "Exit fullscreen" : "Enter fullscreen");
        }
    }

    private void updateControllerLayoutSizes(boolean isFullscreen) {
        refreshEpisodesRowPlacement();
        if (bottomPanel == null || buttonsRow == null) return;
        if (lockButtonInBar != null) {
            lockButtonInBar.setVisibility(isFullscreen ? View.VISIBLE : View.GONE);
        }

        int btnW = isFullscreen ? dp(42) : dp(34);
        int btnH = isFullscreen ? dp(40) : dp(32);
        int iconPad = isFullscreen ? dp(8) : dp(6);
        int corner = isFullscreen ? dp(12) : dp(9);

        if (isFullscreen) {
            bottomPanel.setPadding(dp(12), dp(10), dp(12), dp(8));
        } else {
            bottomPanel.setPadding(dp(8), dp(4), dp(8), dp(4));
        }

        for (int i = 0; i < buttonsRow.getChildCount(); i++) {
            View child = buttonsRow.getChildAt(i);
            ViewGroup.LayoutParams lp = child.getLayoutParams();
            if (lp instanceof LinearLayout.LayoutParams) {
                LinearLayout.LayoutParams llp = (LinearLayout.LayoutParams) lp;
                llp.width = btnW;
                llp.height = btnH;
                llp.leftMargin = dp(2);
                llp.rightMargin = dp(2);
                child.setLayoutParams(llp);
            }
            if (child instanceof ImageView) {
                child.setPadding(iconPad, iconPad, iconPad, iconPad);
            } else if (child instanceof TextView) {
                TextView tv = (TextView) child;
                if (tv == btnPlayPause) {
                    tv.setTextSize(TypedValue.COMPLEX_UNIT_DIP, isFullscreen ? 21 : 17);
                } else {
                    tv.setTextSize(TypedValue.COMPLEX_UNIT_DIP, isFullscreen ? 18 : 14);
                }
            }
            GradientDrawable bg = new GradientDrawable();
            bg.setColor(RasTheme.c(Color.argb(180, 35, 48, 67)));
            bg.setCornerRadius(corner);
            child.setBackground(bg);
        }

        if (timeCurrent != null) {
            timeCurrent.setTextSize(TypedValue.COMPLEX_UNIT_DIP, isFullscreen ? 12 : 10);
        }
        if (timeDuration != null) {
            timeDuration.setTextSize(TypedValue.COMPLEX_UNIT_DIP, isFullscreen ? 12 : 10);
        }
        if (customSeekBar != null) {
            ViewGroup.LayoutParams lp = customSeekBar.getLayoutParams();
            if (lp instanceof LinearLayout.LayoutParams) {
                LinearLayout.LayoutParams seekParams = (LinearLayout.LayoutParams) lp;
                seekParams.leftMargin = isFullscreen ? dp(8) : dp(4);
                seekParams.rightMargin = isFullscreen ? dp(8) : dp(4);
                customSeekBar.setLayoutParams(seekParams);
            }
        }
    }

    @Override
    public void onConfigurationChanged(Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        updateControllerLayoutSizes(fullscreen);
    }

    // ==========================================
    // PLAYER SETTINGS (Video / Audio / Subtitle tabs)
    // ==========================================

    private void showPlayerSettings() {
        if (player == null) return;

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(RasTheme.c(BG_COLOR));

        LinearLayout tabRow = new LinearLayout(this);
        tabRow.setOrientation(LinearLayout.HORIZONTAL);
        root.addView(tabRow, new LinearLayout.LayoutParams(-1, -2));

        LinearLayout listArea = new LinearLayout(this);
        listArea.setOrientation(LinearLayout.VERTICAL);
        listArea.setPadding(dp(8), dp(4), dp(8), dp(8));
        ScrollView scroll = new ScrollView(this);
        scroll.addView(listArea);
        root.addView(scroll, new LinearLayout.LayoutParams(-1, isTelevision() ? dp(210) : dp(280)));

        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle("Player settings")
                .setView(root)
                .setPositiveButton("Close", null)
                .create();
        renderSettingsTab(settingsTab, tabRow, listArea, dialog);
        safeShowDialog(dialog);
        if (isTelevision() && dialog.getWindow() != null) {
            // TV: a smaller box in the middle of the screen
            int screenW = getResources().getDisplayMetrics().widthPixels;
            WindowManager.LayoutParams lp = dialog.getWindow().getAttributes();
            lp.width = Math.min(dp(440), (int) (screenW * 0.42f));
            lp.height = WindowManager.LayoutParams.WRAP_CONTENT;
            lp.gravity = Gravity.CENTER;
            dialog.getWindow().setAttributes(lp);
        }
    }

    private boolean settingsFocusTabNext = false;

    /** TV: highlight for the focused row/tab in the track popup. */
    private void applyTvRowFocus(View v, int normalColor) {
        if (!isTelevision()) return;
        GradientDrawable ring = new GradientDrawable();
        ring.setColor(Color.argb(60, 255, 255, 255));
        ring.setCornerRadius(dp(8));
        ring.setStroke(dp(2), Color.WHITE);
        android.graphics.drawable.StateListDrawable states = new android.graphics.drawable.StateListDrawable();
        states.addState(new int[]{android.R.attr.state_focused}, ring);
        states.addState(new int[]{}, new ColorDrawable(normalColor));
        v.setBackground(states);
    }

    private void renderSettingsTab(final int tab, final LinearLayout tabRow,
                                   final LinearLayout listArea, final AlertDialog dialog) {
        settingsTab = tab;

        tabRow.removeAllViews();
        String[] names = {"Video", "Audio", "Subtitle"};
        for (int i = 0; i < names.length; i++) {
            final int index = i;
            boolean selected = index == tab;
            TextView tabView = new TextView(this);
            tabView.setText(names[i]);
            tabView.setGravity(Gravity.CENTER);
            tabView.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 15);
            tabView.setPadding(0, dp(12), 0, dp(12));
            tabView.setTextColor(selected ? RasTheme.c(Color.WHITE) : RasTheme.c(Color.argb(160, 255, 255, 255)));
            tabView.setTypeface(null, selected ? Typeface.BOLD : Typeface.NORMAL);
            tabView.setBackgroundColor(selected ? RasTheme.c(Color.argb(70, 255, 255, 255)) : Color.TRANSPARENT);
            tabView.setFocusable(true);
            tabView.setClickable(true);
            tabView.setOnClickListener(v -> {
                settingsFocusTabNext = true;
                renderSettingsTab(index, tabRow, listArea, dialog);
            });
            applyTvRowFocus(tabView, selected ? RasTheme.c(Color.argb(70, 255, 255, 255)) : Color.TRANSPARENT);
            tabRow.addView(tabView, new LinearLayout.LayoutParams(0, -2, 1f));
        }

        listArea.removeAllViews();
        if (tab == 0) {
            buildVideoOptions(listArea, tabRow, dialog);
        } else if (tab == 1) {
            buildAudioOptions(listArea, tabRow, dialog);
        } else {
            buildSubtitleOptions(listArea, tabRow, dialog);
        }
        if (isTelevision()) {
            // The lists are rebuilt after every pick, so put the remote focus back on something visible
            final boolean focusTab = settingsFocusTabNext;
            settingsFocusTabNext = false;
            listArea.post(() -> {
                if (focusTab && tabRow.getChildCount() > tab) {
                    tabRow.getChildAt(tab).requestFocus();
                    return;
                }
                View pick = null;
                for (int i = 0; i < listArea.getChildCount(); i++) {
                    View c = listArea.getChildAt(i);
                    if (!c.isFocusable()) continue;
                    if (pick == null) pick = c;
                    if (c instanceof TextView && ((TextView) c).getText().toString().startsWith("\u25CF")) { pick = c; break; }
                }
                if (pick != null) pick.requestFocus();
                else if (tabRow.getChildCount() > tab) tabRow.getChildAt(tab).requestFocus();
            });
        }
    }

    private void addOptionRow(LinearLayout listArea, String label, boolean selected, Runnable onPick) {
        TextView row = new TextView(this);
        row.setText((selected ? "\u25CF  " : "\u25CB  ") + label);
        row.setTextColor(selected ? RasTheme.c(Color.WHITE) : RasTheme.c(Color.argb(200, 255, 255, 255)));
        row.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 15);
        row.setTypeface(null, selected ? Typeface.BOLD : Typeface.NORMAL);
        row.setPadding(dp(12), dp(12), dp(12), dp(12));
        row.setFocusable(true);
        row.setClickable(true);
        row.setOnClickListener(v -> onPick.run());
        applyTvRowFocus(row, Color.TRANSPARENT);
        listArea.addView(row, new LinearLayout.LayoutParams(-1, -2));
    }

    private void addInfoRow(LinearLayout listArea, String text) {
        TextView row = new TextView(this);
        row.setText(text);
        row.setTextColor(RasTheme.c(Color.argb(160, 255, 255, 255)));
        row.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 14);
        row.setPadding(dp(12), dp(12), dp(12), dp(12));
        listArea.addView(row, new LinearLayout.LayoutParams(-1, -2));
    }

    private void buildVideoOptions(final LinearLayout listArea, final LinearLayout tabRow, final AlertDialog dialog) {
        final TrackSelectionParameters params = player.getTrackSelectionParameters();
        final Tracks tracks = player.getCurrentTracks();

        boolean hasVideoOverride = false;
        for (Tracks.Group g : tracks.getGroups()) {
            if (g.getType() == C.TRACK_TYPE_VIDEO && params.overrides.containsKey(g.getMediaTrackGroup())) {
                hasVideoOverride = true;
            }
        }
        addOptionRow(listArea, "Auto", !hasVideoOverride, () -> {
            player.setTrackSelectionParameters(player.getTrackSelectionParameters().buildUpon()
                    .clearOverridesOfType(C.TRACK_TYPE_VIDEO)
                    .build());
            renderSettingsTab(0, tabRow, listArea, dialog);
        });

        int count = 0;
        for (Tracks.Group g : tracks.getGroups()) {
            if (g.getType() != C.TRACK_TYPE_VIDEO) continue;
            for (int i = 0; i < g.length; i++) {
                final Tracks.Group group = g;
                final int trackIndex = i;
                Format f = g.getTrackFormat(i);
                String label = (f.width > 0 && f.height > 0)
                        ? f.width + " \u00D7 " + f.height
                        : "Video track " + (count + 1);
                if (f.bitrate > 0) {
                    label += ", " + String.format(Locale.US, "%.2f Mbps", f.bitrate / 1_000_000f);
                }
                boolean selected = params.overrides.containsKey(g.getMediaTrackGroup())
                        && params.overrides.get(g.getMediaTrackGroup()).trackIndices.contains(i);
                addOptionRow(listArea, label, selected, () -> {
                    player.setTrackSelectionParameters(player.getTrackSelectionParameters().buildUpon()
                            .clearOverridesOfType(C.TRACK_TYPE_VIDEO)
                            .addOverride(new TrackSelectionOverride(group.getMediaTrackGroup(), trackIndex))
                            .build());
                    renderSettingsTab(0, tabRow, listArea, dialog);
                });
                count++;
            }
        }
        if (count == 0) {
            addInfoRow(listArea, "No video tracks found");
        }
    }

    private void buildAudioOptions(final LinearLayout listArea, final LinearLayout tabRow, final AlertDialog dialog) {
        final TrackSelectionParameters params = player.getTrackSelectionParameters();
        final Tracks tracks = player.getCurrentTracks();

        boolean hasAudioOverride = false;
        for (Tracks.Group g : tracks.getGroups()) {
            if (g.getType() == C.TRACK_TYPE_AUDIO && params.overrides.containsKey(g.getMediaTrackGroup())) {
                hasAudioOverride = true;
            }
        }
        addOptionRow(listArea, "Auto", !hasAudioOverride, () -> {
            player.setTrackSelectionParameters(player.getTrackSelectionParameters().buildUpon()
                    .clearOverridesOfType(C.TRACK_TYPE_AUDIO)
                    .setTrackTypeDisabled(C.TRACK_TYPE_AUDIO, false)
                    .build());
            renderSettingsTab(1, tabRow, listArea, dialog);
        });

        int count = 0;
        for (Tracks.Group g : tracks.getGroups()) {
            if (g.getType() != C.TRACK_TYPE_AUDIO) continue;
            for (int i = 0; i < g.length; i++) {
                final Tracks.Group group = g;
                final int trackIndex = i;
                Format f = g.getTrackFormat(i);
                String label = getTrackName(f);
                if (label == null || label.trim().isEmpty()) {
                    label = "Audio track " + (count + 1);
                }
                boolean selected = params.overrides.containsKey(g.getMediaTrackGroup())
                        && params.overrides.get(g.getMediaTrackGroup()).trackIndices.contains(i);
                addOptionRow(listArea, label, selected, () -> {
                    player.setTrackSelectionParameters(player.getTrackSelectionParameters().buildUpon()
                            .clearOverridesOfType(C.TRACK_TYPE_AUDIO)
                            .setTrackTypeDisabled(C.TRACK_TYPE_AUDIO, false)
                            .addOverride(new TrackSelectionOverride(group.getMediaTrackGroup(), trackIndex))
                            .build());
                    renderSettingsTab(1, tabRow, listArea, dialog);
                });
                count++;
            }
        }
        if (count == 0) {
            addInfoRow(listArea, "No audio tracks found");
        }
    }

    private void buildSubtitleOptions(final LinearLayout listArea, final LinearLayout tabRow, final AlertDialog dialog) {
        final TrackSelectionParameters params = player.getTrackSelectionParameters();
        final Tracks tracks = player.getCurrentTracks();

        boolean textOff = params.disabledTrackTypes.contains(C.TRACK_TYPE_TEXT);
        addOptionRow(listArea, "Off", textOff, () -> {
            player.setTrackSelectionParameters(player.getTrackSelectionParameters().buildUpon()
                    .clearOverridesOfType(C.TRACK_TYPE_TEXT)
                    .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
                    .build());
            renderSettingsTab(2, tabRow, listArea, dialog);
        });

        int count = 0;
        for (Tracks.Group g : tracks.getGroups()) {
            if (g.getType() != C.TRACK_TYPE_TEXT) continue;
            for (int i = 0; i < g.length; i++) {
                final Tracks.Group group = g;
                final int trackIndex = i;
                Format f = g.getTrackFormat(i);
                String label = getTrackName(f);
                if (label == null || label.trim().isEmpty()) {
                    label = "Subtitle track " + (count + 1);
                }
                boolean selected = !textOff
                        && params.overrides.containsKey(g.getMediaTrackGroup())
                        && params.overrides.get(g.getMediaTrackGroup()).trackIndices.contains(i);
                addOptionRow(listArea, label, selected, () -> {
                    player.setTrackSelectionParameters(player.getTrackSelectionParameters().buildUpon()
                            .clearOverridesOfType(C.TRACK_TYPE_TEXT)
                            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
                            .addOverride(new TrackSelectionOverride(group.getMediaTrackGroup(), trackIndex))
                            .build());
                    renderSettingsTab(2, tabRow, listArea, dialog);
                });
                count++;
            }
        }
        if (count == 0) {
            addInfoRow(listArea, "No subtitle tracks in this video");
        }
    }

    // ==========================================
    // SIDE MENU (opened from the header menu button)
    // ==========================================

    private void buildSideMenu(FrameLayout parent) {
        sideMenuOverlay = new FrameLayout(this);
        sideMenuOverlay.setBackgroundColor(RasTheme.c(Color.argb(150, 0, 0, 0)));
        sideMenuOverlay.setVisibility(View.GONE);
        sideMenuOverlay.setClickable(true);
        sideMenuOverlay.setOnClickListener(v -> closeSideMenu());

        // Drawer = fixed top part (header + social icons) + scrolling part below it
        sideMenuDrawer = new LinearLayout(this);
        sideMenuDrawer.setOrientation(LinearLayout.VERTICAL);
        sideMenuDrawer.setBackgroundColor(RasTheme.c(BG_COLOR));
        sideMenuDrawer.setClickable(true);
        sideMenuDrawer.setFocusable(true);
        sideMenuDrawer.setTranslationX(-dp(280));

        LinearLayout sideMenuTop = new LinearLayout(this);
        sideMenuTop.setOrientation(LinearLayout.VERTICAL);
        sideMenuTop.setPadding(dp(14), dp(36), dp(14), 0);
        sideMenuTop.setClickable(true);

        sideMenuScroll = new ScrollView(this);
        sideMenuScroll.setFillViewport(true);
        sideMenuScroll.setVerticalScrollBarEnabled(false);
        sideMenuScroll.setBackgroundColor(Color.TRANSPARENT);
        sideMenuScroll.setClickable(true);

        sideMenuPanel = new LinearLayout(this);
        sideMenuPanel.setOrientation(LinearLayout.VERTICAL);
        sideMenuPanel.setBackgroundColor(Color.TRANSPARENT);
        sideMenuPanel.setPadding(dp(14), 0, dp(14), dp(24));
        sideMenuPanel.setClickable(true);

        LinearLayout headerRow = new LinearLayout(this);
        headerRow.setOrientation(LinearLayout.HORIZONTAL);
        headerRow.setGravity(Gravity.CENTER_VERTICAL);
        headerRow.setPadding(0, 0, 0, dp(12));

        ImageView hideMenuBtn = new ImageView(this);
        hideMenuBtn.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        hideMenuBtn.setColorFilter(RasTheme.textOn(RasTheme.c(Color.argb(160, 35, 48, 67))));
        hideMenuBtn.setPadding(dp(7), dp(7), dp(7), dp(7));
        int hideResId = getResources().getIdentifier("ic_side_menu_hide", "drawable", getPackageName());
        if (hideResId != 0) {
            hideMenuBtn.setImageResource(hideResId);
        }
        hideMenuBtn.setContentDescription("Hide menu");
        hideMenuBtn.setFocusable(true);
        hideMenuBtn.setClickable(true);
        GradientDrawable hideBg = new GradientDrawable();
        hideBg.setColor(RasTheme.c(Color.argb(160, 35, 48, 67)));
        hideBg.setCornerRadius(dp(8));
        hideMenuBtn.setBackground(hideBg);
        hideMenuBtn.setOnClickListener(v -> closeSideMenu());
        LinearLayout.LayoutParams hideParams = new LinearLayout.LayoutParams(dp(34), dp(34));
        hideParams.rightMargin = dp(10);
        headerRow.addView(hideMenuBtn, hideParams);

        TextView header = new TextView(this);
        header.setText("RasVibe");
        header.setTextColor(RasTheme.c(Color.WHITE));
        header.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 20);
        header.setTypeface(null, Typeface.BOLD);
        headerRow.addView(header, new LinearLayout.LayoutParams(0, -2, 1f));
        sideMenuTop.addView(headerRow, new LinearLayout.LayoutParams(-1, -2));

        buildSocialMediaCard(sideMenuTop);

        TextView offlineSection = new TextView(this);
        offlineSection.setText("Others");
        offlineSection.setTextColor(RasTheme.c(Color.rgb(250, 204, 21)));
        offlineSection.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 13f);
        offlineSection.setTypeface(null, Typeface.BOLD);
        offlineSection.setPadding(dp(4), 0, 0, dp(6));
        sideMenuPanel.addView(offlineSection, new LinearLayout.LayoutParams(-1, -2));

        addSideMenuRow("Network Stream", () -> {
            closeSideMenu();
            showNetworkStreamPage();
        });

        addSideMenuRow("Downloads", () -> {
            closeSideMenu();
            showDownloadPage();
        });

        addSideMenuRow("Watch Video History", () -> {
            closeSideMenu();
            showWatchHistoryPage();
        });

        addSideMenuRow("⚙  Settings", () -> {
            closeSideMenu();
            showSettingsPage();
        });

        TextView appInfoSection = new TextView(this);
        appInfoSection.setText("About the App");
        appInfoSection.setTextColor(RasTheme.c(Color.rgb(250, 204, 21)));
        appInfoSection.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 13f);
        appInfoSection.setTypeface(null, Typeface.BOLD);
        appInfoSection.setPadding(dp(4), dp(14), 0, dp(6));
        sideMenuPanel.addView(appInfoSection, new LinearLayout.LayoutParams(-1, -2));

        addSideMenuRow("About RasVibe", () -> {
            closeSideMenu();
            showAboutDialog();
        });

        addSideMenuRow("Copyright & Disclaimer", () -> {
            closeSideMenu();
            showCopyrightDialog();
        });

        sideMenuScroll.addView(sideMenuPanel, new ScrollView.LayoutParams(dp(280), -2));
        sideMenuDrawer.addView(sideMenuTop, new LinearLayout.LayoutParams(-1, -2));
        sideMenuDrawer.addView(sideMenuScroll, new LinearLayout.LayoutParams(-1, 0, 1f));
        sideMenuOverlay.addView(sideMenuDrawer, new FrameLayout.LayoutParams(dp(280), -1, Gravity.START));
        parent.addView(sideMenuOverlay, new FrameLayout.LayoutParams(-1, -1));
        refreshSideMenuValues();
    }

    // ==========================================
    // LIGHT / DARK THEME CHOOSER (radio buttons under the social media icons)
    // ==========================================

    /** One theme choice drawn as a small card: icon on top, name below; the chosen card is highlighted. */
    private android.widget.RadioButton makeThemeCard(String icon, String label) {
        int accent = RasTheme.c(Color.rgb(56, 189, 248));
        int cardColor = RasTheme.c(Color.argb(180, 35, 48, 67));
        int normalText = RasTheme.c(Color.WHITE);

        android.widget.RadioButton rb = new android.widget.RadioButton(this);
        rb.setId(View.generateViewId());
        rb.setButtonDrawable(null);
        rb.setGravity(Gravity.CENTER);
        rb.setSingleLine(false);
        rb.setMaxLines(2);
        rb.setText(icon + "\n" + label);
        rb.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 12.5f);
        rb.setTypeface(null, Typeface.BOLD);
        rb.setLineSpacing(dp(2), 1f);
        rb.setPadding(dp(4), dp(6), dp(4), dp(6));
        rb.setTextColor(new ColorStateList(
                new int[][]{new int[]{android.R.attr.state_checked}, new int[]{}},
                new int[]{accent, normalText}));

        GradientDrawable on = new GradientDrawable();
        on.setCornerRadius(dp(12));
        on.setColor(Color.argb(55, Color.red(accent), Color.green(accent), Color.blue(accent)));
        on.setStroke(dp(2), accent);
        GradientDrawable off = new GradientDrawable();
        off.setCornerRadius(dp(12));
        off.setColor(cardColor);
        off.setStroke(Math.max(1, dp(1)), RasTheme.c(Color.argb(90, 148, 163, 184)));
        android.graphics.drawable.StateListDrawable bg = new android.graphics.drawable.StateListDrawable();
        bg.addState(new int[]{android.R.attr.state_checked}, on);
        bg.addState(new int[]{}, off);
        rb.setBackground(bg);
        return rb;
    }

    private void buildThemeChooser(LinearLayout parent) {
        TextView themeSection = new TextView(this);
        themeSection.setText("Theme");
        themeSection.setTextColor(RasTheme.c(Color.rgb(250, 204, 21)));
        themeSection.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 13f);
        themeSection.setTypeface(null, Typeface.BOLD);
        themeSection.setPadding(dp(4), dp(4), 0, dp(6));
        parent.addView(themeSection, new LinearLayout.LayoutParams(-1, -2));

        android.widget.RadioGroup group = new android.widget.RadioGroup(this);
        group.setOrientation(android.widget.RadioGroup.HORIZONTAL);
        group.setGravity(Gravity.CENTER_VERTICAL);

        android.widget.RadioButton lightRadio = makeThemeCard("☀", "Light");
        android.widget.RadioButton darkRadio = makeThemeCard("☾", "Dark");
        android.widget.RadioButton customRadio = makeThemeCard("🎨", "Custom");
        android.widget.RadioGroup.LayoutParams lpL = new android.widget.RadioGroup.LayoutParams(0, dp(66), 1f);
        lpL.rightMargin = dp(4);
        android.widget.RadioGroup.LayoutParams lpD = new android.widget.RadioGroup.LayoutParams(0, dp(66), 1f);
        lpD.leftMargin = dp(4);
        lpD.rightMargin = dp(4);
        android.widget.RadioGroup.LayoutParams lpC = new android.widget.RadioGroup.LayoutParams(0, dp(66), 1f);
        lpC.leftMargin = dp(4);
        group.addView(lightRadio, lpL);
        group.addView(darkRadio, lpD);
        group.addView(customRadio, lpC);

        final int lightId = lightRadio.getId();
        final int darkId = darkRadio.getId();
        final int customId = customRadio.getId();
        final boolean[] silent = {false};
        group.check(RasTheme.isCustom() ? customId : (RasTheme.isLight() ? lightId : darkId));
        group.setOnCheckedChangeListener((g, checkedId) -> {
            if (silent[0] || checkedId == customId) return; // custom opens its color popup on click
            boolean wantLight = checkedId == lightId;
            if (!RasTheme.isCustom() && wantLight == RasTheme.isLight()) return;
            RasTheme.setLight(MainActivity.this, wantLight);
            closeSideMenu();
            // Rebuild the screen so every menu, dialog and control picks up the new colors
            handler.postDelayed(() -> {
                if (isActivityAlive()) recreate();
            }, 250);
        });
        // Tapping "Custom" always opens the color popup (also to change an already chosen color)
        customRadio.setOnClickListener(v -> showCustomThemeDialog(() -> {
            // Cancelled: go back to the theme that is really in use
            silent[0] = true;
            group.check(RasTheme.isCustom() ? customId : (RasTheme.isLight() ? lightId : darkId));
            silent[0] = false;
        }));

        LinearLayout.LayoutParams groupParams = new LinearLayout.LayoutParams(-1, -2);
        groupParams.bottomMargin = dp(12);
        parent.addView(group, groupParams);
    }

    // ==========================================
    // FLOATING OVERLAY (RasVibe's own floating video window)
    // ==========================================

    private void buildFloatingOverlayToggle(LinearLayout parent) {
        TextView section = new TextView(this);
        section.setText("Floating Player (Floating Overlay)");
        section.setTextColor(RasTheme.c(Color.rgb(250, 204, 21)));
        section.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 13f);
        section.setTypeface(null, Typeface.BOLD);
        section.setPadding(dp(4), 0, 0, dp(6));
        parent.addView(section, new LinearLayout.LayoutParams(-1, -2));

        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(8), dp(2), dp(8), dp(6));
        GradientDrawable boxBg = new GradientDrawable();
        boxBg.setColor(RasTheme.c(Color.argb(180, 35, 48, 67)));
        boxBg.setCornerRadius(dp(9));
        box.setBackground(boxBg);

        ColorStateList radioTint = new ColorStateList(
                new int[][]{new int[]{android.R.attr.state_checked}, new int[]{}},
                new int[]{RasTheme.c(Color.rgb(56, 189, 248)), RasTheme.c(Color.rgb(148, 163, 184))}
        );
        floatingOverlayRadio = new android.widget.RadioButton(this);
        floatingOverlayRadio.setText("🪟 Overlay On");
        floatingOverlayRadio.setTextColor(RasTheme.c(Color.WHITE));
        floatingOverlayRadio.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 13f);
        floatingOverlayRadio.setButtonTintList(radioTint);
        floatingOverlayRadio.setChecked(floatingOverlayEnabled && canDrawOverlaysNow());
        floatingOverlayRadio.setOnClickListener(v -> {
            boolean want = !(floatingOverlayEnabled && canDrawOverlaysNow());
            setFloatingOverlayEnabled(want);
        });
        box.addView(floatingOverlayRadio, new LinearLayout.LayoutParams(-1, -2));

        TextView hint = new TextView(this);
        hint.setText("When on, leaving the app shows RasVibe's own floating player instead of Picture-in-Picture");
        hint.setTextColor(RasTheme.c(Color.rgb(148, 163, 184)));
        hint.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 11f);
        hint.setPadding(dp(4), 0, dp(4), 0);
        box.addView(hint, new LinearLayout.LayoutParams(-1, -2));

        LinearLayout.LayoutParams boxParams = new LinearLayout.LayoutParams(-1, -2);
        boxParams.bottomMargin = dp(12);
        parent.addView(box, boxParams);
    }

    private boolean canDrawOverlaysNow() {
        return Build.VERSION.SDK_INT < Build.VERSION_CODES.M || Settings.canDrawOverlays(this);
    }

    private boolean shouldUseFloatingOverlay() {
        if (isTelevision()) return false;
        return floatingOverlayEnabled && canDrawOverlaysNow();
    }

    private boolean isFloatingOverlayShowing() {
        return floatingOverlay != null && floatingOverlay.isShowing();
    }

    private void saveFloatingOverlayEnabled(boolean on) {
        floatingOverlayEnabled = on;
        getSharedPreferences("RasVibePrefs", MODE_PRIVATE)
                .edit()
                .putBoolean(PREF_SETTING_FLOATING_OVERLAY, on)
                .apply();
        if (floatingOverlayRadio != null) floatingOverlayRadio.setChecked(on && canDrawOverlaysNow());
        updatePipParams(); // Android 12+: turn the automatic PiP off/on to match
    }

    private void setFloatingOverlayEnabled(boolean on) {
        if (!on) {
            saveFloatingOverlayEnabled(false);
            toast("Floating player off, standard Picture-in-Picture will be used");
            return;
        }
        requestNotificationPermissionIfNeeded();
        if (canDrawOverlaysNow()) {
            saveFloatingOverlayEnabled(true);
            toast("Floating player on");
            return;
        }
        if (floatingOverlayRadio != null) floatingOverlayRadio.setChecked(false);
        new AlertDialog.Builder(this)
                .setTitle("Permission required")
                .setMessage("To show the floating player over other apps, allow \"Display over other apps\". On the next screen, turn on the switch for RasVibe and come back.")
                .setPositiveButton("Allow", (d, w) -> {
                    try {
                        floatingPermissionPending = true;
                        updatePipParams();
                        Intent i = new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                Uri.parse("package:" + getPackageName()));
                        startActivity(i);
                    } catch (Exception e) {
                        floatingPermissionPending = false;
                        updatePipParams();
                        toast("Could not open settings");
                    }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void onResumeFloatingOverlay() {
        if (floatingPermissionPending) {
            floatingPermissionPending = false;
            updatePipParams();
            // Restore normal layout in case going to Android settings disturbed views
            if (!isInPipMode() && !fullscreen && !isMiniPlayerActive) {
                if (topBarLayout != null && !isSearchOpen && !isTelevision() && topBarLayout.getVisibility() != View.VISIBLE) {
                    topBarLayout.setVisibility(View.VISIBLE);
                }
                if (inputScroll != null && inputScroll.getVisibility() != View.VISIBLE) {
                    inputScroll.setVisibility(View.VISIBLE);
                }
            }
            if (canDrawOverlaysNow()) {
                saveFloatingOverlayEnabled(true);
                toast("Floating player on");
            } else {
                saveFloatingOverlayEnabled(false);
                toast("Permission not granted, standard Picture-in-Picture will be used");
            }
        } else if (floatingOverlayRadio != null) {
            floatingOverlayRadio.setChecked(shouldUseFloatingOverlay());
        }
    }

    private boolean showFloatingOverlay() {
        if (player == null || playerView == null) return false;
        if (isFloatingOverlayShowing()) return true;
        try {
            if (floatingOverlay == null) {
                floatingOverlay = new FloatingPlayerOverlay(this, new FloatingPlayerOverlay.Callback() {
                    @Override
                    public void onOverlayClose() {
                        if (overlayFromInApp) {
                            // Same as closing the mini player: stop the video, no player stays open
                            overlayFromInApp = false;
                            dismissFloatingOverlay(true);
                            if (player != null) player.stop();
                            if (playerContainer != null) playerContainer.setVisibility(View.GONE);
                            try { syncEpisodesRowVisibility(); } catch (Throwable ignored) {}
                            updatePipParams();
                            return;
                        }
                        dismissFloatingOverlay(true);
                    }

                    @Override
                    public void onOverlayFullscreen() {
                        try {
                            Intent i = new Intent(MainActivity.this, MainActivity.class);
                            i.setAction(ACTION_OVERLAY_OPEN);
                            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK
                                    | Intent.FLAG_ACTIVITY_REORDER_TO_FRONT
                                    | Intent.FLAG_ACTIVITY_SINGLE_TOP);
                            startActivity(i);
                        } catch (Exception e) {
                            toast("Could not open the app");
                        }
                    }

                    @Override
                    public long seekStepMs() {
                        return seekStepMs;
                    }
                });
            }
            String t = playerOverlayTitle == null ? "" : playerOverlayTitle.replaceAll("\\s+", " ").trim();
            if (t.isEmpty()) t = "RasVibe";
            if (sideMenuOverlay != null) sideMenuOverlay.setVisibility(View.GONE);
            if (gestureHudCard != null) gestureHudCard.setVisibility(View.GONE);
            playerView.setPlayer(null);          // app view lets go of the video surface first
            floatingOverlay.show(player, t);     // floating window draws the video in its own rounded view
            FloatingPlayerService.start(this, t, player, floatingOverlay);
            return true;
        } catch (Throwable e) {
            try {
                if (floatingOverlay != null) floatingOverlay.hide();
            } catch (Throwable ignored) {}
            try {
                if (playerView != null) playerView.setPlayer(player);
            } catch (Throwable ignored) {}
            return false;
        }
    }

    private void dismissFloatingOverlay(boolean pausePlayback) {
        if (!isFloatingOverlayShowing()) return;
        if (pausePlayback && player != null) player.pause();
        floatingOverlay.hide();               // also releases the floating video surface
        try {
            if (playerView != null) playerView.setPlayer(player);
        } catch (Throwable ignored) {}
        FloatingPlayerService.stop(this);
        if (pausePlayback && btnPlayPause != null) btnPlayPause.setText("▶");
    }

    // ==========================================
    // CUSTOM COLOR THEME POPUP
    // ==========================================

    private static final int[] CUSTOM_THEME_PRESETS = {
            Color.rgb(56, 189, 248), Color.rgb(59, 130, 246), Color.rgb(99, 102, 241), Color.rgb(168, 85, 247),
            Color.rgb(236, 72, 153), Color.rgb(239, 68, 68), Color.rgb(249, 115, 22), Color.rgb(245, 158, 11),
            Color.rgb(132, 204, 22), Color.rgb(34, 197, 94), Color.rgb(20, 184, 166), Color.rgb(6, 182, 212),
            // deep colors
            Color.rgb(15, 23, 42), Color.rgb(30, 27, 75), Color.rgb(59, 7, 100), Color.rgb(80, 7, 36),
            Color.rgb(69, 10, 10), Color.rgb(6, 46, 34),
            // soft colors
            Color.rgb(224, 242, 254), Color.rgb(237, 233, 254), Color.rgb(252, 231, 243), Color.rgb(254, 243, 199),
            Color.rgb(220, 252, 231), Color.rgb(241, 245, 249)
    };

    private void showCustomThemeDialog(Runnable onCancel) {
        if (!isActivityAlive()) return;
        try {
            final Dialog dialog = new Dialog(this);
            dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
            final boolean[] applied = {false};
            final int[] sel = {RasTheme.getAccent()};
            final boolean[] syncing = {false};

            ScrollView scroll = new ScrollView(this);
            scroll.setFillViewport(true);

            LinearLayout root = new LinearLayout(this);
            root.setOrientation(LinearLayout.VERTICAL);
            root.setPadding(dp(20), dp(20), dp(20), dp(18));
            GradientDrawable rootBg = new GradientDrawable();
            rootBg.setColor(RasTheme.c(Color.rgb(15, 23, 42)));
            rootBg.setCornerRadius(dp(18));
            rootBg.setStroke(dp(1), RasTheme.c(Color.argb(60, 255, 255, 255)));
            root.setBackground(rootBg);

            TextView title = new TextView(this);
            title.setText("🎨 Custom Theme");
            title.setTextColor(RasTheme.c(Color.WHITE));
            title.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 19);
            title.setTypeface(null, Typeface.BOLD);
            root.addView(title);

            TextView sub = new TextView(this);
            sub.setText("The color you choose becomes the background of the whole app and its pages. Text and button colors adjust automatically.");
            sub.setTextColor(RasTheme.c(Color.rgb(148, 163, 184)));
            sub.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 12.5f);
            sub.setPadding(0, dp(4), 0, dp(12));
            root.addView(sub);

            // ---- live preview: a mini screen drawn with the chosen color ----
            final LinearLayout preview = new LinearLayout(this);
            preview.setOrientation(LinearLayout.VERTICAL);
            preview.setPadding(dp(12), dp(10), dp(12), dp(12));
            final GradientDrawable previewBg = new GradientDrawable();
            previewBg.setCornerRadius(dp(12));
            preview.setBackground(previewBg);

            LinearLayout previewTop = new LinearLayout(this);
            previewTop.setOrientation(LinearLayout.HORIZONTAL);
            previewTop.setGravity(Gravity.CENTER_VERTICAL);
            final View previewDot = new View(this);
            final GradientDrawable dotBg = new GradientDrawable();
            dotBg.setShape(GradientDrawable.OVAL);
            previewDot.setBackground(dotBg);
            previewTop.addView(previewDot, new LinearLayout.LayoutParams(dp(22), dp(22)));
            final TextView hexText = new TextView(this);
            hexText.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 13);
            hexText.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
            hexText.setPadding(dp(8), 0, dp(8), 0);
            previewTop.addView(hexText, new LinearLayout.LayoutParams(0, -2, 1f));
            final TextView previewTitle = new TextView(this);
            previewTitle.setText("Preview");
            previewTitle.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 12f);
            previewTitle.setTypeface(null, Typeface.BOLD);
            previewTop.addView(previewTitle);
            preview.addView(previewTop, new LinearLayout.LayoutParams(-1, -2));

            final LinearLayout previewCard = new LinearLayout(this);
            previewCard.setOrientation(LinearLayout.HORIZONTAL);
            previewCard.setGravity(Gravity.CENTER_VERTICAL);
            previewCard.setPadding(dp(10), dp(8), dp(10), dp(8));
            final GradientDrawable previewCardBg = new GradientDrawable();
            previewCardBg.setCornerRadius(dp(10));
            previewCard.setBackground(previewCardBg);
            LinearLayout previewTexts = new LinearLayout(this);
            previewTexts.setOrientation(LinearLayout.VERTICAL);
            final TextView previewCardTitle = new TextView(this);
            previewCardTitle.setText("Card text");
            previewCardTitle.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 13f);
            previewCardTitle.setTypeface(null, Typeface.BOLD);
            previewTexts.addView(previewCardTitle);
            final TextView previewCardSub = new TextView(this);
            previewCardSub.setText("Secondary text");
            previewCardSub.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 11.5f);
            previewTexts.addView(previewCardSub);
            previewCard.addView(previewTexts, new LinearLayout.LayoutParams(0, -2, 1f));
            final TextView sampleBtn = new TextView(this);
            sampleBtn.setText("Button");
            sampleBtn.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 12.5f);
            sampleBtn.setTypeface(null, Typeface.BOLD);
            sampleBtn.setPadding(dp(14), dp(7), dp(14), dp(7));
            final GradientDrawable sampleBg = new GradientDrawable();
            sampleBg.setCornerRadius(dp(9));
            sampleBtn.setBackground(sampleBg);
            previewCard.addView(sampleBtn);
            LinearLayout.LayoutParams previewCardP = new LinearLayout.LayoutParams(-1, -2);
            previewCardP.topMargin = dp(8);
            preview.addView(previewCard, previewCardP);
            root.addView(preview, new LinearLayout.LayoutParams(-1, -2));

            // ---- preset colors ----
            TextView presetLabel = new TextView(this);
            presetLabel.setText("Preset colors");
            presetLabel.setTextColor(RasTheme.c(Color.rgb(250, 204, 21)));
            presetLabel.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 13);
            presetLabel.setTypeface(null, Typeface.BOLD);
            presetLabel.setPadding(0, dp(14), 0, dp(8));
            root.addView(presetLabel);

            final java.util.List<View> swatches = new java.util.ArrayList<>();
            final java.util.List<GradientDrawable> swatchBgs = new java.util.ArrayList<>();
            final SeekBar hueBar = new SeekBar(this);
            final SeekBar satBar = new SeekBar(this);
            final SeekBar lightBar = new SeekBar(this);
            final GradientDrawable satTrack = new GradientDrawable();
            final GradientDrawable lightTrack = new GradientDrawable();
            final int ringColor = RasTheme.c(Color.WHITE);

            final Runnable refresh = () -> {
                int c = sel[0];
                int[] pal = RasTheme.previewPalette(c);
                previewBg.setColor(pal[0]);
                previewBg.setStroke(dp(1), RasTheme.c(Color.argb(60, 255, 255, 255)));
                dotBg.setColor(c);
                dotBg.setStroke(dp(2), pal[2]);
                hexText.setText(String.format("#%06X", c & 0xFFFFFF));
                hexText.setTextColor(pal[2]);
                previewTitle.setTextColor(pal[3]);
                previewCardBg.setColor(pal[1]);
                previewCardTitle.setTextColor(pal[2]);
                previewCardSub.setTextColor(pal[3]);
                sampleBg.setColor(pal[4]);
                sampleBtn.setTextColor(pal[5]);
                float[] l = new float[3];
                androidx.core.graphics.ColorUtils.colorToHSL(c, l);
                for (int i = 0; i < swatches.size(); i++) {
                    boolean on = CUSTOM_THEME_PRESETS[i] == c;
                    swatchBgs.get(i).setStroke(dp(on ? 3 : 1), on ? ringColor : RasTheme.c(Color.argb(50, 255, 255, 255)));
                }
                satTrack.setColors(new int[]{
                        androidx.core.graphics.ColorUtils.HSLToColor(new float[]{l[0], 0f, 0.55f}),
                        androidx.core.graphics.ColorUtils.HSLToColor(new float[]{l[0], 1f, 0.55f})});
                lightTrack.setColors(new int[]{
                        Color.BLACK,
                        androidx.core.graphics.ColorUtils.HSLToColor(new float[]{l[0], l[1], 0.5f}),
                        Color.WHITE});
                syncing[0] = true;
                hueBar.setProgress(Math.round(l[0]));
                satBar.setProgress(Math.round(l[1] * 100));
                lightBar.setProgress(Math.round(l[2] * 100));
                syncing[0] = false;
            };

            for (int rowIndex = 0; rowIndex < CUSTOM_THEME_PRESETS.length / 6; rowIndex++) {
                LinearLayout row = new LinearLayout(this);
                row.setOrientation(LinearLayout.HORIZONTAL);
                row.setGravity(Gravity.CENTER);
                for (int k = 0; k < 6; k++) {
                    final int color = CUSTOM_THEME_PRESETS[rowIndex * 6 + k];
                    FrameLayout cell = new FrameLayout(this);
                    View sw = new View(this);
                    GradientDrawable swBg = new GradientDrawable();
                    swBg.setShape(GradientDrawable.OVAL);
                    swBg.setColor(color);
                    sw.setBackground(swBg);
                    sw.setClickable(true);
                    sw.setFocusable(true);
                    sw.setOnClickListener(v -> {
                        sel[0] = color;
                        refresh.run();
                    });
                    cell.addView(sw, new FrameLayout.LayoutParams(dp(34), dp(34), Gravity.CENTER));
                    swatches.add(sw);
                    swatchBgs.add(swBg);
                    row.addView(cell, new LinearLayout.LayoutParams(0, dp(44), 1f));
                }
                root.addView(row, new LinearLayout.LayoutParams(-1, -2));
            }

            // ---- free color picker: hue + intensity ----
            TextView pickLabel = new TextView(this);
            pickLabel.setText("Make your own color");
            pickLabel.setTextColor(RasTheme.c(Color.rgb(250, 204, 21)));
            pickLabel.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 13);
            pickLabel.setTypeface(null, Typeface.BOLD);
            pickLabel.setPadding(0, dp(12), 0, dp(4));
            root.addView(pickLabel);

            int[] rainbow = new int[13];
            for (int i = 0; i < 13; i++) {
                rainbow[i] = androidx.core.graphics.ColorUtils.HSLToColor(new float[]{Math.min(360f, i * 30f) % 360f, 0.9f, 0.55f});
            }
            rainbow[12] = rainbow[0];
            GradientDrawable hueTrack = new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, rainbow);
            satTrack.setOrientation(GradientDrawable.Orientation.LEFT_RIGHT);
            lightTrack.setOrientation(GradientDrawable.Orientation.LEFT_RIGHT);

            hueBar.setMax(359);
            satBar.setMax(100);
            lightBar.setMax(100);
            ColorStateList thumbTint = ColorStateList.valueOf(RasTheme.c(Color.WHITE));
            root.addView(makeColorSlider("Hue", hueBar, hueTrack, thumbTint), new LinearLayout.LayoutParams(-1, -2));
            root.addView(makeColorSlider("Saturation", satBar, satTrack, thumbTint), new LinearLayout.LayoutParams(-1, -2));
            root.addView(makeColorSlider("Lightness", lightBar, lightTrack, thumbTint), new LinearLayout.LayoutParams(-1, -2));

            SeekBar.OnSeekBarChangeListener sliderListener = new SeekBar.OnSeekBarChangeListener() {
                @Override
                public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                    if (syncing[0] || !fromUser) return;
                    sel[0] = androidx.core.graphics.ColorUtils.HSLToColor(new float[]{
                            hueBar.getProgress(), satBar.getProgress() / 100f,
                            Math.max(0.03f, Math.min(0.97f, lightBar.getProgress() / 100f))});
                    refresh.run();
                }
                @Override public void onStartTrackingTouch(SeekBar seekBar) {}
                @Override public void onStopTrackingTouch(SeekBar seekBar) {}
            };
            hueBar.setOnSeekBarChangeListener(sliderListener);
            satBar.setOnSeekBarChangeListener(sliderListener);
            lightBar.setOnSeekBarChangeListener(sliderListener);

            // ---- buttons ----
            LinearLayout buttons = new LinearLayout(this);
            buttons.setOrientation(LinearLayout.HORIZONTAL);
            LinearLayout.LayoutParams buttonsP = new LinearLayout.LayoutParams(-1, -2);
            buttonsP.topMargin = dp(18);

            TextView cancelBtn = new TextView(this);
            cancelBtn.setText("Cancel");
            cancelBtn.setTextColor(RasTheme.c(Color.rgb(203, 213, 225)));
            cancelBtn.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 14);
            cancelBtn.setTypeface(null, Typeface.BOLD);
            cancelBtn.setGravity(Gravity.CENTER);
            cancelBtn.setPadding(0, dp(12), 0, dp(12));
            GradientDrawable cancelBg = new GradientDrawable();
            cancelBg.setColor(RasTheme.c(Color.argb(180, 35, 48, 67)));
            cancelBg.setCornerRadius(dp(10));
            cancelBtn.setBackground(cancelBg);
            cancelBtn.setOnClickListener(v -> dialog.dismiss());
            LinearLayout.LayoutParams cancelP = new LinearLayout.LayoutParams(0, -2, 1f);
            cancelP.rightMargin = dp(10);
            buttons.addView(cancelBtn, cancelP);

            TextView applyBtn = new TextView(this);
            applyBtn.setText("Apply");
            applyBtn.setTextColor(RasTheme.textOn(RasTheme.c(Color.rgb(56, 189, 248))));
            applyBtn.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 14);
            applyBtn.setTypeface(null, Typeface.BOLD);
            applyBtn.setGravity(Gravity.CENTER);
            applyBtn.setPadding(0, dp(12), 0, dp(12));
            GradientDrawable applyBg = new GradientDrawable();
            applyBg.setColor(RasTheme.c(Color.rgb(56, 189, 248)));
            applyBg.setCornerRadius(dp(10));
            applyBtn.setBackground(applyBg);
            applyBtn.setOnClickListener(v -> {
                applied[0] = true;
                RasTheme.setCustom(MainActivity.this, sel[0]);
                dialog.dismiss();
                closeSideMenu();
                handler.postDelayed(() -> {
                    if (isActivityAlive()) recreate();
                }, 250);
            });
            buttons.addView(applyBtn, new LinearLayout.LayoutParams(0, -2, 1.4f));
            root.addView(buttons, buttonsP);

            dialog.setOnDismissListener(d -> {
                if (!applied[0] && onCancel != null) onCancel.run();
            });

            refresh.run();
            scroll.addView(root);
            dialog.setContentView(scroll);
            if (dialog.getWindow() != null) {
                dialog.getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
                int screenWidth = getResources().getDisplayMetrics().widthPixels;
                int dialogWidth = Math.min(dp(420), (int) (screenWidth * 0.92));
                dialog.getWindow().setLayout(dialogWidth, ViewGroup.LayoutParams.WRAP_CONTENT);
            }
            dialog.show();
        } catch (Exception e) {
            if (onCancel != null) onCancel.run();
        }
    }

    /** A slider drawn over a colored track (used by the custom theme color picker). */
    private View makeColorSlider(String label, SeekBar bar, GradientDrawable track, ColorStateList thumbTint) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, dp(4), 0, dp(4));

        TextView name = new TextView(this);
        name.setText(label);
        name.setTextColor(RasTheme.c(Color.rgb(203, 213, 225)));
        name.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 12.5f);
        row.addView(name, new LinearLayout.LayoutParams(dp(52), -2));

        FrameLayout frame = new FrameLayout(this);
        View trackView = new View(this);
        track.setCornerRadius(dp(6));
        trackView.setBackground(track);
        FrameLayout.LayoutParams trackP = new FrameLayout.LayoutParams(-1, dp(12), Gravity.CENTER_VERTICAL);
        trackP.leftMargin = dp(14);
        trackP.rightMargin = dp(14);
        frame.addView(trackView, trackP);

        bar.setProgressDrawable(new ColorDrawable(Color.TRANSPARENT));
        bar.setThumbTintList(thumbTint);
        bar.setPadding(dp(14), 0, dp(14), 0);
        frame.addView(bar, new FrameLayout.LayoutParams(-1, dp(36), Gravity.CENTER_VERTICAL));
        row.addView(frame, new LinearLayout.LayoutParams(0, dp(36), 1f));
        return row;
    }

    private TextView addSideMenuRow(String label, Runnable action) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(12), dp(7), dp(12), dp(7));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(RasTheme.c(Color.argb(180, 35, 48, 67)));
        bg.setCornerRadius(dp(9));
        row.setBackground(bg);
        row.setFocusable(true);
        row.setClickable(true);
        row.setOnFocusChangeListener((v, hasFocus) -> {
            if (hasFocus) {
                GradientDrawable focusedBg = new GradientDrawable();
                focusedBg.setColor(RasTheme.c(Color.argb(255, 37, 99, 235)));
                focusedBg.setCornerRadius(dp(9));
                focusedBg.setStroke(dp(2), Color.WHITE);
                v.setBackground(focusedBg);
                v.setScaleX(1.02f);
                v.setScaleY(1.02f);
            } else {
                GradientDrawable normalBg = new GradientDrawable();
                normalBg.setColor(RasTheme.c(Color.argb(180, 35, 48, 67)));
                normalBg.setCornerRadius(dp(9));
                v.setBackground(normalBg);
                v.setScaleX(1.0f);
                v.setScaleY(1.0f);
            }
        });

        TextView labelView = new TextView(this);
        labelView.setText(label);
        labelView.setTextColor(RasTheme.c(Color.WHITE));
        labelView.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 13f);
        row.addView(labelView, new LinearLayout.LayoutParams(0, -2, 1f));

        TextView value = new TextView(this);
        value.setTextColor(RasTheme.c(Color.rgb(255, 210, 90)));
        value.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 12f);
        value.setTypeface(null, Typeface.BOLD);
        row.addView(value, new LinearLayout.LayoutParams(-2, -2));

        row.setOnClickListener(v -> action.run());

        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
        params.bottomMargin = dp(6);
        (menuRowTarget != null ? menuRowTarget : sideMenuPanel).addView(row, params);
        return value;
    }

    // ==========================================
    // SETTINGS PAGE (one place for every player / floating view option)
    // ==========================================

    private static final String[] ORIENTATION_LABELS = {"Auto landscape", "Landscape (fixed)", "Auto rotate"};
    private static final String[] FLOAT_SIZE_LABELS = {"Small", "Medium", "Large"};
    private static final String[] FLOAT_POSITION_LABELS = {"Bottom center", "Top left", "Top right", "Bottom left", "Bottom right"};
    private static final float[] SPEED_VALUES = {0.5f, 0.75f, 1f, 1.25f, 1.5f, 1.75f, 2f};

    private static int clampIndex(int i, int len, int fallback) {
        return (i >= 0 && i < len) ? i : fallback;
    }

    private String speedLabel(float v) {
        if (Math.abs(v - Math.round(v)) < 0.001f) return Math.round(v) + "x";
        return String.valueOf(v).replaceAll("0+$", "") + "x";
    }

    private int fullscreenOrientation() {
        if (fullscreenOrientationMode == 1) return ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE;
        if (fullscreenOrientationMode == 2) return ActivityInfo.SCREEN_ORIENTATION_FULL_SENSOR;
        return ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE;
    }

    private boolean isSwipeZoneEnabled(int zone) {
        if (zone == ZONE_VOLUME) return swipeVolumeEnabled;
        return swipeBrightnessEnabled;   // screen brightness and video brightness
    }

    /** Default speed and subtitle choice for every newly started video. */
    private void applyPlaybackDefaults() {
        if (player == null) return;
        try {
            player.setPlaybackSpeed(defaultPlaybackSpeed > 0f ? defaultPlaybackSpeed : 1f);
        } catch (Throwable ignored) {}
        try {
            player.setTrackSelectionParameters(player.getTrackSelectionParameters().buildUpon()
                    .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, !subtitlesDefaultOn)
                    .build());
        } catch (Throwable ignored) {}
    }

    // ---------- Phase 2 settings helpers ----------
    private static final int[] SEEK_STEP_SECONDS = {5, 10, 15, 20, 30, 60};
    private static final String[] SWIPE_RANGE_LABELS = {"1 min", "2 min", "3 min", "5 min", "10 min"};
    private static final long[] SWIPE_RANGE_MS = {60000L, SEEK_SWIPE_FULL_WIDTH_MS, 180000L, 300000L, 600000L};
    private static final String[] MAX_BOOST_LABELS = {"Off (100%)", "150%", "200%"};
    private static final int[] MAX_BOOST_VALUES = {0, 50, 100};
    private static final String[] USER_AGENT_LABELS = {"Default (player)", "Chrome (Android)", "Chrome (Desktop)", "VLC", "Custom…"};
    private static final String[] USER_AGENT_SHORT = {"Default", "Chrome Android", "Chrome Desktop", "VLC", "Custom"};
    private static final String[] USER_AGENT_VALUES = {
            null,
            "Mozilla/5.0 (Linux; Android 13; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Mobile Safari/537.36",
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36",
            "VLC/3.0.20 LibVLC/3.0.20",
            null
    };
    private static final int[] TIMEOUT_SECONDS = {8, 15, 30, 60};
    private static final String[] BUFFER_LABELS = {"Low (fast start, less data)", "Normal", "High (smoother on slow net)"};
    private static final String[] BUFFER_SHORT = {"Low", "Normal", "High"};
    private static final String[] DECODER_LABELS = {"Hardware first, FFmpeg fallback", "FFmpeg first", "Hardware only (no FFmpeg)"};
    private static final String[] DECODER_SHORT = {"Hardware + FFmpeg", "FFmpeg first", "Hardware only"};
    private static final int[] DL_PARALLEL_VALUES = {1, 2, 3, 5};

    private int maxBoostPercent() {
        return MAX_BOOST_VALUES[clampIndex(maxBoostIndex, MAX_BOOST_VALUES.length, 2)];
    }

    private void applySeekButtonsVisibility() {
        int vis = showSeekButtons ? View.VISIBLE : View.GONE;
        if (rewindButtonView != null) rewindButtonView.setVisibility(vis);
        if (forwardButtonView != null) forwardButtonView.setVisibility(vis);
    }

    private String effectiveUserAgent() {
        int i = clampIndex(userAgentIndex, USER_AGENT_VALUES.length, 0);
        if (i == USER_AGENT_LABELS.length - 1) {
            String c = customUserAgent == null ? "" : customUserAgent.trim();
            return c.isEmpty() ? null : c;
        }
        return USER_AGENT_VALUES[i];
    }

    private static boolean hasHeaderIgnoreCase(Map<String, String> headers, String name) {
        if (headers == null) return false;
        for (String k : headers.keySet()) {
            if (k != null && k.trim().equalsIgnoreCase(name)) return true;
        }
        return false;
    }

    private void askCustomUserAgent() {
        if (!isActivityAlive()) return;
        final EditText input = new EditText(this);
        input.setSingleLine(true);
        input.setHint("Mozilla/5.0 ...");
        input.setText(customUserAgent);
        int pad = dp(16);
        input.setPadding(pad, pad / 2, pad, pad / 2);
        try {
            new AlertDialog.Builder(this)
                    .setTitle("Custom User-Agent")
                    .setView(input)
                    .setPositiveButton("Save", (d, w) -> {
                        String v = input.getText() == null ? "" : input.getText().toString().trim();
                        if (v.isEmpty()) {
                            toast("User-Agent is empty, kept Default");
                            userAgentIndex = 0;
                        } else {
                            customUserAgent = v;
                            userAgentIndex = USER_AGENT_LABELS.length - 1;
                        }
                        getSharedPreferences("RasVibePrefs", MODE_PRIVATE).edit()
                                .putString(PREF_SETTING_CUSTOM_UA, customUserAgent)
                                .putInt(PREF_SETTING_USER_AGENT, userAgentIndex)
                                .apply();
                        refreshSideMenuValues();
                    })
                    .setNegativeButton("Cancel", null)
                    .show();
        } catch (Exception ignored) {}
    }

    private int decoderExtensionMode() {
        if (decoderModeIndex == 1) return DefaultRenderersFactory.EXTENSION_RENDERER_MODE_PREFER;
        if (decoderModeIndex == 2) return DefaultRenderersFactory.EXTENSION_RENDERER_MODE_OFF;
        return DefaultRenderersFactory.EXTENSION_RENDERER_MODE_ON;
    }

    private DefaultLoadControl buildLoadControl() {
        if (bufferModeIndex == 0) {
            return new DefaultLoadControl.Builder()
                    .setBufferDurationsMs(15000, 30000, 1000, 2000)
                    .build();
        }
        if (bufferModeIndex == 2) {
            return new DefaultLoadControl.Builder()
                    .setBufferDurationsMs(60000, 180000, 2500, 5000)
                    .build();
        }
        return new DefaultLoadControl.Builder().build();
    }

    /** Buffer and decoder are fixed when the player is created, so the app restarts to use them. */
    private void askRestartForPlayerSetting() {
        if (!isActivityAlive()) return;
        try {
            new AlertDialog.Builder(this)
                    .setTitle("Setting saved")
                    .setMessage("The app needs to restart for this change to take effect. Restart now?")
                    .setPositiveButton("Restart now", (d, w) -> restartApp())
                    .setNegativeButton("Later", null)
                    .show();
        } catch (Exception ignored) {}
    }

    private void restartApp() {
        try {
            Intent launch = getPackageManager().getLaunchIntentForPackage(getPackageName());
            if (launch == null || launch.getComponent() == null) {
                toast("Close the app and open it again");
                return;
            }
            try { if (player != null) player.pause(); } catch (Throwable ignored) {}
            Intent restart = Intent.makeRestartActivityTask(launch.getComponent());
            startActivity(restart);
            finishAffinity();
            Runtime.getRuntime().exit(0);
        } catch (Throwable e) {
            toast("Close the app and open it again");
        }
    }

    /** Player PiP button: floating window when it is switched on and allowed, otherwise Android PiP. */
    private void onPipButtonPressed() {
        if (floatingOverlayEnabled) {
            if (!canDrawOverlaysNow()) {
                // Switched on in Settings but the permission was taken away: ask for it again
                setFloatingOverlayEnabled(true);
                return;
            }
            if (player == null || player.getMediaItemCount() == 0) {
                toast("Play a video first");
                return;
            }
            if (isFloatingOverlayShowing()) return;
            if (enterFloatingInsteadOfMini()) return;
        }
        enterPictureInPicture(true);
    }

    private void putSettingBoolean(String key, boolean value) {
        getSharedPreferences("RasVibePrefs", MODE_PRIVATE).edit().putBoolean(key, value).apply();
    }

    private void putSettingInt(String key, int value) {
        getSharedPreferences("RasVibePrefs", MODE_PRIVATE).edit().putInt(key, value).apply();
    }

    private interface OptionPicked {
        void onPicked(int index);
    }

    private void chooseSettingOption(String title, String[] labels, int checked, OptionPicked picked) {
        if (!isActivityAlive()) return;
        try {
            new AlertDialog.Builder(this)
                    .setTitle(title)
                    .setSingleChoiceItems(labels, checked, (dialog, which) -> {
                        dialog.dismiss();
                        picked.onPicked(which);
                        refreshSideMenuValues();
                    })
                    .setNegativeButton("Cancel", null)
                    .show();
        } catch (Exception ignored) {}
    }

    private void addSettingsSection(LinearLayout parent, String text) {
        TextView section = new TextView(this);
        section.setText(text);
        section.setTextColor(RasTheme.c(Color.rgb(250, 204, 21)));
        section.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 13f);
        section.setTypeface(null, Typeface.BOLD);
        section.setPadding(dp(4), dp(12), 0, dp(6));
        parent.addView(section, new LinearLayout.LayoutParams(-1, -2));
    }

    private boolean isSettingsPageShowing() {
        return settingsPageOverlay != null && settingsPageOverlay.getVisibility() == View.VISIBLE;
    }


    // ==========================================
    // REMOTE (D-PAD) FOCUS RING for native pages
    // ==========================================
    /** Makes every clickable view under root reachable by the remote and draws a ring on the focused one. */
    private void applyRemoteFocusRing(View root) {
        if (root == null) return;
        if (root instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) root;
            for (int i = 0; i < g.getChildCount(); i++) applyRemoteFocusRing(g.getChildAt(i));
        }
        if (root == settingsPageOverlay || root == sideMenuOverlay) return;
        // The video area itself is clickable (tap = show controls); a ring there drew a white frame round the video
        if (root == playerContainer || root == playerView || root == customControlsOverlay) return;
        // A panel that holds buttons (player control bar, side menu sections, scroll areas) is never a remote stop:
        // otherwise the remote could land on the whole panel and the ring covered all of it
        // (a card with its own click action outside the player, like a download card, stays a stop)
        if (root instanceof ViewGroup && hasClickableChild((ViewGroup) root)) {
            // A list card that has its own action AND buttons inside (Favorites, Downloads, History):
            // the remote can never step from a focused card to a button inside it, so the card itself
            // stops being a stop and its main text area takes over the card's action
            if (root.hasOnClickListeners() && !isInside(root, playerContainer)) {
                View main = promoteCardMainArea((ViewGroup) root);
                if (main != null) applyRemoteFocusRing(main);
            }
            root.setFocusable(false);
            root.setForeground(null);
            return;
        }
        if (root.isClickable() && !(root instanceof EditText)) {
            root.setFocusable(true);
            if (root.getForeground() == null) {
                GradientDrawable ring = new GradientDrawable();
                ring.setColor(Color.argb(40, 255, 255, 255));
                ring.setCornerRadius(dp(10));
                ring.setStroke(dp(3), Color.WHITE);
                android.graphics.drawable.StateListDrawable states = new android.graphics.drawable.StateListDrawable();
                states.addState(new int[]{android.R.attr.state_focused}, ring);
                states.addState(new int[]{}, new ColorDrawable(Color.TRANSPARENT));
                root.setForeground(states);
            }
        }
    }

    private final java.util.Map<View, Boolean> promotedCardMain = new java.util.WeakHashMap<>();

    /** Picks the card's main (non-button) child, makes it clickable with the card's action. */
    private View promoteCardMainArea(ViewGroup card) {
        View pick = null;
        for (int i = 0; i < card.getChildCount(); i++) {
            View c = card.getChildAt(i);
            if (promotedCardMain.containsKey(c)) return c;
            if (c.getVisibility() != View.VISIBLE || c.isClickable()) continue;
            if (c instanceof ViewGroup && hasClickableChild((ViewGroup) c)) continue;
            ViewGroup.LayoutParams lp = c.getLayoutParams();
            boolean weighted = lp instanceof LinearLayout.LayoutParams && ((LinearLayout.LayoutParams) lp).weight > 0;
            if (pick == null || weighted) pick = c;
            if (weighted) break;
        }
        if (pick == null) return null;
        final View cardRef = card;
        promotedCardMain.put(pick, Boolean.TRUE);
        pick.setClickable(true);
        pick.setOnClickListener(v -> cardRef.performClick());
        return pick;
    }

    private static boolean hasClickableChild(ViewGroup g) {
        for (int i = 0; i < g.getChildCount(); i++) {
            View c = g.getChildAt(i);
            if (c.isClickable() || c instanceof EditText || c instanceof android.widget.SeekBar) return true;
            if (c instanceof ViewGroup && hasClickableChild((ViewGroup) c)) return true;
        }
        return false;
    }

    /** TV: the native page currently on top (same order as Back closes them), or null. */
    private View tvTopNativePage() {
        View[] pages = {settingsPageOverlay, watchHistoryOverlay, networkStreamHistoryOverlay, networkStreamOverlay,
                offlineChoiceOverlay, downloadPageOverlay, favoritePageOverlay};
        for (View p : pages) {
            if (p != null && p.getVisibility() == View.VISIBLE && p.isShown()) return p;
        }
        return null;
    }

    /** TV native pages and side menu: the remote's arrows move to the nearest button on screen in that
     *  direction, always inside the page on top. Android's own focus search could stop on a whole card,
     *  get stuck in the scroll list, or jump to the Home page behind, so the page does it itself.
     *  Returns true when the key was handled (also its key-up). */
    private boolean tvHandleArrow(View root, View from, KeyEvent event) {
        int k = event.getKeyCode();
        if (k != KeyEvent.KEYCODE_DPAD_UP && k != KeyEvent.KEYCODE_DPAD_DOWN
                && k != KeyEvent.KEYCODE_DPAD_LEFT && k != KeyEvent.KEYCODE_DPAD_RIGHT) return false;
        boolean horizontal = k == KeyEvent.KEYCODE_DPAD_LEFT || k == KeyEvent.KEYCODE_DPAD_RIGHT;
        // Text boxes and sliders keep Left/Right for the cursor / value
        if (horizontal && (from instanceof EditText || from instanceof android.widget.SeekBar)) return false;
        if (event.getAction() != KeyEvent.ACTION_DOWN) return true;
        View next = tvFindNext(root, from, k);
        if (next != null) next.requestFocus();
        return true;
    }

    private View tvFindNext(View root, View from, int key) {
        int[] loc = new int[2];
        from.getLocationOnScreen(loc);
        int fl = loc[0], ft = loc[1], fr = fl + from.getWidth(), fb = ft + from.getHeight();
        float cx = (fl + fr) / 2f, cy = (ft + fb) / 2f;
        View best = null;
        double bestScore = Double.MAX_VALUE;
        for (View v : root.getFocusables(View.FOCUS_DOWN)) {
            if (v == from || v == root || !v.isShown() || !v.isEnabled() || v.getWidth() == 0 || v.getHeight() == 0) continue;
            // A view that holds the current one (or sits inside it) is never the next stop
            if (isInside(from, v) || isInside(v, from)) continue;
            v.getLocationOnScreen(loc);
            int l = loc[0], t = loc[1], r = l + v.getWidth(), b = t + v.getHeight();
            float vx = (l + r) / 2f, vy = (t + b) / 2f;
            double major, gap, off;
            switch (key) {
                case KeyEvent.KEYCODE_DPAD_DOWN:
                    if (vy <= cy + 2 || t < cy) continue;
                    major = Math.max(0, t - fb); gap = Math.max(0, Math.max(l - fr, fl - r)); off = Math.abs(vx - cx);
                    break;
                case KeyEvent.KEYCODE_DPAD_UP:
                    if (vy >= cy - 2 || b > cy) continue;
                    major = Math.max(0, ft - b); gap = Math.max(0, Math.max(l - fr, fl - r)); off = Math.abs(vx - cx);
                    break;
                case KeyEvent.KEYCODE_DPAD_RIGHT:
                    if (vx <= cx + 2 || l < cx) continue;
                    major = Math.max(0, l - fr); gap = Math.max(0, Math.max(t - fb, ft - b)); off = Math.abs(vy - cy);
                    break;
                default:
                    if (vx >= cx - 2 || r > cx) continue;
                    major = Math.max(0, fl - r); gap = Math.max(0, Math.max(t - fb, ft - b)); off = Math.abs(vy - cy);
                    break;
            }
            // Left/Right stays in the same row: a button in another row is only taken by Up/Down
            if ((key == KeyEvent.KEYCODE_DPAD_LEFT || key == KeyEvent.KEYCODE_DPAD_RIGHT) && gap > 0) continue;
            double score = major + gap * 4 + off * 0.05;
            if (score < bestScore) { bestScore = score; best = v; }
        }
        return best;
    }

    /** TV: focus the first item of a page's list (Favorites / Downloads), else its first button. */
    private void focusFirstNow(View page) {
        View list = page == favoritePageOverlay ? favoriteListContainer
                : page == downloadPageOverlay ? downloadListContainer : null;
        if (list != null && list.isShown()) {
            for (View v : list.getFocusables(View.FOCUS_DOWN)) {
                if (v != list && v.isShown()) { v.requestFocus(); return; }
            }
        }
        for (View v : page.getFocusables(View.FOCUS_DOWN)) {
            if (v != page && v.isShown()) { v.requestFocus(); return; }
        }
    }

    private void focusFirstIn(View root) {
        if (root == null) return;
        root.post(() -> {
            View first = root.focusSearch(View.FOCUS_DOWN);
            ArrayList<View> list = root.getFocusables(View.FOCUS_DOWN);
            for (View v : list) {
                if (v != root && v.isShown()) { v.requestFocus(); return; }
            }
            if (first != null) first.requestFocus();
        });
    }


    // ==========================================
    // ANDROID TV: Favorites & Downloads bridge for the TV page
    // ==========================================
    private void evalOnTvPage(String js) {
        if (eventWebView == null || js == null) return;
        try { eventWebView.evaluateJavascript(js, null); } catch (Throwable ignored) {}
    }

    private void pushFavoritesToTvPage() {
        String json = getSharedPreferences(PREFS_FAVORITES, MODE_PRIVATE).getString(KEY_FAVORITES_DATA, "[]");
        try { new JSONArray(json); } catch (Exception e) { json = "[]"; }
        evalOnTvPage("window.tvReceiveFavorites && window.tvReceiveFavorites(" + json + ");");
    }

    private static String tvStateName(Download d) {
        switch (d.state) {
            case Download.STATE_COMPLETED: return "completed";
            case Download.STATE_DOWNLOADING: return "downloading";
            case Download.STATE_QUEUED: return "queued";
            case Download.STATE_RESTARTING: return "queued";
            case Download.STATE_FAILED: return "failed";
            case Download.STATE_REMOVING: return "removing";
            default: return "paused";
        }
    }

    private void pushDownloadsToTvPage() {
        JSONArray arr = new JSONArray();
        boolean ready = RasDownloads.isReady();
        if (ready) {
            try {
                for (Download d : RasDownloads.listForPage()) {
                    if (d == null || d.request == null) continue;
                    JSONObject o = new JSONObject();
                    String url = d.request.uri != null ? d.request.uri.toString() : d.request.id;
                    o.put("id", d.request.id);
                    o.put("title", RasDownloads.titleOf(this, d));
                    String thumb = RasDownloads.getSavedThumbUrl(this, url);
                    o.put("thumb", thumb == null ? "" : thumb);
                    o.put("state", tvStateName(d));
                    o.put("percent", Math.max(0, RasDownloads.percentOf(d)));
                    String status = RasDownloads.statusLineOf(d);
                    o.put("status", status == null ? "" : status);
                    o.put("size", d.getBytesDownloaded() > 0 ? RasDownloads.formatBytes(d.getBytesDownloaded()) : "");
                    arr.put(o);
                }
            } catch (Exception ignored) {}
        }
        evalOnTvPage("window.tvReceiveDownloads && window.tvReceiveDownloads(" + arr + "," + ready + ");");
    }

    private Download findDownloadById(String id) {
        if (id == null || !RasDownloads.isReady()) return null;
        try {
            for (Download d : RasDownloads.listForPage()) {
                if (d != null && d.request != null && id.equals(d.request.id)) return d;
            }
        } catch (Exception ignored) {}
        return null;
    }

    /** cmd = "play>ID" | "pause>ID" | "resume>ID" | "retry>ID" | "delete>ID" */
    private void handleTvDownloadCommand(String cmd) {
        int sep = cmd.indexOf('>');
        if (sep <= 0) return;
        String action = cmd.substring(0, sep);
        Download d = findDownloadById(cmd.substring(sep + 1));
        if (d == null) { pushDownloadsToTvPage(); return; }
        switch (action) {
            case "play":
                if (d.state == Download.STATE_COMPLETED) playOfflineDownload(d);
                break;
            case "pause":
                RasDownloads.pause(this, d);
                break;
            case "resume":
                requestNotificationPermissionIfNeeded();
                RasDownloads.resume(this, d);
                break;
            case "retry":
                RasDownloads.retry(this, d);
                break;
            case "delete":
                RasDownloads.remove(this, d);
                break;
            default:
                break;
        }
        downloadTicker.postDelayed(this::pushDownloadsToTvPage, 400);
    }

    /** json = {title, thumbnail, url}; url may carry headers after '|' like any other link. */
    private void startTvDownload(String json) {
        try {
            JSONObject o = new JSONObject(json);
            String title = o.optString("title", "").trim();
            String thumb = o.optString("thumbnail", "").trim();
            String raw = o.optString("url", "").trim();
            StreamConfig cfg = parseStreamInput(raw);
            if (cfg == null || cfg.url.isEmpty()) { toast("This link cannot be downloaded"); return; }
            if (!cfg.drmScheme.isEmpty()) { toast("Protected (DRM) videos cannot be downloaded"); return; }
            String lower = cfg.url.toLowerCase(java.util.Locale.ROOT);
            if (lower.contains(".m3u8") || lower.contains(".mpd")) { toast("Live/streaming links cannot be downloaded"); return; }
            if (RasDownloads.isAlreadyAdded(this, cfg.url)) { toast("Already in Downloads"); return; }
            if (title.isEmpty()) title = RasDownloads.titleFromUrl(cfg.url);
            requestNotificationPermissionIfNeeded();
            RasDownloads.enqueue(this, cfg.url, cfg.headers, title, thumb.isEmpty() ? null : thumb);
            toast("Download started: " + title);
            downloadTicker.postDelayed(this::pushDownloadsToTvPage, 600);
        } catch (Exception e) {
            toast("This link cannot be downloaded");
        }
    }

    /** TV: the native Favorites/Downloads pages are replaced by the TV page's own views. */
    private boolean openTvPageView(String view) {
        // Mobile and TV both use the native Favorites/Downloads pages now (the web page has no such views).
        // Returning true here used to hide the Downloads page on phones when opened from the side menu.
        return false;
    }

    private void showSettingsPage() {
        if (settingsPageOverlay == null) return;
        if (fullscreen) toggleFullscreen();
        if (floatingOverlayRadio != null) floatingOverlayRadio.setChecked(shouldUseFloatingOverlay());
        refreshSideMenuValues();
        settingsPageOverlay.setVisibility(View.VISIBLE);
        settingsPageOverlay.bringToFront();
        if (isTelevision()) {
            applyRemoteFocusRing(settingsPageOverlay);
            focusFirstIn(settingsPageOverlay);
        }
    }

    private void hideSettingsPage() {
        if (settingsPageOverlay != null) settingsPageOverlay.setVisibility(View.GONE);
    }

    private void buildSettingsPage(FrameLayout parent) {
        settingsPageOverlay = new FrameLayout(this);
        settingsPageOverlay.setBackgroundColor(RasTheme.c(BG_COLOR));
        settingsPageOverlay.setClickable(true);
        settingsPageOverlay.setFocusable(true);
        settingsPageOverlay.setVisibility(View.GONE);

        LinearLayout contentWrapper = new LinearLayout(this);
        contentWrapper.setOrientation(LinearLayout.VERTICAL);

        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(dp(14), dp(10), dp(14), dp(10));

        FrameLayout backButton = new FrameLayout(this);
        backButton.setClickable(true);
        backButton.setFocusable(true);
        GradientDrawable backBg = new GradientDrawable();
        backBg.setColor(RasTheme.c(Color.argb(170, 32, 45, 64)));
        backBg.setCornerRadius(dp(20));
        backBg.setStroke(dp(1), RasTheme.c(Color.argb(55, 255, 255, 255)));
        backButton.setBackground(backBg);
        ImageView backIcon = new ImageView(this);
        backIcon.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        backIcon.setImageDrawable(createDownloadsBackArrow());
        backButton.addView(backIcon, new FrameLayout.LayoutParams(-1, -1));
        backButton.setOnClickListener(v -> hideSettingsPage());
        header.addView(backButton, new LinearLayout.LayoutParams(dp(40), dp(40)));

        LinearLayout titleCol = new LinearLayout(this);
        titleCol.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams titleColParams = new LinearLayout.LayoutParams(0, -2, 1f);
        titleColParams.leftMargin = dp(14);
        TextView title = new TextView(this);
        title.setText("Settings");
        title.setTextColor(RasTheme.c(Color.WHITE));
        title.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 18);
        title.setTypeface(null, Typeface.BOLD);
        titleCol.addView(title);
        TextView sub = new TextView(this);
        sub.setText("Player, gestures, network, decoder and downloads");
        sub.setTextColor(RasTheme.c(Color.rgb(148, 163, 184)));
        sub.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 12);
        titleCol.addView(sub);
        header.addView(titleCol, titleColParams);
        contentWrapper.addView(header, new LinearLayout.LayoutParams(-1, -2));

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setVerticalScrollBarEnabled(false);

        LinearLayout panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setPadding(dp(14), dp(4), dp(14), dp(96));
        scroll.addView(panel, new ScrollView.LayoutParams(-1, -2));
        contentWrapper.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1f));

        // ---- Appearance ----
        buildThemeChooser(panel);

        menuRowTarget = panel;
        if (isTelevision()) {
            addSettingsSection(panel, "Android TV & Remote");
            addSideMenuRow("D-Pad Seek Step (Remote Left/Right)", () -> {
                String[] labels = {"5 seconds", "10 seconds", "15 seconds", "30 seconds", "60 seconds"};
                int[] vals = {5000, 10000, 15000, 30000, 60000};
                int cur = 1;
                for (int i = 0; i < vals.length; i++) {
                    if (vals[i] == seekStepMs) cur = i;
                }
                chooseSettingOption("D-Pad Seek Step", labels, cur, i -> {
                    seekStepMs = vals[i];
                    putSettingInt(PREF_SETTING_SEEK_STEP, seekStepMs);
                    refreshSideMenuValues();
                });
            });
        } else {
            // Lets a TV box that looks like a phone be switched to the TV layout
            addSideMenuRow("Display mode (Auto / TV / Mobile)", () -> {
                String[] modes = {"Auto Detect", "Android TV (Force)", "Mobile (Force)"};
                int cur = getSharedPreferences("RasVibePrefs", MODE_PRIVATE).getInt("pref_setting_ui_mode", 0);
                chooseSettingOption("Display mode", modes, cur, i -> {
                    getSharedPreferences("RasVibePrefs", MODE_PRIVATE).edit().putInt("pref_setting_ui_mode", i).apply();
                    toast("Restart the app to apply the display mode");
                });
            });
            // ---- Floating view (Mobile only) ----
            buildFloatingOverlayToggle(panel);
            menuRowTarget = panel;
            menuFloatSizeValue = addSideMenuRow("Floating view default size", () -> {
                int cur = clampIndex(getSharedPreferences("RasVibePrefs", MODE_PRIVATE).getInt(PREF_SETTING_FLOAT_SIZE, 2), FLOAT_SIZE_LABELS.length, 2);
                chooseSettingOption("Floating view default size", FLOAT_SIZE_LABELS, cur,
                        i -> putSettingInt(PREF_SETTING_FLOAT_SIZE, i));
            });
            menuFloatPositionValue = addSideMenuRow("Floating view default position", () -> {
                int cur = clampIndex(getSharedPreferences("RasVibePrefs", MODE_PRIVATE).getInt(PREF_SETTING_FLOAT_POSITION, 0), FLOAT_POSITION_LABELS.length, 0);
                chooseSettingOption("Floating view default position", FLOAT_POSITION_LABELS, cur,
                        i -> putSettingInt(PREF_SETTING_FLOAT_POSITION, i));
            });
            menuFloatRememberValue = addSideMenuRow("Remember last size & position", () -> {
                boolean cur = getSharedPreferences("RasVibePrefs", MODE_PRIVATE).getBoolean(PREF_SETTING_FLOAT_REMEMBER, false);
                putSettingBoolean(PREF_SETTING_FLOAT_REMEMBER, !cur);
                refreshSideMenuValues();
            });
        }

        // ---- Video player ----
        addSettingsSection(panel, "Video Player");
        menuDisplayValue = addSideMenuRow("Video display", () ->
                chooseSettingOption("Video display", RESIZE_LABELS,
                        clampIndex(resizeMode, RESIZE_LABELS.length, 1), this::setResizeModeChoice));
        if (!isTelevision()) {
            menuPipValue = addSideMenuRow("Auto Picture-in-Picture", () -> {
                autoPipEnabled = !autoPipEnabled;
                getSharedPreferences("RasVibePrefs", MODE_PRIVATE)
                        .edit()
                        .putBoolean(PREF_SETTING_AUTO_PIP, autoPipEnabled)
                        .apply();
                refreshSideMenuValues();
            });
        }
        menuSpeedValue = addSideMenuRow("Show speed button", () -> {
            speedButtonVisible = !speedButtonVisible;
            getSharedPreferences("RasVibePrefs", MODE_PRIVATE)
                    .edit()
                    .putBoolean(PREF_SETTING_SPEED_BTN, speedButtonVisible)
                    .apply();
            if (speedButton != null) {
                speedButton.setVisibility(speedButtonVisible ? View.VISIBLE : View.GONE);
            }
            refreshSideMenuValues();
        });
        menuShowSeekBtnsValue = addSideMenuRow("Show rewind/forward buttons", () -> {
            showSeekButtons = !showSeekButtons;
            putSettingBoolean(PREF_SETTING_SHOW_SEEK_BTNS, showSeekButtons);
            applySeekButtonsVisibility();
            refreshSideMenuValues();
        });
        menuSeekValue = addSideMenuRow("Seek step (buttons & double-tap)", () -> {
            String[] labels = new String[SEEK_STEP_SECONDS.length];
            int cur = 1;
            for (int i = 0; i < SEEK_STEP_SECONDS.length; i++) {
                labels[i] = SEEK_STEP_SECONDS[i] + " seconds";
                if (SEEK_STEP_SECONDS[i] * 1000 == seekStepMs) cur = i;
            }
            chooseSettingOption("Seek step", labels, cur, i -> {
                seekStepMs = SEEK_STEP_SECONDS[i] * 1000;
                putSettingInt(PREF_SETTING_SEEK_STEP, seekStepMs);
            });
        });
        menuHideValue = addSideMenuRow("Controls hide after", () -> {
            if (autoHideDelayMs == 3000) autoHideDelayMs = 5000;
            else if (autoHideDelayMs == 5000) autoHideDelayMs = 8000;
            else if (autoHideDelayMs == 8000) autoHideDelayMs = 10000;
            else autoHideDelayMs = 3000;
            getSharedPreferences("RasVibePrefs", MODE_PRIVATE)
                    .edit()
                    .putInt(PREF_SETTING_AUTO_HIDE, autoHideDelayMs)
                    .apply();
            resetAutoHide();
            refreshSideMenuValues();
        });
        menuKeepOnValue = addSideMenuRow("Keep screen on while playing", () -> {
            keepScreenOn = !keepScreenOn;
            getSharedPreferences("RasVibePrefs", MODE_PRIVATE)
                    .edit()
                    .putBoolean(PREF_SETTING_KEEP_SCREEN, keepScreenOn)
                    .apply();
            applyKeepScreenOn();
            refreshSideMenuValues();
        });

        menuDefaultSpeedValue = addSideMenuRow("Default playback speed", () -> {
            String[] labels = new String[SPEED_VALUES.length];
            int cur = 2;
            for (int i = 0; i < SPEED_VALUES.length; i++) {
                labels[i] = speedLabel(SPEED_VALUES[i]);
                if (Math.abs(SPEED_VALUES[i] - defaultPlaybackSpeed) < 0.001f) cur = i;
            }
            chooseSettingOption("Default playback speed", labels, cur, i -> {
                defaultPlaybackSpeed = SPEED_VALUES[i];
                getSharedPreferences("RasVibePrefs", MODE_PRIVATE).edit()
                        .putFloat(PREF_SETTING_DEFAULT_SPEED, defaultPlaybackSpeed).apply();
            });
        });
        menuResumeValue = addSideMenuRow("Resume from last position", () -> {
            resumePlaybackEnabled = !resumePlaybackEnabled;
            putSettingBoolean(PREF_SETTING_RESUME, resumePlaybackEnabled);
            refreshSideMenuValues();
        });
        menuSubtitlesValue = addSideMenuRow("Subtitles on by default", () -> {
            subtitlesDefaultOn = !subtitlesDefaultOn;
            putSettingBoolean(PREF_SETTING_SUBTITLES_DEFAULT, subtitlesDefaultOn);
            refreshSideMenuValues();
        });
        if (!isTelevision()) menuOrientationValue = addSideMenuRow("Fullscreen orientation", () ->
                chooseSettingOption("Fullscreen orientation", ORIENTATION_LABELS,
                        clampIndex(fullscreenOrientationMode, ORIENTATION_LABELS.length, 0), i -> {
                            fullscreenOrientationMode = i;
                            putSettingInt(PREF_SETTING_FS_ORIENTATION, i);
                            if (fullscreen) setRequestedOrientation(fullscreenOrientation());
                        }));

        if (!isTelevision()) {
            addSettingsSection(panel, "Gestures");
            menuDoubleTapValue = addSideMenuRow("Double-tap to seek", () -> {
                doubleTapSeekEnabled = !doubleTapSeekEnabled;
                putSettingBoolean(PREF_SETTING_DOUBLE_TAP, doubleTapSeekEnabled);
                refreshSideMenuValues();
            });
            menuSwipeSeekValue = addSideMenuRow("Swipe left/right to seek", () -> {
                swipeSeekEnabled = !swipeSeekEnabled;
                putSettingBoolean(PREF_SETTING_SWIPE_SEEK, swipeSeekEnabled);
                refreshSideMenuValues();
            });
            menuSwipeBrightnessValue = addSideMenuRow("Swipe for brightness", () -> {
                swipeBrightnessEnabled = !swipeBrightnessEnabled;
                putSettingBoolean(PREF_SETTING_SWIPE_BRIGHTNESS, swipeBrightnessEnabled);
                refreshSideMenuValues();
            });
            menuSwipeVolumeValue = addSideMenuRow("Swipe for volume", () -> {
                swipeVolumeEnabled = !swipeVolumeEnabled;
                putSettingBoolean(PREF_SETTING_SWIPE_VOLUME, swipeVolumeEnabled);
                refreshSideMenuValues();
            });
            menuSwipeRangeValue = addSideMenuRow("Swipe seek range (full width)", () ->
                    chooseSettingOption("Swipe seek range", SWIPE_RANGE_LABELS,
                            clampIndex(swipeSeekRangeIndex, SWIPE_RANGE_LABELS.length, 1), i -> {
                                swipeSeekRangeIndex = i;
                                putSettingInt(PREF_SETTING_SWIPE_SEEK_RANGE, i);
                            }));
            menuPinchValue = addSideMenuRow("Two-finger zoom", () -> {
                pinchZoomEnabled = !pinchZoomEnabled;
                putSettingBoolean(PREF_SETTING_PINCH_ZOOM, pinchZoomEnabled);
                refreshSideMenuValues();
            });
        }
        menuMaxBoostValue = addSideMenuRow("Audio boost (max volume)", () ->
                chooseSettingOption("Audio boost (max volume)", MAX_BOOST_LABELS,
                        clampIndex(maxBoostIndex, MAX_BOOST_LABELS.length, 2), i -> {
                            maxBoostIndex = i;
                            putSettingInt(PREF_SETTING_MAX_BOOST, i);
                            if (currentBoostPercent > maxBoostPercent()) setAudioBoostPercent(maxBoostPercent());
                        }));

        // ---- Network & stream ----
        addSettingsSection(panel, "Network & Stream");
        menuMultiLinkValue = addSideMenuRow("Multi-link auto switch on error", () -> {
            multiLinkAutoSwitch = !multiLinkAutoSwitch;
            putSettingBoolean(PREF_SETTING_MULTILINK_AUTO, multiLinkAutoSwitch);
            refreshSideMenuValues();
        });
        menuUserAgentValue = addSideMenuRow("Default User-Agent", () ->
                chooseSettingOption("Default User-Agent", USER_AGENT_LABELS,
                        clampIndex(userAgentIndex, USER_AGENT_LABELS.length, 0), i -> {
                            if (i == USER_AGENT_LABELS.length - 1) {
                                askCustomUserAgent();
                                return;
                            }
                            userAgentIndex = i;
                            putSettingInt(PREF_SETTING_USER_AGENT, i);
                        }));
        menuTimeoutValue = addSideMenuRow("Connection timeout", () -> {
            String[] labels = new String[TIMEOUT_SECONDS.length];
            for (int i = 0; i < TIMEOUT_SECONDS.length; i++) labels[i] = TIMEOUT_SECONDS[i] + " seconds";
            chooseSettingOption("Connection timeout", labels,
                    clampIndex(networkTimeoutIndex, TIMEOUT_SECONDS.length, 1), i -> {
                        networkTimeoutIndex = i;
                        putSettingInt(PREF_SETTING_NET_TIMEOUT, i);
                    });
        });
        menuBufferValue = addSideMenuRow("Buffer size", () ->
                chooseSettingOption("Buffer size", BUFFER_LABELS,
                        clampIndex(bufferModeIndex, BUFFER_LABELS.length, 1), i -> {
                            if (i == bufferModeIndex) return;
                            bufferModeIndex = i;
                            putSettingInt(PREF_SETTING_BUFFER, i);
                            askRestartForPlayerSetting();
                        }));

        // ---- Decoder ----
        addSettingsSection(panel, "Decoder");
        menuDecoderValue = addSideMenuRow("Decoder priority", () ->
                chooseSettingOption("Decoder priority", DECODER_LABELS,
                        clampIndex(decoderModeIndex, DECODER_LABELS.length, 0), i -> {
                            if (i == decoderModeIndex) return;
                            decoderModeIndex = i;
                            putSettingInt(PREF_SETTING_DECODER, i);
                            askRestartForPlayerSetting();
                        }));

        // ---- Downloads ----
        addSettingsSection(panel, "Downloads");
        menuDlParallelValue = addSideMenuRow("Downloads at the same time", () -> {
            String[] labels = new String[DL_PARALLEL_VALUES.length];
            int cur = DL_PARALLEL_VALUES.length - 1;
            int saved = getSharedPreferences("RasVibePrefs", MODE_PRIVATE).getInt(PREF_SETTING_DL_PARALLEL, 5);
            for (int i = 0; i < DL_PARALLEL_VALUES.length; i++) {
                labels[i] = String.valueOf(DL_PARALLEL_VALUES[i]);
                if (DL_PARALLEL_VALUES[i] == saved) cur = i;
            }
            chooseSettingOption("Downloads at the same time", labels, cur, i -> {
                putSettingInt(PREF_SETTING_DL_PARALLEL, DL_PARALLEL_VALUES[i]);
                RasDownloads.applySettings(this);
            });
        });
        menuDlWifiValue = addSideMenuRow("Download on Wi-Fi only", () -> {
            boolean cur = getSharedPreferences("RasVibePrefs", MODE_PRIVATE).getBoolean(PREF_SETTING_DL_WIFI_ONLY, false);
            putSettingBoolean(PREF_SETTING_DL_WIFI_ONLY, !cur);
            RasDownloads.applySettings(this);
            refreshSideMenuValues();
        });
        menuDlNotifyValue = addSideMenuRow("Notify when download completes", () -> {
            boolean cur = getSharedPreferences("RasVibePrefs", MODE_PRIVATE).getBoolean(PREF_SETTING_DL_NOTIFY, true);
            putSettingBoolean(PREF_SETTING_DL_NOTIFY, !cur);
            refreshSideMenuValues();
        });
        menuRowTarget = null;

        settingsPageOverlay.addView(contentWrapper, new FrameLayout.LayoutParams(-1, -1));
        parent.addView(settingsPageOverlay, new FrameLayout.LayoutParams(-1, -1));
        refreshSideMenuValues();
    }

    private void refreshSideMenuValues() {
        if (menuDisplayValue != null) menuDisplayValue.setText(resizeModeName());
        if (menuPipValue != null) menuPipValue.setText(autoPipEnabled ? "On" : "Off");
        if (menuSpeedValue != null) menuSpeedValue.setText(speedButtonVisible ? "On" : "Off");
        if (menuSeekValue != null) menuSeekValue.setText((seekStepMs / 1000) + "s");
        if (menuHideValue != null) menuHideValue.setText((autoHideDelayMs / 1000) + "s");
        if (menuKeepOnValue != null) menuKeepOnValue.setText(keepScreenOn ? "On" : "Off");
        if (menuDefaultSpeedValue != null) menuDefaultSpeedValue.setText(speedLabel(defaultPlaybackSpeed));
        if (menuResumeValue != null) menuResumeValue.setText(resumePlaybackEnabled ? "On" : "Off");
        if (menuDoubleTapValue != null) menuDoubleTapValue.setText(doubleTapSeekEnabled ? "On" : "Off");
        if (menuSwipeSeekValue != null) menuSwipeSeekValue.setText(swipeSeekEnabled ? "On" : "Off");
        if (menuSwipeBrightnessValue != null) menuSwipeBrightnessValue.setText(swipeBrightnessEnabled ? "On" : "Off");
        if (menuSwipeVolumeValue != null) menuSwipeVolumeValue.setText(swipeVolumeEnabled ? "On" : "Off");
        if (menuOrientationValue != null) menuOrientationValue.setText(ORIENTATION_LABELS[clampIndex(fullscreenOrientationMode, ORIENTATION_LABELS.length, 0)]);
        if (menuSubtitlesValue != null) menuSubtitlesValue.setText(subtitlesDefaultOn ? "On" : "Off");
        SharedPreferences fp = getSharedPreferences("RasVibePrefs", MODE_PRIVATE);
        if (menuFloatSizeValue != null) menuFloatSizeValue.setText(FLOAT_SIZE_LABELS[clampIndex(fp.getInt(PREF_SETTING_FLOAT_SIZE, 2), FLOAT_SIZE_LABELS.length, 2)]);
        if (menuFloatPositionValue != null) menuFloatPositionValue.setText(FLOAT_POSITION_LABELS[clampIndex(fp.getInt(PREF_SETTING_FLOAT_POSITION, 0), FLOAT_POSITION_LABELS.length, 0)]);
        if (menuFloatRememberValue != null) menuFloatRememberValue.setText(fp.getBoolean(PREF_SETTING_FLOAT_REMEMBER, false) ? "On" : "Off");
        if (menuShowSeekBtnsValue != null) menuShowSeekBtnsValue.setText(showSeekButtons ? "On" : "Off");
        if (menuSwipeRangeValue != null) menuSwipeRangeValue.setText(SWIPE_RANGE_LABELS[clampIndex(swipeSeekRangeIndex, SWIPE_RANGE_LABELS.length, 1)]);
        if (menuPinchValue != null) menuPinchValue.setText(pinchZoomEnabled ? "On" : "Off");
        if (menuMaxBoostValue != null) menuMaxBoostValue.setText(MAX_BOOST_LABELS[clampIndex(maxBoostIndex, MAX_BOOST_LABELS.length, 2)]);
        if (menuMultiLinkValue != null) menuMultiLinkValue.setText(multiLinkAutoSwitch ? "On" : "Off");
        if (menuUserAgentValue != null) menuUserAgentValue.setText(USER_AGENT_SHORT[clampIndex(userAgentIndex, USER_AGENT_SHORT.length, 0)]);
        if (menuTimeoutValue != null) menuTimeoutValue.setText(TIMEOUT_SECONDS[clampIndex(networkTimeoutIndex, TIMEOUT_SECONDS.length, 1)] + "s");
        if (menuBufferValue != null) menuBufferValue.setText(BUFFER_SHORT[clampIndex(bufferModeIndex, BUFFER_SHORT.length, 1)]);
        if (menuDecoderValue != null) menuDecoderValue.setText(DECODER_SHORT[clampIndex(decoderModeIndex, DECODER_SHORT.length, 0)]);
        if (menuDlParallelValue != null) menuDlParallelValue.setText(String.valueOf(fp.getInt(PREF_SETTING_DL_PARALLEL, 5)));
        if (menuDlWifiValue != null) menuDlWifiValue.setText(fp.getBoolean(PREF_SETTING_DL_WIFI_ONLY, false) ? "On" : "Off");
        if (menuDlNotifyValue != null) menuDlNotifyValue.setText(fp.getBoolean(PREF_SETTING_DL_NOTIFY, true) ? "On" : "Off");
    }

    private void applyKeepScreenOn() {
        if (playerView != null) playerView.setKeepScreenOn(keepScreenOn);
    }

    private boolean isDownloadPageShowing() {
        return downloadPageOverlay != null && downloadPageOverlay.getVisibility() == View.VISIBLE;
    }

    // Brings the Downloads page back after leaving PiP, so it does not turn into a blank screen
    private void restoreDownloadPageAfterPip() {
        if (!downloadPageWasVisibleBeforePip) return;
        downloadPageWasVisibleBeforePip = false;
        if (fullscreen || downloadPageOverlay == null) return;
        if (inputScroll != null) inputScroll.setVisibility(View.VISIBLE);
        downloadPageOverlay.setVisibility(View.VISIBLE);
        refreshDownloadPage();
        downloadTicker.removeCallbacks(downloadTickRunnable);
        downloadTicker.post(downloadTickRunnable);
    }

    private String resizeModeName() {
        return RESIZE_SHORT[clampIndex(resizeMode, RESIZE_SHORT.length, 1)];
    }

    // ==========================================
    // OFFLINE CHOICE CARD (shown when the app opens without internet)
    // ==========================================

    private FrameLayout offlineChoiceOverlay;

    private void buildOfflineChoice(FrameLayout parent) {
        offlineChoiceOverlay = new FrameLayout(this);
        offlineChoiceOverlay.setBackgroundColor(RasTheme.c(Color.argb(170, 0, 0, 0)));
        offlineChoiceOverlay.setVisibility(View.GONE);
        offlineChoiceOverlay.setClickable(true);
        offlineChoiceOverlay.setOnClickListener(v -> hideOfflineChoice());

        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(20), dp(20), dp(20), dp(16));
        GradientDrawable cardBg = new GradientDrawable();
        cardBg.setColor(RasTheme.c(BG_COLOR));
        cardBg.setCornerRadius(dp(16));
        cardBg.setStroke(dp(1), RasTheme.c(Color.argb(60, 255, 255, 255)));
        card.setBackground(cardBg);
        card.setClickable(true); // taps inside the card do not close it

        TextView title = new TextView(this);
        title.setText("No internet connection");
        title.setTextColor(RasTheme.c(Color.WHITE));
        title.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 18);
        title.setTypeface(null, Typeface.BOLD);
        card.addView(title, new LinearLayout.LayoutParams(-1, -2));

        TextView subtitle = new TextView(this);
        subtitle.setText("Tap the button below to open your Downloads offline.");
        subtitle.setTextColor(Color.LTGRAY);
        subtitle.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 14);
        LinearLayout.LayoutParams subParams = new LinearLayout.LayoutParams(-1, -2);
        subParams.topMargin = dp(8);
        subParams.bottomMargin = dp(16);
        card.addView(subtitle, subParams);

        LinearLayout.LayoutParams btnParams = new LinearLayout.LayoutParams(-1, -2);
        btnParams.bottomMargin = dp(10);

        card.addView(makeOfflineChoiceButton("Downloads", () -> {
            hideOfflineChoice();
            showDownloadPage();
        }), btnParams);


        TextView later = new TextView(this);
        later.setText("Later");
        later.setTextColor(Color.LTGRAY);
        later.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 14);
        later.setGravity(Gravity.CENTER);
        later.setPadding(0, dp(8), 0, dp(4));
        later.setClickable(true);
        later.setOnClickListener(v -> hideOfflineChoice());
        card.addView(later, new LinearLayout.LayoutParams(-1, -2));

        FrameLayout.LayoutParams cardParams = new FrameLayout.LayoutParams(-1, -2, Gravity.CENTER);
        cardParams.setMargins(dp(24), 0, dp(24), 0);
        offlineChoiceOverlay.addView(card, cardParams);
        parent.addView(offlineChoiceOverlay, new FrameLayout.LayoutParams(-1, -1));
    }

    private TextView makeOfflineChoiceButton(String label, Runnable action) {
        TextView btn = new TextView(this);
        btn.setText(label);
        btn.setTextColor(RasTheme.textOn(RasTheme.c(Color.argb(180, 35, 48, 67))));
        btn.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 15);
        btn.setTypeface(null, Typeface.BOLD);
        btn.setGravity(Gravity.CENTER);
        btn.setPadding(dp(14), dp(14), dp(14), dp(14));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(RasTheme.c(Color.argb(180, 35, 48, 67)));
        bg.setCornerRadius(dp(12));
        btn.setBackground(bg);
        btn.setClickable(true);
        btn.setFocusable(true);
        btn.setOnClickListener(v -> action.run());
        return btn;
    }

    private boolean isOfflineChoiceShowing() {
        return offlineChoiceOverlay != null && offlineChoiceOverlay.getVisibility() == View.VISIBLE;
    }

    private void showOfflineChoice() {
        if (offlineChoiceOverlay != null) offlineChoiceOverlay.setVisibility(View.VISIBLE);
    }

    private void hideOfflineChoice() {
        if (offlineChoiceOverlay != null) offlineChoiceOverlay.setVisibility(View.GONE);
    }

    // Title bar at the top of the video
    private void buildPlayerTitle() {
        playerTitleView = new TextView(this);
        playerTitleView.setTextColor(RasTheme.onVideo(Color.parseColor("#E5E7EB")));
        playerTitleView.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 12);
        playerTitleView.setTypeface(null, Typeface.BOLD);
        playerTitleView.setSingleLine(true);
        playerTitleView.setMaxLines(1);
        playerTitleView.setEllipsize(android.text.TextUtils.TruncateAt.END);
        playerTitleView.setPadding(dp(14), dp(10), dp(14), dp(22));
        playerTitleView.setBackground(new GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{RasTheme.v(Color.argb(190, 0, 0, 0)), Color.TRANSPARENT}));
        playerTitleView.setClickable(false);
        playerTitleView.setFocusable(false);
        playerTitleView.setVisibility(View.GONE);
    }

    private void updatePlayerTitle() {
        if (playerTitleView == null) return;
        // The title follows the controller: it shows only while the controls are on screen
        boolean controlsOn = bottomPanel != null && bottomPanel.getVisibility() == View.VISIBLE;
        boolean show = playerOverlayTitle != null && !playerOverlayTitle.trim().isEmpty()
                && controlsOn
                && !isInPipMode() && !isMiniPlayerActive
                && playerContainer != null && playerContainer.getVisibility() == View.VISIBLE;
        // One line only: newlines and extra spaces from the web page are flattened
        String oneLine = playerOverlayTitle == null ? "" : playerOverlayTitle.replaceAll("\\s+", " ").trim();
        playerTitleView.setText(oneLine);
        playerTitleView.setVisibility(show ? View.VISIBLE : View.GONE);
        syncPlayerTitleLayout();
    }

    // In fullscreen the multi-link row sits at the top, so the title moves down below it
    private void syncPlayerTitleLayout() {
        if (playerTitleView == null) return;
        float offset = 0f;
        if (episodesScroll != null && customControlsOverlay != null
                && episodesScroll.getParent() == customControlsOverlay
                && episodesScroll.getVisibility() == View.VISIBLE) {
            offset = episodesScroll.getHeight();
        }
        playerTitleView.setTranslationY(offset);
    }

    // Centre card used for a link that cannot play; stays while in error state
    private void showErrorHud(String text) {
        if (gestureHudCard == null || isInPipMode()) return;
        gestureHudHandler.removeCallbacks(hideGestureHudRunnable);
        gestureHudIcon.setText("⚠️");
        gestureHudText.setText(text);
        gestureHudProgress.setVisibility(View.GONE);
        gestureHudCard.setAlpha(1f);
        gestureHudCard.setVisibility(View.VISIBLE);
    }

    private void hideErrorHud() {
        if (gestureHudCard != null) {
            gestureHudHandler.removeCallbacks(hideGestureHudRunnable);
            gestureHudCard.setVisibility(View.GONE);
            gestureHudCard.setAlpha(1f);
        }
    }

    /**
     * Top bar (menu, search, reload, favourite...) rule:
     * - big player on screen (portrait, not mini)  -> hidden
     * - mini player, or no player                  -> visible
     * - fullscreen / Picture-in-Picture            -> hidden
     */
    private void syncTopBarVisibility() {
        if (topBarLayout == null) return;
        boolean inPip = Build.VERSION.SDK_INT >= Build.VERSION_CODES.N && isInPictureInPictureMode();
        boolean bigPlayerOnScreen = playerContainer != null
                && playerContainer.getVisibility() == View.VISIBLE
                && !isMiniPlayerActive;
        int want = (fullscreen || inPip || bigPlayerOnScreen || isTelevision()) ? View.GONE : View.VISIBLE;
        if (topBarLayout.getVisibility() != want) topBarLayout.setVisibility(want);
        if (isTelevision()) syncTvSearchBarVisibility();
    }

    private void openSideMenu() {
        if (sideMenuOverlay == null || sideMenuDrawer == null) return;
        if (!isMiniPlayerActive && player != null && playerContainer != null
                && playerContainer.getVisibility() == View.VISIBLE) {
            enterInAppMiniPlayer();
        }
        refreshSideMenuValues();
        if (isSettingsPageShowing()) hideSettingsPage();
        sideMenuOverlay.setVisibility(View.VISIBLE);
        sideMenuDrawer.animate().translationX(0).setDuration(200).start();
        if (isTelevision()) {
            sideMenuDrawer.setFocusable(false);
            applyRemoteFocusRing(sideMenuDrawer);
            focusFirstIn(sideMenuDrawer);
        }
    }

    private void closeSideMenu() {
        if (sideMenuOverlay == null || sideMenuDrawer == null) return;
        sideMenuDrawer.animate().translationX(-dp(280)).setDuration(200)
                .withEndAction(() -> {
                    sideMenuOverlay.setVisibility(View.GONE);
                    // TV: give the remote back to the page if nothing else took it
                    if (isTelevision() && isHomeShowing()) {
                        View f = getCurrentFocus();
                        if (f == null || isInside(f, sideMenuOverlay)) focusHome();
                    }
                })
                .start();
    }

    // ==========================================
    // IN-APP MINIPLAYER (FLOATING OVER DISPLAY)
    // ==========================================

    private void buildMiniControls() {
        miniControlsOverlay = new FrameLayout(this);
        miniControlsOverlay.setLayoutParams(new FrameLayout.LayoutParams(-1, -1));
        miniControlsOverlay.setVisibility(View.GONE);
        miniControlsOverlay.setClickable(true);
        miniControlsOverlay.setFocusable(false);

        // Dark gradient vignette for readability
        miniVignetteDrawable = new GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{RasTheme.c(Color.argb(170, 0, 0, 0)), RasTheme.c(Color.argb(40, 0, 0, 0)), RasTheme.c(Color.argb(190, 0, 0, 0))}
        );
        miniControlsOverlay.setBackground(miniVignetteDrawable);

        // Top bar: Expand button on left, Close button on right
        miniTopBar = new LinearLayout(this);
        miniTopBar.setOrientation(LinearLayout.HORIZONTAL);
        miniTopBar.setPadding(dp(6), dp(6), dp(6), 0);
        miniTopBar.setGravity(Gravity.CENTER_VERTICAL);

        btnMiniExpand = new TextView(this);
        btnMiniExpand.setText("⛶");
        btnMiniExpand.setTextColor(RasTheme.textOn(RasTheme.c(Color.argb(180, 20, 28, 42))));
        btnMiniExpand.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 14);
        btnMiniExpand.setGravity(Gravity.CENTER);
        GradientDrawable expBg = new GradientDrawable();
        expBg.setColor(RasTheme.c(Color.argb(180, 20, 28, 42)));
        expBg.setCornerRadius(dp(15));
        expBg.setStroke(dp(1), RasTheme.c(Color.argb(110, 255, 255, 255)));
        btnMiniExpand.setBackground(expBg);
        btnMiniExpand.setClickable(true);
        btnMiniExpand.setOnClickListener(v -> exitInAppMiniPlayer());
        miniTopBar.addView(btnMiniExpand, new LinearLayout.LayoutParams(dp(30), dp(30)));

        View spacer = new View(this);
        miniTopBar.addView(spacer, new LinearLayout.LayoutParams(0, 1, 1f));

        btnMiniClose = new TextView(this);
        btnMiniClose.setText("✕");
        btnMiniClose.setTextColor(RasTheme.textOn(RasTheme.c(Color.argb(210, 220, 38, 38))));
        btnMiniClose.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 13);
        btnMiniClose.setGravity(Gravity.CENTER);
        GradientDrawable closeBg = new GradientDrawable();
        closeBg.setColor(RasTheme.c(Color.argb(210, 220, 38, 38)));
        closeBg.setCornerRadius(dp(15));
        closeBg.setStroke(dp(1), RasTheme.c(Color.argb(110, 255, 255, 255)));
        btnMiniClose.setBackground(closeBg);
        btnMiniClose.setClickable(true);
        btnMiniClose.setOnClickListener(v -> closeMiniPlayer());
        miniTopBar.addView(btnMiniClose, new LinearLayout.LayoutParams(dp(30), dp(30)));

        miniControlsOverlay.addView(miniTopBar, new FrameLayout.LayoutParams(-1, -2, Gravity.TOP));

        // Center Play/Pause button
        btnMiniPlayPause = new TextView(this);
        btnMiniPlayPause.setText("❚❚");
        btnMiniPlayPause.setTextColor(RasTheme.textOn(RasTheme.c(Color.argb(190, 18, 24, 38))));
        btnMiniPlayPause.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 18);
        btnMiniPlayPause.setGravity(Gravity.CENTER);
        GradientDrawable playBg = new GradientDrawable();
        playBg.setColor(RasTheme.c(Color.argb(190, 18, 24, 38)));
        playBg.setCornerRadius(dp(22));
        playBg.setStroke(dp(1), RasTheme.c(Color.argb(140, 255, 255, 255)));
        btnMiniPlayPause.setBackground(playBg);
        btnMiniPlayPause.setClickable(true);
        btnMiniPlayPause.setOnClickListener(v -> {
            if (player != null) {
                if (player.isPlaying()) {
                    player.pause();
                    btnMiniPlayPause.setText("▶");
                } else {
                    player.play();
                    btnMiniPlayPause.setText("❚❚");
                }
                resetMiniAutoHide();
            }
        });
        FrameLayout.LayoutParams playParams = new FrameLayout.LayoutParams(dp(44), dp(44), Gravity.CENTER);
        miniControlsOverlay.addView(btnMiniPlayPause, playParams);

        // Touch & Drag handler for the miniplayer overlay
        miniControlsOverlay.setOnTouchListener(new View.OnTouchListener() {
            private float downX, downY;
            private float startTranslationX, startTranslationY;
            private boolean isDragging = false;

            @Override
            public boolean onTouch(View v, MotionEvent event) {
                // If controls are visible, let direct clicks on buttons go through
                if (isMiniControlsVisible) {
                    if (isTouchOnMiniView(btnMiniClose, event)) {
                        return false;
                    }
                    if (isTouchOnMiniView(btnMiniExpand, event)) {
                        return false;
                    }
                    if (isTouchOnMiniView(btnMiniPlayPause, event)) {
                        return false;
                    }
                }

                switch (event.getAction()) {
                    case MotionEvent.ACTION_DOWN:
                        downX = event.getRawX();
                        downY = event.getRawY();
                        startTranslationX = playerContainer.getTranslationX();
                        startTranslationY = playerContainer.getTranslationY();
                        isDragging = false;
                        return true;

                    case MotionEvent.ACTION_MOVE:
                        float dx = event.getRawX() - downX;
                        float dy = event.getRawY() - downY;
                        if (!isDragging && (Math.hypot(dx, dy) > dp(6))) {
                            isDragging = true;
                        }
                        if (isDragging) {
                            playerContainer.setTranslationX(startTranslationX + dx);
                            playerContainer.setTranslationY(startTranslationY + dy);
                        }
                        return true;

                    case MotionEvent.ACTION_UP:
                        if (!isDragging) {
                            v.performClick();
                            // Tap on the mini card toggles button visibility!
                            // Only btnMiniExpand restores full player view.
                            toggleMiniControls();
                        }
                        isDragging = false;
                        return true;

                    case MotionEvent.ACTION_CANCEL:
                        isDragging = false;
                        return true;
                }
                return false;
            }
        });

        playerContainer.addView(miniControlsOverlay, new FrameLayout.LayoutParams(-1, -1));
    }

    private boolean isTouchOnMiniView(View view, MotionEvent event) {
        if (view == null || view.getVisibility() != View.VISIBLE) return false;
        Rect r = new Rect();
        view.getGlobalVisibleRect(r);
        r.inset(-dp(6), -dp(6));
        return r.contains((int) event.getRawX(), (int) event.getRawY());
    }

    private void showMiniControls() {
        if (!isMiniPlayerActive || miniControlsOverlay == null) return;
        if (miniVignetteDrawable != null) {
            miniControlsOverlay.setBackground(miniVignetteDrawable);
        }
        if (miniTopBar != null) miniTopBar.setVisibility(View.VISIBLE);
        if (btnMiniPlayPause != null) {
            btnMiniPlayPause.setVisibility(View.VISIBLE);
            if (player != null) {
                btnMiniPlayPause.setText(player.isPlaying() ? "❚❚" : "▶");
            }
        }
        isMiniControlsVisible = true;
        resetMiniAutoHide();
    }

    private void hideMiniControls() {
        if (miniControlsOverlay == null) return;
        handler.removeCallbacks(miniAutoHideRunnable);
        miniControlsOverlay.setBackground(null);
        if (miniTopBar != null) miniTopBar.setVisibility(View.GONE);
        if (btnMiniPlayPause != null) btnMiniPlayPause.setVisibility(View.GONE);
        isMiniControlsVisible = false;
    }

    private void toggleMiniControls() {
        if (isMiniControlsVisible) {
            hideMiniControls();
        } else {
            showMiniControls();
        }
    }

    private void resetMiniAutoHide() {
        handler.removeCallbacks(miniAutoHideRunnable);
        if (isMiniControlsVisible && isMiniPlayerActive) {
            handler.postDelayed(miniAutoHideRunnable, 3500);
        }
    }

    /** Overlay on: the floating window replaces the in-app mini player. Returns true when shown. */
    private boolean enterFloatingInsteadOfMini() {
        if (!shouldUseFloatingOverlay() || player == null || playerContainer == null) return false;
        if (player.getMediaItemCount() == 0) return false;
        int st = player.getPlaybackState();
        if (st == androidx.media3.common.Player.STATE_IDLE || st == androidx.media3.common.Player.STATE_ENDED) return false;
        if (isFloatingOverlayShowing()) return true;
        if (fullscreen) toggleFullscreen();
        hideControls();
        if (customControlsOverlay != null) customControlsOverlay.setVisibility(View.GONE);
        if (gestureHudCard != null) gestureHudCard.setVisibility(View.GONE);
        if (!showFloatingOverlay()) return false;
        overlayFromInApp = true;
        playerContainer.setVisibility(View.GONE);   // app looks like no player is open
        try { syncEpisodesRowVisibility(); } catch (Throwable ignored) {}
        setStatus("Floating player active");
        return true;
    }

    /** Brings the video from the in-app floating window back into the app's big player. */
    private void restoreFromInAppFloating() {
        if (!overlayFromInApp) return;
        overlayFromInApp = false;
        if (isFloatingOverlayShowing()) dismissFloatingOverlay(false);
        if (playerContainer != null) {
            playerContainer.setVisibility(View.VISIBLE);
            updatePipParams();
        }
        if (inputScroll != null && !isMiniPlayerActive) {
            inputScroll.setLayoutParams(new LinearLayout.LayoutParams(-1, 0, 0.75f));
        }
        try { syncEpisodesRowVisibility(); } catch (Throwable ignored) {}
        handler.post(() -> {
            if (!isActivityAlive() || isInPipMode()) return;
            showControls();
            resetAutoHide();
        });
    }

    private void toggleInAppMiniPlayer() {
        if (isMiniPlayerActive) {
            exitInAppMiniPlayer();
        } else {
            enterInAppMiniPlayer();
        }
    }

    private void enterInAppMiniPlayer() {
        if (isMiniPlayerActive || playerContainer == null || mainAppContainer == null) {
            return;
        }
        // Android TV has no mini player: leave the video and show the page/playlist full screen
        if (isTelevision()) {
            if (player != null) player.stop();
            if (fullscreen) toggleFullscreen();
            hideEpisodeButtons();
            playerContainer.setVisibility(View.GONE);
            updatePipParams();
            return;
        }
        // Overlay switched on (permission given): use the floating window instead of the mini player
        if (enterFloatingInsteadOfMini()) return;

        if (fullscreen) {
            toggleFullscreen();
        }

        isMiniPlayerActive = true;

        // Reset any prior translation from dragging
        playerContainer.setTranslationX(0);
        playerContainer.setTranslationY(0);

        // Hide full controls and gesture HUD
        hideControls();
        if (customControlsOverlay != null) {
            customControlsOverlay.setVisibility(View.GONE);
        }
        if (gestureHudCard != null) {
            gestureHudCard.setVisibility(View.GONE);
        }

        // Apply rounded card styling and elevation (Android 5.0+ / API 21+)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            GradientDrawable miniBg = new GradientDrawable();
            miniBg.setColor(Color.BLACK);
            miniBg.setCornerRadius(dp(12));
            miniBg.setStroke(dp(1), RasTheme.c(Color.argb(90, 255, 255, 255)));
            playerContainer.setBackground(miniBg);
            playerContainer.setOutlineProvider(new ViewOutlineProvider() {
                @Override
                public void getOutline(View view, Outline outline) {
                    outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(), dp(12));
                }
            });
            playerContainer.setClipToOutline(true);
            playerContainer.setElevation(dp(10));
        }

        // Detach from rootLayout
        if (playerContainer.getParent() != null) {
            ((ViewGroup) playerContainer.getParent()).removeView(playerContainer);
        }

        // In rootLayout, inputScroll takes full remaining height below topBar
        if (inputScroll != null) {
            inputScroll.setLayoutParams(new LinearLayout.LayoutParams(-1, 0, 1.0f));
        }

        // Float at bottom-right inside mainAppContainer
        int miniW = dp(210);
        int miniH = dp(118);
        FrameLayout.LayoutParams miniParams = new FrameLayout.LayoutParams(miniW, miniH, Gravity.BOTTOM | Gravity.END);
        miniParams.rightMargin = dp(16);
        miniParams.bottomMargin = dp(24) + navBottomInset;
        playerContainer.setLayoutParams(miniParams);

        mainAppContainer.addView(playerContainer, miniParams);
        playerContainer.setVisibility(View.VISIBLE);
        updatePipParams();

        // Show mini controls overlay with auto-hide
        if (miniControlsOverlay != null) {
            miniControlsOverlay.setVisibility(View.VISIBLE);
            showMiniControls();
        }
        syncEpisodesRowVisibility();

        startMiniFill();
        setStatus("Mini Player active");
    }

    private void startMiniFill() {
        if (playerView == null) return;
        stopBigResizeHelpers();
        if (miniFill == null) miniFill = new VideoFillHelper(playerView, null);
        miniFill.start();
    }

    /** Gives the big player back its normal layout and the user's chosen resize mode. */
    private void stopMiniFill() {
        if (miniFill != null) miniFill.stop();
        applyResizeMode();
    }

    private void exitInAppMiniPlayer() {
        if (!isMiniPlayerActive || playerContainer == null || rootLayout == null) {
            return;
        }

        isMiniPlayerActive = false;
        stopMiniFill();

        // Reset translation
        playerContainer.setTranslationX(0);
        playerContainer.setTranslationY(0);

        // Hide mini controls
        hideMiniControls();
        if (miniControlsOverlay != null) {
            miniControlsOverlay.setVisibility(View.GONE);
        }

        // Restore normal background and clear elevation
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            playerContainer.setBackgroundColor(Color.BLACK);
            playerContainer.setOutlineProvider(null);
            playerContainer.setClipToOutline(false);
            playerContainer.setElevation(0);
        }

        // Detach from mainAppContainer
        if (playerContainer.getParent() != null) {
            ((ViewGroup) playerContainer.getParent()).removeView(playerContainer);
        }

        // Re-attach into rootLayout at index 1 (between topBarLayout and inputScroll)
        LinearLayout.LayoutParams normalParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 0.25f
        );
        playerContainer.setLayoutParams(normalParams);

        int targetIndex = 1;
        if (rootLayout.getChildCount() < 1) {
            targetIndex = 0;
        } else if (targetIndex > rootLayout.getChildCount()) {
            targetIndex = rootLayout.getChildCount();
        }
        rootLayout.addView(playerContainer, targetIndex, normalParams);

        // Restore inputScroll weight to 0.75f
        if (inputScroll != null) {
            inputScroll.setLayoutParams(new LinearLayout.LayoutParams(-1, 0, 0.75f));
        }
        updateControllerLayoutSizes(fullscreen);

        if (customControlsOverlay != null) {
            customControlsOverlay.setVisibility(View.VISIBLE);
        }

        playerContainer.setVisibility(View.VISIBLE);

        updatePipParams();
        resetAutoHide();
        setStatus("Normal Mode");
        syncEpisodesRowVisibility();
    }

    private void closeMiniPlayer() {
        if (player != null) {
            player.stop();
        }

        if (isMiniPlayerActive) {
            isMiniPlayerActive = false;
            stopMiniFill();
            playerContainer.setTranslationX(0);
            playerContainer.setTranslationY(0);

            hideMiniControls();
            if (miniControlsOverlay != null) {
                miniControlsOverlay.setVisibility(View.GONE);
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                playerContainer.setBackgroundColor(Color.BLACK);
                playerContainer.setOutlineProvider(null);
                playerContainer.setClipToOutline(false);
                playerContainer.setElevation(0);
            }

            if (playerContainer.getParent() != null) {
                ((ViewGroup) playerContainer.getParent()).removeView(playerContainer);
            }

            // Put back into rootLayout hidden so view hierarchy is consistent
            LinearLayout.LayoutParams normalParams = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, 0, 0.25f
            );
            int targetIndex = Math.min(1, rootLayout.getChildCount());
            rootLayout.addView(playerContainer, targetIndex, normalParams);
        }

        if (playerContainer != null) {
            playerContainer.setVisibility(View.GONE);
            updatePipParams();
        }

        if (inputScroll != null) {
            inputScroll.setLayoutParams(new LinearLayout.LayoutParams(-1, 0, 1.0f));
        }

        hideEpisodeButtons();
        setStatus("Player closed");
    }

    // ==========================================
    // PICTURE IN PICTURE (VIDEO LAYOUT ONLY)
    // ==========================================

    private boolean isInPipMode() {
        return Build.VERSION.SDK_INT >= Build.VERSION_CODES.N && isInPictureInPictureMode();
    }

    private void updatePipParams() {
        if (overlayFromInApp && playerContainer != null && playerContainer.getVisibility() == View.VISIBLE) {
            handler.post(this::restoreFromInAppFloating);
        }
        updatePlayerTitle();
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O || isTelevision()) return;
        try {
            Rational aspectRatio = new Rational(16, 9);
            if (player != null && player.getVideoSize().width > 0 && player.getVideoSize().height > 0) {
                int vw = player.getVideoSize().width;
                int vh = player.getVideoSize().height;
                float r = (float) vw / (float) vh;
                if (r >= 0.42f && r <= 2.39f) {
                    aspectRatio = new Rational(vw, vh);
                }
            }

            PictureInPictureParams.Builder builder = new PictureInPictureParams.Builder()
                    .setAspectRatio(aspectRatio);

            Rect sourceRect = new Rect();
            playerView.getGlobalVisibleRect(sourceRect);
            if (!sourceRect.isEmpty()) {
                builder.setSourceRectHint(sourceRect);
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                builder.setAutoEnterEnabled(canAutoEnterPip());
            }

            setPictureInPictureParams(builder.build());
        } catch (Exception ignored) {}
    }

    private void setPlayerContainerMatchParent() {
        if (playerContainer == null) return;
        ViewParent parent = playerContainer.getParent();
        if (parent instanceof FrameLayout) {
            FrameLayout.LayoutParams flp = new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT
            );
            playerContainer.setLayoutParams(flp);
        } else if (parent instanceof LinearLayout) {
            LinearLayout.LayoutParams llp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT
            );
            llp.weight = 0;
            playerContainer.setLayoutParams(llp);
        } else {
            ViewGroup.LayoutParams lp = playerContainer.getLayoutParams();
            if (lp != null) {
                lp.width = ViewGroup.LayoutParams.MATCH_PARENT;
                lp.height = ViewGroup.LayoutParams.MATCH_PARENT;
                playerContainer.setLayoutParams(lp);
            }
        }
    }

    // Auto PiP only when video is really playing and visible.
    private boolean canAutoEnterPip() {
        if (isTelevision()) return false;
        if (floatingPermissionPending) return false;
        if (shouldUseFloatingOverlay()) return false; // our own floating window is used instead
        return isVideoActiveForMiniWindow();
    }

    private boolean isVideoActiveForMiniWindow() {
        if (player == null || playerContainer == null) return false;
        if (playerContainer.getVisibility() != View.VISIBLE) return false;
        if (player.getMediaItemCount() == 0) return false;
        int state = player.getPlaybackState();
        if (state == androidx.media3.common.Player.STATE_IDLE
                || state == androidx.media3.common.Player.STATE_ENDED) return false;
        return player.isPlaying();
    }

    private void enterPictureInPicture() {
        enterPictureInPicture(false);
    }

    // manual = true when the user presses the PiP button; then playback state is not required.
    private void enterPictureInPicture(boolean manual) {
        if (isTelevision()) return;
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            if (manual) toast("Picture-in-Picture is not supported on this phone");
            return;
        }
        if (manual) {
            if (player == null || player.getMediaItemCount() == 0) {
                toast("Play a video first");
                return;
            }
        } else if (!canAutoEnterPip()) {
            return;
        }
        try {
            wasMiniPlayerBeforePip = isMiniPlayerActive;
            wasFullscreenBeforePip = fullscreen;
            downloadPageWasVisibleBeforePip |= isDownloadPageShowing();
            if (miniFill != null) miniFill.stop();
            applyFillResizeMode();

            // Keep current orientation during entry; system smoothly handles transition via aspectRatio and sourceRectHint

            // Immediately hide everything except video view
            if (sideMenuOverlay != null) sideMenuOverlay.setVisibility(View.GONE);
            if (downloadPageOverlay != null) downloadPageOverlay.setVisibility(View.GONE);
            if (splashLayout != null) splashLayout.setVisibility(View.GONE);
            if (topBarLayout != null) topBarLayout.setVisibility(View.GONE);
            if (inputScroll != null) inputScroll.setVisibility(View.GONE);
            if (customControlsOverlay != null) customControlsOverlay.setVisibility(View.GONE);
            if (bottomPanel != null) bottomPanel.setVisibility(View.GONE);
            if (gestureHudCard != null) gestureHudCard.setVisibility(View.GONE);
            hideMiniControls();
            if (miniControlsOverlay != null) miniControlsOverlay.setVisibility(View.GONE);

            playerContainer.setTranslationX(0);
            playerContainer.setTranslationY(0);

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                playerContainer.setOutlineProvider(null);
                playerContainer.setClipToOutline(false);
                playerContainer.setElevation(0);
                playerContainer.setBackgroundColor(Color.BLACK);
            }

            setPlayerContainerMatchParent();
            playerContainer.setVisibility(View.VISIBLE);
            updatePipParams();

            Rational aspectRatio = new Rational(16, 9);
            if (player != null && player.getVideoSize().width > 0 && player.getVideoSize().height > 0) {
                int vw = player.getVideoSize().width;
                int vh = player.getVideoSize().height;
                float r = (float) vw / (float) vh;
                if (r >= 0.42f && r <= 2.39f) {
                    aspectRatio = new Rational(vw, vh);
                }
            }

            PictureInPictureParams.Builder builder = new PictureInPictureParams.Builder()
                    .setAspectRatio(aspectRatio);

            Rect sourceRect = new Rect();
            playerView.getGlobalVisibleRect(sourceRect);
            if (!sourceRect.isEmpty()) {
                builder.setSourceRectHint(sourceRect);
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                builder.setAutoEnterEnabled(canAutoEnterPip());
            }

            enterPictureInPictureMode(builder.build());

        } catch (Exception e) {
            restoreLayoutFromPip();
            toast("PiP error: " + e.getMessage());
        }
    }

    private void restoreLayoutFromPip() {
        if (wasMiniPlayerBeforePip) {
            wasMiniPlayerBeforePip = false;
            isMiniPlayerActive = false; // reset flag so enterInAppMiniPlayer() re-attaches cleanly
            enterInAppMiniPlayer();
            syncTopBarVisibility();
            if (inputScroll != null) inputScroll.setVisibility(View.VISIBLE);
            applyFullscreenSystemUi(false);
            return;
        }

        // Ensure playerContainer is inside rootLayout
        if (playerContainer.getParent() != rootLayout) {
            if (playerContainer.getParent() != null) {
                ((ViewGroup) playerContainer.getParent()).removeView(playerContainer);
            }
            rootLayout.addView(playerContainer, Math.min(1, rootLayout.getChildCount()));
        }

        fullscreen = wasFullscreenBeforePip;
        if (fullscreen) {
            setRequestedOrientation(fullscreenOrientation());
            if (topBarLayout != null) topBarLayout.setVisibility(View.GONE);
            if (inputScroll != null) inputScroll.setVisibility(View.GONE);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
            );
            playerContainer.setLayoutParams(lp);
            applyFullscreenSystemUi(true);
        } else {
            setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED);
            syncTopBarVisibility();
            if (inputScroll != null) {
                inputScroll.setVisibility(View.VISIBLE);
                inputScroll.setLayoutParams(new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, 0, 0.75f));
            }
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    0,
                    0.25f
            );
            playerContainer.setLayoutParams(lp);
            applyFullscreenSystemUi(false);
        }
        if (customControlsOverlay != null) {
            customControlsOverlay.setVisibility(View.VISIBLE);
        }
        showControls();
        updateFullscreenButton();
        updateControllerLayoutSizes(fullscreen);
        if (mainAppContainer != null) {
            ViewCompat.requestApplyInsets(mainAppContainer);
        }
    }

    @Override
    public void onPictureInPictureModeChanged(boolean isInPictureInPictureMode, Configuration newConfig) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig);
        updatePlayerTitle();
        if (isInPictureInPictureMode) {
            wasMiniPlayerBeforePip = isMiniPlayerActive;
            wasFullscreenBeforePip = fullscreen;
            downloadPageWasVisibleBeforePip |= isDownloadPageShowing();
            if (miniFill != null) miniFill.stop();
            applyFillResizeMode();

            if (sideMenuOverlay != null) sideMenuOverlay.setVisibility(View.GONE);
            if (downloadPageOverlay != null) downloadPageOverlay.setVisibility(View.GONE);
            if (splashLayout != null) splashLayout.setVisibility(View.GONE);
            if (topBarLayout != null) topBarLayout.setVisibility(View.GONE);
            if (inputScroll != null) inputScroll.setVisibility(View.GONE);
            if (customControlsOverlay != null) customControlsOverlay.setVisibility(View.GONE);
            if (bottomPanel != null) bottomPanel.setVisibility(View.GONE);
            if (gestureHudCard != null) gestureHudCard.setVisibility(View.GONE);
            hideMiniControls();
            if (miniControlsOverlay != null) miniControlsOverlay.setVisibility(View.GONE);

            playerContainer.setTranslationX(0);
            playerContainer.setTranslationY(0);
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                playerContainer.setOutlineProvider(null);
                playerContainer.setClipToOutline(false);
                playerContainer.setElevation(0);
                playerContainer.setBackgroundColor(Color.BLACK);
            }
            setPlayerContainerMatchParent();
        } else {
            // Restored from PiP
            restoreLayoutFromPip();
            restoreDownloadPageAfterPip();
            if (playerView != null) playerView.post(this::applyResizeMode);
        }
    }

    @Override
    protected void onUserLeaveHint() {
        super.onUserLeaveHint();
        if (floatingPermissionPending) {
            // User is temporarily switching to Android Settings to grant overlay permission.
            // Do NOT enter PiP, do NOT hide UI, do NOT modify player layout.
            return;
        }
        if (sideMenuOverlay != null && sideMenuOverlay.getVisibility() == View.VISIBLE) {
            sideMenuOverlay.setVisibility(View.GONE);
        }
        if (isTelevision()) return; // TV: no PiP / floating window
        if (isFloatingOverlayShowing()) return; // floating window already carries the video
        // Floating overlay switched on: show RasVibe's own floating window instead of PiP
        if (shouldUseFloatingOverlay() && isVideoActiveForMiniWindow()) {
            if (showFloatingOverlay()) return;
        }
        // Auto-enter PiP when Home button/gesture is pressed while video is playing (Android 8.0+)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            updatePipParams();
            if (autoPipEnabled && canAutoEnterPip()) {
                enterPictureInPicture();
            }
        }
    }

    // ==========================================
    // WEBVIEW BRIDGE & DYNAMIC MULTI-LINK BUTTONS
    // ==========================================

    private static class EpisodeItem {
        final String title;
        final String url;

        EpisodeItem(String title, String url) {
            this.title = title;
            this.url = url;
        }
    }

    private class HtmlItemBridge {
        @JavascriptInterface
        public void setWebViewString(String value) {
            if (value == null) return;
            runOnUiThread(() -> handleWebViewData(value));
        }
    }

    private void handleWebViewData(String raw) {
        if (raw == null) return;
        String clean = raw.trim();

        if ("OPEN_SETTINGS".equals(clean)) {
            runOnUiThread(this::showSettingsPage);
            return;
        }
        if ("OPEN_MENU".equals(clean)) {
            runOnUiThread(this::openSideMenu);
            return;
        }
        if ("OPEN_SEARCH".equals(clean)) {
            runOnUiThread(this::showTvSearchBar);
            return;
        }
        if ("OPEN_FAVS".equals(clean)) {
            runOnUiThread(this::showFavoritePage);
            return;
        }
        if ("OPEN_DOWNLOADS".equals(clean)) {
            runOnUiThread(this::showDownloadPage);
            return;
        }
        if ("TV_SEARCH_CLEARED".equals(clean)) {
            runOnUiThread(() -> closeTvSearchBar(false));
            return;
        }
        if ("TV_KEYBOARD".equals(clean)) {
            runOnUiThread(() -> {
                if (eventWebView == null) return;
                focusHome();
                InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
                if (imm != null) imm.showSoftInput(eventWebView, InputMethodManager.SHOW_IMPLICIT);
            });
            return;
        }
        if ("TV_GET_FAVS".equals(clean)) {
            runOnUiThread(this::pushFavoritesToTvPage);
            return;
        }
        if ("TV_GET_DOWNLOADS".equals(clean)) {
            runOnUiThread(this::pushDownloadsToTvPage);
            return;
        }
        if (clean.startsWith("TV_DL>")) {
            final String cmd = clean.substring("TV_DL>".length());
            runOnUiThread(() -> handleTvDownloadCommand(cmd));
            return;
        }
        if (clean.startsWith("TV_DOWNLOAD>")) {
            final String json = clean.substring("TV_DOWNLOAD>".length());
            runOnUiThread(() -> startTvDownload(json));
            return;
        }
        if ("CLOSE_PLAYLIST".equals(clean)) {
            runOnUiThread(this::closePlaylistTab);
            return;
        }
        if (clean.startsWith("FAV_UPDATE>")) {
            String favJson = clean.substring("FAV_UPDATE>".length()).trim();
            saveFavoritesFromWeb(favJson);
            return;
        }

        metaVideoUrl = "";
        pageOverlayTitle = "";

        // Check if Movie UI JSON metadata was emitted
        if (clean.startsWith("{") && clean.endsWith("}")) {
            try {
                JSONObject movieJson = new JSONObject(clean);
                String title = movieJson.optString("title", "").trim();
                String thumbnail = movieJson.optString("thumbnail", "").trim();
                String videoUrl = movieJson.optString("videoUrl", movieJson.optString("url", "")).trim();
                boolean isMovie = movieJson.optBoolean("isMovie", false);
                String rawLinks = movieJson.optString("rawLinks", "").trim();

                // If not explicitly flagged, detect movie (not live events with "links" array or LTV channel)
                if (!isMovie && !movieJson.has("links") && !clean.contains("ltv-fallback") && !thumbnail.isEmpty() && !title.isEmpty()) {
                    isMovie = true;
                }

                currentMovieTitle = title;
                playerOverlayTitle = title;
                pageOverlayTitle = title;
                currentMovieThumbnailUrl = thumbnail;
                metaVideoUrl = videoUrl;

                // Watch Video History records ONLY items from Movie section
                if (isMovie && (!videoUrl.isEmpty() || !rawLinks.isEmpty())) {
                    recordWatchHistory(title, videoUrl, thumbnail, rawLinks, false);
                }

                if (eventWebView != null && !title.isEmpty()) {
                    final String syncJs = "if(window.setExternalActivePlayingTitle) window.setExternalActivePlayingTitle(" + JSONObject.quote(title) + ");";
                    runOnUiThread(() -> eventWebView.evaluateJavascript(syncJs, null));
                }

                // Multi-link (live event): show the page title above the link buttons
                String linkList = movieJson.optString("links", "").trim();
                if (!linkList.isEmpty() && linkList.contains(",,")) {
                    List<EpisodeItem> linkItems = parseEpisodeList(linkList);
                    if (!linkItems.isEmpty()) {
                        renderEpisodeButtons(linkItems);
                        return;
                    }
                }

                if (!videoUrl.isEmpty()) {
                    hideEpisodeButtons();
                    if (urlInput != null) {
                        urlInput.setText(videoUrl);
                        urlInput.setSelection(urlInput.getText().length());
                    }
                    setStatus(!title.isEmpty() ? "Playing: " + title : "Playing from web content");
                    if (playerContainer != null) {
                        playerContainer.setVisibility(View.VISIBLE);
                        updatePipParams();
                    }
                    playStream();
                }
                return;
            } catch (Exception ignored) {}
        }

        // Check if the link contains Playlist>
        if ("ACTION>RETRY".equalsIgnoreCase(clean)) {
            setStatus("Retrying content load...");
            preloadHtmlTemplates();
            return;
        }

        if (clean.contains("Playlist>")) {
            playerOverlayTitle = "";
            String targetUrl = clean.replace("Playlist>", "").trim();
            if (urlInput != null) {
                urlInput.setText(targetUrl);
                urlInput.setSelection(urlInput.getText().length());
            }
            hideEpisodeButtons();
            // Video does NOT stop and does NOT hide. If active, it shrinks into the In-App Miniplayer!
            if (player != null && (player.isPlaying() || player.getPlayWhenReady())) {
                if (!isMiniPlayerActive) {
                    enterInAppMiniPlayer();
                }
            } else {
                if (playerContainer != null) {
                    playerContainer.setVisibility(View.GONE);
                    updatePipParams();
                }
            }
            openNativePlaylist(targetUrl);
            return;
        }

        // Multi-link parsing: check for ,, and ,) separators
        if (clean.contains(",,") && (clean.contains(",)") || clean.contains(","))) {
            String[] rawItems = clean.split(",\\)");
            List<EpisodeItem> episodes = new ArrayList<>();
            for (String it : rawItems) {
                it = it.trim();
                if (it.isEmpty()) continue;
                String[] parts = it.split(",,", 2);
                if (parts.length == 2) {
                    String title = parts[0].trim();
                    String link = parts[1].trim();
                    if (!title.isEmpty() && !link.isEmpty()) {
                        episodes.add(new EpisodeItem(title, link));
                    }
                }
            }

            if (!episodes.isEmpty()) {
                renderEpisodeButtons(episodes);
                return;
            }
        }

        // Single link fallback: put link into urlInput, reveal player, and auto-play
        currentMovieTitle = "";
        currentMovieThumbnailUrl = "";
        playerOverlayTitle = "";
        hideEpisodeButtons();
        if (!clean.isEmpty()) {
            if (urlInput != null) {
                urlInput.setText(clean);
                urlInput.setSelection(urlInput.getText().length());
            }
            setStatus("Playing from web content");
            if (playerContainer != null) {
                playerContainer.setVisibility(View.VISIBLE);
                updatePipParams();
            }
            playStream();
        }
    }

    private List<EpisodeItem> parseEpisodeList(String raw) {
        List<EpisodeItem> episodes = new ArrayList<>();
        for (String it : raw.split(",\\)")) {
            it = it.trim();
            if (it.isEmpty()) continue;
            String[] parts = it.split(",,", 2);
            if (parts.length == 2) {
                String label = parts[0].trim();
                String link = parts[1].trim();
                if (label.isEmpty()) label = "Link " + (episodes.size() + 1);
                if (!link.isEmpty()) episodes.add(new EpisodeItem(label, link));
            }
        }
        return episodes;
    }

    private void renderEpisodeButtons(List<EpisodeItem> episodes) {
        if (episodesContainer == null || episodesScroll == null) return;

        episodesContainer.removeAllViews();
        episodeButtonViews.clear();

        for (int i = 0; i < episodes.size(); i++) {
            final int index = i;
            final EpisodeItem item = episodes.get(i);

            TextView btn = new TextView(this);
            btn.setText(item.title);
            btn.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 12);
            btn.setTypeface(null, android.graphics.Typeface.BOLD);
            btn.setGravity(Gravity.CENTER);
            btn.setPadding(dp(14), dp(8), dp(14), dp(8));
            btn.setClickable(true);
            btn.setFocusable(true);

            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
            );
            lp.rightMargin = dp(8);
            btn.setLayoutParams(lp);

            btn.setOnClickListener(v -> selectEpisode(episodes, index));

            episodesContainer.addView(btn);
            episodeButtonViews.add(btn);
        }

        syncEpisodesRowVisibility();

        currentActiveEpisodes = episodes;
        currentActiveEpisodeIndex = 0;

        // Select the first episode by default and output its URL
        selectEpisode(episodes, 0);
    }

    private void selectEpisode(List<EpisodeItem> episodes, int selectedIndex) {
        currentActiveEpisodes = episodes;
        currentActiveEpisodeIndex = selectedIndex;
        if (selectedIndex < 0 || selectedIndex >= episodes.size()) return;

        EpisodeItem selectedItem = episodes.get(selectedIndex);

        // Highlight selected button with distinct color & border, dim others
        for (int i = 0; i < episodeButtonViews.size(); i++) {
            TextView btn = episodeButtonViews.get(i);
            boolean isSelected = (i == selectedIndex);

            GradientDrawable gd = new GradientDrawable();
            gd.setCornerRadius(dp(14));
            // Transparent cards with a theme-colored border (selected = thicker border + soft tint)
            int accentBorder = RasTheme.c(PRIMARY_COLOR);
            if (isSelected) {
                gd.setColor(androidx.core.graphics.ColorUtils.setAlphaComponent(accentBorder, 46));
                gd.setStroke(dp(2), accentBorder);
                btn.setTextColor(RasTheme.c(Color.WHITE));
                btn.setTypeface(null, android.graphics.Typeface.BOLD);
                if (episodesScroll != null) {
                    final View target = btn;
                    episodesScroll.post(() -> episodesScroll.smoothScrollTo(target.getLeft() - dp(20), 0));
                }
            } else {
                gd.setColor(Color.TRANSPARENT);
                gd.setStroke(dp(1), androidx.core.graphics.ColorUtils.setAlphaComponent(accentBorder, 150));
                btn.setTextColor(RasTheme.c(Color.rgb(180, 195, 215)));
                btn.setTypeface(null, android.graphics.Typeface.NORMAL);
            }
            btn.setBackground(gd);
        }

        String itemUrl = (selectedItem.url != null) ? selectedItem.url.trim() : "";
        if (itemUrl.contains("Playlist>")) {
            playerOverlayTitle = "";
            String targetUrl = itemUrl.replace("Playlist>", "").trim();
            if (urlInput != null) {
                urlInput.setText(targetUrl);
                urlInput.setSelection(urlInput.getText().length());
            }
            setStatus("Selected: " + selectedItem.title);
            if (player != null && (player.isPlaying() || player.getPlayWhenReady())) {
                if (!isMiniPlayerActive) {
                    enterInAppMiniPlayer();
                }
            } else {
                if (playerContainer != null) {
                    playerContainer.setVisibility(View.GONE);
                    updatePipParams();
                }
            }
            openNativePlaylist(targetUrl);
            return;
        }

        // Put URL into urlInput
        if (urlInput != null) {
            urlInput.setText(itemUrl);
            urlInput.setSelection(urlInput.getText().length());
        }

        setStatus("Selected: " + selectedItem.title);
        playerOverlayTitle = pageOverlayTitle.isEmpty() ? selectedItem.title : pageOverlayTitle;

        // Make player visible and auto-play selected episode
        if (playerContainer != null) {
            playerContainer.setVisibility(View.VISIBLE);
            updatePipParams();
        }
        playStream();
    }

    private void hideEpisodeButtons() {
        if (episodesContainer != null) {
            episodesContainer.removeAllViews();
        }
        episodeButtonViews.clear();
        currentActiveEpisodes = null;
        currentActiveEpisodeIndex = -1;
        if (episodesScroll != null) {
            episodesScroll.setVisibility(View.GONE);
        }
    }

    // ==========================================
    // TOP BAR SEARCH CONTROLS
    // ==========================================

    private void toggleSearch() {
        if (isSearchOpen) {
            closeSearch();
        } else {
            openSearch();
        }
    }

    private void openSearch() {
        isSearchOpen = true;
        if (titleBar != null) {
            titleBar.setVisibility(View.GONE);
        }
        if (reloadBtnView != null) {
            reloadBtnView.setVisibility(View.GONE);
        }
        if (favoriteTopBtnView != null) {
            favoriteTopBtnView.setVisibility(View.GONE);
        }
        if (searchEditText != null) {
            searchEditText.setVisibility(View.VISIBLE);
            searchEditText.requestFocus();
            InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
            if (imm != null) {
                imm.showSoftInput(searchEditText, InputMethodManager.SHOW_IMPLICIT);
            }
        }
        if (searchToggleBtn != null) {
            applySearchToggleIcon(true);
        }
    }

    // Shows the search icon when closed, and a ✕ when open
    private void applySearchToggleIcon(boolean isOpen) {
        if (searchToggleIcon != null) searchToggleIcon.setVisibility(isOpen ? View.GONE : View.VISIBLE);
        if (searchToggleClose != null) searchToggleClose.setVisibility(isOpen ? View.VISIBLE : View.GONE);
    }

    private void closeSearch() {
        isSearchOpen = false;
        if (searchEditText != null) {
            searchEditText.setText("");
            searchEditText.clearFocus();
            InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
            if (imm != null) {
                imm.hideSoftInputFromWindow(searchEditText.getWindowToken(), 0);
            }
            searchEditText.setVisibility(View.GONE);
        }
        if (titleBar != null) {
            titleBar.setVisibility(View.VISIBLE);
        }
        if (reloadBtnView != null) {
            reloadBtnView.setVisibility(View.VISIBLE);
        }
        if (favoriteTopBtnView != null) {
            favoriteTopBtnView.setVisibility(View.VISIBLE);
        }
        if (searchToggleBtn != null) {
            applySearchToggleIcon(false);
        }
        filterWebView("");
    }

    private void reloadWebView() {
        if (reloadIconView != null) {
            reloadIconView.animate().rotationBy(360f).setDuration(450).start();
        }
        if (isPlaylistViewActive && playlistWebView != null) {
            playlistWebView.reload();
        } else {
            preloadHtmlTemplates();
        }
    }


    // ---- Local image cache for WebView (posters / thumbnails) ----
    private static final String IMG_CACHE_DIR_NAME = "web_img_cache";
    private static final long IMG_CACHE_MAX_BYTES = 150L * 1024 * 1024;
    private static final Object IMG_CACHE_LOCK = new Object();
    private OkHttpClient imageHttpClient;

    private OkHttpClient getImageHttpClient() {
        if (imageHttpClient == null) {
            imageHttpClient = new OkHttpClient.Builder()
                    .connectTimeout(10, TimeUnit.SECONDS)
                    .readTimeout(20, TimeUnit.SECONDS)
                    .build();
        }
        return imageHttpClient;
    }

    private boolean isImageRequest(WebResourceRequest request) {
        if (request == null || request.isForMainFrame()) return false;
        if (!"GET".equalsIgnoreCase(request.getMethod())) return false;
        Map<String, String> headers = request.getRequestHeaders();
        if (headers != null) {
            for (Map.Entry<String, String> e : headers.entrySet()) {
                if (e.getKey() != null && e.getKey().equalsIgnoreCase("Accept")
                        && e.getValue() != null
                        && e.getValue().toLowerCase(Locale.US).contains("image/")) {
                    return true;
                }
            }
        }
        if (request.getUrl() == null || request.getUrl().getPath() == null) return false;
        String p = request.getUrl().getPath().toLowerCase(Locale.US);
        return p.endsWith(".jpg") || p.endsWith(".jpeg") || p.endsWith(".png")
                || p.endsWith(".webp") || p.endsWith(".gif") || p.endsWith(".bmp");
    }

    private WebResourceResponse getCachedOrFetchImage(WebResourceRequest request) {
        String url = request.getUrl().toString();
        String key = sha256Hex(url);
        if (key == null) return null;
        File dir = new File(getCacheDir(), IMG_CACHE_DIR_NAME);

        // 1. Serve from local cache if already stored
        synchronized (IMG_CACHE_LOCK) {
            if (!dir.exists()) dir.mkdirs();
            File dataFile = new File(dir, key + ".bin");
            File mimeFile = new File(dir, key + ".mime");
            if (dataFile.exists() && dataFile.length() > 0) {
                try {
                    dataFile.setLastModified(System.currentTimeMillis());
                    String mime = readSmallText(mimeFile, "image/*");
                    return imageResponse(mime, new FileInputStream(dataFile));
                } catch (IOException ignored) {
                    // fall through to network
                }
            }
        }

        // 2. Not cached yet: download once, store, then serve
        try {
            Request.Builder rb = new Request.Builder().url(url).get();
            Map<String, String> headers = request.getRequestHeaders();
            if (headers != null) {
                for (Map.Entry<String, String> e : headers.entrySet()) {
                    String k = e.getKey();
                    if (k == null) continue;
                    if (k.equalsIgnoreCase("User-Agent") || k.equalsIgnoreCase("Referer")
                            || k.equalsIgnoreCase("Accept")) {
                        rb.header(k, e.getValue() != null ? e.getValue() : "");
                    }
                }
            }
            try (Response resp = getImageHttpClient().newCall(rb.build()).execute()) {
                if (!resp.isSuccessful() || resp.body() == null) return null;
                String mime = resp.header("Content-Type", "image/*");
                mime = (mime != null) ? mime.split(";")[0].trim() : "image/*";
                if (!mime.startsWith("image/")) return null;
                byte[] bytes = resp.body().bytes();
                if (bytes.length == 0) return null;
                synchronized (IMG_CACHE_LOCK) {
                    if (!dir.exists()) dir.mkdirs();
                    writeBytes(new File(dir, key + ".bin"), bytes);
                    writeText(new File(dir, key + ".mime"), mime);
                    trimImageCache(dir);
                }
                return imageResponse(mime, new ByteArrayInputStream(bytes));
            }
        } catch (IOException e) {
            return null; // let WebView load it the normal way
        }
    }

    private WebResourceResponse imageResponse(String mime, InputStream in) {
        Map<String, String> h = new HashMap<>();
        h.put("Access-Control-Allow-Origin", "*");
        h.put("Cache-Control", "max-age=31536000");
        return new WebResourceResponse(mime, null, 200, "OK", h, in);
    }

    private void trimImageCache(File dir) {
        File[] files = dir.listFiles();
        if (files == null) return;
        List<File> bins = new ArrayList<>();
        long total = 0;
        for (File f : files) {
            if (f.getName().endsWith(".bin")) {
                bins.add(f);
                total += f.length();
            }
        }
        if (total <= IMG_CACHE_MAX_BYTES) return;
        Collections.sort(bins, (a, b) -> Long.compare(a.lastModified(), b.lastModified()));
        for (File f : bins) {
            if (total <= IMG_CACHE_MAX_BYTES) break;
            long len = f.length();
            if (f.delete()) {
                total -= len;
                new File(dir, f.getName().replace(".bin", ".mime")).delete();
            }
        }
    }

    private static String sha256Hex(String s) {
        try {
            byte[] d = MessageDigest.getInstance("SHA-256").digest(s.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            for (byte b : d) sb.append(String.format(Locale.US, "%02x", b));
            return sb.toString();
        } catch (Exception e) {
            return null;
        }
    }

    private static void writeBytes(File target, byte[] bytes) throws IOException {
        File tmp = new File(target.getParentFile(), target.getName() + ".tmp");
        try (FileOutputStream out = new FileOutputStream(tmp)) {
            out.write(bytes);
        }
        if (target.exists()) target.delete();
        if (!tmp.renameTo(target)) throw new IOException("Could not store cache file");
    }

    private static void writeText(File target, String text) throws IOException {
        writeBytes(target, text.getBytes(StandardCharsets.UTF_8));
    }

    private static String readSmallText(File f, String fallback) {
        if (!f.exists()) return fallback;
        try (FileInputStream in = new FileInputStream(f)) {
            byte[] b = new byte[(int) f.length()];
            int read = 0;
            while (read < b.length) {
                int n = in.read(b, read, b.length - read);
                if (n < 0) break;
                read += n;
            }
            String s = new String(b, 0, read, StandardCharsets.UTF_8).trim();
            return s.isEmpty() ? fallback : s;
        } catch (IOException e) {
            return fallback;
        }
    }

    // ----------------------------------------------------
    // Light / Dark theme for HTML pages (follows the app theme, saved in RasTheme prefs)
    // ----------------------------------------------------
    private String rasThemeJs;

    public class RasThemeJsBridge {
        @android.webkit.JavascriptInterface
        public boolean isLight() {
            return RasTheme.isLight();
        }

        /** "#rrggbb" when the custom color theme is on, otherwise "". */
        @android.webkit.JavascriptInterface
        public String getAccent() {
            return RasTheme.accentHex();
        }
    }

    private String getRasThemeJs() {
        if (rasThemeJs != null) return rasThemeJs;
        try (java.io.InputStream in = getAssets().open("ras_theme.js")) {
            java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
            rasThemeJs = out.toString("UTF-8");
        } catch (Exception e) {
            rasThemeJs = "";
        }
        return rasThemeJs;
    }

    /** Applies the theme to any HTML page (also older cached pages without the built-in theme script). */
    private void injectRasTheme(WebView view) {
        if (view == null) return;
        String mode = RasTheme.isLight() ? "light" : "dark";
        String engine = getRasThemeJs();
        String js = "(function(){try{" + engine + "\n}catch(e){}"
                + "try{if(window.__rasTheme)window.__rasTheme.set('" + mode + "','" + RasTheme.accentHex() + "');}catch(e){}})();";
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.KITKAT) {
            view.evaluateJavascript(js, null);
        } else {
            view.loadUrl("javascript:" + js);
        }
    }

    private String tvRemoteJs = null;

    /** Old TV-only pages (before TV used the phone layout) left in the local cache. */
    private static boolean isOldTvPage(String html) {
        return html != null && (html.contains("tv-nav-item") || html.contains("RasVibe TV Playlist"));
    }

    /** TV edition: puts the TV layer straight into the page HTML, so the page never shows without it
     *  (no phone layout on TV, even for a moment or after a reload). */
    private String tvHtml(String html) {
        if (html == null || html.isEmpty()) return html;
        if (tvRemoteJs == null) injectTvRemote(null);
        if (tvRemoteJs == null || tvRemoteJs.isEmpty() || html.contains("id=\"rasTvLayerScript\"")) return html;
        String tag = "<script id=\"rasTvLayerScript\">(function(){try{" + tvRemoteJs + "\n}catch(e){}})();</script>";
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("<head(\\s[^>]*)?>", java.util.regex.Pattern.CASE_INSENSITIVE).matcher(html);
        if (m.find()) return html.substring(0, m.end()) + tag + html.substring(m.end());
        return tag + html;
    }

    /** Android TV: adds remote (D-pad) focus to the phone pages: arrows move, OK opens, Back closes popups. */
    private void injectTvRemote(WebView view) {
        if (tvRemoteJs == null) {
            try (java.io.InputStream in = getAssets().open("ras_tv_remote.js")) {
                java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
                byte[] buf = new byte[8192];
                int n;
                while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
                tvRemoteJs = out.toString("UTF-8");
            } catch (Exception e) {
                tvRemoteJs = "";
            }
        }
        if (tvRemoteJs.isEmpty() || view == null) return;
        try {
            view.evaluateJavascript("(function(){try{" + tvRemoteJs + "\n}catch(e){}})();", null);
        } catch (Throwable ignored) {}
    }

    /** TV: make sure the TV layer (top bar, 6-column cards, no card icons, remote focus) is really in the page;
     *  if the page was loaded or replaced without it, add it again. */
    private void ensureTvRemote(WebView view) {
        if (view == null || !isTelevision() || !isActivityAlive()) return;
        try {
            view.evaluateJavascript("(function(){try{return window.__rasTvEnsure?window.__rasTvEnsure():'0';}catch(e){return '0';}})()", r -> {
                if (r == null || !r.contains("1")) {
                    injectTvRemote(view);
                }
            });
        } catch (Throwable ignored) {}
    }

    // TV: checks every few seconds that the visible page still has the TV layer (cheap; does nothing when it does)
    private final Runnable tvLayerWatchdog = new Runnable() {
        @Override
        public void run() {
            if (!isActivityAlive() || !isTelevision()) return;
            if (tvHomeView == null && isHomeShowing()) ensureTvRemote(eventWebView);
            if (playlistWebView != null && playlistWebView.getVisibility() == View.VISIBLE) ensureTvRemote(playlistWebView);
            handler.removeCallbacks(this);
            handler.postDelayed(this, 3000);
        }
    };

    private void startTvLayerWatchdog() {
        if (!isTelevision()) return;
        handler.removeCallbacks(tvLayerWatchdog);
        handler.postDelayed(tvLayerWatchdog, 3000);
    }

    private void ensureTvRemoteSoon(WebView view) {
        if (view == null || !isTelevision()) return;
        handler.postDelayed(() -> ensureTvRemote(view), 800);
        handler.postDelayed(() -> ensureTvRemote(view), 2500);
        handler.postDelayed(() -> ensureTvRemote(view), 6000);
    }

    private void configureWebViewSettings(WebView wv) {
        WebSettings s = wv.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setDatabaseEnabled(true);
        s.setLoadsImagesAutomatically(true);
        s.setUseWideViewPort(true);
        s.setLoadWithOverviewMode(true);
        s.setCacheMode(WebSettings.LOAD_DEFAULT);
        s.setAllowFileAccess(true);
        s.setAllowContentAccess(true);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            s.setMixedContentMode(WebSettings.MIXED_CONTENT_ALWAYS_ALLOW);
            android.webkit.CookieManager.getInstance().setAcceptThirdPartyCookies(wv, true);
        }
        wv.setScrollBarStyle(View.SCROLLBARS_INSIDE_OVERLAY);
        wv.setBackgroundColor(RasTheme.c(Color.rgb(13, 17, 23)));
        wv.setWebChromeClient(new WebChromeClient());
        // TV: keep the page's process from being stopped first when memory is short (that blanked and reloaded the page)
        if (isTelevision() && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            try { wv.setRendererPriorityPolicy(WebView.RENDERER_PRIORITY_IMPORTANT, false); } catch (Throwable ignored) {}
        }
        wv.addJavascriptInterface(new RasThemeJsBridge(), "RasThemeBridge");
        wv.setWebViewClient(new WebViewClient() {
            @Override
            public WebResourceResponse shouldInterceptRequest(WebView view, WebResourceRequest request) {
                if (isImageRequest(request)) {
                    WebResourceResponse cached = getCachedOrFetchImage(request);
                    if (cached != null) return cached;
                }
                return super.shouldInterceptRequest(view, request);
            }

            @Override
            public boolean onRenderProcessGone(WebView view, android.webkit.RenderProcessGoneDetail detail) {
                // The page's process was stopped (low memory, common on TVs). Without this the whole app was
                // closed and started again (black screen). Rebuild the screen once instead.
                if (!isFinishing() && !tvRendererRecovering) {
                    tvRendererRecovering = true;
                    handler.post(() -> { if (isActivityAlive()) recreate(); });
                }
                return true;
            }

            @Override
            public void onPageFinished(WebView view, String url) {
                super.onPageFinished(view, url);
                injectRasTheme(view);
                if (isTelevision()) { injectTvRemote(view); ensureTvRemoteSoon(view); startTvLayerWatchdog(); }
                hideHomeLoadingView();
                // Android TV: give the page the remote's focus so arrow keys reach the TV layout
                if (isTelevision() && view.getVisibility() == View.VISIBLE && !fullscreen) view.requestFocus();
                // Clear navigation history so repeated script loads/swaps do not accumulate reload states
                view.clearHistory();
                // Guarantee the EventCode.html loader container is dismissed even if external CDN images hang
                String js = "(function(){ var el = document.getElementById('loader-container'); if(el) el.style.display='none'; })();";
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.KITKAT) {
                    view.evaluateJavascript(js, null);
                } else {
                    view.loadUrl("javascript:" + js);
                }
            }
        });
    }

    public boolean isFavoritePageVisible() {
        return favoritePageOverlay != null && favoritePageOverlay.getVisibility() == View.VISIBLE;
    }

    private void toggleFavoritesFilter() {
        if (isFavoritePageVisible()) {
            hideFavoritePage();
        } else {
            showFavoritePage();
        }
    }

    private void showFavoritePage() {
        if (openTvPageView("favorites")) return;
        if (favoritePageOverlay == null) return;
        hideNetworkStreamPage();
        hideNetworkStreamHistory();
        if (!isMiniPlayerActive && player != null && playerContainer != null
                && playerContainer.getVisibility() == View.VISIBLE) {
            enterInAppMiniPlayer();
        }
        if (fullscreen) {
            toggleFullscreen();
        }
        if (inputScroll != null) {
            inputScroll.setVisibility(View.VISIBLE);
        }
        if (downloadPageOverlay != null) downloadPageOverlay.setVisibility(View.GONE);
        if (eventWebView != null) setHomeVisibility(View.GONE);
        if (playlistWebView != null) playlistWebView.setVisibility(View.GONE);

        refreshFavoritePage();
        favoritePageOverlay.setVisibility(View.VISIBLE);
        if (isTelevision()) {
            applyRemoteFocusRing(favoritePageOverlay);
            favoritePageOverlay.post(() -> focusFirstNow(favoritePageOverlay));
        }
        isFavoritesFilterActive = true;
        updateFavoriteTopIcon();

        if (eventWebView != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.KITKAT) {
            eventWebView.evaluateJavascript("localStorage.getItem('rasvibe_fav_movies')", val -> {
                if (val != null && !val.equals("null") && !val.trim().isEmpty()) {
                    String unquoted = val;
                    if (unquoted.length() >= 2 && unquoted.charAt(0) == '"' && unquoted.charAt(unquoted.length() - 1) == '"') {
                        try {
                            unquoted = new org.json.JSONTokener(unquoted).nextValue().toString();
                        } catch (Exception ignored) {}
                    }
                    saveFavoritesFromWeb(unquoted);
                }
            });
        }
    }

    private void hideFavoritePage() {
        if (favoritePageOverlay != null) favoritePageOverlay.setVisibility(View.GONE);
        isFavoritesFilterActive = false;
        updateFavoriteTopIcon();

        if (playlistWebView != null) {
            playlistWebView.setVisibility(isPlaylistViewActive ? View.VISIBLE : View.GONE);
        }
        if (eventWebView != null) {
            setHomeVisibility(isPlaylistViewActive ? View.GONE : View.VISIBLE);
            if (tvHomeView != null && !isPlaylistViewActive) handler.post(this::focusHome);
        }
    }

    private void buildFavoritePage(FrameLayout parent) {
        favoritePageOverlay = new FrameLayout(this);
        favoritePageOverlay.setBackgroundColor(RasTheme.c(BG_COLOR));
        favoritePageOverlay.setClickable(true);
        favoritePageOverlay.setFocusable(true);
        favoritePageOverlay.setVisibility(View.GONE);

        LinearLayout contentWrapper = new LinearLayout(this);
        contentWrapper.setOrientation(LinearLayout.VERTICAL);

        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(dp(14), dp(10), dp(14), dp(10));

        FrameLayout backButton = new FrameLayout(this);
        backButton.setClickable(true);
        backButton.setFocusable(true);
        GradientDrawable backBg = new GradientDrawable();
        backBg.setColor(RasTheme.c(Color.argb(170, 32, 45, 64)));
        backBg.setCornerRadius(dp(20));
        backBg.setStroke(dp(1), RasTheme.c(Color.argb(55, 255, 255, 255)));
        backButton.setBackground(backBg);

        ImageView backIcon = new ImageView(this);
        backIcon.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        backIcon.setImageDrawable(createDownloadsBackArrow());
        backButton.addView(backIcon, new FrameLayout.LayoutParams(-1, -1));
        backButton.setOnClickListener(v -> hideFavoritePage());
        header.addView(backButton, new LinearLayout.LayoutParams(dp(40), dp(40)));

        LinearLayout titleCol = new LinearLayout(this);
        titleCol.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams titleColParams = new LinearLayout.LayoutParams(0, -2, 1f);
        titleColParams.leftMargin = dp(14);

        TextView title = new TextView(this);
        title.setText("Favorite Videos");
        title.setTextColor(RasTheme.c(Color.WHITE));
        title.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 18);
        title.setTypeface(null, Typeface.BOLD);
        titleCol.addView(title);

        favoriteHeaderCount = new TextView(this);
        favoriteHeaderCount.setText("Favorites list");
        favoriteHeaderCount.setTextColor(RasTheme.c(Color.rgb(148, 163, 184)));
        favoriteHeaderCount.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 12);
        titleCol.addView(favoriteHeaderCount);

        header.addView(titleCol, titleColParams);

        TextView clearAllBtn = new TextView(this);
        clearAllBtn.setText("Clear all");
        clearAllBtn.setTextColor(RasTheme.c(Color.rgb(248, 113, 113)));
        clearAllBtn.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 12);
        clearAllBtn.setPadding(dp(10), dp(6), dp(10), dp(6));
        clearAllBtn.setClickable(true);
        clearAllBtn.setFocusable(true);
        GradientDrawable clearBg = new GradientDrawable();
        clearBg.setColor(RasTheme.c(Color.argb(40, 248, 113, 113)));
        clearBg.setCornerRadius(dp(12));
        clearAllBtn.setBackground(clearBg);
        clearAllBtn.setOnClickListener(v -> confirmClearAllFavorites());
        header.addView(clearAllBtn, new LinearLayout.LayoutParams(-2, -2));

        contentWrapper.addView(header, new LinearLayout.LayoutParams(-1, -2));

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setVerticalScrollBarEnabled(false);

        favoriteListContainer = new LinearLayout(this);
        favoriteListContainer.setOrientation(LinearLayout.VERTICAL);
        favoriteListContainer.setPadding(dp(12), dp(6), dp(12), dp(32));
        scroll.addView(favoriteListContainer, new ScrollView.LayoutParams(-1, -2));

        contentWrapper.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1f));

        favoritePageOverlay.addView(contentWrapper, new FrameLayout.LayoutParams(-1, -1));
        parent.addView(favoritePageOverlay, new FrameLayout.LayoutParams(-1, -1));
    }

    private void refreshFavoritePage() {
        if (favoriteListContainer == null) return;
        if (!isTelevision()) { refreshFavoritePageInner(); return; }
        int focusIndex = -1;
        View f = getCurrentFocus();
        if (f != null && isInside(f, favoriteListContainer)) {
            focusIndex = favoriteListContainer.getFocusables(View.FOCUS_DOWN).indexOf(f);
        }
        refreshFavoritePageInner();
        applyRemoteFocusRing(favoriteListContainer);
        if (favoritePageOverlay != null && favoritePageOverlay.getVisibility() == View.VISIBLE) {
            ArrayList<View> list = favoriteListContainer.getFocusables(View.FOCUS_DOWN);
            if (focusIndex >= 0 && !list.isEmpty()) list.get(Math.min(focusIndex, list.size() - 1)).requestFocus();
            else if (focusIndex >= 0 || getCurrentFocus() == null) focusFirstNow(favoritePageOverlay);
        }
    }

    private void refreshFavoritePageInner() {
        favoriteListContainer.removeAllViews();

        List<JSONObject> items = getFavoriteItemsList();

        if (favoriteHeaderCount != null) {
            favoriteHeaderCount.setText(items.isEmpty() ? "List is empty" : items.size() + " videos saved");
        }

        if (items.isEmpty()) {
            LinearLayout emptyBox = new LinearLayout(this);
            emptyBox.setOrientation(LinearLayout.VERTICAL);
            emptyBox.setGravity(Gravity.CENTER);
            emptyBox.setPadding(dp(20), dp(70), dp(20), dp(40));

            FrameLayout starCircle = new FrameLayout(this);
            GradientDrawable circleBg = new GradientDrawable();
            circleBg.setShape(GradientDrawable.OVAL);
            circleBg.setColor(RasTheme.c(Color.argb(45, 250, 204, 21)));
            circleBg.setStroke(dp(2), RasTheme.c(Color.argb(120, 250, 204, 21)));
            starCircle.setBackground(circleBg);

            TextView starIcon = new TextView(this);
            starIcon.setText("★");
            starIcon.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 32);
            starIcon.setTextColor(RasTheme.c(Color.rgb(250, 204, 21)));
            starIcon.setGravity(Gravity.CENTER);
            starCircle.addView(starIcon, new FrameLayout.LayoutParams(-1, -1));

            emptyBox.addView(starCircle, new LinearLayout.LayoutParams(dp(70), dp(70)));

            TextView emptyTitle = new TextView(this);
            emptyTitle.setText("No favorite videos yet");
            emptyTitle.setTextColor(RasTheme.c(Color.WHITE));
            emptyTitle.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 16);
            emptyTitle.setTypeface(null, Typeface.BOLD);
            emptyTitle.setGravity(Gravity.CENTER);
            LinearLayout.LayoutParams titleP = new LinearLayout.LayoutParams(-2, -2);
            titleP.topMargin = dp(16);
            emptyBox.addView(emptyTitle, titleP);

            TextView emptySubtitle = new TextView(this);
            emptySubtitle.setText("Tap the star (★) in any video's options popup to see your favorite videos in this list.");
            emptySubtitle.setTextColor(RasTheme.c(Color.rgb(148, 163, 184)));
            emptySubtitle.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 13);
            emptySubtitle.setGravity(Gravity.CENTER);
            LinearLayout.LayoutParams subP = new LinearLayout.LayoutParams(-2, -2);
            subP.topMargin = dp(8);
            subP.leftMargin = dp(24);
            subP.rightMargin = dp(24);
            emptyBox.addView(emptySubtitle, subP);

            favoriteListContainer.addView(emptyBox, new LinearLayout.LayoutParams(-1, -2));
            return;
        }

        for (int i = 0; i < items.size(); i++) {
            final int index = i;
            final JSONObject item = items.get(i);
            View card = buildFavoriteCard(item, index);
            favoriteListContainer.addView(card);
        }
    }

    private List<JSONObject> getFavoriteItemsList() {
        List<JSONObject> list = new ArrayList<>();
        try {
            String json = getSharedPreferences(PREFS_FAVORITES, MODE_PRIVATE)
                    .getString(KEY_FAVORITES_DATA, "[]");
            JSONArray arr = new JSONArray(json);
            for (int i = 0; i < arr.length(); i++) {
                list.add(arr.getJSONObject(i));
            }
        } catch (Exception ignored) {}
        return list;
    }

    private View buildFavoriteCard(JSONObject item, int index) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.HORIZONTAL);
        card.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams cardParams = new LinearLayout.LayoutParams(-1, -2);
        cardParams.bottomMargin = dp(11);
        card.setLayoutParams(cardParams);

        GradientDrawable cardBg = new GradientDrawable();
        cardBg.setColor(RasTheme.c(Color.rgb(18, 25, 39)));
        cardBg.setCornerRadius(dp(14));
        cardBg.setStroke(dp(1), RasTheme.c(Color.argb(40, 255, 255, 255)));
        card.setBackground(cardBg);
        card.setPadding(dp(10), dp(10), dp(10), dp(10));
        card.setClickable(true);
        card.setFocusable(true);
        card.setOnClickListener(v -> playFavoriteMovie(item));

        // Thumbnail Container
        FrameLayout thumbBox = new FrameLayout(this);
        GradientDrawable thumbBg = new GradientDrawable();
        thumbBg.setColor(RasTheme.c(Color.rgb(12, 17, 28)));
        thumbBg.setCornerRadius(dp(10));
        thumbBox.setBackground(thumbBg);
        thumbBox.setClipToOutline(true);

        int thumbW = dp(96);
        int thumbH = dp(64);
        LinearLayout.LayoutParams thumbParams = new LinearLayout.LayoutParams(thumbW, thumbH);
        thumbParams.rightMargin = dp(12);

        ImageView thumbView = new ImageView(this);
        thumbView.setScaleType(ImageView.ScaleType.CENTER_CROP);
        thumbBox.addView(thumbView, new FrameLayout.LayoutParams(-1, -1));

        String imgUrl = item.optString("img", item.optString("thumbnail", ""));
        if (!imgUrl.isEmpty()) {
            loadFavoriteThumbnail(imgUrl, thumbView);
        } else {
            TextView iconHolder = new TextView(this);
            iconHolder.setText("▶");
            iconHolder.setTextColor(RasTheme.c(Color.rgb(100, 116, 139)));
            iconHolder.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 22);
            iconHolder.setGravity(Gravity.CENTER);
            thumbBox.addView(iconHolder, new FrameLayout.LayoutParams(-1, -1));
        }

        // Star badge in corner of thumbnail
        TextView starBadge = new TextView(this);
        starBadge.setText("★");
        starBadge.setTextColor(RasTheme.c(Color.rgb(250, 204, 21)));
        starBadge.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 11);
        starBadge.setPadding(dp(4), dp(2), dp(4), dp(2));
        GradientDrawable badgeBg = new GradientDrawable();
        badgeBg.setColor(RasTheme.c(Color.argb(200, 15, 23, 42)));
        badgeBg.setCornerRadius(dp(4));
        starBadge.setBackground(badgeBg);
        FrameLayout.LayoutParams badgeParams = new FrameLayout.LayoutParams(-2, -2, Gravity.TOP | Gravity.START);
        badgeParams.leftMargin = dp(4);
        badgeParams.topMargin = dp(4);
        thumbBox.addView(starBadge, badgeParams);

        card.addView(thumbBox, thumbParams);

        // Details column
        LinearLayout infoCol = new LinearLayout(this);
        infoCol.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams infoParams = new LinearLayout.LayoutParams(0, -2, 1f);
        infoParams.rightMargin = dp(8);

        TextView titleView = new TextView(this);
        titleView.setText(item.optString("title", "Unknown video"));
        titleView.setTextColor(RasTheme.c(Color.WHITE));
        titleView.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 14.5f);
        titleView.setTypeface(null, Typeface.BOLD);
        titleView.setMaxLines(2);
        titleView.setEllipsize(TextUtils.TruncateAt.END);
        infoCol.addView(titleView);

        String details = item.optString("details", "");
        if (!details.isEmpty()) {
            TextView descView = new TextView(this);
            descView.setText(details);
            descView.setTextColor(RasTheme.c(Color.rgb(148, 163, 184)));
            descView.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 11.5f);
            descView.setMaxLines(1);
            descView.setEllipsize(TextUtils.TruncateAt.END);
            LinearLayout.LayoutParams descParams = new LinearLayout.LayoutParams(-2, -2);
            descParams.topMargin = dp(3);
            infoCol.addView(descView, descParams);
        }

        TextView playHint = new TextView(this);
        playHint.setText("▶ Tap to watch");
        playHint.setTextColor(RasTheme.c(Color.rgb(56, 189, 248)));
        playHint.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 11);
        LinearLayout.LayoutParams hintParams = new LinearLayout.LayoutParams(-2, -2);
        hintParams.topMargin = dp(4);
        infoCol.addView(playHint, hintParams);

        card.addView(infoCol, infoParams);

        // Action Buttons Column
        LinearLayout actionsCol = new LinearLayout(this);
        actionsCol.setOrientation(LinearLayout.HORIZONTAL);
        actionsCol.setGravity(Gravity.CENTER_VERTICAL);

        // Delete button
        FrameLayout delBtn = new FrameLayout(this);
        delBtn.setClickable(true);
        delBtn.setFocusable(true);
        GradientDrawable delBg = new GradientDrawable();
        delBg.setColor(RasTheme.c(Color.argb(35, 239, 68, 68)));
        delBg.setCornerRadius(dp(16));
        delBg.setStroke(dp(1), RasTheme.c(Color.argb(70, 239, 68, 68)));
        delBtn.setBackground(delBg);

        TextView delIcon = new TextView(this);
        delIcon.setText("🗑");
        delIcon.setTextColor(RasTheme.c(Color.rgb(248, 113, 113)));
        delIcon.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 13);
        delIcon.setGravity(Gravity.CENTER);
        delBtn.addView(delIcon, new FrameLayout.LayoutParams(-1, -1));
        delBtn.setOnClickListener(v -> removeFavoriteItem(index));

        actionsCol.addView(delBtn, new LinearLayout.LayoutParams(dp(32), dp(32)));

        card.addView(actionsCol, new LinearLayout.LayoutParams(-2, -2));
        return card;
    }

    private void loadFavoriteThumbnail(String imageUrl, ImageView targetView) {
        if (imageUrl == null || imageUrl.trim().isEmpty() || targetView == null) return;
        final String cleanUrl = imageUrl.trim();
        targetView.setTag(cleanUrl);

        FAV_THUMB_EXECUTOR.execute(() -> {
            try {
                Bitmap bmp = null;
                String key = sha256Hex(cleanUrl);
                File dir = new File(getCacheDir(), IMG_CACHE_DIR_NAME);
                File f = (key != null) ? new File(dir, key + ".bin") : null;
                if (f != null && f.exists() && f.length() > 0) {
                    bmp = BitmapFactory.decodeFile(f.getAbsolutePath());
                }
                if (bmp == null) {
                    Request req = new Request.Builder().url(cleanUrl).build();
                    try (Response resp = getImageHttpClient().newCall(req).execute()) {
                        if (resp.isSuccessful() && resp.body() != null) {
                            byte[] bytes = resp.body().bytes();
                            if (key != null) {
                                if (!dir.exists()) dir.mkdirs();
                                try (FileOutputStream fos = new FileOutputStream(f)) {
                                    fos.write(bytes);
                                }
                            }
                            bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.length);
                        }
                    }
                }
                if (bmp != null) {
                    final Bitmap finalBmp = bmp;
                    runOnUiThread(() -> {
                        if (cleanUrl.equals(targetView.getTag())) {
                            targetView.setImageBitmap(finalBmp);
                        }
                    });
                }
            } catch (Exception ignored) {}
        });
    }

    private void saveFavoritesFromWeb(String favJson) {
        if (favJson == null || favJson.trim().isEmpty() || favJson.equals("null")) return;
        try {
            new JSONArray(favJson);
            getSharedPreferences(PREFS_FAVORITES, MODE_PRIVATE)
                    .edit()
                    .putString(KEY_FAVORITES_DATA, favJson)
                    .apply();
            if (isFavoritePageVisible()) {
                runOnUiThread(this::refreshFavoritePage);
            }
        } catch (Exception ignored) {}
    }

    private void removeFavoriteItem(int index) {
        try {
            String jsonStr = getSharedPreferences(PREFS_FAVORITES, MODE_PRIVATE)
                    .getString(KEY_FAVORITES_DATA, "[]");
            JSONArray arr = new JSONArray(jsonStr);
            if (index >= 0 && index < arr.length()) {
                JSONObject removed = arr.getJSONObject(index);
                String removedTitle = removed.optString("title", "");
                JSONArray updated = new JSONArray();
                for (int i = 0; i < arr.length(); i++) {
                    if (i != index) updated.put(arr.getJSONObject(i));
                }
                getSharedPreferences(PREFS_FAVORITES, MODE_PRIVATE)
                        .edit()
                        .putString(KEY_FAVORITES_DATA, updated.toString())
                        .apply();
                refreshFavoritePage();
                toast("Removed from favorites");

                if (!removedTitle.isEmpty() && eventWebView != null) {
                    String js = "if (typeof onFavoriteRemovedFromNative === 'function') { onFavoriteRemovedFromNative(" + org.json.JSONObject.quote(removedTitle) + "); }";
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.KITKAT) {
                        eventWebView.evaluateJavascript(js, null);
                    } else {
                        eventWebView.loadUrl("javascript:" + js);
                    }
                }
            }
        } catch (Exception ignored) {}
    }

    private void confirmClearAllFavorites() {
        if (!isActivityAlive()) return;
        try {
            new androidx.appcompat.app.AlertDialog.Builder(this)
                .setTitle("Clear favorites list?")
                .setMessage("Do you want to remove all favorite videos?")
                .setPositiveButton("Delete", (dialog, which) -> {
                    getSharedPreferences(PREFS_FAVORITES, MODE_PRIVATE)
                            .edit()
                            .putString(KEY_FAVORITES_DATA, "[]")
                            .apply();
                    refreshFavoritePage();
                    if (eventWebView != null) {
                        String js = "localStorage.setItem('rasvibe_fav_movies', '[]');";
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.KITKAT) {
                            eventWebView.evaluateJavascript(js, null);
                        } else {
                            eventWebView.loadUrl("javascript:" + js);
                        }
                    }
                    toast("All favorites removed");
                })
                .setNegativeButton("Cancel", null)
                .show();
        } catch (Exception ignored) {}
    }

    private void playFavoriteMovie(JSONObject item) {
        if (item == null) return;
        String title = item.optString("title", "").trim();
        String thumb = item.optString("img", item.optString("thumbnail", "")).trim();
        String rawLink = item.optString("link", item.optString("videoUrl", "")).trim();

        hideFavoritePage();

        currentMovieTitle = title;
        playerOverlayTitle = title;
        pageOverlayTitle = title;
        currentMovieThumbnailUrl = thumb;

        if (rawLink.contains(",,")) {
            List<EpisodeItem> linkItems = parseEpisodeList(rawLink);
            if (!linkItems.isEmpty()) {
                renderEpisodeButtons(linkItems);
                if (playerContainer != null) {
                    playerContainer.setVisibility(View.VISIBLE);
                    updatePipParams();
                }
                return;
            }
        }

        if (!rawLink.isEmpty()) {
            hideEpisodeButtons();
            if (urlInput != null) {
                urlInput.setText(rawLink);
                urlInput.setSelection(urlInput.getText().length());
            }
            setStatus(!title.isEmpty() ? "Playing: " + title : "Playing favorite");
            if (playerContainer != null) {
                playerContainer.setVisibility(View.VISIBLE);
                updatePipParams();
            }
            playStream();
        }
    }

    private void updateFavoriteTopIcon() {
        if (favoriteTopIcon != null) {
            if (isFavoritesFilterActive) {
                favoriteTopIcon.setColorFilter(RasTheme.c(Color.rgb(250, 204, 21)));
            } else {
                favoriteTopIcon.setColorFilter(RasTheme.c(Color.WHITE));
            }
        }
    }

    // ==========================================
    // WATCH HISTORY (লাস্ট ১০০ প্লে হিস্টরি)
    // ==========================================

    private void recordWatchHistory(String title, String url, String thumbnail, String rawLink, boolean isOffline) {
        if (url == null || url.trim().isEmpty()) return;
        final String cleanUrl = url.trim();
        final String cleanTitle = (title != null && !title.trim().isEmpty()) ? title.trim() : "Videos";
        final String cleanThumb = (thumbnail != null) ? thumbnail.trim() : "";
        final String cleanRawLink = (rawLink != null) ? rawLink.trim() : "";

        FAV_THUMB_EXECUTOR.execute(() -> {
            try {
                SharedPreferences sp = getSharedPreferences(PREFS_WATCH_HISTORY, MODE_PRIVATE);
                String jsonStr = sp.getString(KEY_WATCH_HISTORY_ITEMS, "[]");
                JSONArray arr = new JSONArray(jsonStr);

                JSONArray updated = new JSONArray();
                JSONObject newItem = new JSONObject();
                newItem.put("title", cleanTitle);
                newItem.put("url", cleanUrl);
                newItem.put("thumbnail", cleanThumb);
                newItem.put("rawLink", cleanRawLink);
                newItem.put("isOffline", isOffline);
                newItem.put("timestamp", System.currentTimeMillis());

                SimpleDateFormat sdf = new SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault());
                newItem.put("playedAt", sdf.format(new Date()));

                updated.put(newItem);

                int count = 1;
                for (int i = 0; i < arr.length() && count < MAX_WATCH_HISTORY_ITEMS; i++) {
                    JSONObject old = arr.optJSONObject(i);
                    if (old == null) continue;
                    String oldUrl = old.optString("url", "");
                    String oldTitle = old.optString("title", "");
                    // Skip duplicate (same URL or identical title) so newest entry stays on top
                    if (cleanUrl.equals(oldUrl) || (!cleanTitle.isEmpty() && cleanTitle.equalsIgnoreCase(oldTitle))) {
                        continue;
                    }
                    updated.put(old);
                    count++;
                }

                sp.edit().putString(KEY_WATCH_HISTORY_ITEMS, updated.toString()).apply();

                runOnUiThread(() -> {
                    if (isWatchHistoryVisible()) {
                        refreshWatchHistoryPage();
                    }
                });
            } catch (Exception ignored) {}
        });
    }

    private boolean isWatchHistoryVisible() {
        return watchHistoryOverlay != null && watchHistoryOverlay.getVisibility() == View.VISIBLE;
    }

    private void showWatchHistoryPage() {
        if (watchHistoryOverlay == null) return;
        refreshWatchHistoryPage();
        watchHistoryOverlay.setVisibility(View.VISIBLE);
    }

    private void hideWatchHistoryPage() {
        if (watchHistoryOverlay != null) {
            watchHistoryOverlay.setVisibility(View.GONE);
        }
    }

    private List<JSONObject> getWatchHistoryItemsList() {
        List<JSONObject> list = new ArrayList<>();
        try {
            String json = getSharedPreferences(PREFS_WATCH_HISTORY, MODE_PRIVATE)
                    .getString(KEY_WATCH_HISTORY_ITEMS, "[]");
            JSONArray arr = new JSONArray(json);
            for (int i = 0; i < arr.length(); i++) {
                list.add(arr.getJSONObject(i));
            }
        } catch (Exception ignored) {}
        return list;
    }


    // ==========================================
    // SOCIAL MEDIA BAR (FACEBOOK, WHATSAPP, TELEGRAM)
    // ==========================================

    private void buildSocialMediaCard(LinearLayout parent) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.HORIZONTAL);
        card.setGravity(Gravity.CENTER);
        card.setPadding(dp(8), dp(8), dp(8), dp(8));

        GradientDrawable cardBg = new GradientDrawable();
        cardBg.setColor(RasTheme.c(Color.argb(160, 24, 34, 53))); // Soft dark slate #182235
        cardBg.setCornerRadius(dp(12));
        cardBg.setStroke(dp(1), RasTheme.c(Color.argb(45, 255, 255, 255)));
        card.setBackground(cardBg);

        // Facebook Item
        card.addView(createSocialIconItem("Facebook", R.drawable.ic_social_facebook, RasTheme.c(Color.rgb(24, 119, 242)), () -> {
            String fbUrl = AppConfig.getFacebookUrl(this);
            openSocialUrl(fbUrl, "com.facebook.katana");
        }), new LinearLayout.LayoutParams(0, -2, 1f));

        // WhatsApp Item
        card.addView(createSocialIconItem("WhatsApp", R.drawable.ic_social_whatsapp, RasTheme.c(Color.rgb(37, 211, 102)), () -> {
            String waUrl = AppConfig.getWhatsappUrl(this);
            openSocialUrl(waUrl, "com.whatsapp");
        }), new LinearLayout.LayoutParams(0, -2, 1f));

        // Telegram Item
        card.addView(createSocialIconItem("Telegram", R.drawable.ic_social_telegram, RasTheme.c(Color.rgb(34, 158, 217)), () -> {
            String tgUrl = AppConfig.getTelegramUrl(this);
            openSocialUrl(tgUrl, "org.telegram.messenger");
        }), new LinearLayout.LayoutParams(0, -2, 1f));

        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
        params.bottomMargin = dp(14);
        parent.addView(card, params);
    }

    private View createSocialIconItem(String label, int iconResId, int brandColor, Runnable onClick) {
        LinearLayout item = new LinearLayout(this);
        item.setOrientation(LinearLayout.VERTICAL);
        item.setGravity(Gravity.CENTER);
        item.setPadding(dp(4), dp(4), dp(4), dp(4));
        item.setClickable(true);
        item.setFocusable(true);

        FrameLayout iconCircle = new FrameLayout(this);
        GradientDrawable circleBg = new GradientDrawable();
        circleBg.setShape(GradientDrawable.OVAL);
        circleBg.setColor(RasTheme.c(Color.argb(40, Color.red(brandColor), Color.green(brandColor), Color.blue(brandColor))));
        circleBg.setStroke(dp(1), RasTheme.c(Color.argb(120, Color.red(brandColor), Color.green(brandColor), Color.blue(brandColor))));
        iconCircle.setBackground(circleBg);

        ImageView icon = new ImageView(this);
        icon.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        if (iconResId != 0) {
            icon.setImageResource(iconResId);
        }
        icon.setPadding(dp(7), dp(7), dp(7), dp(7));
        iconCircle.addView(icon, new FrameLayout.LayoutParams(-1, -1));

        item.addView(iconCircle, new LinearLayout.LayoutParams(dp(38), dp(38)));

        TextView labelText = new TextView(this);
        labelText.setText(label);
        labelText.setTextColor(RasTheme.c(Color.rgb(203, 213, 225)));
        labelText.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 11);
        labelText.setTypeface(null, Typeface.BOLD);
        labelText.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
        lp.topMargin = dp(4);
        item.addView(labelText, lp);

        item.setOnClickListener(v -> onClick.run());
        return item;
    }

    private void openSocialUrl(String url, String packageName) {
        if (url == null || url.trim().isEmpty() || url.trim().equalsIgnoreCase("null")) {
            toast("Link Not Found");
            return;
        }
        String cleanUrl = url.trim();
        // WhatsApp number formatting helper
        if (packageName != null && packageName.contains("whatsapp") && !cleanUrl.startsWith("http://") && !cleanUrl.startsWith("https://")) {
            String digits = cleanUrl.replaceAll("[^0-9]", "");
            if (!digits.isEmpty()) {
                cleanUrl = "https://wa.me/" + digits;
            }
        } else if (!cleanUrl.startsWith("http://") && !cleanUrl.startsWith("https://")) {
            cleanUrl = "https://" + cleanUrl;
        }

        try {
            Uri uri = Uri.parse(cleanUrl);
            Intent intent = new Intent(Intent.ACTION_VIEW, uri);
            if (packageName != null) {
                intent.setPackage(packageName);
            }
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(intent);
        } catch (Exception e) {
            try {
                // If specific app is not installed, open in browser
                Intent fallback = new Intent(Intent.ACTION_VIEW, Uri.parse(cleanUrl));
                fallback.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                startActivity(fallback);
            } catch (Exception ignored) {
                toast("Link Not Found");
            }
        }
    }

    private void buildWatchHistoryPage(FrameLayout parent) {
        watchHistoryOverlay = new FrameLayout(this);
        watchHistoryOverlay.setBackgroundColor(RasTheme.c(BG_COLOR));
        watchHistoryOverlay.setClickable(true);
        watchHistoryOverlay.setFocusable(true);
        watchHistoryOverlay.setVisibility(View.GONE);

        LinearLayout contentWrapper = new LinearLayout(this);
        contentWrapper.setOrientation(LinearLayout.VERTICAL);

        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(dp(14), dp(10), dp(14), dp(10));

        FrameLayout backButton = new FrameLayout(this);
        backButton.setClickable(true);
        backButton.setFocusable(true);
        GradientDrawable backBg = new GradientDrawable();
        backBg.setColor(RasTheme.c(Color.argb(170, 32, 45, 64)));
        backBg.setCornerRadius(dp(20));
        backBg.setStroke(dp(1), RasTheme.c(Color.argb(55, 255, 255, 255)));
        backButton.setBackground(backBg);

        ImageView backIcon = new ImageView(this);
        backIcon.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        backIcon.setImageDrawable(createDownloadsBackArrow());
        backButton.addView(backIcon, new FrameLayout.LayoutParams(-1, -1));
        backButton.setOnClickListener(v -> hideWatchHistoryPage());
        header.addView(backButton, new LinearLayout.LayoutParams(dp(40), dp(40)));

        LinearLayout titleCol = new LinearLayout(this);
        titleCol.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams titleColParams = new LinearLayout.LayoutParams(0, -2, 1f);
        titleColParams.leftMargin = dp(14);

        TextView title = new TextView(this);
        title.setText("Watch Video History");
        title.setTextColor(RasTheme.c(Color.WHITE));
        title.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 18);
        title.setTypeface(null, Typeface.BOLD);
        titleCol.addView(title);

        watchHistoryHeaderCount = new TextView(this);
        watchHistoryHeaderCount.setText("Recently watched movie videos (max 100)");
        watchHistoryHeaderCount.setTextColor(RasTheme.c(Color.rgb(148, 163, 184)));
        watchHistoryHeaderCount.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 12);
        titleCol.addView(watchHistoryHeaderCount);

        header.addView(titleCol, titleColParams);

        TextView clearAllBtn = new TextView(this);
        clearAllBtn.setText("Clear all");
        clearAllBtn.setTextColor(RasTheme.c(Color.rgb(248, 113, 113)));
        clearAllBtn.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 12);
        clearAllBtn.setPadding(dp(10), dp(6), dp(10), dp(6));
        clearAllBtn.setClickable(true);
        clearAllBtn.setFocusable(true);
        GradientDrawable clearBg = new GradientDrawable();
        clearBg.setColor(RasTheme.c(Color.argb(40, 248, 113, 113)));
        clearBg.setCornerRadius(dp(12));
        clearAllBtn.setBackground(clearBg);
        clearAllBtn.setOnClickListener(v -> confirmClearWatchHistory());
        header.addView(clearAllBtn, new LinearLayout.LayoutParams(-2, -2));

        contentWrapper.addView(header, new LinearLayout.LayoutParams(-1, -2));

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setVerticalScrollBarEnabled(false);

        watchHistoryListContainer = new LinearLayout(this);
        watchHistoryListContainer.setOrientation(LinearLayout.VERTICAL);
        watchHistoryListContainer.setPadding(dp(12), dp(6), dp(12), dp(32));
        scroll.addView(watchHistoryListContainer, new ScrollView.LayoutParams(-1, -2));

        contentWrapper.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1f));

        watchHistoryOverlay.addView(contentWrapper, new FrameLayout.LayoutParams(-1, -1));
        parent.addView(watchHistoryOverlay, new FrameLayout.LayoutParams(-1, -1));
    }

    private void refreshWatchHistoryPage() {
        if (watchHistoryListContainer == null) return;
        watchHistoryListContainer.removeAllViews();

        List<JSONObject> items = getWatchHistoryItemsList();

        if (watchHistoryHeaderCount != null) {
            watchHistoryHeaderCount.setText(items.isEmpty() ? "No history" : items.size() + " videos saved (max 100)");
        }

        if (items.isEmpty()) {
            LinearLayout emptyBox = new LinearLayout(this);
            emptyBox.setOrientation(LinearLayout.VERTICAL);
            emptyBox.setGravity(Gravity.CENTER);
            emptyBox.setPadding(dp(20), dp(70), dp(20), dp(40));

            FrameLayout clockCircle = new FrameLayout(this);
            GradientDrawable circleBg = new GradientDrawable();
            circleBg.setShape(GradientDrawable.OVAL);
            circleBg.setColor(RasTheme.c(Color.argb(45, 56, 189, 248)));
            circleBg.setStroke(dp(2), RasTheme.c(Color.argb(120, 56, 189, 248)));
            clockCircle.setBackground(circleBg);

            TextView clockIcon = new TextView(this);
            clockIcon.setText("🕒");
            clockIcon.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 32);
            clockIcon.setGravity(Gravity.CENTER);
            clockCircle.addView(clockIcon, new FrameLayout.LayoutParams(-1, -1));

            emptyBox.addView(clockCircle, new LinearLayout.LayoutParams(dp(70), dp(70)));

            TextView emptyTitle = new TextView(this);
            emptyTitle.setText("No movie videos watched yet");
            emptyTitle.setTextColor(RasTheme.c(Color.WHITE));
            emptyTitle.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 16);
            emptyTitle.setTypeface(null, Typeface.BOLD);
            emptyTitle.setGravity(Gravity.CENTER);
            LinearLayout.LayoutParams titleP = new LinearLayout.LayoutParams(-2, -2);
            titleP.topMargin = dp(16);
            emptyBox.addView(emptyTitle, titleP);

            TextView emptySubtitle = new TextView(this);
            emptySubtitle.setText("Videos you play from the Movie section are saved here automatically so you can watch them again easily.");
            emptySubtitle.setTextColor(RasTheme.c(Color.rgb(148, 163, 184)));
            emptySubtitle.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 13);
            emptySubtitle.setGravity(Gravity.CENTER);
            LinearLayout.LayoutParams subP = new LinearLayout.LayoutParams(-2, -2);
            subP.topMargin = dp(8);
            subP.leftMargin = dp(24);
            subP.rightMargin = dp(24);
            emptyBox.addView(emptySubtitle, subP);

            watchHistoryListContainer.addView(emptyBox, new LinearLayout.LayoutParams(-1, -2));
            return;
        }

        for (int i = 0; i < items.size(); i++) {
            final int index = i;
            final JSONObject item = items.get(i);
            View card = buildWatchHistoryCard(item, index);
            watchHistoryListContainer.addView(card);
        }
    }

    private View buildWatchHistoryCard(JSONObject item, int index) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.HORIZONTAL);
        card.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams cardParams = new LinearLayout.LayoutParams(-1, -2);
        cardParams.bottomMargin = dp(11);
        card.setLayoutParams(cardParams);

        GradientDrawable cardBg = new GradientDrawable();
        cardBg.setColor(RasTheme.c(Color.rgb(18, 25, 39)));
        cardBg.setCornerRadius(dp(14));
        cardBg.setStroke(dp(1), RasTheme.c(Color.argb(40, 255, 255, 255)));
        card.setBackground(cardBg);
        card.setPadding(dp(10), dp(10), dp(10), dp(10));
        card.setClickable(true);
        card.setFocusable(true);
        card.setOnClickListener(v -> playWatchHistoryItem(item));

        // Thumbnail Container
        FrameLayout thumbBox = new FrameLayout(this);
        GradientDrawable thumbBg = new GradientDrawable();
        thumbBg.setColor(RasTheme.c(Color.rgb(12, 17, 28)));
        thumbBg.setCornerRadius(dp(10));
        thumbBox.setBackground(thumbBg);
        thumbBox.setClipToOutline(true);

        int thumbW = dp(96);
        int thumbH = dp(64);
        LinearLayout.LayoutParams thumbParams = new LinearLayout.LayoutParams(thumbW, thumbH);
        thumbParams.rightMargin = dp(12);

        ImageView thumbView = new ImageView(this);
        thumbView.setScaleType(ImageView.ScaleType.CENTER_CROP);
        thumbBox.addView(thumbView, new FrameLayout.LayoutParams(-1, -1));

        String imgUrl = item.optString("thumbnail", "");
        if (!imgUrl.isEmpty()) {
            loadFavoriteThumbnail(imgUrl, thumbView);
        } else {
            TextView iconHolder = new TextView(this);
            iconHolder.setText("▶");
            iconHolder.setTextColor(RasTheme.c(Color.rgb(100, 116, 139)));
            iconHolder.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 22);
            iconHolder.setGravity(Gravity.CENTER);
            thumbBox.addView(iconHolder, new FrameLayout.LayoutParams(-1, -1));
        }

        // Small Clock badge in corner of thumbnail
        TextView histBadge = new TextView(this);
        histBadge.setText("🕒");
        histBadge.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 10);
        histBadge.setPadding(dp(4), dp(2), dp(4), dp(2));
        GradientDrawable badgeBg = new GradientDrawable();
        badgeBg.setColor(RasTheme.c(Color.argb(200, 15, 23, 42)));
        badgeBg.setCornerRadius(dp(4));
        histBadge.setBackground(badgeBg);
        FrameLayout.LayoutParams badgeParams = new FrameLayout.LayoutParams(-2, -2, Gravity.TOP | Gravity.START);
        badgeParams.leftMargin = dp(4);
        badgeParams.topMargin = dp(4);
        thumbBox.addView(histBadge, badgeParams);

        card.addView(thumbBox, thumbParams);

        // Details column
        LinearLayout infoCol = new LinearLayout(this);
        infoCol.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams infoParams = new LinearLayout.LayoutParams(0, -2, 1f);
        infoParams.rightMargin = dp(8);

        TextView titleView = new TextView(this);
        titleView.setText(item.optString("title", "Videos"));
        titleView.setTextColor(RasTheme.c(Color.WHITE));
        titleView.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 14.5f);
        titleView.setTypeface(null, Typeface.BOLD);
        titleView.setMaxLines(2);
        titleView.setEllipsize(TextUtils.TruncateAt.END);
        infoCol.addView(titleView);

        String playedAt = item.optString("playedAt", "");
        if (!playedAt.isEmpty()) {
            TextView timeView = new TextView(this);
            timeView.setText("Watched: " + playedAt);
            timeView.setTextColor(RasTheme.c(Color.rgb(148, 163, 184)));
            timeView.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 11f);
            LinearLayout.LayoutParams timeP = new LinearLayout.LayoutParams(-2, -2);
            timeP.topMargin = dp(3);
            infoCol.addView(timeView, timeP);
        }

        // Resume status line
        String mediaUrl = item.optString("url", "");
        long savedPos = 0L;
        if (!mediaUrl.isEmpty()) {
            try {
                String norm = baseUrlOf(mediaUrl);
                String hash = sha256Hex(norm);
                if (hash == null || hash.isEmpty()) hash = Integer.toHexString(norm.hashCode());
                savedPos = getSharedPreferences(PLAYBACK_PREFS, MODE_PRIVATE)
                        .getLong(PLAYBACK_POSITION_PREFIX + hash, 0L);
            } catch (Exception ignored) {}
        }

        TextView playHint = new TextView(this);
        if (savedPos > 0L) {
            playHint.setText("▶ Continue (from " + formatTime(savedPos) + ")");
            playHint.setTextColor(RasTheme.c(Color.rgb(52, 211, 153))); // Emerald green for resume
        } else {
            playHint.setText("▶ Tap to watch again");
            playHint.setTextColor(RasTheme.c(Color.rgb(56, 189, 248))); // Sky blue
        }
        playHint.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 11);
        playHint.setTypeface(null, Typeface.BOLD);
        LinearLayout.LayoutParams hintParams = new LinearLayout.LayoutParams(-2, -2);
        hintParams.topMargin = dp(4);
        infoCol.addView(playHint, hintParams);

        card.addView(infoCol, infoParams);

        // Action Buttons Column: Delete button
        LinearLayout actionsCol = new LinearLayout(this);
        actionsCol.setOrientation(LinearLayout.HORIZONTAL);
        actionsCol.setGravity(Gravity.CENTER_VERTICAL);

        FrameLayout delBtn = new FrameLayout(this);
        delBtn.setClickable(true);
        delBtn.setFocusable(true);
        GradientDrawable delBg = new GradientDrawable();
        delBg.setColor(RasTheme.c(Color.argb(35, 239, 68, 68)));
        delBg.setCornerRadius(dp(16));
        delBg.setStroke(dp(1), RasTheme.c(Color.argb(70, 239, 68, 68)));
        delBtn.setBackground(delBg);

        TextView delIcon = new TextView(this);
        delIcon.setText("🗑");
        delIcon.setTextColor(RasTheme.c(Color.rgb(248, 113, 113)));
        delIcon.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 13);
        delIcon.setGravity(Gravity.CENTER);
        delBtn.addView(delIcon, new FrameLayout.LayoutParams(-1, -1));
        delBtn.setOnClickListener(v -> removeWatchHistoryItem(index));

        actionsCol.addView(delBtn, new LinearLayout.LayoutParams(dp(32), dp(32)));

        card.addView(actionsCol, new LinearLayout.LayoutParams(-2, -2));
        return card;
    }

    private void confirmClearWatchHistory() {
        if (!isActivityAlive()) return;
        try {
            new androidx.appcompat.app.AlertDialog.Builder(this)
                .setTitle("Clear history list?")
                .setMessage("Do you want to clear your watch history?")
                .setPositiveButton("Delete", (dialog, which) -> {
                    getSharedPreferences(PREFS_WATCH_HISTORY, MODE_PRIVATE)
                            .edit()
                            .putString(KEY_WATCH_HISTORY_ITEMS, "[]")
                            .apply();
                    refreshWatchHistoryPage();
                    toast("History cleared");
                })
                .setNegativeButton("Cancel", null)
                .show();
        } catch (Exception ignored) {}
    }

    private void removeWatchHistoryItem(int index) {
        try {
            String jsonStr = getSharedPreferences(PREFS_WATCH_HISTORY, MODE_PRIVATE)
                    .getString(KEY_WATCH_HISTORY_ITEMS, "[]");
            JSONArray arr = new JSONArray(jsonStr);
            if (index >= 0 && index < arr.length()) {
                JSONArray updated = new JSONArray();
                for (int i = 0; i < arr.length(); i++) {
                    if (i != index) updated.put(arr.getJSONObject(i));
                }
                getSharedPreferences(PREFS_WATCH_HISTORY, MODE_PRIVATE)
                        .edit()
                        .putString(KEY_WATCH_HISTORY_ITEMS, updated.toString())
                        .apply();
                refreshWatchHistoryPage();
                toast("Removed from history");
            }
        } catch (Exception ignored) {}
    }

    private void playWatchHistoryItem(JSONObject item) {
        if (item == null) return;
        String title = item.optString("title", "").trim();
        String thumb = item.optString("thumbnail", "").trim();
        String url = item.optString("url", "").trim();
        String rawLink = item.optString("rawLink", "").trim();

        hideWatchHistoryPage();

        currentMovieTitle = title;
        playerOverlayTitle = title;
        pageOverlayTitle = title;
        currentMovieThumbnailUrl = thumb;

        if (!rawLink.isEmpty() && rawLink.contains(",,")) {
            List<EpisodeItem> linkItems = parseEpisodeList(rawLink);
            if (!linkItems.isEmpty()) {
                renderEpisodeButtons(linkItems);

                int matchIndex = 0;
                if (!url.isEmpty()) {
                    for (int i = 0; i < linkItems.size(); i++) {
                        if (url.equalsIgnoreCase(linkItems.get(i).url)) {
                            matchIndex = i;
                            break;
                        }
                    }
                }
                selectEpisode(linkItems, matchIndex);
                if (playerContainer != null) {
                    playerContainer.setVisibility(View.VISIBLE);
                    updatePipParams();
                }
                return;
            }
        }

        if (!url.isEmpty()) {
            hideEpisodeButtons();
            if (urlInput != null) {
                urlInput.setText(url);
                urlInput.setSelection(urlInput.getText().length());
            }
            setStatus(!title.isEmpty() ? "Playing: " + title : "Playing from history");
            if (playerContainer != null) {
                playerContainer.setVisibility(View.VISIBLE);
                updatePipParams();
            }
            playStream();
        }
    }

    // ==========================================
    // ABOUT & COPYRIGHT DIALOGS
    // ==========================================

    private void showAboutDialog() {
        if (!isActivityAlive()) return;
        try {
            Dialog dialog = new Dialog(this);
            dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);

            ScrollView scroll = new ScrollView(this);
            scroll.setFillViewport(true);

            LinearLayout root = new LinearLayout(this);
            root.setOrientation(LinearLayout.VERTICAL);
            root.setPadding(dp(22), dp(22), dp(22), dp(22));

            GradientDrawable rootBg = new GradientDrawable();
            rootBg.setColor(RasTheme.c(Color.rgb(15, 23, 42))); // Slate 900 (#0f172a)
            rootBg.setCornerRadius(dp(18));
            rootBg.setStroke(dp(1), RasTheme.c(Color.argb(60, 255, 255, 255)));
            root.setBackground(rootBg);

            // App Title & Version Header
            LinearLayout headerBox = new LinearLayout(this);
            headerBox.setOrientation(LinearLayout.HORIZONTAL);
            headerBox.setGravity(Gravity.CENTER_VERTICAL);

            TextView appIconText = new TextView(this);
            appIconText.setText("🎬");
            appIconText.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 26);
            headerBox.addView(appIconText);

            LinearLayout titleCol = new LinearLayout(this);
            titleCol.setOrientation(LinearLayout.VERTICAL);
            titleCol.setPadding(dp(10), 0, 0, 0);

            TextView title = new TextView(this);
            title.setText("RasVibe");
            title.setTextColor(RasTheme.c(Color.WHITE));
            title.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 20);
            title.setTypeface(null, Typeface.BOLD);
            titleCol.addView(title);

            TextView version = new TextView(this);
            version.setText("Version: 2.0.1");
            version.setTextColor(RasTheme.c(Color.rgb(250, 204, 21)));
            version.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 12);
            titleCol.addView(version);

            headerBox.addView(titleCol, new LinearLayout.LayoutParams(0, -2, 1f));
            root.addView(headerBox);

            // Divider
            View divider = new View(this);
            divider.setBackgroundColor(RasTheme.c(Color.argb(40, 255, 255, 255)));
            LinearLayout.LayoutParams divP = new LinearLayout.LayoutParams(-1, dp(1));
            divP.topMargin = dp(14);
            divP.bottomMargin = dp(14);
            root.addView(divider, divP);

            // About Text
            TextView intro = new TextView(this);
            intro.setText("RasVibe is a modern multimedia player and professional marine calculation platform.");
            intro.setTextColor(RasTheme.c(Color.rgb(226, 232, 240)));
            intro.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 13.5f);
            root.addView(intro);

            // Features Box
            LinearLayout featBox = new LinearLayout(this);
            featBox.setOrientation(LinearLayout.VERTICAL);
            featBox.setPadding(dp(12), dp(12), dp(12), dp(12));
            GradientDrawable featBg = new GradientDrawable();
            featBg.setColor(RasTheme.c(Color.rgb(24, 34, 53)));
            featBg.setCornerRadius(dp(12));
            featBox.setBackground(featBg);
            LinearLayout.LayoutParams featP = new LinearLayout.LayoutParams(-1, -2);
            featP.topMargin = dp(14);
            featP.bottomMargin = dp(14);
            root.addView(featBox, featP);

            String[] features = {
                "🎥 Modern video player (swipe volume/brightness, pinch zoom, double-tap seek)",
                "🔊 Audio loudness boost up to 200%",
                "📺 YouTube-style auto Picture-in-Picture (PiP) and mini player",
                "⚡ Background video download manager and offline playback",
                "📡 Live network streams (HLS/m3u8, DASH, ClearKey DRM)",
                "⭐ Favorite bookmarks, watch history and resume support",
                "🔄 One-tap in-app auto update",
                "🌗 Light / Dark theme (switch in one tap, your choice is saved)",
                "🎨 Custom color theme (style the whole app with a preset or your own color)",
                "🌐 All HTML pages (Home, Playlist) follow the app theme",
                "🎬 Transparent controls over video; video colors stay unchanged in any theme"
            };

            for (String f : features) {
                TextView item = new TextView(this);
                item.setText(f);
                item.setTextColor(RasTheme.c(Color.rgb(203, 213, 225)));
                item.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 12);
                item.setPadding(0, dp(3), 0, dp(3));
                featBox.addView(item);
            }

            // Developer Info
            TextView dev = new TextView(this);
            dev.setText("Developer: Md. Rasel Rana\nSupport: raselahomed467@gmail.com");
            dev.setTextColor(RasTheme.c(Color.rgb(148, 163, 184)));
            dev.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 12f);
            dev.setTypeface(null, Typeface.BOLD);
            root.addView(dev);

            // Close Button
            TextView closeBtn = new TextView(this);
            closeBtn.setText("OK");
            closeBtn.setTextColor(RasTheme.textOn(RasTheme.c(Color.rgb(56, 189, 248))));
            closeBtn.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 14);
            closeBtn.setTypeface(null, Typeface.BOLD);
            closeBtn.setGravity(Gravity.CENTER);
            closeBtn.setPadding(0, dp(12), 0, dp(12));
            GradientDrawable btnBg = new GradientDrawable();
            btnBg.setColor(RasTheme.c(Color.rgb(56, 189, 248)));
            btnBg.setCornerRadius(dp(10));
            closeBtn.setBackground(btnBg);
            closeBtn.setClickable(true);
            closeBtn.setFocusable(true);
            closeBtn.setOnClickListener(v -> dialog.dismiss());

            LinearLayout.LayoutParams btnP = new LinearLayout.LayoutParams(-1, -2);
            btnP.topMargin = dp(16);
            root.addView(closeBtn, btnP);

            scroll.setVerticalScrollBarEnabled(true);
            scroll.setScrollbarFadingEnabled(false);
            scroll.addView(root);
            dialog.setContentView(scroll);

            if (dialog.getWindow() != null) {
                dialog.getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
                int screenWidth = getResources().getDisplayMetrics().widthPixels;
                int screenHeight = getResources().getDisplayMetrics().heightPixels;
                int dialogWidth = Math.min(dp(440), (int) (screenWidth * 0.92));
                int dialogHeight = (int) (screenHeight * 0.82);
                dialog.getWindow().setLayout(dialogWidth, dialogHeight);
            }
            dialog.show();
        } catch (Exception ignored) {}
    }

    private void showCopyrightDialog() {
        if (!isActivityAlive()) return;
        try {
            Dialog dialog = new Dialog(this);
            dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);

            ScrollView scroll = new ScrollView(this);
            scroll.setFillViewport(true);

            LinearLayout root = new LinearLayout(this);
            root.setOrientation(LinearLayout.VERTICAL);
            root.setPadding(dp(22), dp(22), dp(22), dp(22));

            GradientDrawable rootBg = new GradientDrawable();
            rootBg.setColor(RasTheme.c(Color.rgb(15, 23, 42))); // Slate 900
            rootBg.setCornerRadius(dp(18));
            rootBg.setStroke(dp(1), RasTheme.c(Color.argb(60, 255, 255, 255)));
            root.setBackground(rootBg);

            // Header
            LinearLayout headerBox = new LinearLayout(this);
            headerBox.setOrientation(LinearLayout.HORIZONTAL);
            headerBox.setGravity(Gravity.CENTER_VERTICAL);

            TextView iconText = new TextView(this);
            iconText.setText("⚖️");
            iconText.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 26);
            headerBox.addView(iconText);

            TextView title = new TextView(this);
            title.setText("Copyright & Disclaimer");
            title.setTextColor(RasTheme.c(Color.WHITE));
            title.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 19);
            title.setTypeface(null, Typeface.BOLD);
            title.setPadding(dp(10), 0, 0, 0);
            headerBox.addView(title);

            root.addView(headerBox);

            // Divider
            View divider = new View(this);
            divider.setBackgroundColor(RasTheme.c(Color.argb(40, 255, 255, 255)));
            LinearLayout.LayoutParams divP = new LinearLayout.LayoutParams(-1, dp(1));
            divP.topMargin = dp(14);
            divP.bottomMargin = dp(14);
            root.addView(divider, divP);

            // 1. Copyright Section
            TextView copyTitle = new TextView(this);
            copyTitle.setText("1. Copyright");
            copyTitle.setTextColor(RasTheme.c(Color.rgb(250, 204, 21)));
            copyTitle.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 14);
            copyTitle.setTypeface(null, Typeface.BOLD);
            root.addView(copyTitle);

            TextView copyBody = new TextView(this);
            copyBody.setText("© 2026 RasVibe. All rights reserved.\nThe app's codebase, interface design, and architecture are owned by the developer Md. Rasel Rana.");
            copyBody.setTextColor(RasTheme.c(Color.rgb(203, 213, 225)));
            copyBody.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 12.5f);
            LinearLayout.LayoutParams cbp = new LinearLayout.LayoutParams(-1, -2);
            cbp.topMargin = dp(4);
            cbp.bottomMargin = dp(14);
            root.addView(copyBody, cbp);

            // 2. Disclaimer Section
            TextView discTitle = new TextView(this);
            discTitle.setText("2. Disclaimer");
            discTitle.setTextColor(RasTheme.c(Color.rgb(250, 204, 21)));
            discTitle.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 14);
            discTitle.setTypeface(null, Typeface.BOLD);
            root.addView(discTitle);

            TextView discBody = new TextView(this);
            discBody.setText("RasVibe works as a client tool for personal entertainment, online video playback and simpler marine calculations.\n\nThe app does not store (host) any video, media or protected content on its own servers. The ExoPlayer engine is only used to play online or user-provided links. All rights to and responsibility for streamed content belong entirely to the respective content provider.");
            discBody.setTextColor(RasTheme.c(Color.rgb(203, 213, 225)));
            discBody.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 12.5f);
            LinearLayout.LayoutParams dbp = new LinearLayout.LayoutParams(-1, -2);
            dbp.topMargin = dp(4);
            dbp.bottomMargin = dp(14);
            root.addView(discBody, dbp);

            // 3. DMCA & Contact Section
            TextView dmcaTitle = new TextView(this);
            dmcaTitle.setText("3. Policy & Contact (DMCA)");
            dmcaTitle.setTextColor(RasTheme.c(Color.rgb(250, 204, 21)));
            dmcaTitle.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 14);
            dmcaTitle.setTypeface(null, Typeface.BOLD);
            root.addView(dmcaTitle);

            TextView dmcaBody = new TextView(this);
            dmcaBody.setText("For any copyright complaint or question, contact us directly at the email below:\nraselahomed467@gmail.com");
            dmcaBody.setTextColor(RasTheme.c(Color.rgb(203, 213, 225)));
            dmcaBody.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 12.5f);
            LinearLayout.LayoutParams mbp = new LinearLayout.LayoutParams(-1, -2);
            mbp.topMargin = dp(4);
            root.addView(dmcaBody, mbp);

            // Close Button
            TextView closeBtn = new TextView(this);
            closeBtn.setText("Got it");
            closeBtn.setTextColor(RasTheme.textOn(RasTheme.c(Color.rgb(56, 189, 248))));
            closeBtn.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 14);
            closeBtn.setTypeface(null, Typeface.BOLD);
            closeBtn.setGravity(Gravity.CENTER);
            closeBtn.setPadding(0, dp(12), 0, dp(12));
            GradientDrawable btnBg = new GradientDrawable();
            btnBg.setColor(RasTheme.c(Color.rgb(56, 189, 248)));
            btnBg.setCornerRadius(dp(10));
            closeBtn.setBackground(btnBg);
            closeBtn.setClickable(true);
            closeBtn.setFocusable(true);
            closeBtn.setOnClickListener(v -> dialog.dismiss());

            LinearLayout.LayoutParams btnP = new LinearLayout.LayoutParams(-1, -2);
            btnP.topMargin = dp(16);
            root.addView(closeBtn, btnP);

            scroll.setVerticalScrollBarEnabled(true);
            scroll.setScrollbarFadingEnabled(false);
            scroll.addView(root);
            dialog.setContentView(scroll);

            if (dialog.getWindow() != null) {
                dialog.getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
                int screenWidth = getResources().getDisplayMetrics().widthPixels;
                int screenHeight = getResources().getDisplayMetrics().heightPixels;
                int dialogWidth = Math.min(dp(440), (int) (screenWidth * 0.92));
                int dialogHeight = (int) (screenHeight * 0.82);
                dialog.getWindow().setLayout(dialogWidth, dialogHeight);
            }
            dialog.show();
        } catch (Exception ignored) {}
    }


    private String tvSearchQuery = "";

    // Android TV search box: a native text box across the top of the page, hidden until the Search button is pressed.
    // (A text box inside the web page lost the TV keyboard after the first letter.)
    private LinearLayout tvSearchBar;
    private EditText tvSearchInput;
    private final Runnable tvSearchTyped = () -> {
        if (tvSearchInput != null) applyTvSearchLive(tvSearchInput.getText().toString());
    };

    private boolean tvSearchActive = false;
    private boolean tvRendererRecovering = false;

    /** The box can only take focus while the user is typing, so it never grabs the keyboard by itself. */
    private void setTvSearchTyping(boolean typing) {
        if (tvSearchInput == null) return;
        tvSearchInput.setFocusable(typing);
        tvSearchInput.setFocusableInTouchMode(typing);
        if (!typing) tvSearchInput.clearFocus();
    }

    /** Hides the search box while the video, a menu or another page is on screen; brings it back afterwards. */
    private void syncTvSearchBarVisibility() {
        if (tvSearchBar == null) return;
        boolean show = tvSearchActive && !fullscreen
                && (playerContainer == null || playerContainer.getVisibility() != View.VISIBLE || isMiniPlayerActive)
                && tvTopNativePage() == null
                && (sideMenuOverlay == null || sideMenuOverlay.getVisibility() != View.VISIBLE)
                && !isPlaylistViewActive;
        int want = show ? View.VISIBLE : View.GONE;
        if (tvSearchBar.getVisibility() != want) {
            if (!show) setTvSearchTyping(false);
            tvSearchBar.setVisibility(want);
        }
    }

    private boolean isTvSearchBarShowing() {
        return tvSearchBar != null && tvSearchBar.getVisibility() == View.VISIBLE;
    }

    private void buildTvSearchBar() {
        if (tvSearchBar != null || mainAppContainer == null) return;
        tvSearchBar = new LinearLayout(this);
        tvSearchBar.setOrientation(LinearLayout.HORIZONTAL);
        tvSearchBar.setGravity(Gravity.CENTER_VERTICAL);
        tvSearchBar.setPadding(dp(12), dp(8), dp(12), dp(8));
        tvSearchBar.setBackgroundColor(RasTheme.c(Color.rgb(13, 17, 23)));
        tvSearchBar.setClickable(true);
        tvSearchBar.setVisibility(View.GONE);

        tvSearchInput = new EditText(this);
        tvSearchInput.setSingleLine(true);
        tvSearchInput.setHint("\uD83D\uDD0D  Search movies, matches...");
        tvSearchInput.setHintTextColor(RasTheme.c(Color.argb(130, 255, 255, 255)));
        tvSearchInput.setTextColor(RasTheme.c(Color.WHITE));
        tvSearchInput.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 15);
        tvSearchInput.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH
                | android.view.inputmethod.EditorInfo.IME_FLAG_NO_EXTRACT_UI);
        tvSearchInput.setInputType(android.text.InputType.TYPE_CLASS_TEXT
                | android.text.InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(RasTheme.c(Color.rgb(22, 27, 34)));
        bg.setCornerRadius(dp(10));
        bg.setStroke(dp(2), RasTheme.c(Color.rgb(34, 197, 94)));
        tvSearchInput.setBackground(bg);
        tvSearchInput.setPadding(dp(14), 0, dp(14), 0);
        tvSearchBar.addView(tvSearchInput, new LinearLayout.LayoutParams(0, dp(42), 1f));

        // Live search while typing (short pause so every letter does not rebuild the page)
        tvSearchInput.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence c, int a, int b, int d) {}
            @Override public void onTextChanged(CharSequence c, int a, int b, int d) {}
            @Override public void afterTextChanged(android.text.Editable e) {
                handler.removeCallbacks(tvSearchTyped);
                handler.postDelayed(tvSearchTyped, 400);
            }
        });
        // Search key on the keyboard: search now, close the keyboard, remote goes to the results
        tvSearchInput.setOnEditorActionListener((v, actionId, ev) -> {
            boolean enter = ev != null && ev.getAction() == KeyEvent.ACTION_DOWN
                    && (ev.getKeyCode() == KeyEvent.KEYCODE_ENTER || ev.getKeyCode() == KeyEvent.KEYCODE_NUMPAD_ENTER);
            if (actionId == android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH
                    || actionId == android.view.inputmethod.EditorInfo.IME_ACTION_DONE || enter) {
                handler.removeCallbacks(tvSearchTyped);
                applyTvSearchLive(tvSearchInput.getText().toString());
                goFromSearchToResults();
                return true;
            }
            return false;
        });
        // Remote Down from the box goes to the results
        tvSearchInput.setOnKeyListener((v, keyCode, ev) -> {
            if (keyCode == KeyEvent.KEYCODE_DPAD_DOWN) {
                if (ev.getAction() == KeyEvent.ACTION_DOWN) goFromSearchToResults();
                return true;
            }
            return false;
        });

        // Left part of the page's top row (over the RasVibe name); the Search / Favorites / Menu / Settings buttons stay visible
        int w = (int) (getResources().getDisplayMetrics().widthPixels * 0.46f);
        GradientDrawable barBg = new GradientDrawable();
        barBg.setColor(RasTheme.c(Color.argb(235, 13, 17, 23)));
        barBg.setCornerRadii(new float[]{0, 0, 0, 0, dp(14), dp(14), dp(14), dp(14)});
        tvSearchBar.setBackground(barBg);
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(w, -2, Gravity.TOP | Gravity.START);
        mainAppContainer.addView(tvSearchBar, lp);
    }

    private void showTvSearchBar() {
        if (tvHomeView != null) {
            if (isPlaylistViewActive) closePlaylistTab();
            setHomeVisibility(View.VISIBLE);
            tvHomeView.openSearch();
            return;
        }
        buildTvSearchBar();
        if (tvSearchBar == null || tvSearchInput == null) return;
        if (isPlaylistViewActive) closePlaylistTab();
        tvSearchActive = true;
        setTvSearchTyping(true);
        tvSearchBar.setVisibility(View.VISIBLE);
        tvSearchBar.bringToFront();
        tvSearchInput.setSelection(tvSearchInput.getText().length());
        tvSearchInput.requestFocus();
        tvSearchInput.post(() -> {
            InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
            if (imm != null) imm.showSoftInput(tvSearchInput, InputMethodManager.SHOW_IMPLICIT);
        });
    }

    private void hideTvKeyboard() {
        InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
        if (imm == null) return;
        View f = getCurrentFocus();
        android.os.IBinder token = f != null ? f.getWindowToken()
                : (eventWebView != null ? eventWebView.getWindowToken() : null);
        if (token != null) imm.hideSoftInputFromWindow(token, 0);
    }

    private void goFromSearchToResults() {
        hideTvKeyboard();
        setTvSearchTyping(false);
        if (eventWebView != null) {
            focusHome();
            evalOnTvPage("window.rtvSearchDone && window.rtvSearchDone();");
        }
    }

    /** Ends TV search: empties the box, hides it and shows the whole page again. */
    private void closeTvSearchBar(boolean clearPage) {
        handler.removeCallbacks(tvSearchTyped);
        hideTvKeyboard();
        if (tvSearchInput != null) {
            tvSearchInput.setText("");
            tvSearchInput.clearFocus();
        }
        handler.removeCallbacks(tvSearchTyped);
        tvSearchActive = false;
        setTvSearchTyping(false);
        if (tvSearchBar != null) tvSearchBar.setVisibility(View.GONE);
        tvSearchQuery = "";
        if (clearPage) {
            filterWebView("");
            evalOnTvPage("window.rtvSetSearch && window.rtvSetSearch('');");
        }
        if (isHomeShowing()) focusHome();
    }

    /** TV: back on the page after the video; nothing may pop the keyboard up. */
    private void tvReturnToPageWithoutKeyboard() {
        setTvSearchTyping(false);
        hideTvKeyboard();
        if (isHomeShowing()) {
            evalOnTvPage("window.rtvNoKeyboard && window.rtvNoKeyboard();");
            focusHome();
        }
        handler.postDelayed(this::hideTvKeyboard, 300);
    }

    private void applyTvSearchLive(String query) {
        tvSearchQuery = query == null ? "" : query.trim();
        if (eventWebView == null) return;
        String q = tvSearchQuery.replace("\\", "\\\\").replace("'", "\\'");
        evalOnTvPage("window.rtvSetSearch ? window.rtvSetSearch('" + q + "') : (typeof filterMatches==='function' && filterMatches('" + q + "'));");
    }

    private void applyTvSearch(String query) {
        tvSearchQuery = query == null ? "" : query.trim();
        filterWebView(tvSearchQuery);
        if (eventWebView != null) {
            String q = tvSearchQuery.replace("\\", "\\\\").replace("'", "\\'");
            evalOnTvPage("window.rtvSetSearch && window.rtvSetSearch('" + q + "');");
            focusHome();
        }
    }

    private void filterWebView(String query) {
        WebView target = isPlaylistViewActive ? playlistWebView : eventWebView;
        if (target == null) return;
        String cleanQuery = (query != null)
                ? query.replace("\\", "\\\\").replace("'", "\\'").trim()
                : "";
        String js = "if (typeof filterMatches === 'function') { filterMatches('" + cleanQuery + "'); }";
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.KITKAT) {
            target.evaluateJavascript(js, null);
        } else {
            target.loadUrl("javascript:" + js);
        }
    }

    private void saveHtmlToLocal(String filename, String content) {
        if (content == null || content.trim().isEmpty()) return;
        try {
            File file = new File(getFilesDir(), filename);
            try (FileOutputStream fos = new FileOutputStream(file)) {
                fos.write(content.getBytes(StandardCharsets.UTF_8));
                fos.flush();
            }
        } catch (Exception ignored) {
        }
    }

    private String loadHtmlFromLocal(String filename) {
        try {
            File file = new File(getFilesDir(), filename);
            if (!file.exists() || file.length() == 0) return null;
            byte[] buffer = new byte[(int) file.length()];
            try (FileInputStream fis = new FileInputStream(file)) {
                int read = fis.read(buffer);
                if (read > 0) {
                    return new String(buffer, 0, read, StandardCharsets.UTF_8);
                }
            }
        } catch (Exception ignored) {
        }
        return null;
    }

    private String getErrorHtml(String message) {
        return "<!DOCTYPE html><html><head><meta name='viewport' content='width=device-width, initial-scale=1.0'>"
                + "<style>body{background:#0d1117;color:#c9d1d9;font-family:sans-serif;display:flex;flex-direction:column;align-items:center;justify-content:center;height:80vh;margin:0;padding:20px;text-align:center;box-sizing:border-box;}"
                + "h3{color:#fff;margin:0 0 10px 0;font-size:18px;}p{color:#8b949e;font-size:13px;margin:0 0 20px 0;line-height:1.4;}"
                + "button{background:#10b981;color:#fff;border:none;padding:12px 28px;font-size:14px;font-weight:bold;border-radius:8px;cursor:pointer;outline:none;}</style></head>"
                + "<body><h3>Failed to load home content</h3><p>"
                + (message != null ? message.replace("<", "&lt;").replace(">", "&gt;") : "Network connection error")
                + "</p><button onclick=\"if(window.AppInventor)window.AppInventor.setWebViewString('ACTION>RETRY');else if(window.CustomWebView)window.CustomWebView.setWebViewString('ACTION>RETRY');else location.reload();\">Tap to Retry</button></body></html>";
    }

    private void preloadHtmlTemplates() {
        isPlaylistViewActive = false;
        // Home data: read fresh from Firebase and every linked list (nothing is saved)
        if (tvHomeView != null) tvHomeView.load();
        htmlLoadThread = new Thread(() -> {
            OkHttpClient client = new OkHttpClient.Builder()
                    .connectTimeout(8, TimeUnit.SECONDS)
                    .readTimeout(12, TimeUnit.SECONDS)
                    .build();
            // App links / version info from Firebase and the update check
            AppConfig.syncFromFirebase(MainActivity.this, client);
            AppUpdateManager.checkForUpdate(MainActivity.this);
        }, "app-config-sync");
        htmlLoadThread.start();
    }

    /** Playlist> links open the native playlist page of the TV Home. */
    private void openNativePlaylist(String targetUrl) {
        if (tvHomeView == null) { loadPlaylistHtml(targetUrl); return; }
        if (fullscreen) toggleFullscreen();
        if (playerContainer != null && (player == null || !player.isPlaying())) {
            playerContainer.setVisibility(View.GONE);
            updatePipParams();
        }
        hideFavoritePage();
        if (downloadPageOverlay != null) downloadPageOverlay.setVisibility(View.GONE);
        setHomeVisibility(View.VISIBLE);
        tvHomeView.openPlaylist(targetUrl, "Playlist");
    }

    private boolean isHomeShowing() {
        return tvHomeView != null ? tvHomeView.getVisibility() == View.VISIBLE
                : (eventWebView != null && eventWebView.getVisibility() == View.VISIBLE);
    }

    private void setHomeVisibility(int visibility) {
        if (tvHomeView != null) {
            if (eventWebView != null) eventWebView.setVisibility(View.GONE);
            tvHomeView.setVisibility(visibility);
        } else if (eventWebView != null) {
            eventWebView.setVisibility(visibility);
        }
    }

    private void focusHome() {
        if (tvHomeView != null) tvHomeView.focusHome();
        else if (eventWebView != null) eventWebView.requestFocus();
    }

    /** What the native TV Home asks the app to do. */
    private class TvHomeHost implements TvHomeView.Host {
        @Override public void play(String payload) { handleWebViewData(payload); }
        @Override public void openSettings() { showSettingsPage(); }
        @Override public void openMenu() { openSideMenu(); }
        @Override public void openFavorites() { showFavoritePage(); }
        @Override public void openDownloads() { showDownloadPage(); }
        @Override public String favoritesJson() {
            return getSharedPreferences(PREFS_FAVORITES, MODE_PRIVATE).getString(KEY_FAVORITES_DATA, "[]");
        }
        @Override public void saveFavorites(String json) { saveFavoritesFromWeb(json); }
        @Override public void download(String json) { startTvDownload(json); }
        @Override public void toast(String msg) { MainActivity.this.toast(msg); }
        @Override public void onHomeReady() { hideHomeLoadingView(); onHtmlContentLoaded(); }
        @Override public void onHomeFailed() { dismissSplashScreen(); }
    }

    private void loadPlaylistHtml(final String targetUrl) {
        setStatus("Loading playlist...");

        if (cachedPlaylistTemplate != null && !cachedPlaylistTemplate.isEmpty()) {
            applyAndDisplayPlaylistHtml(cachedPlaylistTemplate, targetUrl);
            return;
        }

        String localTemplate = loadHtmlFromLocal(CACHED_PLAYLIST_HTML_FILE);
        if (localTemplate != null && !localTemplate.isEmpty() && !isOldTvPage(localTemplate)) {
            cachedPlaylistTemplate = localTemplate;
            applyAndDisplayPlaylistHtml(localTemplate, targetUrl);
            return;
        }

        playlistLoadThread = new Thread(() -> {
            OkHttpClient client = new OkHttpClient.Builder()
                    .connectTimeout(8, TimeUnit.SECONDS)
                    .readTimeout(12, TimeUnit.SECONDS)
                    .build();
            String playlistUrl = AppConfig.getPlaylistUrl(MainActivity.this);
            Request request = new Request.Builder().url(playlistUrl).build();
            try (Response response = client.newCall(request).execute()) {
                if (!response.isSuccessful() || response.body() == null) {
                    throw new IllegalStateException("HTTP " + response.code());
                }
                String htmlTemplate = response.body().string();
                cachedPlaylistTemplate = htmlTemplate;
                saveHtmlToLocal(CACHED_PLAYLIST_HTML_FILE, htmlTemplate);
                runOnUiThread(() -> applyAndDisplayPlaylistHtml(htmlTemplate, targetUrl));
            } catch (Exception e) {
                runOnUiThread(() -> {
                    setStatus("Could not load playlist: " + e.getMessage());
                    toast("Playlist error: " + e.getMessage());
                });
            }
        }, "playlist-html-loader");
        playlistLoadThread.start();
    }

    private void applyAndDisplayPlaylistHtml(String template, String targetUrl) {
        if (playlistWebView == null || isFinishing()) return;

        String finalHtml = template.replace("INPUT URL", targetUrl);
        // The app downloads the playlist itself: many playlist servers do not allow the page to read them (CORS),
        // which showed "network error" for some categories. A dead playlist now says why.
        boolean nativeFetch = finalHtml.contains("await fetch(targetUrl)") && finalHtml.contains("const targetUrl");
        if (nativeFetch) {
            finalHtml = finalHtml.replace("await fetch(targetUrl)", "await window.__rasGet(targetUrl)");
            int at = finalHtml.indexOf("const targetUrl");
            int end = finalHtml.indexOf(';', at);
            if (end > 0) {
                finalHtml = finalHtml.substring(0, end + 1) + PLAYLIST_BRIDGE_JS + finalHtml.substring(end + 1);
            } else {
                nativeFetch = false;
            }
        }
        if (nativeFetch) fetchPlaylistForPage(targetUrl, ++playlistFetchToken);
        isPlaylistViewActive = true;
        setHomeVisibility(View.GONE);
        playlistWebView.setVisibility(View.VISIBLE);
        playlistWebView.loadDataWithBaseURL(
                AppConfig.getBaseUrl(this),
                tvHtml(finalHtml),
                "text/html",
                "UTF-8",
                null
        );
        setStatus("Playlist loaded");
    }

    private int playlistFetchToken = 0;

    private static final String PLAYLIST_BRIDGE_JS =
            "\nwindow.__rasWait=new Promise(function(r){window.__rasDone=r;});"
            + "window.__rasMsg=function(m){var go=function(){var s=document.getElementById('status');"
            + "if(s){s.style.display='block';s.innerHTML=\"<div style='color:#f87171;padding:12px;line-height:1.5'>\"+m+\"</div>\";}};"
            + "if(document.getElementById('status'))go();else document.addEventListener('DOMContentLoaded',go);};"
            + "window.__rasDeliver=function(text,code,err){window.__rasDone({text:text,code:code,err:err});};"
            + "window.__rasGet=function(u){return window.__rasWait.then(function(res){"
            + "if(res.err==='net'){window.__rasMsg('প্লেলিস্ট লোড হয়নি। ইন্টারনেট সংযোগ দেখুন।');return new Promise(function(){});}"
            + "if(res.code<200||res.code>=300){window.__rasMsg('এই প্লেলিস্টের সার্ভার এখন বন্ধ (HTTP '+res.code+')। পরে আবার চেষ্টা করুন।');return new Promise(function(){});}"
            + "if(String(res.text||'').indexOf('#EXTINF')<0){window.__rasMsg('এই প্লেলিস্টে এখন কোনো চ্যানেল নেই।');return new Promise(function(){});}"
            + "return {text:function(){return Promise.resolve(res.text);}};});};\n";

    /** Downloads the m3u in the app (no CORS limits) and hands it to the playlist page. */
    private void fetchPlaylistForPage(final String url, final int token) {
        new Thread(() -> {
            String text = "";
            int code = 0;
            String err = "";
            try {
                OkHttpClient client = new OkHttpClient.Builder()
                        .connectTimeout(10, TimeUnit.SECONDS)
                        .readTimeout(20, TimeUnit.SECONDS)
                        .build();
                Request req = new Request.Builder().url(url)
                        .header("User-Agent", "Mozilla/5.0 (Linux; Android 11) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0 Mobile Safari/537.36")
                        .build();
                try (Response r = client.newCall(req).execute()) {
                    code = r.code();
                    if (r.body() != null) text = r.body().string();
                }
            } catch (Exception e) {
                err = "net";
            }
            final String js = "window.__rasDeliver ? (window.__rasDeliver(" + JSONObject.quote(text) + "," + code + ","
                    + JSONObject.quote(err) + "),'ok') : 'no'";
            runOnUiThread(() -> deliverPlaylist(js, token, 0));
        }, "playlist-m3u-loader").start();
    }

    private void deliverPlaylist(String js, int token, int attempt) {
        if (token != playlistFetchToken || playlistWebView == null || isFinishing() || attempt > 40) return;
        playlistWebView.evaluateJavascript(js, res -> {
            if (res == null || !res.contains("ok")) {
                handler.postDelayed(() -> deliverPlaylist(js, token, attempt + 1), 250);
            }
        });
    }

    private void closePlaylistTab() {
        isPlaylistViewActive = false;
        if (playlistWebView != null) {
            playlistWebView.setVisibility(View.GONE);
        }
        if (eventWebView != null) {
            setHomeVisibility(View.VISIBLE);
        }
        setStatus("Ready");
    }

    // ==========================================
    // STATUS + TOAST
    // ==========================================

    // ==========================================
    // DOWNLOADS (movies & series only)
    // ==========================================

    private void applyDownloadButtonVisibility() {
        if (downloadControlWrapper == null) return;
        boolean show = canDownloadNow && isControlsVisible && !isInPipMode() && !isScreenLocked;
        downloadControlWrapper.setVisibility(show ? View.VISIBLE : View.GONE);
        if (show) {
            updateDownloadControlProgress();
        }
    }

    // A stream is a movie or series when the web page sent all three parts for it:
    // thumbnail, title and link. Plain links and anything else are not offered for download.
    private boolean isMovieOrSeriesStream() {
        if (currentConfig == null || metaVideoUrl.isEmpty()) return false;
        if (currentMovieTitle == null || currentMovieTitle.trim().isEmpty()) return false;
        if (currentMovieThumbnailUrl == null || currentMovieThumbnailUrl.trim().isEmpty()) return false;
        // Links may carry headers after '|' (e.g. |Referer=...); compare only the base URL
        return baseUrlOf(metaVideoUrl).equals(currentConfig.url.trim());
    }

    private static String baseUrlOf(String raw) {
        if (raw == null) return "";
        int pipe = raw.indexOf('|');
        return (pipe >= 0 ? raw.substring(0, pipe) : raw).trim();
    }

    // Downloadable = movie/series (see above), on-demand (not live), not DRM protected, not offline playback
    private void updateDownloadAvailability() {
        boolean downloadable = false;
        try {
            downloadable = player != null
                    && !isOfflinePlayback
                    && currentConfig != null
                    && !currentConfig.url.isEmpty()
                    && currentConfig.drmScheme.isEmpty()
                    && !player.isCurrentMediaItemLive()
                    && isMovieOrSeriesStream();
        } catch (Exception ignored) {}
        canDownloadNow = downloadable;
        applyDownloadButtonVisibility();
    }

    private void startDownloadForCurrentStream() {
        if (!canDownloadNow || currentConfig == null) {
            toast("This link cannot be downloaded");
            return;
        }
        if (RasDownloads.isAlreadyAdded(this, currentConfig.url)) {
            toast("This video is already in Downloads");
            return;
        }
        String title = (currentMovieTitle != null && !currentMovieTitle.trim().isEmpty())
                ? currentMovieTitle.trim()
                : RasDownloads.titleFromUrl(currentConfig.url);
        String thumbUrl = (currentMovieThumbnailUrl != null && !currentMovieThumbnailUrl.trim().isEmpty())
                ? currentMovieThumbnailUrl.trim()
                : null;

        requestNotificationPermissionIfNeeded();
        RasDownloads.enqueue(
                this,
                currentConfig.url,
                currentConfig.headers,
                title,
                thumbUrl
        );
        toast("Download started: " + title);
        setStatus("Download started: " + title);
    }

    private Drawable createDownloadsBackArrow() {
        return new Drawable() {
            private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
            {
                paint.setColor(RasTheme.c(Color.WHITE));
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(dp(2));
                paint.setStrokeCap(Paint.Cap.ROUND);
                paint.setStrokeJoin(Paint.Join.ROUND);
            }

            @Override
            public void draw(Canvas canvas) {
                Rect b = getBounds();
                float cx = b.centerX();
                float cy = b.centerY();
                float length = dp(7);
                float wing = dp(6);
                canvas.drawLine(cx + length, cy, cx - length, cy, paint);
                canvas.drawLine(cx - length, cy, cx - length + wing, cy - wing, paint);
                canvas.drawLine(cx - length, cy, cx - length + wing, cy + wing, paint);
            }

            @Override
            public void setAlpha(int alpha) {
                paint.setAlpha(alpha);
            }

            @Override
            public void setColorFilter(ColorFilter colorFilter) {
                paint.setColorFilter(colorFilter);
            }

            @Override
            public int getOpacity() {
                return PixelFormat.TRANSLUCENT;
            }
        };
    }


    // ==========================================
    // NETWORK STREAM (VIDEO) PLAYER LAYOUT
    // ==========================================

    private Drawable createHistoryIconDrawable(final int color) {
        return new Drawable() {
            private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
            private final Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
            {
                paint.setColor(color);
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(dp(2));
                paint.setStrokeCap(Paint.Cap.ROUND);
                paint.setStrokeJoin(Paint.Join.ROUND);

                fillPaint.setColor(color);
                fillPaint.setStyle(Paint.Style.FILL);
            }

            @Override
            public void draw(Canvas canvas) {
                Rect b = getBounds();
                float cx = b.centerX();
                float cy = b.centerY();
                float r = Math.min(b.width(), b.height()) * 0.32f;

                // Draw circular arc around clock (approx 300 degrees, leaving gap at top-left)
                RectF oval = new RectF(cx - r, cy - r, cx + r, cy + r);
                canvas.drawArc(oval, -60, 300, false, paint);

                // Draw counter-clockwise arrow head on arc near -60 degrees
                double angleRad = Math.toRadians(-60);
                float ax = cx + (float) (r * Math.cos(angleRad));
                float ay = cy + (float) (r * Math.sin(angleRad));

                Path arrow = new Path();
                float arrowSize = (float) dp(4);
                arrow.moveTo(ax, ay);
                arrow.lineTo(ax - arrowSize * 1.6f, ay - arrowSize * 0.9f);
                arrow.lineTo(ax - arrowSize * 0.5f, ay + arrowSize * 1.3f);
                arrow.close();
                canvas.drawPath(arrow, fillPaint);

                // Draw clock hour and minute hands from center
                canvas.drawLine(cx, cy, cx, cy - r * 0.52f, paint);
                canvas.drawLine(cx, cy, cx + r * 0.44f, cy, paint);
            }

            @Override
            public void setAlpha(int alpha) {
                paint.setAlpha(alpha);
                fillPaint.setAlpha(alpha);
            }

            @Override
            public void setColorFilter(ColorFilter colorFilter) {
                paint.setColorFilter(colorFilter);
                fillPaint.setColorFilter(colorFilter);
            }

            @Override
            public int getOpacity() {
                return PixelFormat.TRANSLUCENT;
            }
        };
    }

    private void saveNetworkStreamFormInputs() {
        try {
            SharedPreferences sp = getSharedPreferences("net_stream_form_prefs", MODE_PRIVATE);
            SharedPreferences.Editor ed = sp.edit();
            if (netStreamUrlInput != null) ed.putString("saved_stream_url", netStreamUrlInput.getText().toString());
            if (netCookieInput != null) ed.putString("saved_cookie", netCookieInput.getText().toString());
            if (netRefererInput != null) ed.putString("saved_referer", netRefererInput.getText().toString());
            if (netOriginInput != null) ed.putString("saved_origin", netOriginInput.getText().toString());
            if (netDrmLicenseInput != null) ed.putString("saved_drm_license", netDrmLicenseInput.getText().toString());
            if (netUserAgentSpinner != null) ed.putInt("saved_ua_index", netUserAgentSpinner.getSelectedItemPosition());
            if (netDrmSchemeSpinner != null) ed.putInt("saved_drm_index", netDrmSchemeSpinner.getSelectedItemPosition());
            ed.apply();
        } catch (Exception ignored) {}
    }

    private void restoreNetworkStreamFormInputs() {
        try {
            SharedPreferences sp = getSharedPreferences("net_stream_form_prefs", MODE_PRIVATE);
            String url = sp.getString("saved_stream_url", "");
            String cookie = sp.getString("saved_cookie", "");
            String referer = sp.getString("saved_referer", "");
            String origin = sp.getString("saved_origin", "");
            String drm = sp.getString("saved_drm_license", "");
            int uaIdx = sp.getInt("saved_ua_index", 0);
            int drmIdx = sp.getInt("saved_drm_index", 0);

            if (netStreamUrlInput != null && !url.isEmpty() && netStreamUrlInput.getText().length() == 0) {
                netStreamUrlInput.setText(url);
            }
            if (netCookieInput != null && !cookie.isEmpty() && netCookieInput.getText().length() == 0) {
                netCookieInput.setText(cookie);
            }
            if (netRefererInput != null && !referer.isEmpty() && netRefererInput.getText().length() == 0) {
                netRefererInput.setText(referer);
            }
            if (netOriginInput != null && !origin.isEmpty() && netOriginInput.getText().length() == 0) {
                netOriginInput.setText(origin);
            }
            if (netDrmLicenseInput != null && !drm.isEmpty() && netDrmLicenseInput.getText().length() == 0) {
                netDrmLicenseInput.setText(drm);
            }
            if (netUserAgentSpinner != null && uaIdx >= 0 && uaIdx < netUserAgentSpinner.getCount()) {
                netUserAgentSpinner.setSelection(uaIdx);
            }
            if (netDrmSchemeSpinner != null && drmIdx >= 0 && drmIdx < netDrmSchemeSpinner.getCount()) {
                netDrmSchemeSpinner.setSelection(drmIdx);
            }
        } catch (Exception ignored) {}
    }

    private void buildNetworkStreamPage(FrameLayout parent) {
        networkStreamOverlay = new LinearLayout(this);
        networkStreamOverlay.setOrientation(LinearLayout.VERTICAL);
        networkStreamOverlay.setBackgroundColor(RasTheme.c(BG_COLOR));
        networkStreamOverlay.setClickable(true);
        networkStreamOverlay.setFocusable(true);
        networkStreamOverlay.setVisibility(View.GONE);

        // Header with Back button, Title, and History button
        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(dp(12), dp(10), dp(14), dp(10));
        header.setBackgroundColor(RasTheme.c(Color.rgb(15, 23, 42))); // Slate-900

        FrameLayout backButton = new FrameLayout(this);
        backButton.setClickable(true);
        backButton.setFocusable(true);
        GradientDrawable backBg = new GradientDrawable();
        backBg.setColor(RasTheme.c(Color.argb(170, 32, 45, 64)));
        backBg.setCornerRadius(dp(20));
        backBg.setStroke(dp(1), RasTheme.c(Color.argb(55, 255, 255, 255)));
        backButton.setBackground(backBg);

        ImageView backIcon = new ImageView(this);
        backIcon.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        backIcon.setImageDrawable(createDownloadsBackArrow());
        backButton.addView(backIcon, new FrameLayout.LayoutParams(-1, -1));
        backButton.setOnClickListener(v -> hideNetworkStreamPage());
        header.addView(backButton, new LinearLayout.LayoutParams(dp(40), dp(40)));

        TextView title = new TextView(this);
        title.setText("Network Stream (Video) Player");
        title.setTextColor(RasTheme.c(Color.WHITE));
        title.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 16);
        title.setTypeface(null, Typeface.BOLD);
        LinearLayout.LayoutParams titleParams = new LinearLayout.LayoutParams(0, -2, 1f);
        titleParams.leftMargin = dp(12);
        titleParams.rightMargin = dp(12);
        header.addView(title, titleParams);

        networkStreamOverlay.addView(header, new LinearLayout.LayoutParams(-1, -2));

        // Content Area with Floating Action Buttons
        FrameLayout contentFrame = new FrameLayout(this);

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setVerticalScrollBarEnabled(false);

        LinearLayout formContainer = new LinearLayout(this);
        formContainer.setOrientation(LinearLayout.VERTICAL);
        // Extra bottom padding so fields are not covered by bottom bar and FABs
        formContainer.setPadding(dp(16), dp(16), dp(16), dp(230));

        // Single-line inputs wrapped in card layout with individual clear (✕) buttons & auto-save
        EditText[] urlHolder = new EditText[1];
        formContainer.addView(createNetworkInputField("Media Stream URL", urlHolder));
        netStreamUrlInput = urlHolder[0];

        EditText[] cookieHolder = new EditText[1];
        formContainer.addView(createNetworkInputField("Cookie Value", cookieHolder));
        netCookieInput = cookieHolder[0];

        EditText[] refererHolder = new EditText[1];
        formContainer.addView(createNetworkInputField("Referer Value", refererHolder));
        netRefererInput = refererHolder[0];

        EditText[] originHolder = new EditText[1];
        formContainer.addView(createNetworkInputField("Origin Value", originHolder));
        netOriginInput = originHolder[0];

        EditText[] drmLicenseHolder = new EditText[1];
        formContainer.addView(createNetworkInputField("DRM License URL", drmLicenseHolder));
        netDrmLicenseInput = drmLicenseHolder[0];

        // UserAgent & DrmScheme row
        LinearLayout dropdownRow = new LinearLayout(this);
        dropdownRow.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams rowParams = new LinearLayout.LayoutParams(-1, -2);
        rowParams.topMargin = dp(4);
        rowParams.bottomMargin = dp(14);

        // UserAgent Spinner
        netUserAgentSpinner = new Spinner(this);
        String[] uaOptions = new String[]{"Default", "Chrome(Android)", "Chrome(Windows)", "ExoPlayer", "iPhone / Safari"};
        ArrayAdapter<String> uaAdapter = new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, uaOptions);
        netUserAgentSpinner.setAdapter(uaAdapter);
        netUserAgentSpinner.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                saveNetworkStreamFormInputs();
            }
            @Override
            public void onNothingSelected(AdapterView<?> parent) {}
        });

        View uaCard = createSpinnerCard("UserAgent", netUserAgentSpinner);
        LinearLayout.LayoutParams uaParams = new LinearLayout.LayoutParams(0, -2, 1f);
        uaParams.rightMargin = dp(6);
        dropdownRow.addView(uaCard, uaParams);

        // DrmScheme Spinner (Default: None)
        netDrmSchemeSpinner = new Spinner(this);
        String[] drmOptions = new String[]{"None", "widevine", "clearkey", "playready"};
        ArrayAdapter<String> drmAdapter = new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, drmOptions);
        netDrmSchemeSpinner.setAdapter(drmAdapter);
        netDrmSchemeSpinner.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                saveNetworkStreamFormInputs();
            }
            @Override
            public void onNothingSelected(AdapterView<?> parent) {}
        });

        View drmCard = createSpinnerCard("DrmScheme", netDrmSchemeSpinner);
        LinearLayout.LayoutParams drmParams = new LinearLayout.LayoutParams(0, -2, 1f);
        drmParams.leftMargin = dp(6);
        dropdownRow.addView(drmCard, drmParams);

        formContainer.addView(dropdownRow, rowParams);

        scroll.addView(formContainer, new ScrollView.LayoutParams(-1, -2));
        contentFrame.addView(scroll, new FrameLayout.LayoutParams(-1, -1));

        // Floating History Button with custom vector icon (placed directly above Play button)
        FrameLayout historyFab = new FrameLayout(this);
        historyFab.setClickable(true);
        historyFab.setFocusable(true);
        GradientDrawable histFabBg = new GradientDrawable();
        histFabBg.setColor(RasTheme.c(Color.argb(240, 30, 41, 59))); // Slate-800
        histFabBg.setCornerRadius(dp(18));
        histFabBg.setStroke(dp(1), RasTheme.c(Color.argb(90, 255, 255, 255)));
        historyFab.setBackground(histFabBg);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            historyFab.setElevation(dp(6));
        }

        ImageView fabHistIcon = new ImageView(this);
        fabHistIcon.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        fabHistIcon.setImageDrawable(createHistoryIconDrawable(Color.WHITE));
        fabHistIcon.setPadding(dp(12), dp(12), dp(12), dp(12));
        historyFab.addView(fabHistIcon, new FrameLayout.LayoutParams(-1, -1));
        historyFab.setOnClickListener(v -> showNetworkStreamHistory());

        FrameLayout.LayoutParams histParams = new FrameLayout.LayoutParams(dp(54), dp(54));
        histParams.gravity = Gravity.BOTTOM | Gravity.END;
        histParams.rightMargin = dp(22);
        histParams.bottomMargin = dp(164); // Directly above Play FAB
        contentFrame.addView(historyFab, histParams);

        // Floating Play Button (Orange, placed above bottom navigation bar)
        FrameLayout playFab = new FrameLayout(this);
        playFab.setClickable(true);
        playFab.setFocusable(true);
        GradientDrawable fabBg = new GradientDrawable();
        fabBg.setColor(RasTheme.c(Color.rgb(249, 115, 22))); // Orange
        fabBg.setCornerRadius(dp(18));
        playFab.setBackground(fabBg);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            playFab.setElevation(dp(6));
        }

        TextView playIcon = new TextView(this);
        playIcon.setText("▶");
        playIcon.setTextColor(Color.BLACK);
        playIcon.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 22);
        playIcon.setGravity(Gravity.CENTER);
        playFab.addView(playIcon, new FrameLayout.LayoutParams(-1, -1));

        playFab.setOnClickListener(v -> playNetworkStream());

        FrameLayout.LayoutParams fabParams = new FrameLayout.LayoutParams(dp(58), dp(58));
        fabParams.gravity = Gravity.BOTTOM | Gravity.END;
        fabParams.rightMargin = dp(20);
        fabParams.bottomMargin = dp(96); // Raised above bottom navigation bar
        contentFrame.addView(playFab, fabParams);

        networkStreamOverlay.addView(contentFrame, new LinearLayout.LayoutParams(-1, 0, 1f));
        parent.addView(networkStreamOverlay, new FrameLayout.LayoutParams(-1, -1));

        // Restore previously entered text & selections
        restoreNetworkStreamFormInputs();
    }

    private View createNetworkInputField(String hint, EditText[] holder) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.HORIZONTAL);
        card.setGravity(Gravity.CENTER_VERTICAL);
        card.setPadding(dp(14), dp(4), dp(8), dp(4));

        GradientDrawable bg = new GradientDrawable();
        bg.setColor(RasTheme.c(Color.argb(35, 255, 255, 255)));
        bg.setCornerRadius(dp(10));
        bg.setStroke(dp(1), RasTheme.c(Color.argb(60, 255, 255, 255)));
        card.setBackground(bg);

        LinearLayout.LayoutParams cardParams = new LinearLayout.LayoutParams(-1, -2);
        cardParams.bottomMargin = dp(14); // Space between cards
        card.setLayoutParams(cardParams);

        EditText input = new EditText(this);
        input.setHint(hint);
        input.setTextColor(RasTheme.textOn(Color.TRANSPARENT));
        input.setHintTextColor(RasTheme.c(Color.rgb(156, 163, 175)));
        input.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 14);
        input.setBackgroundColor(Color.TRANSPARENT);
        input.setSingleLine(true);
        input.setMaxLines(1);
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
        input.setPadding(0, dp(10), dp(6), dp(10));

        LinearLayout.LayoutParams inputParams = new LinearLayout.LayoutParams(0, -2, 1f);
        card.addView(input, inputParams);

        // Clear (Cross ✕) button
        TextView clearBtn = new TextView(this);
        clearBtn.setText("✕");
        clearBtn.setTextColor(RasTheme.c(Color.rgb(180, 185, 195)));
        clearBtn.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 16);
        clearBtn.setGravity(Gravity.CENTER);
        clearBtn.setClickable(true);
        clearBtn.setFocusable(true);
        clearBtn.setVisibility(View.GONE);

        clearBtn.setOnClickListener(v -> {
            input.setText("");
            saveNetworkStreamFormInputs();
        });

        input.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                clearBtn.setVisibility(s != null && s.length() > 0 ? View.VISIBLE : View.GONE);
                saveNetworkStreamFormInputs();
            }

            @Override
            public void afterTextChanged(Editable s) {}
        });

        card.addView(clearBtn, new LinearLayout.LayoutParams(dp(32), dp(32)));

        if (holder != null && holder.length > 0) {
            holder[0] = input;
        }

        return card;
    }

    private View createSpinnerCard(String label, Spinner spinner) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(12), dp(8), dp(12), dp(8));

        GradientDrawable bg = new GradientDrawable();
        bg.setColor(RasTheme.c(Color.argb(35, 255, 255, 255)));
        bg.setCornerRadius(dp(10));
        bg.setStroke(dp(1), RasTheme.c(Color.argb(60, 255, 255, 255)));
        box.setBackground(bg);

        TextView lbl = new TextView(this);
        lbl.setText(label);
        lbl.setTextColor(RasTheme.c(Color.rgb(156, 163, 175)));
        lbl.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 11);
        lbl.setPadding(dp(2), 0, 0, dp(4));
        box.addView(lbl, new LinearLayout.LayoutParams(-1, -2));

        box.addView(spinner, new LinearLayout.LayoutParams(-1, -2));
        return box;
    }

    private void showNetworkStreamPage() {
        if (networkStreamOverlay == null) return;
        restoreNetworkStreamFormInputs();
        if (downloadPageOverlay != null) downloadPageOverlay.setVisibility(View.GONE);
        if (favoritePageOverlay != null) favoritePageOverlay.setVisibility(View.GONE);
        if (networkStreamHistoryOverlay != null) networkStreamHistoryOverlay.setVisibility(View.GONE);

        if (!isMiniPlayerActive && player != null && playerContainer != null
                && playerContainer.getVisibility() == View.VISIBLE) {
            enterInAppMiniPlayer();
        }
        if (fullscreen) {
            toggleFullscreen();
        }
        networkStreamOverlay.setVisibility(View.VISIBLE);
        syncEpisodesRowVisibility();
    }

    private void hideNetworkStreamPage() {
        saveNetworkStreamFormInputs();
        if (networkStreamOverlay != null) {
            networkStreamOverlay.setVisibility(View.GONE);
        }
        if (networkStreamHistoryOverlay != null) {
            networkStreamHistoryOverlay.setVisibility(View.GONE);
        }
        syncEpisodesRowVisibility();
    }

    private void playNetworkStream() {
        if (netStreamUrlInput == null) return;
        String rawInput = netStreamUrlInput.getText().toString().trim();
        if (rawInput.isEmpty()) {
            toast("Please enter a stream URL");
            return;
        }
        if (HiddenCapture.hasCaptureMark(rawInput)) {
            hideNetworkStreamPage();
            hideEpisodeButtons();
            startHiddenCapture(rawInput);
            return;
        }

        // Full NSPlayer style parsing (extracts url, drmScheme, drmLicense, headers)
        StreamConfig config = parseStreamInput(rawInput);
        if (config.url == null || config.url.isEmpty()) {
            config.url = rawInput;
        }

        // Form inputs fallback / overrides
        String formCookie = (netCookieInput != null) ? netCookieInput.getText().toString().trim() : "";
        String formReferer = (netRefererInput != null) ? netRefererInput.getText().toString().trim() : "";
        String formOrigin = (netOriginInput != null) ? netOriginInput.getText().toString().trim() : "";
        String formDrmLicense = (netDrmLicenseInput != null) ? netDrmLicenseInput.getText().toString().trim() : "";
        int formUaIndex = (netUserAgentSpinner != null) ? netUserAgentSpinner.getSelectedItemPosition() : 0;
        int formDrmIndex = (netDrmSchemeSpinner != null) ? netDrmSchemeSpinner.getSelectedItemPosition() : 0;

        // Apply headers from form if provided, or reflect URL headers in form fields
        if (!formCookie.isEmpty()) {
            config.headers.put("Cookie", formCookie);
        } else if (config.headers.containsKey("Cookie") && netCookieInput != null) {
            netCookieInput.setText(config.headers.get("Cookie"));
        }

        if (!formReferer.isEmpty()) {
            config.headers.put("Referer", formReferer);
        } else if (config.headers.containsKey("Referer") && netRefererInput != null) {
            netRefererInput.setText(config.headers.get("Referer"));
        }

        if (!formOrigin.isEmpty()) {
            config.headers.put("Origin", formOrigin);
        } else if (config.headers.containsKey("Origin") && netOriginInput != null) {
            netOriginInput.setText(config.headers.get("Origin"));
        }

        // UserAgent mapping
        String chosenUa = null;
        if (formUaIndex == 1) {
            chosenUa = "Mozilla/5.0 (Linux; Android 13; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Mobile Safari/537.36";
        } else if (formUaIndex == 2) {
            chosenUa = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36";
        } else if (formUaIndex == 3) {
            chosenUa = "ExoPlayerLib/2.19.1";
        } else if (formUaIndex == 4) {
            chosenUa = "Mozilla/5.0 (iPhone; CPU iPhone OS 17_0 like Mac OS X) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/17.0 Mobile/15E148 Safari/604.1";
        }

        if (chosenUa != null && !chosenUa.isEmpty()) {
            config.headers.put("User-Agent", chosenUa);
        }

        // DRM Scheme & License handling
        if (!formDrmLicense.isEmpty()) {
            config.drmLicense = formDrmLicense;
            if (formDrmIndex == 1) config.drmScheme = "widevine";
            else if (formDrmIndex == 2) config.drmScheme = "clearkey";
            else if (formDrmIndex == 3) config.drmScheme = "playready";
            else if (config.drmScheme == null || config.drmScheme.isEmpty()) {
                if (formDrmLicense.contains(":") && !formDrmLicense.startsWith("http")) {
                    config.drmScheme = "clearkey";
                } else {
                    config.drmScheme = "widevine";
                }
            }
        } else if (config.drmLicense != null && !config.drmLicense.isEmpty()) {
            // DRM was provided in the piped URL
            if (netDrmLicenseInput != null && netDrmLicenseInput.getText().length() == 0) {
                netDrmLicenseInput.setText(config.drmLicense);
            }
            if (netDrmSchemeSpinner != null && formDrmIndex == 0) {
                if ("widevine".equalsIgnoreCase(config.drmScheme)) {
                    netDrmSchemeSpinner.setSelection(1);
                    formDrmIndex = 1;
                } else if ("clearkey".equalsIgnoreCase(config.drmScheme)) {
                    netDrmSchemeSpinner.setSelection(2);
                    formDrmIndex = 2;
                } else if ("playready".equalsIgnoreCase(config.drmScheme)) {
                    netDrmSchemeSpinner.setSelection(3);
                    formDrmIndex = 3;
                }
            }
        } else {
            // No DRM
            config.drmScheme = "";
            config.drmLicense = "";
        }

        saveNetworkStreamFormInputs();

        String historyCookie = config.headers.get("Cookie") != null ? config.headers.get("Cookie") : formCookie;
        String historyReferer = config.headers.get("Referer") != null ? config.headers.get("Referer") : formReferer;
        String historyOrigin = config.headers.get("Origin") != null ? config.headers.get("Origin") : formOrigin;
        int resolvedDrmIndex = formDrmIndex;
        if (resolvedDrmIndex == 0 && config.drmScheme != null) {
            if ("widevine".equalsIgnoreCase(config.drmScheme)) resolvedDrmIndex = 1;
            else if ("clearkey".equalsIgnoreCase(config.drmScheme)) resolvedDrmIndex = 2;
            else if ("playready".equalsIgnoreCase(config.drmScheme)) resolvedDrmIndex = 3;
        }

        saveNetworkStreamHistoryItem(config.url, historyCookie, historyReferer, historyOrigin, config.drmLicense, formUaIndex, resolvedDrmIndex);

        hideNetworkStreamPage();
        hideEpisodeButtons();
        playStreamWithConfig(config);
    }

    private void saveNetworkStreamHistoryItem(String url, String cookie, String referer, String origin, String drmLicense, int uaIndex, int drmIndex) {
        if (url == null || url.trim().isEmpty()) return;
        try {
            SharedPreferences sp = getSharedPreferences("net_stream_prefs", MODE_PRIVATE);
            String existingJson = sp.getString("history_v2", "[]");
            JSONArray arr = new JSONArray(existingJson);

            JSONArray newArr = new JSONArray();
            JSONObject current = new JSONObject();
            current.put("url", url.trim());
            current.put("cookie", cookie != null ? cookie.trim() : "");
            current.put("referer", referer != null ? referer.trim() : "");
            current.put("origin", origin != null ? origin.trim() : "");
            current.put("drmLicense", drmLicense != null ? drmLicense.trim() : "");
            current.put("uaIndex", uaIndex);
            current.put("drmIndex", drmIndex);
            current.put("time", System.currentTimeMillis());
            newArr.put(current);

            for (int i = 0; i < arr.length(); i++) {
                JSONObject item = arr.getJSONObject(i);
                if (!url.trim().equalsIgnoreCase(item.optString("url", "").trim())) {
                    newArr.put(item);
                }
                if (newArr.length() >= 40) break;
            }
            sp.edit().putString("history_v2", newArr.toString()).apply();
        } catch (Exception ignored) {}
    }

    // ==========================================
    // DEDICATED STREAM HISTORY CARD-LIST LAYOUT
    // ==========================================

    private void buildNetworkStreamHistoryPage(FrameLayout parent) {
        networkStreamHistoryOverlay = new LinearLayout(this);
        networkStreamHistoryOverlay.setOrientation(LinearLayout.VERTICAL);
        networkStreamHistoryOverlay.setBackgroundColor(RasTheme.c(Color.rgb(15, 23, 42))); // Slate-900 (#0f172a)
        networkStreamHistoryOverlay.setClickable(true);
        networkStreamHistoryOverlay.setFocusable(true);
        networkStreamHistoryOverlay.setVisibility(View.GONE);

        // Header
        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(dp(12), dp(10), dp(14), dp(10));
        header.setBackgroundColor(RasTheme.c(Color.rgb(30, 41, 59))); // Slate-800 (#1e293b)

        // Back button
        FrameLayout backBtn = new FrameLayout(this);
        backBtn.setClickable(true);
        backBtn.setFocusable(true);
        GradientDrawable backBg = new GradientDrawable();
        backBg.setColor(RasTheme.c(Color.argb(170, 32, 45, 64)));
        backBg.setCornerRadius(dp(20));
        backBg.setStroke(dp(1), RasTheme.c(Color.argb(55, 255, 255, 255)));
        backBtn.setBackground(backBg);

        ImageView backIcon = new ImageView(this);
        backIcon.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        backIcon.setImageDrawable(createDownloadsBackArrow());
        backBtn.addView(backIcon, new FrameLayout.LayoutParams(-1, -1));
        backBtn.setOnClickListener(v -> hideNetworkStreamHistory());
        header.addView(backBtn, new LinearLayout.LayoutParams(dp(40), dp(40)));

        // Title and Subtitle column
        LinearLayout titleCol = new LinearLayout(this);
        titleCol.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams titleColParams = new LinearLayout.LayoutParams(0, -2, 1f);
        titleColParams.leftMargin = dp(14);

        TextView title = new TextView(this);
        title.setText("Stream History");
        title.setTextColor(RasTheme.c(Color.WHITE));
        title.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 17);
        title.setTypeface(null, Typeface.BOLD);
        titleCol.addView(title);

        TextView subtitle = new TextView(this);
        subtitle.setText("Previously played videos and links");
        subtitle.setTextColor(RasTheme.c(Color.rgb(148, 163, 184)));
        subtitle.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 11);
        titleCol.addView(subtitle);

        header.addView(titleCol, titleColParams);

        // "Clear all" (Clear All) Button
        TextView clearAllBtn = new TextView(this);
        clearAllBtn.setText("Clear all");
        clearAllBtn.setTextColor(RasTheme.c(Color.rgb(248, 113, 113))); // Light red
        clearAllBtn.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 12);
        clearAllBtn.setTypeface(null, Typeface.BOLD);
        clearAllBtn.setGravity(Gravity.CENTER);
        clearAllBtn.setPadding(dp(12), dp(6), dp(12), dp(6));
        GradientDrawable clearBg = new GradientDrawable();
        clearBg.setColor(RasTheme.c(Color.argb(40, 239, 68, 68)));
        clearBg.setCornerRadius(dp(14));
        clearBg.setStroke(dp(1), RasTheme.c(Color.argb(80, 239, 68, 68)));
        clearAllBtn.setBackground(clearBg);
        clearAllBtn.setClickable(true);
        clearAllBtn.setFocusable(true);
        clearAllBtn.setOnClickListener(v -> confirmClearAllStreamHistory());
        header.addView(clearAllBtn, new LinearLayout.LayoutParams(-2, -2));

        networkStreamHistoryOverlay.addView(header, new LinearLayout.LayoutParams(-1, -2));

        // ScrollView for list of cards
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setVerticalScrollBarEnabled(false);

        networkStreamHistoryListContainer = new LinearLayout(this);
        networkStreamHistoryListContainer.setOrientation(LinearLayout.VERTICAL);
        networkStreamHistoryListContainer.setPadding(dp(14), dp(14), dp(14), dp(60));

        scroll.addView(networkStreamHistoryListContainer, new ScrollView.LayoutParams(-1, -2));
        networkStreamHistoryOverlay.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1f));

        parent.addView(networkStreamHistoryOverlay, new FrameLayout.LayoutParams(-1, -1));
    }

    private void showNetworkStreamHistory() {
        if (networkStreamHistoryOverlay == null) return;
        renderNetworkStreamHistoryCards();
        networkStreamHistoryOverlay.setVisibility(View.VISIBLE);
        syncEpisodesRowVisibility();
    }

    private void hideNetworkStreamHistory() {
        if (networkStreamHistoryOverlay != null) {
            networkStreamHistoryOverlay.setVisibility(View.GONE);
        }
        syncEpisodesRowVisibility();
    }

    private void renderNetworkStreamHistoryCards() {
        if (networkStreamHistoryListContainer == null) return;
        networkStreamHistoryListContainer.removeAllViews();

        try {
            SharedPreferences sp = getSharedPreferences("net_stream_prefs", MODE_PRIVATE);
            String historyJson = sp.getString("history_v2", "[]");
            final JSONArray arr = new JSONArray(historyJson);

            if (arr.length() == 0) {
                // Empty state view
                LinearLayout emptyBox = new LinearLayout(this);
                emptyBox.setOrientation(LinearLayout.VERTICAL);
                emptyBox.setGravity(Gravity.CENTER);
                emptyBox.setPadding(dp(20), dp(80), dp(20), dp(40));

                ImageView emptyIcon = new ImageView(this);
                emptyIcon.setImageDrawable(createHistoryIconDrawable(RasTheme.c(Color.rgb(100, 116, 139))));
                emptyBox.addView(emptyIcon, new LinearLayout.LayoutParams(dp(54), dp(54)));

                TextView emptyText = new TextView(this);
                emptyText.setText("No previous streams");
                emptyText.setTextColor(RasTheme.c(Color.rgb(203, 213, 225)));
                emptyText.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 16);
                emptyText.setTypeface(null, Typeface.BOLD);
                emptyText.setGravity(Gravity.CENTER);
                LinearLayout.LayoutParams p1 = new LinearLayout.LayoutParams(-2, -2);
                p1.topMargin = dp(14);
                emptyBox.addView(emptyText, p1);

                TextView emptySub = new TextView(this);
                emptySub.setText("Videos you play from Network Stream will be listed here as cards.");
                emptySub.setTextColor(RasTheme.c(Color.rgb(148, 163, 184)));
                emptySub.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 12);
                emptySub.setGravity(Gravity.CENTER);
                LinearLayout.LayoutParams p2 = new LinearLayout.LayoutParams(-2, -2);
                p2.topMargin = dp(6);
                emptyBox.addView(emptySub, p2);

                networkStreamHistoryListContainer.addView(emptyBox, new LinearLayout.LayoutParams(-1, -2));
                return;
            }

            for (int i = 0; i < arr.length(); i++) {
                final int index = i;
                final JSONObject item = arr.getJSONObject(i);
                final String url = item.optString("url", "").trim();
                final String cookie = item.optString("cookie", "").trim();
                final String referer = item.optString("referer", "").trim();
                final String origin = item.optString("origin", "").trim();
                final String drmLicense = item.optString("drmLicense", "").trim();
                final int uaIndex = item.optInt("uaIndex", 0);
                final int drmIndex = item.optInt("drmIndex", 0);
                final long time = item.optLong("time", 0);

                // Card Container
                LinearLayout card = new LinearLayout(this);
                card.setOrientation(LinearLayout.VERTICAL);
                card.setPadding(dp(14), dp(12), dp(14), dp(12));

                GradientDrawable cardBg = new GradientDrawable();
                cardBg.setColor(RasTheme.c(Color.rgb(30, 41, 59))); // Slate-800 (#1e293b)
                cardBg.setCornerRadius(dp(12));
                cardBg.setStroke(dp(1), RasTheme.c(Color.argb(80, 71, 85, 105))); // Slate-600
                card.setBackground(cardBg);

                LinearLayout.LayoutParams cardParams = new LinearLayout.LayoutParams(-1, -2);
                cardParams.bottomMargin = dp(12);
                card.setLayoutParams(cardParams);

                // Top row: Index badge + Time
                LinearLayout topRow = new LinearLayout(this);
                topRow.setOrientation(LinearLayout.HORIZONTAL);
                topRow.setGravity(Gravity.CENTER_VERTICAL);

                TextView idxBadge = new TextView(this);
                idxBadge.setText("#" + (i + 1));
                idxBadge.setTextColor(RasTheme.c(Color.rgb(249, 115, 22))); // Orange
                idxBadge.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 11);
                idxBadge.setTypeface(null, Typeface.BOLD);
                topRow.addView(idxBadge, new LinearLayout.LayoutParams(0, -2, 1f));

                if (time > 0) {
                    TextView timeText = new TextView(this);
                    timeText.setText(formatHistoryTime(time));
                    timeText.setTextColor(RasTheme.c(Color.rgb(148, 163, 184)));
                    timeText.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 11);
                    topRow.addView(timeText, new LinearLayout.LayoutParams(-2, -2));
                }
                card.addView(topRow, new LinearLayout.LayoutParams(-1, -2));

                // URL Text
                TextView urlView = new TextView(this);
                urlView.setText(url);
                urlView.setTextColor(RasTheme.c(Color.WHITE));
                urlView.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 13);
                urlView.setTypeface(null, Typeface.BOLD);
                urlView.setMaxLines(3);
                urlView.setEllipsize(TextUtils.TruncateAt.END);
                LinearLayout.LayoutParams urlParams = new LinearLayout.LayoutParams(-1, -2);
                urlParams.topMargin = dp(6);
                urlParams.bottomMargin = dp(6);
                card.addView(urlView, urlParams);

                // Badges row (Cookie, Referer, Origin, DRM, UA)
                LinearLayout badgesRow = new LinearLayout(this);
                badgesRow.setOrientation(LinearLayout.HORIZONTAL);
                badgesRow.setGravity(Gravity.CENTER_VERTICAL);
                boolean hasAnyBadge = false;

                if (!referer.isEmpty()) {
                    badgesRow.addView(createHistoryBadge("Referer", RasTheme.c(Color.rgb(56, 189, 248)))); // Sky blue
                    hasAnyBadge = true;
                }
                if (!cookie.isEmpty()) {
                    badgesRow.addView(createHistoryBadge("Cookie", RasTheme.c(Color.rgb(168, 85, 247)))); // Purple
                    hasAnyBadge = true;
                }
                if (!origin.isEmpty()) {
                    badgesRow.addView(createHistoryBadge("Origin", RasTheme.c(Color.rgb(234, 179, 8)))); // Amber
                    hasAnyBadge = true;
                }
                if (!drmLicense.isEmpty()) {
                    badgesRow.addView(createHistoryBadge("DRM", RasTheme.c(Color.rgb(239, 68, 68)))); // Red
                    hasAnyBadge = true;
                }
                if (uaIndex > 0) {
                    badgesRow.addView(createHistoryBadge("UA", RasTheme.c(Color.rgb(34, 197, 94)))); // Green
                    hasAnyBadge = true;
                }
                if (hasAnyBadge) {
                    LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(-1, -2);
                    bp.bottomMargin = dp(8);
                    card.addView(badgesRow, bp);
                }

                // Action buttons row (Play Now, Load, Delete)
                LinearLayout actionsRow = new LinearLayout(this);
                actionsRow.setOrientation(LinearLayout.HORIZONTAL);
                actionsRow.setGravity(Gravity.CENTER_VERTICAL);

                // Play Now button
                TextView playBtn = new TextView(this);
                playBtn.setText("▶ Play");
                playBtn.setTextColor(RasTheme.c(Color.WHITE));
                playBtn.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 12);
                playBtn.setTypeface(null, Typeface.BOLD);
                playBtn.setGravity(Gravity.CENTER);
                playBtn.setPadding(dp(12), dp(6), dp(12), dp(6));
                GradientDrawable playBg = new GradientDrawable();
                playBg.setColor(RasTheme.c(Color.rgb(249, 115, 22))); // Orange
                playBg.setCornerRadius(dp(10));
                playBtn.setBackground(playBg);
                playBtn.setClickable(true);
                playBtn.setFocusable(true);
                playBtn.setOnClickListener(v -> {
                    // Load into inputs and play immediately
                    loadHistoryItemIntoForm(item);
                    hideNetworkStreamHistory();
                    playNetworkStream();
                });
                LinearLayout.LayoutParams playParams = new LinearLayout.LayoutParams(0, -2, 1.2f);
                playParams.rightMargin = dp(8);
                actionsRow.addView(playBtn, playParams);

                // Load to Form button
                TextView loadBtn = new TextView(this);
                loadBtn.setText("✏️ Load");
                loadBtn.setTextColor(RasTheme.c(Color.rgb(226, 232, 240)));
                loadBtn.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 12);
                loadBtn.setGravity(Gravity.CENTER);
                loadBtn.setPadding(dp(10), dp(6), dp(10), dp(6));
                GradientDrawable loadBg = new GradientDrawable();
                loadBg.setColor(RasTheme.c(Color.argb(70, 71, 85, 105))); // Slate-600
                loadBg.setCornerRadius(dp(10));
                loadBg.setStroke(dp(1), RasTheme.c(Color.argb(90, 148, 163, 184)));
                loadBtn.setBackground(loadBg);
                loadBtn.setClickable(true);
                loadBtn.setFocusable(true);
                loadBtn.setOnClickListener(v -> {
                    loadHistoryItemIntoForm(item);
                    hideNetworkStreamHistory();
                    toast("Loaded into the fields");
                });
                LinearLayout.LayoutParams loadParams = new LinearLayout.LayoutParams(0, -2, 1.2f);
                loadParams.rightMargin = dp(8);
                actionsRow.addView(loadBtn, loadParams);

                // Delete button
                TextView delBtn = new TextView(this);
                delBtn.setText("🗑️ Delete");
                delBtn.setTextColor(RasTheme.c(Color.rgb(248, 113, 113)));
                delBtn.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 12);
                delBtn.setGravity(Gravity.CENTER);
                delBtn.setPadding(dp(8), dp(6), dp(8), dp(6));
                GradientDrawable delBg = new GradientDrawable();
                delBg.setColor(RasTheme.c(Color.argb(40, 239, 68, 68)));
                delBg.setCornerRadius(dp(10));
                delBg.setStroke(dp(1), RasTheme.c(Color.argb(80, 239, 68, 68)));
                delBtn.setBackground(delBg);
                delBtn.setClickable(true);
                delBtn.setFocusable(true);
                delBtn.setOnClickListener(v -> deleteHistoryItem(index));
                actionsRow.addView(delBtn, new LinearLayout.LayoutParams(0, -2, 0.9f));

                card.addView(actionsRow, new LinearLayout.LayoutParams(-1, -2));
                networkStreamHistoryListContainer.addView(card);
            }
        } catch (Exception ignored) {}
    }

    private View createHistoryBadge(String text, int color) {
        TextView badge = new TextView(this);
        badge.setText(text);
        badge.setTextColor(color);
        badge.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 10);
        badge.setTypeface(null, Typeface.BOLD);
        badge.setPadding(dp(6), dp(2), dp(6), dp(2));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(RasTheme.c(Color.argb(40, Color.red(color), Color.green(color), Color.blue(color))));
        bg.setCornerRadius(dp(6));
        bg.setStroke(dp(1), RasTheme.c(Color.argb(90, Color.red(color), Color.green(color), Color.blue(color))));
        badge.setBackground(bg);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
        lp.rightMargin = dp(6);
        badge.setLayoutParams(lp);
        return badge;
    }

    private String formatHistoryTime(long time) {
        try {
            long now = System.currentTimeMillis();
            long diff = now - time;
            if (diff < 60000L) {
                return "Just now";
            } else if (diff < 3600000L) {
                return (diff / 60000L) + " min ago";
            } else if (diff < 86400000L) {
                return (diff / 3600000L) + " h ago";
            } else {
                SimpleDateFormat sdf = new SimpleDateFormat("dd MMM, HH:mm", Locale.getDefault());
                return sdf.format(new Date(time));
            }
        } catch (Exception e) {
            return "";
        }
    }

    private void loadHistoryItemIntoForm(JSONObject item) {
        if (item == null) return;
        if (netStreamUrlInput != null) netStreamUrlInput.setText(item.optString("url", ""));
        if (netCookieInput != null) netCookieInput.setText(item.optString("cookie", ""));
        if (netRefererInput != null) netRefererInput.setText(item.optString("referer", ""));
        if (netOriginInput != null) netOriginInput.setText(item.optString("origin", ""));
        if (netDrmLicenseInput != null) netDrmLicenseInput.setText(item.optString("drmLicense", ""));
        if (netUserAgentSpinner != null) {
            int ua = item.optInt("uaIndex", 0);
            if (ua >= 0 && ua < netUserAgentSpinner.getCount()) netUserAgentSpinner.setSelection(ua);
        }
        if (netDrmSchemeSpinner != null) {
            int drm = item.optInt("drmIndex", 0);
            if (drm >= 0 && drm < netDrmSchemeSpinner.getCount()) netDrmSchemeSpinner.setSelection(drm);
        }
        saveNetworkStreamFormInputs();
    }

    private void deleteHistoryItem(int index) {
        try {
            SharedPreferences sp = getSharedPreferences("net_stream_prefs", MODE_PRIVATE);
            String historyJson = sp.getString("history_v2", "[]");
            JSONArray arr = new JSONArray(historyJson);
            JSONArray updatedArr = new JSONArray();
            for (int i = 0; i < arr.length(); i++) {
                if (i != index) updatedArr.put(arr.getJSONObject(i));
            }
            sp.edit().putString("history_v2", updatedArr.toString()).apply();
            renderNetworkStreamHistoryCards();
            toast("Item removed from the list");
        } catch (Exception ignored) {}
    }

    private void confirmClearAllStreamHistory() {
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle("Clear history");
        builder.setMessage("Do you want to delete all stream history?");
        builder.setPositiveButton("Yes, delete all", (d, w) -> {
            SharedPreferences sp = getSharedPreferences("net_stream_prefs", MODE_PRIVATE);
            sp.edit().putString("history_v2", "[]").apply();
            renderNetworkStreamHistoryCards();
            toast("All history deleted");
        });
        builder.setNegativeButton("Cancel", null);
        builder.show();
    }

    private void buildDownloadPage(FrameLayout parent) {
        downloadPageOverlay = new LinearLayout(this);
        downloadPageOverlay.setOrientation(LinearLayout.VERTICAL);
        downloadPageOverlay.setBackgroundColor(RasTheme.c(BG_COLOR));
        downloadPageOverlay.setClickable(true);
        downloadPageOverlay.setFocusable(true);
        downloadPageOverlay.setVisibility(View.GONE);

        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(dp(12), dp(10), dp(14), dp(10));

        FrameLayout backButton = new FrameLayout(this);
        backButton.setClickable(true);
        backButton.setFocusable(true);
        GradientDrawable backBackground = new GradientDrawable();
        backBackground.setColor(RasTheme.c(Color.argb(170, 32, 45, 64)));
        backBackground.setCornerRadius(dp(20));
        backBackground.setStroke(dp(1), RasTheme.c(Color.argb(55, 255, 255, 255)));
        backButton.setBackground(backBackground);

        ImageView backIcon = new ImageView(this);
        backIcon.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        backIcon.setImageDrawable(createDownloadsBackArrow());
        backButton.addView(backIcon, new FrameLayout.LayoutParams(-1, -1));
        backButton.setOnClickListener(v -> hideDownloadPage());
        header.addView(backButton, new LinearLayout.LayoutParams(dp(40), dp(40)));

        TextView title = new TextView(this);
        title.setText("Downloads");
        title.setTextColor(RasTheme.c(Color.WHITE));
        title.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 18);
        title.setTypeface(null, Typeface.BOLD);
        LinearLayout.LayoutParams titleParams = new LinearLayout.LayoutParams(0, -2, 1f);
        titleParams.leftMargin = dp(12);
        header.addView(title, titleParams);

        downloadPageOverlay.addView(header, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setVerticalScrollBarEnabled(false);

        downloadListContainer = new LinearLayout(this);
        downloadListContainer.setOrientation(LinearLayout.VERTICAL);
        downloadListContainer.setPadding(dp(12), dp(6), dp(12), dp(24));
        scroll.addView(downloadListContainer, new ScrollView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        downloadPageOverlay.addView(scroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        parent.addView(downloadPageOverlay, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
    }

    private void showDownloadPage() {
        if (openTvPageView("downloads")) return;
        if (downloadPageOverlay == null) return;
        hideNetworkStreamPage();
        hideNetworkStreamHistory();
        if (favoritePageOverlay != null) favoritePageOverlay.setVisibility(View.GONE);
        if (!isMiniPlayerActive && player != null && playerContainer != null
                && playerContainer.getVisibility() == View.VISIBLE) {
            enterInAppMiniPlayer();
        }
        if (fullscreen) {
            toggleFullscreen();
        }
        if (inputScroll != null) {
            inputScroll.setVisibility(View.VISIBLE);
        }
        if (eventWebView != null) setHomeVisibility(View.GONE);
        if (playlistWebView != null) playlistWebView.setVisibility(View.GONE);
        lastTvDownloadSignature = null;
        refreshDownloadPage();
        downloadPageOverlay.setVisibility(View.VISIBLE);
        if (isTelevision()) {
            applyRemoteFocusRing(downloadPageOverlay);
            downloadPageOverlay.post(() -> focusFirstNow(downloadPageOverlay));
        }
        downloadTicker.removeCallbacks(downloadTickRunnable);
        downloadTicker.post(downloadTickRunnable);
    }

    private void hideDownloadPage() {
        downloadTicker.removeCallbacks(downloadTickRunnable);
        if (downloadPageOverlay != null) downloadPageOverlay.setVisibility(View.GONE);
        if (playlistWebView != null) {
            playlistWebView.setVisibility(isPlaylistViewActive ? View.VISIBLE : View.GONE);
        }
        if (eventWebView != null) {
            setHomeVisibility(isPlaylistViewActive ? View.GONE : View.VISIBLE);
            if (tvHomeView != null && !isPlaylistViewActive) handler.post(this::focusHome);
        }
    }

    private long lastDownloadRefreshTime = 0;
    private final Handler downloadRefreshHandler = new Handler(Looper.getMainLooper());
    private final Runnable downloadRefreshRunnable = this::refreshDownloadPage;

    private void refreshDownloadPageLater() {
        runOnUiThread(() -> {
            if (downloadPageOverlay == null || downloadPageOverlay.getVisibility() != View.VISIBLE) return;
            long now = android.os.SystemClock.uptimeMillis();
            if (now - lastDownloadRefreshTime < 600) {
                downloadRefreshHandler.removeCallbacks(downloadRefreshRunnable);
                downloadRefreshHandler.postDelayed(downloadRefreshRunnable, 600 - (now - lastDownloadRefreshTime));
                return;
            }
            lastDownloadRefreshTime = now;
            refreshDownloadPage();
        });
    }

    private String lastTvDownloadSignature = null;
    private String lastTvDownloadLayout = null;
    // TV: the progress views of each Downloads row, so progress can update without rebuilding the row
    // (rebuilding every second took the remote's focus away from the buttons)
    private final java.util.Map<String, View[]> tvDownloadRowViews = new java.util.HashMap<>();

    /** Only what changes the buttons of the rows: which downloads exist and their state. */
    private String tvDownloadLayout() {
        if (!RasDownloads.isReady()) return "loading";
        StringBuilder b = new StringBuilder();
        try {
            for (Download d : RasDownloads.listForPage()) {
                if (d == null || d.request == null) continue;
                b.append(d.request.id).append(':').append(d.state).append(';');
            }
        } catch (Exception e) {
            return null;
        }
        return b.toString();
    }

    /** TV: updates status text, badge and bar of the existing rows. False if a row is missing. */
    private boolean updateTvDownloadRowsInPlace() {
        try {
            for (Download d : RasDownloads.listForPage()) {
                if (d == null || d.request == null) continue;
                View[] v = tvDownloadRowViews.get(d.request.id);
                if (v == null) return false;
                int p = RasDownloads.percentOf(d);
                if (v[0] instanceof TextView) ((TextView) v[0]).setText(RasDownloads.statusLineOf(d));
                if (v[1] instanceof ProgressBar) {
                    ProgressBar bar = (ProgressBar) v[1];
                    bar.setIndeterminate(p < 0 && (d.state == Download.STATE_DOWNLOADING || d.state == Download.STATE_QUEUED));
                    bar.setProgress(d.state == Download.STATE_COMPLETED ? 100 : Math.max(0, p));
                }
                if (v[2] instanceof TextView && d.state == Download.STATE_DOWNLOADING) {
                    ((TextView) v[2]).setText(RasDownloads.speedText(d));
                }
            }
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    private String tvDownloadSignature() {
        if (!RasDownloads.isReady()) return "loading";
        StringBuilder b = new StringBuilder();
        try {
            for (Download d : RasDownloads.listForPage()) {
                if (d == null || d.request == null) continue;
                b.append(d.request.id).append(':').append(d.state).append(':')
                        .append(RasDownloads.percentOf(d)).append(':').append(d.getBytesDownloaded() >> 16).append(';');
            }
        } catch (Exception e) {
            return null;
        }
        return b.toString();
    }

    private void refreshDownloadPage() {
        if (!isTelevision() || downloadListContainer == null) {
            refreshDownloadPageInner();
            return;
        }
        String sig = tvDownloadSignature();
        if (sig != null && sig.equals(lastTvDownloadSignature) && downloadListContainer.getChildCount() > 0) return;
        lastTvDownloadSignature = sig;
        // Same rows, same states: only progress moved. Update it in place and keep the remote where it is.
        String layout = tvDownloadLayout();
        if (layout != null && layout.equals(lastTvDownloadLayout) && downloadListContainer.getChildCount() > 0
                && updateTvDownloadRowsInPlace()) {
            return;
        }
        lastTvDownloadLayout = layout;
        int focusIndex = -1;
        Object focusTag = null;
        View f = getCurrentFocus();
        if (f != null && isInside(f, downloadListContainer)) {
            focusIndex = downloadListContainer.getFocusables(View.FOCUS_DOWN).indexOf(f);
            focusTag = f.getTag();
        }
        refreshDownloadPageInner();
        applyRemoteFocusRing(downloadListContainer);
        if (downloadPageOverlay == null || downloadPageOverlay.getVisibility() != View.VISIBLE) return;
        ArrayList<View> list = downloadListContainer.getFocusables(View.FOCUS_DOWN);
        if (focusTag instanceof String) {
            String key = (String) focusTag;
            String row = key.contains("|") ? key.substring(0, key.indexOf('|')) + "|" : key;
            View sameRow = null;
            for (View v : list) {
                Object t = v.getTag();
                if (key.equals(t)) { v.requestFocus(); return; }
                if (sameRow == null && t instanceof String && ((String) t).startsWith(row)) sameRow = v;
            }
            if (sameRow != null) { sameRow.requestFocus(); return; }
        }
        if (focusIndex >= 0 && !list.isEmpty()) {
            list.get(Math.min(focusIndex, list.size() - 1)).requestFocus();
        } else if (focusIndex >= 0 || getCurrentFocus() == null || !isInside(getCurrentFocus(), downloadPageOverlay)) {
            focusFirstNow(downloadPageOverlay);
        }
    }

    private void refreshDownloadPageInner() {
        if (downloadListContainer == null) return;
        downloadListContainer.removeAllViews();
        tvDownloadRowViews.clear();

        if (!RasDownloads.isReady()) {
            TextView loading = new TextView(this);
            loading.setText("Loading downloads...");
            loading.setTextColor(RasTheme.c(Color.rgb(170, 185, 205)));
            loading.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 14);
            loading.setPadding(dp(4), dp(20), dp(4), dp(20));
            downloadListContainer.addView(loading, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            return;
        }

        List<Download> items = RasDownloads.listForPage();

        if (items.isEmpty()) {
            TextView empty = new TextView(this);
            empty.setText("No downloads yet.\nTap the download button while playing a video.");
            empty.setTextColor(RasTheme.c(Color.rgb(170, 185, 205)));
            empty.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 14);
            empty.setGravity(Gravity.CENTER);
            empty.setPadding(dp(16), dp(60), dp(16), dp(40));
            downloadListContainer.addView(empty, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            return;
        }

        for (Download d : items) {
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            params.bottomMargin = dp(10);
            downloadRowKey = d.request != null ? d.request.id : null;
            downloadListContainer.addView(buildDownloadRow(d), params);
            downloadRowKey = null;
        }
    }

    private View buildDownloadRow(Download d) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        GradientDrawable cardBg = new GradientDrawable();
        cardBg.setColor(RasTheme.c(Color.argb(235, 18, 24, 38)));
        cardBg.setCornerRadius(dp(12));
        cardBg.setStroke(dp(1), RasTheme.c(Color.argb(45, 255, 255, 255)));
        card.setBackground(cardBg);
        card.setClipToOutline(true);
        card.setPadding(dp(12), dp(10), dp(12), dp(10));

        // 1. Top Header: Left Poster Thumbnail, Right: 1. Title + 2. Status Line
        LinearLayout topHeader = new LinearLayout(this);
        topHeader.setOrientation(LinearLayout.HORIZONTAL);
        topHeader.setGravity(Gravity.CENTER_VERTICAL);

        // Poster Thumbnail (Left)
        FrameLayout thumbBox = new FrameLayout(this);
        GradientDrawable thumbBg = new GradientDrawable();
        thumbBg.setColor(RasTheme.c(Color.rgb(15, 22, 34)));
        thumbBg.setCornerRadius(dp(8));
        thumbBox.setBackground(thumbBg);
        thumbBox.setClipToOutline(true);

        int thumbW = dp(100);
        int thumbH = dp(62);
        LinearLayout.LayoutParams thumbParams = new LinearLayout.LayoutParams(thumbW, thumbH);
        thumbParams.rightMargin = dp(12);

        android.graphics.Bitmap thumb = RasDownloads.loadThumbnail(this, d);
        if (thumb != null) {
            ImageView thumbView = new ImageView(this);
            thumbView.setScaleType(ImageView.ScaleType.CENTER_CROP);
            thumbView.setImageBitmap(thumb);
            thumbBox.addView(thumbView, new FrameLayout.LayoutParams(-1, -1));
        } else {
            TextView placeholder = new TextView(this);
            placeholder.setText(d.state == Download.STATE_COMPLETED ? "▶" : "⬇");
            placeholder.setTextColor(RasTheme.c(Color.rgb(120, 140, 165)));
            placeholder.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 22);
            placeholder.setGravity(Gravity.CENTER);
            thumbBox.addView(placeholder, new FrameLayout.LayoutParams(-1, -1));
        }

        // Small badge on thumbnail
        TextView badge = new TextView(this);
        badge.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 8.5f);
        badge.setTextColor(RasTheme.textOn(RasTheme.c(Color.argb(210, 16, 185, 129))));
        badge.setTypeface(null, Typeface.BOLD);
        GradientDrawable badgeBg = new GradientDrawable();
        badgeBg.setCornerRadius(dp(4));

        int p = RasDownloads.percentOf(d);
        if (d.state == Download.STATE_COMPLETED) {
            badge.setText("OFFLINE");
            badgeBg.setColor(RasTheme.c(Color.argb(210, 16, 185, 129)));
        } else if (d.state == Download.STATE_DOWNLOADING) {
            badge.setText(RasDownloads.speedText(d));
            badgeBg.setColor(RasTheme.c(Color.argb(210, 14, 165, 233)));
        } else if (d.state == Download.STATE_FAILED) {
            badge.setText("ERROR");
            badgeBg.setColor(RasTheme.c(Color.argb(210, 239, 68, 68)));
        } else {
            badge.setText("PAUSED");
            badgeBg.setColor(RasTheme.c(Color.argb(210, 100, 116, 139)));
        }
        badge.setBackground(badgeBg);
        badge.setPadding(dp(5), dp(2), dp(5), dp(2));
        FrameLayout.LayoutParams badgeParams = new FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM | Gravity.LEFT);
        badgeParams.setMargins(dp(4), 0, 0, dp(4));
        thumbBox.addView(badge, badgeParams);

        if (d.state == Download.STATE_COMPLETED) {
            if (!isTelevision()) thumbBox.setOnClickListener(v -> playOfflineDownload(d));
            RasDownloads.generateThumbnailIfNeeded(this, d, null);
            RasDownloads.assembleOfflineVideoIfNeeded(this, d, null);
        }
        topHeader.addView(thumbBox, thumbParams);

        // Right Meta Container: 1. Title, 2. Status Line
        LinearLayout meta = new LinearLayout(this);
        meta.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams metaParams = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.0f);

        // ১ আমাদের মুভি টাইটেল
        TextView titleView = new TextView(this);
        titleView.setText(RasDownloads.titleOf(this, d));
        titleView.setTextColor(RasTheme.c(Color.WHITE));
        titleView.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 14);
        titleView.setTypeface(null, Typeface.BOLD);
        titleView.setMaxLines(2);
        titleView.setEllipsize(android.text.TextUtils.TruncateAt.END);
        meta.addView(titleView);

        // ২ ডাউনলোড পার্সেন্টেজ কত এমবি ডাউনলোড হয়েছে/মূল কত এমবি ফাইল (এক লাইনে)
        TextView statusView = new TextView(this);
        statusView.setText(RasDownloads.statusLineOf(d));
        statusView.setTextColor(d.state == Download.STATE_COMPLETED ? RasTheme.c(Color.rgb(52, 211, 153)) : RasTheme.c(Color.rgb(56, 189, 248)));
        statusView.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 12f);
        statusView.setSingleLine(true);
        statusView.setEllipsize(android.text.TextUtils.TruncateAt.END);
        statusView.setPadding(0, dp(4), 0, 0);
        meta.addView(statusView);

        topHeader.addView(meta, metaParams);
        card.addView(topHeader, new LinearLayout.LayoutParams(-1, -2));

        // ৩ ফুল প্রগ্রেস লাইন বার
        ProgressBar bar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        bar.setMax(100);
        bar.setProgress(d.state == Download.STATE_COMPLETED ? 100 : Math.max(0, p));
        bar.setIndeterminate(p < 0 && (d.state == Download.STATE_DOWNLOADING || d.state == Download.STATE_QUEUED));
        int barColor = (d.state == Download.STATE_COMPLETED) ? RasTheme.c(Color.rgb(16, 185, 129))
                : (d.state == Download.STATE_STOPPED) ? RasTheme.c(Color.rgb(245, 158, 11))
                : RasTheme.c(Color.rgb(14, 165, 233));
        bar.setProgressTintList(android.content.res.ColorStateList.valueOf(barColor));
        bar.setProgressBackgroundTintList(android.content.res.ColorStateList.valueOf(RasTheme.c(Color.argb(35, 255, 255, 255))));

        LinearLayout.LayoutParams barParams = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(5));
        barParams.topMargin = dp(10);
        barParams.bottomMargin = dp(10);
        card.addView(bar, barParams);

        // ৪ ডাউনলোড থাকা অবস্থায় প্লে পস এবং স্টপ বাটন গুলো একদম নিচে থাকবে
        LinearLayout bottomRow = new LinearLayout(this);
        bottomRow.setOrientation(LinearLayout.HORIZONTAL);
        bottomRow.setGravity(Gravity.CENTER_VERTICAL);

        if (d.state == Download.STATE_COMPLETED) {
            View playBtn = makeDownloadRowButton("▶ Play offline", RasTheme.c(Color.rgb(6, 182, 212)), true, true, () -> playOfflineDownload(d));
            LinearLayout.LayoutParams playLp = new LinearLayout.LayoutParams(0, dp(34), 2.0f);
            playLp.rightMargin = dp(8);
            bottomRow.addView(playBtn, playLp);

            View delBtn = makeDownloadRowButton("🗑 Delete", RasTheme.c(Color.rgb(248, 113, 113)), true, true, () -> confirmDeleteDownload(d));
            bottomRow.addView(delBtn, new LinearLayout.LayoutParams(0, dp(34), 1.0f));

            if (!isTelevision()) card.setOnClickListener(v -> playOfflineDownload(d));
        } else if (d.state == Download.STATE_FAILED) {
            View retryBtn = makeDownloadRowButton("↻ Retry", RasTheme.c(Color.rgb(245, 158, 11)), true, true, () -> {
                RasDownloads.retry(this, d);
                refreshDownloadPageLater();
            });
            LinearLayout.LayoutParams retryLp = new LinearLayout.LayoutParams(0, dp(34), 2.0f);
            retryLp.rightMargin = dp(8);
            bottomRow.addView(retryBtn, retryLp);

            View delBtn = makeDownloadRowButton("✕ Cancel", RasTheme.c(Color.rgb(248, 113, 113)), true, true, () -> confirmDeleteDownload(d));
            bottomRow.addView(delBtn, new LinearLayout.LayoutParams(0, dp(34), 1.0f));
        } else {
            // Downloading, Queued, or Stopped (Paused)
            boolean isRunning = (d.state == Download.STATE_DOWNLOADING || d.state == Download.STATE_QUEUED);

            // ১. প্লে বাটন
            View playBtn = makeDownloadRowButton("▶ Play", RasTheme.c(Color.rgb(56, 189, 248)), !isRunning, !isRunning, () -> {
                RasDownloads.resume(this, d);
                refreshDownloadPageLater();
            });
            LinearLayout.LayoutParams playLp = new LinearLayout.LayoutParams(0, dp(32), 1.0f);
            playLp.rightMargin = dp(6);
            bottomRow.addView(playBtn, playLp);

            // ২. পজ বাটন
            View pauseBtn = makeDownloadRowButton("❚❚ Pause", RasTheme.c(Color.rgb(251, 191, 36)), isRunning, isRunning, () -> {
                RasDownloads.pause(this, d);
                refreshDownloadPageLater();
            });
            LinearLayout.LayoutParams pauseLp = new LinearLayout.LayoutParams(0, dp(32), 1.0f);
            pauseLp.rightMargin = dp(6);
            bottomRow.addView(pauseBtn, pauseLp);

            // ৩. স্টপ বাটন
            View stopBtn = makeDownloadRowButton("✕ Stop", RasTheme.c(Color.rgb(248, 113, 113)), true, true, () -> confirmDeleteDownload(d));
            bottomRow.addView(stopBtn, new LinearLayout.LayoutParams(0, dp(32), 1.0f));
        }

        card.addView(bottomRow, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        if (isTelevision() && d.request != null) {
            tvDownloadRowViews.put(d.request.id, new View[]{statusView, bar, badge});
        }
        return card;
    }

    private void confirmDeleteDownload(Download d) {
        String title = RasDownloads.titleOf(this, d);
        String dialogTitle;
        String actionPrompt;
        String positiveText;
        String negativeText = "Cancel";

        if (d.state == Download.STATE_COMPLETED) {
            dialogTitle = "Delete this video?";
            actionPrompt = "This video file will be permanently deleted from your device.";
            positiveText = "Delete";
        } else if (d.state == Download.STATE_FAILED) {
            dialogTitle = "Cancel download?";
            actionPrompt = "The failed download will be removed from the list.";
            positiveText = "Delete";
        } else {
            dialogTitle = "Stop download?";
            actionPrompt = "The running download will be stopped and the file deleted.";
            positiveText = "Yes, stop";
        }

        android.app.AlertDialog.Builder builder = new android.app.AlertDialog.Builder(this, RasTheme.isLight() ? android.R.style.Theme_DeviceDefault_Light_Dialog_Alert : android.R.style.Theme_DeviceDefault_Dialog_Alert);
        builder.setTitle(dialogTitle);
        builder.setMessage("\"" + title + "\"\n\n" + actionPrompt);
        builder.setPositiveButton(positiveText, (dialog, which) -> {
            RasDownloads.remove(this, d);
            refreshDownloadPage();
        });
        builder.setNegativeButton(negativeText, null);
        android.app.AlertDialog dialog = builder.create();
        safeShowDialog(dialog);
        try {
            dialog.getButton(android.content.DialogInterface.BUTTON_POSITIVE).setTextColor(RasTheme.c(Color.rgb(239, 68, 68)));
            dialog.getButton(android.content.DialogInterface.BUTTON_NEGATIVE).setTextColor(RasTheme.c(Color.rgb(148, 163, 184)));
        } catch (Exception ignored) {}
    }

    private String downloadRowKey = null;

    private View makeDownloadRowButton(String text, int color, boolean active, boolean enabled, Runnable action) {
        TextView btn = new TextView(this);
        btn.setText(text);
        if (downloadRowKey != null) btn.setTag(downloadRowKey + "|" + text);
        if (isTelevision()) {
            btn.setFocusable(enabled && active);
            btn.setMinHeight(dp(36));
        }
        btn.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 11.5f);
        btn.setTypeface(null, Typeface.BOLD);
        btn.setGravity(Gravity.CENTER);
        btn.setSingleLine(true);

        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(dp(8));
        if (enabled && active) {
            btn.setTextColor(RasTheme.c(Color.WHITE));
            bg.setColor(RasTheme.c(Color.argb(55, Color.red(color), Color.green(color), Color.blue(color))));
            bg.setStroke(dp(1), RasTheme.c(Color.argb(180, Color.red(color), Color.green(color), Color.blue(color))));
            btn.setOnClickListener(v -> action.run());
            if (isTelevision()) {
                GradientDrawable focused = new GradientDrawable();
                focused.setCornerRadius(dp(8));
                focused.setColor(RasTheme.c(Color.argb(150, Color.red(color), Color.green(color), Color.blue(color))));
                focused.setStroke(dp(3), Color.WHITE);
                android.graphics.drawable.StateListDrawable states = new android.graphics.drawable.StateListDrawable();
                states.addState(new int[]{android.R.attr.state_focused}, focused);
                states.addState(new int[]{}, bg);
                btn.setBackground(states);
                btn.setFocusable(true);
                btn.setClickable(true);
                return btn;
            }
        } else {
            btn.setTextColor(RasTheme.c(Color.argb(120, 160, 175, 195)));
            bg.setColor(RasTheme.c(Color.argb(20, 255, 255, 255)));
            bg.setStroke(dp(1), RasTheme.c(Color.argb(30, 255, 255, 255)));
            btn.setClickable(false);
        }
        btn.setBackground(bg);
        return btn;
    }

    private TextView makeDownloadActionButton(String text, boolean primary, Runnable action) {
        TextView btn = new TextView(this);
        btn.setText(text);
        btn.setTextColor(RasTheme.textOn(RasTheme.c(Color.argb(20, 255, 255, 255))));
        btn.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 13);
        btn.setTypeface(null, Typeface.BOLD);
        btn.setGravity(Gravity.CENTER);
        btn.setPadding(dp(14), dp(7), dp(14), dp(7));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(primary ? RasTheme.c(PRIMARY_COLOR) : RasTheme.c(BUTTON_COLOR));
        bg.setCornerRadius(dp(10));
        btn.setBackground(bg);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
        lp.rightMargin = dp(8);
        btn.setLayoutParams(lp);
        btn.setOnClickListener(v -> action.run());
        return btn;
    }

    private void playOfflineDownload(Download d) {
        ensurePlayerHealthy();
        if (player == null) return;
        // The Downloads page stays open; only the player is shown above it

        if (isMiniPlayerActive) {
            exitInAppMiniPlayer();
        }

        String offlineTitle = RasDownloads.titleOf(this, d);
        if (offlineTitle == null || offlineTitle.trim().isEmpty()) {
            offlineTitle = RasDownloads.titleFromUrl(d.request != null && d.request.uri != null ? d.request.uri.toString() : (d.request != null ? d.request.id : ""));
        }
        currentMovieTitle = offlineTitle;
        playerOverlayTitle = offlineTitle;
        pageOverlayTitle = offlineTitle;

        if (d.request != null && d.request.uri != null && urlInput != null) {
            urlInput.setText(d.request.uri.toString());
        }

        hideEpisodeButtons();

        if (playerContainer != null) {
            playerContainer.setVisibility(View.VISIBLE);
            updatePipParams();
        }
        if (isTelevision() && !fullscreen) {
            toggleFullscreen();
        }
        if (inputScroll != null && !isMiniPlayerActive) {
            inputScroll.setLayoutParams(new LinearLayout.LayoutParams(-1, 0, 0.75f));
        }

        try {
            isOfflinePlayback = true;
            canDownloadNow = false;
            applyDownloadButtonVisibility();

            long resumePositionMs = beginPlaybackPositionTracking(d.request.id, true);
            File localFile = RasDownloads.getLocalVideoFile(this, d);
            if (localFile != null && localFile.exists() && localFile.length() > 0) {
                Uri fileUri = Uri.fromFile(localFile);
                MediaItem item = MediaItem.fromUri(fileUri);
                player.setMediaItem(item);
                prepareVideoEffectsForNextVideo(false);
                player.prepare();
                applyPlaybackDefaults();
                if (resumePositionMs > 0L) player.seekTo(resumePositionMs);
                player.play();

                btnPlayPause.setText("❚❚");
                updatePlayerTitle();
                showControls();
                resetAutoHide();
                setStatus("Playing: " + offlineTitle);
                return;
            }

            Uri uri = d.request.uri;
            MediaItem item = new MediaItem.Builder()
                    .setUri(uri)
                    .setMimeType(d.request.mimeType)
                    .build();

            DefaultMediaSourceFactory sourceFactory = new DefaultMediaSourceFactory(this)
                    .setDataSourceFactory(RasDownloads.getPlaybackCacheFactory(this));

            player.setMediaSource(sourceFactory.createMediaSource(item));
            prepareVideoEffectsForNextVideo(false);
            player.prepare();
            applyPlaybackDefaults();
            if (resumePositionMs > 0L) player.seekTo(resumePositionMs);
            player.play();

            btnPlayPause.setText("❚❚");
            updatePlayerTitle();
            showControls();
            resetAutoHide();
            setStatus("Playing: " + offlineTitle);
        } catch (Exception e) {
            toast("Offline play error: " + e.getMessage());
        }
    }


    private boolean isNetworkAvailable() {
        try {
            ConnectivityManager cm = (ConnectivityManager) getSystemService(Context.CONNECTIVITY_SERVICE);
            if (cm == null) return true;
            NetworkCapabilities caps = cm.getNetworkCapabilities(cm.getActiveNetwork());
            return caps != null && caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET);
        } catch (Exception e) {
            return true;
        }
    }

    private long beginPlaybackPositionTracking(String mediaUrl, boolean enabled) {
        saveCurrentPlaybackPosition();
        handler.removeCallbacks(savePlaybackPositionRunnable);
        activeResumePositionKey = null;

        if (!enabled || mediaUrl == null || mediaUrl.trim().isEmpty()) {
            return 0L;
        }

        String normalizedUrl = baseUrlOf(mediaUrl);
        String hash = sha256Hex(normalizedUrl);
        if (hash == null || hash.isEmpty()) {
            hash = Integer.toHexString(normalizedUrl.hashCode());
        }
        activeResumePositionKey = PLAYBACK_POSITION_PREFIX + hash;
        long savedPosition = getSharedPreferences(PLAYBACK_PREFS, MODE_PRIVATE)
                .getLong(activeResumePositionKey, 0L);
        handler.postDelayed(savePlaybackPositionRunnable, 1500L);
        return resumePlaybackEnabled ? Math.max(0L, savedPosition) : 0L;
    }

    private void saveCurrentPlaybackPosition() {
        if (activeResumePositionKey == null || player == null || player.getMediaItemCount() == 0) return;
        try {
            long position = Math.max(0L, player.getCurrentPosition());
            long duration = player.getDuration();
            if (position <= 0L && !player.isPlaying()) return;
            if (duration > 0L && position >= duration) return;
            getSharedPreferences(PLAYBACK_PREFS, MODE_PRIVATE)
                    .edit()
                    .putLong(activeResumePositionKey, position)
                    .apply();
        } catch (Exception ignored) {
        }
    }

    private void clearCurrentPlaybackPosition() {
        if (activeResumePositionKey == null) return;
        getSharedPreferences(PLAYBACK_PREFS, MODE_PRIVATE)
                .edit()
                .remove(activeResumePositionKey)
                .apply();
        handler.removeCallbacks(savePlaybackPositionRunnable);
        activeResumePositionKey = null;
    }

    private void setupAnnouncements() {
        RasFirebaseMessagingService.createChannel(this);
        FirebaseMessaging.getInstance().subscribeToTopic("announcements")
                .addOnCompleteListener(task -> {
                    if (task.isSuccessful()) {
                        android.util.Log.d("RasVibe", "Subscribed to announcements topic successfully");
                    } else {
                        android.util.Log.w("RasVibe", "Failed to subscribe to announcements topic", task.getException());
                    }
                });
    }

    private void requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= 33
                && checkSelfPermission("android.permission.POST_NOTIFICATIONS") != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"}, 4421);
        }
    }

    // ==========================================
    // STATUS / TOAST
    // ==========================================

    private void setStatus(String message) {
        if (statusText != null) {
            statusText.setText(message);
        }
    }

    private void toast(String message) {
        if (message == null) return;
        if (Looper.myLooper() != Looper.getMainLooper()) {
            runOnUiThread(() -> toast(message));
            return;
        }
        if (!isActivityAlive()) return;
        try {
            Toast.makeText(
                    this,
                    message,
                    Toast.LENGTH_LONG
            ).show();
        } catch (Exception ignored) {}
    }

    private String value(EditText edit) {
        return edit == null
                ? ""
                : edit.getText().toString().trim();
    }

    // ==========================================
    // LIFECYCLE
    // ==========================================

    @Override
    protected void onStop() {
        super.onStop();
        handler.removeCallbacks(tvLayerWatchdog);
        RasStats.onBackground();
        saveCurrentPlaybackPosition();
        if (player != null && !isInPipMode() && !isFloatingOverlayShowing()) {
            player.pause();
        }
    }

    @Override
    protected void onStart() {
        super.onStart();
        // Back in the app: the video moves from the floating window back into the app player
        // (not when the floating window is being used as the app's mini player)
        if (isFloatingOverlayShowing() && !overlayFromInApp) {
            dismissFloatingOverlay(false);
            handler.post(() -> {
                if (!isActivityAlive() || isInPipMode()) return;
                showControls();
                resetAutoHide();
            });
        }
    }

    // ==========================================
    // SPLASH SCREEN & DEEP LINK INTENT HANDLING
    // ==========================================

    private void buildSplashScreen(FrameLayout container) {
        splashLayout = new FrameLayout(this);
        splashLayout.setLayoutParams(new FrameLayout.LayoutParams(-1, -1));
        splashLayout.setClickable(true);
        splashLayout.setFocusable(true);

        // Elegant dark gradient background matching screenshot
        GradientDrawable splashBg = new GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{
                        RasTheme.c(Color.rgb(12, 16, 28)),
                        RasTheme.c(Color.rgb(8, 11, 20)),
                        RasTheme.c(Color.rgb(4, 6, 12))
                }
        );
        splashLayout.setBackground(splashBg);

        // Center group: App Icon, Title, Subtitle, Progress Bar
        LinearLayout centerGroup = new LinearLayout(this);
        centerGroup.setOrientation(LinearLayout.VERTICAL);
        centerGroup.setGravity(Gravity.CENTER_HORIZONTAL);
        FrameLayout.LayoutParams centerParams = new FrameLayout.LayoutParams(-2, -2);
        centerParams.gravity = Gravity.CENTER;
        centerParams.bottomMargin = dp(60);
        splashLayout.addView(centerGroup, centerParams);

        // 1. App Icon Card (Squircle / Rounded White Container)
        FrameLayout iconCard = new FrameLayout(this);
        LinearLayout.LayoutParams cardParams = new LinearLayout.LayoutParams(dp(86), dp(86));
        cardParams.bottomMargin = dp(16);
        iconCard.setLayoutParams(cardParams);

        GradientDrawable cardBg = new GradientDrawable();
        cardBg.setColor(Color.WHITE);
        cardBg.setCornerRadius(dp(18));
        iconCard.setBackground(cardBg);

        ImageView appIconView = new ImageView(this);
        int iconRes = getResources().getIdentifier("app_icon", "drawable", getPackageName());
        if (iconRes == 0) {
            iconRes = getApplicationInfo().icon;
        }
        if (iconRes != 0) {
            appIconView.setImageResource(iconRes);
        }
        appIconView.setScaleType(ImageView.ScaleType.FIT_CENTER);
        FrameLayout.LayoutParams iconParams = new FrameLayout.LayoutParams(dp(80), dp(80));
        iconParams.gravity = Gravity.CENTER;
        iconCard.addView(appIconView, iconParams);

        centerGroup.addView(iconCard);

        // 2. App Name: "RasVibe"
        TextView splashTitle = new TextView(this);
        splashTitle.setText("RasVibe");
        splashTitle.setTextColor(RasTheme.c(Color.WHITE));
        splashTitle.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 26);
        splashTitle.setTypeface(null, Typeface.BOLD);
        splashTitle.setGravity(Gravity.CENTER);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            splashTitle.setLetterSpacing(0.02f);
        }
        centerGroup.addView(splashTitle, new LinearLayout.LayoutParams(-2, -2));

        // 3. Subtitle / Tagline: "Stream More. Watch Better."
        TextView splashSubtitle = new TextView(this);
        splashSubtitle.setText("Stream More. Watch Better.");
        splashSubtitle.setTextColor(RasTheme.c(Color.argb(200, 180, 195, 215)));
        splashSubtitle.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 14);
        splashSubtitle.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams subtitleParams = new LinearLayout.LayoutParams(-2, -2);
        subtitleParams.topMargin = dp(8);
        centerGroup.addView(splashSubtitle, subtitleParams);

        // 4. Stylish Circular Progress Bar
        ProgressBar splashProgressBar = new ProgressBar(this);
        splashProgressBar.setIndeterminate(true);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            splashProgressBar.setIndeterminateTintList(
                    ColorStateList.valueOf(RasTheme.c(Color.rgb(85, 194, 255)))
            );
        }
        LinearLayout.LayoutParams progressParams = new LinearLayout.LayoutParams(dp(36), dp(36));
        progressParams.topMargin = dp(42);
        centerGroup.addView(splashProgressBar, progressParams);

        // Bottom footer layout (Version & Thank you note)
        LinearLayout bottomGroup = new LinearLayout(this);
        bottomGroup.setOrientation(LinearLayout.VERTICAL);
        bottomGroup.setGravity(Gravity.CENTER_HORIZONTAL);
        FrameLayout.LayoutParams bottomParams = new FrameLayout.LayoutParams(-2, -2);
        bottomParams.gravity = Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL;
        bottomParams.bottomMargin = dp(72);
        splashLayout.addView(bottomGroup, bottomParams);

        // Version text
        TextView versionText = new TextView(this);
        versionText.setText("VERSION 1.0");
        versionText.setTextColor(RasTheme.c(Color.argb(230, 255, 255, 255)));
        versionText.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 12);
        versionText.setTypeface(null, Typeface.BOLD);
        versionText.setGravity(Gravity.CENTER);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            versionText.setLetterSpacing(0.08f);
        }
        bottomGroup.addView(versionText, new LinearLayout.LayoutParams(-2, -2));

        // Thank you text
        TextView thanksText = new TextView(this);
        thanksText.setText("Thank you for choosing RasVibe");
        thanksText.setTextColor(RasTheme.c(Color.argb(160, 160, 175, 195)));
        thanksText.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 12);
        thanksText.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams thanksParams = new LinearLayout.LayoutParams(-2, -2);
        thanksParams.topMargin = dp(6);
        bottomGroup.addView(thanksText, thanksParams);

        // Allow user to tap anywhere to dismiss instantly
        splashLayout.setOnClickListener(v -> dismissSplashScreen());

        container.addView(splashLayout);
    }

    private void scheduleSplashDismiss() {
        splashStartTime = System.currentTimeMillis();
        // Maximum fallback timeout of 4000ms if network is offline or slow
        handler.postDelayed(splashDismissRunnable, 4000);
    }

    private void onHtmlContentLoaded() {
        if (isSplashDismissed) return;
        long elapsed = System.currentTimeMillis() - splashStartTime;
        long minDisplayTime = 1800; // Minimum splash display time for branding
        if (elapsed >= minDisplayTime) {
            dismissSplashScreen();
        } else {
            handler.removeCallbacks(splashDismissRunnable);
            handler.postDelayed(splashDismissRunnable, minDisplayTime - elapsed);
        }
    }

    void dismissSplashScreen() {
        if (isSplashDismissed || splashLayout == null) return;
        isSplashDismissed = true;
        handler.removeCallbacks(splashDismissRunnable);
        splashLayout.animate()
                .alpha(0f)
                .setDuration(450)
                .withEndAction(() -> {
                    if (splashLayout != null) {
                        splashLayout.setVisibility(View.GONE);
                    }
                })
                .start();
    }

    private void handleIncomingIntent(Intent intent) {
        if (intent == null) return;
        if (intent.getBooleanExtra("open_downloads", false)) {
            dismissSplashScreen();
            if (sideMenuOverlay != null && sideMenuOverlay.getVisibility() == View.VISIBLE) {
                closeSideMenu();
            }
            runOnUiThread(this::showDownloadPage);
            return;
        }
        String streamUrl = null;
        Uri data = intent.getData();
        if (data != null && "rasvibe".equalsIgnoreCase(data.getScheme())) {
            handleMovieDeepLink(intent, data);
            return;
        }
        // Video opened from a file manager / gallery (content:// or file://): play it in our player with its file name
        if (handleLocalVideoIntent(intent)) return;
        if (data != null) {
            streamUrl = data.toString();
        } else if (Intent.ACTION_SEND.equals(intent.getAction()) && "text/plain".equals(intent.getType())) {
            String sharedText = intent.getStringExtra(Intent.EXTRA_TEXT);
            if (sharedText != null) {
                String trimmed = sharedText.trim();
                if (trimmed.startsWith("http://") || trimmed.startsWith("https://")
                        || trimmed.startsWith("rtsp://") || trimmed.startsWith("rtmp://")
                        || trimmed.startsWith("content://") || trimmed.startsWith("file://")) {
                    streamUrl = trimmed;
                }
            }
        }

        if (streamUrl != null && !streamUrl.trim().isEmpty()) {
            final String finalUrl = streamUrl.trim();
            dismissSplashScreen();
            runOnUiThread(() -> playStreamWithUrl(finalUrl));
        }
    }

    // ===== Local video from a file manager, gallery or "Share to RasVibe" =====
    private static final String EXTRA_LOCAL_VIDEO_CONSUMED = "rasvibe_local_video_consumed";

    private boolean handleLocalVideoIntent(Intent intent) {
        Uri uri = intent.getData();
        if (uri == null && Intent.ACTION_SEND.equals(intent.getAction())) {
            try {
                Object extra = intent.getParcelableExtra(Intent.EXTRA_STREAM);
                if (extra instanceof Uri) uri = (Uri) extra;
            } catch (Exception ignored) {}
        }
        if (uri == null) return false;
        String scheme = uri.getScheme();
        if (!"content".equalsIgnoreCase(scheme) && !"file".equalsIgnoreCase(scheme)) return false;
        // Do not replay after a theme change/recreate or when reopened from Recents
        if (intent.getBooleanExtra(EXTRA_LOCAL_VIDEO_CONSUMED, false)) return true;
        if ((intent.getFlags() & Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY) != 0) return true;
        intent.putExtra(EXTRA_LOCAL_VIDEO_CONSUMED, true);

        final Uri videoUri = uri;
        final String mime = intent.getType();
        dismissSplashScreen();
        runOnUiThread(() -> playLocalVideo(videoUri, mime));
        return true;
    }

    // File name without extension, e.g. "My Movie (2024) 1080p.mkv" -> "My Movie (2024) 1080p"
    private String localVideoTitle(Uri uri) {
        String name = null;
        if ("content".equalsIgnoreCase(uri.getScheme())) {
            android.database.Cursor c = null;
            try {
                c = getContentResolver().query(uri,
                        new String[]{android.provider.OpenableColumns.DISPLAY_NAME}, null, null, null);
                if (c != null && c.moveToFirst()) {
                    int idx = c.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME);
                    if (idx >= 0) name = c.getString(idx);
                }
            } catch (Exception ignored) {
            } finally {
                if (c != null) try { c.close(); } catch (Exception ignored) {}
            }
        }
        if (name == null || name.trim().isEmpty()) {
            String seg = uri.getLastPathSegment();
            if (seg != null) {
                int slash = seg.lastIndexOf('/');
                name = slash >= 0 ? seg.substring(slash + 1) : seg;
            }
        }
        if (name == null || name.trim().isEmpty() || name.matches("\\d+")) name = "Video";
        name = name.trim();
        int dot = name.lastIndexOf('.');
        if (dot > 0 && name.length() - dot <= 6) name = name.substring(0, dot);
        return name.replace('_', ' ').replaceAll("\\s+", " ").trim();
    }

    private void playLocalVideo(Uri uri, String mimeType) {
        ensurePlayerHealthy();
        if (player == null) {
            toast("Player is not ready");
            return;
        }
        hideErrorHud();
        hideEpisodeButtons();
        if (isMiniPlayerActive) {
            exitInAppMiniPlayer();
        }

        String title = localVideoTitle(uri);
        currentMovieTitle = title;
        playerOverlayTitle = title;
        pageOverlayTitle = title;
        if (urlInput != null) urlInput.setText(uri.toString());

        if (playerContainer != null) {
            playerContainer.setVisibility(View.VISIBLE);
            updatePipParams();
        }
        if (inputScroll != null && !isMiniPlayerActive) {
            inputScroll.setLayoutParams(new LinearLayout.LayoutParams(-1, 0, 0.75f));
        }

        try {
            // A local file is not downloadable
            isOfflinePlayback = true;
            canDownloadNow = false;
            applyDownloadButtonVisibility();

            long resumePositionMs = beginPlaybackPositionTracking(uri.toString(), true);
            MediaItem.Builder b = new MediaItem.Builder().setUri(uri);
            if (mimeType != null && (mimeType.startsWith("video/") || mimeType.startsWith("audio/"))
                    && !mimeType.endsWith("/*")) {
                b.setMimeType(mimeType);
            }
            // Default data source reads content:// and file:// (the HTTP-only source used for streams cannot)
            player.setMediaSource(new DefaultMediaSourceFactory(this).createMediaSource(b.build()));
            prepareVideoEffectsForNextVideo(false);
            player.prepare();
            applyPlaybackDefaults();
            if (resumePositionMs > 0L) player.seekTo(resumePositionMs);
            player.play();

            btnPlayPause.setText("❚❚");
            updatePlayerTitle();
            showControls();
            resetAutoHide();
            setStatus("Playing: " + title);
        } catch (Exception e) {
            toast("Could not play this file: " + e.getMessage());
        }
    }

    // ===== Deep link: rasvibe://open?id=212401 (from https://shokaleralo24.github.io/Rasvibe/?id=212401) =====

    private void handleMovieDeepLink(Intent intent, Uri data) {
        // Do not replay the same link after a theme change/recreate or when reopened from Recents
        if (intent.getBooleanExtra(EXTRA_DEEPLINK_CONSUMED, false)) return;
        if ((intent.getFlags() & Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY) != 0) return;
        intent.putExtra(EXTRA_DEEPLINK_CONSUMED, true);

        String id = extractDeepLinkMovieId(data);
        if (id == null || id.isEmpty()) return;

        pendingDeepLinkMovieId = id;
        pendingDeepLinkSince = System.currentTimeMillis();
        deepLinkMissingCount = 0;
        handler.removeCallbacks(deepLinkDeliverRunnable);
        handler.postDelayed(deepLinkDeliverRunnable, 600);
    }

    private static String extractDeepLinkMovieId(Uri data) {
        if (data == null) return null;
        String id = null;
        try {
            id = data.getQueryParameter("id");
            if (id == null || id.trim().isEmpty()) id = data.getQueryParameter("movie");
            if (id == null || id.trim().isEmpty()) {
                // Also accept rasvibe://movie/212401
                List<String> segs = data.getPathSegments();
                if (segs != null && !segs.isEmpty()) id = segs.get(segs.size() - 1);
            }
        } catch (Exception ignored) {}
        if (id == null) return null;
        id = id.trim();
        return id.matches("[A-Za-z0-9_\\-]{1,64}") ? id : null;
    }

    private boolean isHomeReadyForDeepLink() {
        if (tvHomeView != null) return isSplashDismissed && tvHomeView.moviesReady();
        return eventWebView != null
                && isSplashDismissed
                && (homeLoadingView == null || homeLoadingView.getVisibility() != View.VISIBLE);
    }

    private void deliverPendingDeepLink() {
        final String id = pendingDeepLinkMovieId;
        if (id == null || isFinishing()) return;

        if (System.currentTimeMillis() - pendingDeepLinkSince > DEEPLINK_TIMEOUT_MS) {
            pendingDeepLinkMovieId = null;
            Toast.makeText(this, "Could not open the shared movie", Toast.LENGTH_SHORT).show();
            return;
        }

        if (!isHomeReadyForDeepLink()) {
            handler.postDelayed(deepLinkDeliverRunnable, 700);
            return;
        }
        if (tvHomeView != null) {
            pendingDeepLinkMovieId = null;
            if (!tvHomeView.playMovieById(id)) {
                Toast.makeText(this, "Could not open the shared movie", Toast.LENGTH_SHORT).show();
            }
            return;
        }

        String js = "(function(){try{return window.rasvibeOpenMovieById?window.rasvibeOpenMovieById("
                + JSONObject.quote(id) + "):'missing';}catch(e){return 'error';}})()";
        eventWebView.evaluateJavascript(js, result -> {
            if (pendingDeepLinkMovieId == null || !id.equals(pendingDeepLinkMovieId)) return;
            if (result != null && result.contains("missing")) {
                deepLinkMissingCount++;
                // An older cached Home UI without deep link support is showing: load the freshly saved copy once
                if (deepLinkMissingCount >= 5 && !deepLinkReloadedFromCache && eventWebView != null) {
                    String fresh = loadHtmlFromLocal(CACHED_EVENT_HTML_FILE);
                    if (fresh != null && fresh.contains("rasvibeOpenMovieById")) {
                        deepLinkReloadedFromCache = true;
                        eventWebView.loadDataWithBaseURL(AppConfig.getBaseUrl(MainActivity.this),
                                tvHtml(fresh), "text/html", "UTF-8", null);
                    }
                }
                handler.postDelayed(deepLinkDeliverRunnable, 800);
            } else {
                // Queued in the page: it plays once the movie list is ready and then calls deepLinkHandled().
                // Resend now and then in case the page reloads before that.
                handler.postDelayed(deepLinkDeliverRunnable, 2500);
            }
        });
    }

    private class RasVibeAppBridge {
        @JavascriptInterface
        public void deepLinkHandled(String id, boolean found) {
            runOnUiThread(() -> {
                if (id != null && id.equals(pendingDeepLinkMovieId)) {
                    pendingDeepLinkMovieId = null;
                    handler.removeCallbacks(deepLinkDeliverRunnable);
                }
            });
        }

        @JavascriptInterface
        public void copyText(String text) {
            if (text == null) return;
            runOnUiThread(() -> {
                try {
                    android.content.ClipboardManager cm =
                            (android.content.ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
                    if (cm != null) cm.setPrimaryClip(android.content.ClipData.newPlainText("RasVibe link", text));
                } catch (Exception ignored) {}
            });
        }

        @JavascriptInterface
        public void shareText(String subject, String text) {
            if (text == null || text.trim().isEmpty()) return;
            runOnUiThread(() -> {
                try {
                    Intent send = new Intent(Intent.ACTION_SEND);
                    send.setType("text/plain");
                    if (subject != null) send.putExtra(Intent.EXTRA_SUBJECT, subject);
                    send.putExtra(Intent.EXTRA_TEXT, text);
                    startActivity(Intent.createChooser(send, "Share movie"));
                } catch (Exception e) {
                    Toast.makeText(MainActivity.this, "No app found to share", Toast.LENGTH_SHORT).show();
                }
            });
        }
    }

    private void playStreamWithUrl(String streamUrl) {
        if (streamUrl == null || streamUrl.trim().isEmpty()) return;
        hideErrorHud();
        hideEpisodeButtons();
        String cleanUrl = streamUrl.trim();
        if (urlInput != null) {
            urlInput.setText(cleanUrl);
            urlInput.setSelection(urlInput.getText().length());
        }
        String extTitle = RasDownloads.titleFromUrl(cleanUrl);
        currentMovieTitle = extTitle;
        playerOverlayTitle = extTitle;
        pageOverlayTitle = extTitle;
        setStatus("Playing external stream");
        if (playerContainer != null) {
            playerContainer.setVisibility(View.VISIBLE);
            updatePipParams();
        }
        playStream();
    }

    // ==========================================
    // HIDDEN CAPTURE (<Capture> links)
    // ==========================================

    private void startHiddenCapture(String rawInput) {
        String page = HiddenCapture.stripCaptureMark(rawInput);
        int pipe = page.indexOf('|');
        if (pipe > 0) page = page.substring(0, pipe).trim();
        if (page.isEmpty()) {
            toast("Enter a Video URL first");
            return;
        }
        hideErrorHud();
        try {
            if (player != null) {
                player.stop();
                player.clearMediaItems();
            }
        } catch (Throwable ignored) {}
        if (isMiniPlayerActive) {
            exitInAppMiniPlayer();
        }
        if (playerContainer != null) {
            playerContainer.setVisibility(View.VISIBLE);
            updatePipParams();
        }
        if (inputScroll != null && !isMiniPlayerActive) {
            inputScroll.setLayoutParams(new LinearLayout.LayoutParams(-1, 0, 0.75f));
        }
        if (isTelevision() && !fullscreen) {
            toggleFullscreen();
        }
        showCaptureHud();
        if (captureHolder == null) return;
        if (hiddenCapture == null) {
            hiddenCapture = new HiddenCapture(this, captureHolder, new HiddenCapture.Listener() {
                @Override
                public void onFound(String url, Map<String, String> headers) {
                    hideCaptureHud();
                    if (playerContainer == null || playerContainer.getVisibility() != View.VISIBLE) return;
                    StreamConfig config = new StreamConfig();
                    config.url = url;
                    config.headers.putAll(headers);
                    streamAutoRetried = false;
                    lastStartedStreamUrl = "";
                    deliveringCapture = true;
                    try { playStreamWithConfig(config); } finally { deliveringCapture = false; }
                }

                @Override
                public void onFailed() {
                    hideCaptureHud();
                    if (playerContainer != null && playerContainer.getVisibility() == View.VISIBLE) {
                        showErrorHud("Video not found. Try another link.");
                    }
                }
            });
        }
        hiddenCapture.start(page);
    }

    private void stopHiddenCapture() {
        hideCaptureHud();
        if (hiddenCapture != null && hiddenCapture.isRunning()) hiddenCapture.stop();
    }

    /** Centre card on the player: spinner + "Please wait, finding link..." until the video link is found. */
    private void showCaptureHud() {
        if (playerContainer == null) return;
        if (captureHud == null) {
            captureHud = new LinearLayout(this);
            captureHud.setOrientation(LinearLayout.VERTICAL);
            captureHud.setGravity(Gravity.CENTER);
            GradientDrawable bg = new GradientDrawable();
            bg.setShape(GradientDrawable.RECTANGLE);
            bg.setColor(RasTheme.v(Color.argb(220, 18, 22, 28)));
            bg.setCornerRadius(dp(16));
            bg.setStroke(dp(1), RasTheme.v(Color.argb(60, 255, 255, 255)));
            captureHud.setBackground(bg);
            captureHud.setPadding(dp(22), dp(16), dp(22), dp(14));
            ProgressBar spin = new ProgressBar(this);
            spin.setIndeterminate(true);
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                spin.setIndeterminateTintList(ColorStateList.valueOf(RasTheme.c(Color.rgb(85, 194, 255))));
            }
            captureHud.addView(spin, new LinearLayout.LayoutParams(dp(40), dp(40)));
            TextView t = new TextView(this);
            t.setText("Please wait, finding link...");
            t.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 14);
            t.setTextColor(RasTheme.v(Color.WHITE));
            t.setTypeface(null, android.graphics.Typeface.BOLD);
            t.setGravity(Gravity.CENTER);
            LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(-2, -2);
            tp.topMargin = dp(8);
            captureHud.addView(t, tp);
            captureHud.setClickable(false);
            playerContainer.addView(captureHud, new FrameLayout.LayoutParams(-2, -2, Gravity.CENTER));
        }
        captureHud.setVisibility(View.VISIBLE);
        captureHud.bringToFront();
        if (bufferingProgress != null) bufferingProgress.setVisibility(View.GONE);
    }

    private void hideCaptureHud() {
        if (captureHud != null) captureHud.setVisibility(View.GONE);
    }

    @Override
    protected void onDestroy() {
        if (hiddenCapture != null) {
            try { hiddenCapture.destroy(); } catch (Throwable ignored) {}
            hiddenCapture = null;
        }
        if (isFloatingOverlayShowing()) {
            try {
                floatingOverlay.hide();
            } catch (Throwable ignored) {}
        }
        FloatingPlayerService.stop(this);
        saveCurrentPlaybackPosition();
        super.onDestroy();

        handler.removeCallbacksAndMessages(null);
        downloadTicker.removeCallbacksAndMessages(null);
        if (RasDownloads.getManager() != null) {
            RasDownloads.getManager().removeListener(downloadListener);
        }
        if (splashDismissRunnable != null) {
            handler.removeCallbacks(splashDismissRunnable);
        }

        if (htmlLoadThread != null) {
            htmlLoadThread.interrupt();
            htmlLoadThread = null;
        }
        if (playlistLoadThread != null) {
            playlistLoadThread.interrupt();
            playlistLoadThread = null;
        }
        if (playlistWebView != null) {
            playlistWebView.removeJavascriptInterface("CustomWebView");
            playlistWebView.removeJavascriptInterface("AppInventor");
            playlistWebView.destroy();
            playlistWebView = null;
        }
        if (eventWebView != null) {
            eventWebView.removeJavascriptInterface("CustomWebView");
            eventWebView.removeJavascriptInterface("AppInventor");
            eventWebView.destroy();
            eventWebView = null;
        }

        releaseLoudnessEnhancer();

        if (player != null) {
            playerView.setPlayer(null);
            player.release();
            player = null;
        }
    }
}
