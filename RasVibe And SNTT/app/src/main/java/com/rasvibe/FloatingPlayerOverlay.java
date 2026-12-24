package com.rasvibe;

import android.annotation.SuppressLint;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Canvas;
import android.graphics.Matrix;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Outline;
import android.graphics.RectF;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.text.TextUtils;
import android.util.DisplayMetrics;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.MotionEvent;
import android.view.View;
import android.view.TextureView;
import android.view.ViewOutlineProvider;
import android.view.ViewConfiguration;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;

import androidx.media3.common.C;
import androidx.media3.common.Format;
import androidx.media3.common.Player;
import androidx.media3.common.VideoSize;
import androidx.media3.common.util.UnstableApi;
import androidx.media3.ui.AspectRatioFrameLayout;
import androidx.media3.ui.PlayerView;
import androidx.media3.ui.SubtitleView;
import androidx.media3.common.text.CueGroup;

import java.util.Locale;

/**
 * RasVibe's own floating video window. It stays on top of other apps and the home screen,
 * can be dragged anywhere (also while locked) and freely resized from the bottom-right corner
 * (top-left stays put; the picture always fills the window).
 * Buttons: close, title, mute, fullscreen (back to the app), lock, play/pause,
 * seek bar with times and a resize handle.
 */
@UnstableApi
public final class FloatingPlayerOverlay {

    public interface Callback {
        void onOverlayClose();
        void onOverlayFullscreen();
        long seekStepMs();
    }

    private final Context ctx;
    private final WindowManager wm;
    private final Callback callback;
    private final Handler handler = new Handler(Looper.getMainLooper());

    private FrameLayout root;       // rounded card holding video + buttons
    private FrameLayout windowRoot; // window top view (a top view cannot clip itself)
    // Video is drawn straight into our own TextureView (not a PlayerView): a TextureView is part of
    // the normal view tree, so the rounded card really clips the picture's corners.
    private TextureView videoView;
    private SubtitleView subtitleView;
    private FrameLayout controls;
    private LinearLayout topRow, centerRow, bottomRow;
    private IconView volumeBtn, lockBtn, playBtn;
    private TextView titleView, positionView, durationView;
    private SeekBar seekBar;
    private WindowManager.LayoutParams lp;

    private Player player;
    private boolean showing = false;
    private boolean locked = false;
    private boolean controlsVisible = true;
    private boolean userSeeking = false;
    private float aspect = 16f / 9f;
    private VideoFillHelper fill;   // keeps the picture filling the whole window (crops burned-in bars)
    private float volumeBeforeMute = 1f;
    private int lastScreenW = 0;
    // Set once the user drags the resize corner: from then on the window keeps the user's own
    // width/height and the picture simply fills (crops) it.
    private boolean userSized = false;
    // Burned-in bar crop in use (part of frame that is real picture). Only ever grows the zoom for
    // the same video, so it can't flip back and forth; reset when the video size changes.
    private float cropCx = 1f, cropCy = 1f;

    private final Player.Listener playerListener = new Player.Listener() {
        @Override
        public void onIsPlayingChanged(boolean isPlaying) {
            updatePlayIcon();
            if (root != null) root.setKeepScreenOn(isPlaying);
        }

        @Override
        public void onPlaybackStateChanged(int state) {
            updatePlayIcon();
            updateProgress();
        }

        @Override
        public void onVideoSizeChanged(VideoSize size) {
            cropCx = cropCy = 1f;
            if (size.width > 0 && size.height > 0) {
                float r = (size.width * size.pixelWidthHeightRatio) / (float) size.height;
                if (r >= 0.4f && r <= 2.6f) {
                    aspect = r;
                    if (!userSized) applySize(lp != null ? lp.width : defaultWidth());
                }
            }
            applyVideoTransform();
        }

        @Override
        public void onTracksChanged(androidx.media3.common.Tracks tracks) {
            handler.post(FloatingPlayerOverlay.this::applyVideoTransform);
        }

        @Override
        public void onRenderedFirstFrame() {
            applyVideoTransform();
        }

        @Override
        public void onCues(CueGroup cueGroup) {
            if (subtitleView != null) subtitleView.setCues(cueGroup.cues);
        }

        @Override
        public void onVolumeChanged(float volume) {
            updateVolumeIcon();
        }
    };

    private final Runnable progressTicker = new Runnable() {
        @Override
        public void run() {
            updateProgress();
            // Screen turned (e.g. the app was in landscape): keep the window fully on screen
            DisplayMetrics dm = screen();
            if (dm.widthPixels != lastScreenW) {
                lastScreenW = dm.widthPixels;
                if (lp != null) {
                    if (userSized) applyFreeSize(lp.width, lp.height);
                    else applySize(Math.min(lp.width, defaultWidth()));
                }
            }
            if (showing) handler.postDelayed(this, 500);
        }
    };

    private final Runnable autoHide = () -> {
        if (locked) {
            if (lockBtn != null) lockBtn.setVisibility(View.GONE);
        } else if (player != null && player.isPlaying()) {
            setControlsVisible(false);
        }
    };

    public FloatingPlayerOverlay(Context context, Callback callback) {
        this.ctx = context.getApplicationContext();
        this.wm = (WindowManager) ctx.getSystemService(Context.WINDOW_SERVICE);
        this.callback = callback;
    }

    public boolean isShowing() {
        return showing;
    }

    /** Gives the video surface back (call before the app's own PlayerView takes the player again). */
    public void releaseVideo() {
        if (player != null && videoView != null) {
            try { player.clearVideoTextureView(videoView); } catch (Exception ignored) {}
        }
    }

    /** Builds and shows the window. The caller moves the player into the returned view. */
    public void show(Player p, String title) {
        if (showing) return;
        player = p;
        locked = false;
        userSized = false;
        cropCx = cropCy = 1f;
        if (p.getVideoSize().width > 0 && p.getVideoSize().height > 0) {
            float r = (p.getVideoSize().width * p.getVideoSize().pixelWidthHeightRatio) / (float) p.getVideoSize().height;
            if (r >= 0.4f && r <= 2.6f) aspect = r;
        }
        buildViews();
        titleView.setText(title);

        int type = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
                ? WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                : WindowManager.LayoutParams.TYPE_PHONE;
        lp = new WindowManager.LayoutParams(
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.WRAP_CONTENT,
                type,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                        | WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED
                        | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS, // may slide half off screen
                PixelFormat.TRANSLUCENT);
        lp.gravity = Gravity.TOP | Gravity.START;
        int w = defaultWidth();
        lp.width = w;
        lp.height = Math.round(w / aspect);
        DisplayMetrics dm = screen();
        applyDefaultPosition(dm);
        restorePlacement();
        clampPosition();

        lastScreenW = dm.widthPixels;
        wm.addView(windowRoot, lp);
        showing = true;
        syncContentSize();
        player.addListener(playerListener);
        root.setKeepScreenOn(player.isPlaying());
        updatePlayIcon();
        updateVolumeIcon();
        setControlsVisible(true);
        handler.post(progressTicker);
        player.setVideoTextureView(videoView);
        try { subtitleView.setCues(player.getCurrentCues().cues); } catch (Exception ignored) {}
        if (fill != null) handler.postDelayed(() -> {
            if (showing && fill != null) {
                fill.start();
                syncContentSize();
            }
        }, 150);
    }

    /** Same as tapping the X on the floating window (used by the notification's Close button). */
    public void requestClose() {
        if (callback != null) callback.onOverlayClose();
    }

    public void hide() {
        if (showing) savePlacement();
        handler.removeCallbacksAndMessages(null);
        if (fill != null) {
            fill.stop();
            fill = null;
        }
        if (player != null) player.removeListener(playerListener);
        releaseVideo();
        if (showing && root != null) {
            try {
                wm.removeViewImmediate(windowRoot);
            } catch (Exception ignored) {}
        }
        showing = false;
        root = null;
        windowRoot = null;
        videoView = null;
        subtitleView = null;
        player = null;
    }

    // ------------------------------------------------------------------
    // Layout
    // ------------------------------------------------------------------

    @SuppressLint("ClickableViewAccessibility")
    private void buildViews() {
        root = new FrameLayout(ctx);
        // Rounded card look: black rounded background + clip everything (video included) to it
        final float corner = dp(16);
        GradientDrawable cardBg = new GradientDrawable();
        cardBg.setColor(Color.BLACK);
        cardBg.setCornerRadius(corner);
        root.setBackground(cardBg);
        root.setOutlineProvider(new ViewOutlineProvider() {
            @Override
            public void getOutline(View view, Outline outline) {
                outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(), corner);
            }
        });
        root.setClipToOutline(true);
        windowRoot = new FrameLayout(ctx);
        windowRoot.setBackgroundColor(Color.TRANSPARENT);
        windowRoot.addView(root, new FrameLayout.LayoutParams(-1, -1));

        videoView = new TextureView(ctx);
        // Not opaque: if any part of the card is ever not covered by the picture it shows the
        // card's black background, never the wallpaper behind the window.
        videoView.setOpaque(false);
        lastVW = Integer.MIN_VALUE;
        root.setClipChildren(true);
        root.addView(videoView, new FrameLayout.LayoutParams(-1, -1));
        // The video view itself is made bigger than the card (same shape as the picture) and
        // centred; the rounded card clips the overflow. Re-fit whenever the card changes size.
        root.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, orr, ob) -> {
            if ((r - l) != (orr - ol) || (b - t) != (ob - ot)) applyVideoTransform();
        });
        subtitleView = new SubtitleView(ctx);
        subtitleView.setUserDefaultStyle();
        subtitleView.setUserDefaultTextSize();
        root.addView(subtitleView, new FrameLayout.LayoutParams(-1, -1));
        fill = new VideoFillHelper(videoView, new VideoFillHelper.Source() {
            @Override public Player player() { return player; }
            @Override public View surface() { return videoView; }
        }, contentAspect -> applyVideoTransform(), true);
        fill.setCropListener(this::applyVideoTransform);

        // Touch layer under the buttons: drag the window, tap to show/hide the buttons
        View touchLayer = new View(ctx);
        touchLayer.setOnTouchListener(new DragTouch());
        root.addView(touchLayer, new FrameLayout.LayoutParams(-1, -1));

        controls = new FrameLayout(ctx);
        controls.setBackgroundColor(Color.argb(95, 0, 0, 0));
        root.addView(controls, new FrameLayout.LayoutParams(-1, -1));

        // ---- Top row: ✕  title  🔊  ⛶  🔒
        topRow = new LinearLayout(ctx);
        topRow.setOrientation(LinearLayout.HORIZONTAL);
        topRow.setGravity(Gravity.CENTER_VERTICAL);
        topRow.setPadding(dp(6), dp(6), dp(8), 0);

        IconView closeBtn = icon(IconView.CLOSE, dp(26));
        closeBtn.setOnClickListener(v -> callback.onOverlayClose());
        GradientDrawable closeCircle = new GradientDrawable();
        closeCircle.setShape(GradientDrawable.OVAL);
        closeCircle.setColor(Color.argb(150, 0, 0, 0));
        closeCircle.setStroke(Math.max(1, dp(1)), Color.argb(170, 255, 255, 255));
        closeBtn.setBackground(closeCircle);
        topRow.addView(closeBtn, new LinearLayout.LayoutParams(dp(26), dp(26)));

        titleView = new TextView(ctx);
        titleView.setTextColor(Color.WHITE);
        titleView.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 12f);
        titleView.setSingleLine(true);
        titleView.setEllipsize(TextUtils.TruncateAt.END);
        titleView.setShadowLayer(3f, 0f, 1f, Color.argb(160, 0, 0, 0));
        titleView.setPadding(dp(6), 0, dp(6), 0);
        topRow.addView(titleView, new LinearLayout.LayoutParams(0, -2, 1f));

        volumeBtn = icon(IconView.VOLUME, dp(24));
        volumeBtn.setOnClickListener(v -> toggleMute());
        topRow.addView(volumeBtn, new LinearLayout.LayoutParams(dp(24), dp(24)));

        View gap = new View(ctx);
        topRow.addView(gap, new LinearLayout.LayoutParams(dp(8), 1));

        IconView fullBtn = icon(IconView.FULLSCREEN, dp(24));
        fullBtn.setOnClickListener(v -> callback.onOverlayFullscreen());
        topRow.addView(fullBtn, new LinearLayout.LayoutParams(dp(24), dp(24)));

        View gap2 = new View(ctx);
        topRow.addView(gap2, new LinearLayout.LayoutParams(dp(8), 1));

        lockBtn = icon(IconView.UNLOCK, dp(24));
        lockBtn.setOnClickListener(v -> setLocked(!locked));
        topRow.addView(lockBtn, new LinearLayout.LayoutParams(dp(24), dp(24)));

        controls.addView(topRow, new FrameLayout.LayoutParams(-1, -2, Gravity.TOP));

        // ---- Center row: ⏪  ⏯  ⏩
        centerRow = new LinearLayout(ctx);
        centerRow.setOrientation(LinearLayout.HORIZONTAL);
        centerRow.setGravity(Gravity.CENTER);

        playBtn = icon(IconView.PAUSE, dp(34));
        playBtn.setOnClickListener(v -> togglePlay());
        centerRow.addView(playBtn, new LinearLayout.LayoutParams(dp(34), dp(34)));

        controls.addView(centerRow, new FrameLayout.LayoutParams(-2, -2, Gravity.CENTER));

        // ---- Bottom row: 00:52  ────●──  01:00  ⌟
        bottomRow = new LinearLayout(ctx);
        bottomRow.setOrientation(LinearLayout.HORIZONTAL);
        bottomRow.setGravity(Gravity.CENTER_VERTICAL);
        bottomRow.setPadding(dp(10), 0, dp(6), dp(4));

        positionView = timeText();
        bottomRow.addView(positionView, new LinearLayout.LayoutParams(-2, -2));

        seekBar = new SeekBar(ctx);
        seekBar.setMax(1000);
        seekBar.setPadding(dp(10), dp(6), dp(10), dp(6));
        seekBar.setProgressTintList(ColorStateList.valueOf(Color.rgb(230, 20, 20)));
        seekBar.setProgressBackgroundTintList(ColorStateList.valueOf(Color.WHITE));
        seekBar.setThumbTintList(ColorStateList.valueOf(Color.WHITE));
        seekBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar s, int progress, boolean fromUser) {
                if (fromUser && player != null) {
                    long d = player.getDuration();
                    if (d > 0) positionView.setText(format(d * progress / 1000L));
                }
            }

            @Override
            public void onStartTrackingTouch(SeekBar s) {
                userSeeking = true;
                handler.removeCallbacks(autoHide);
            }

            @Override
            public void onStopTrackingTouch(SeekBar s) {
                userSeeking = false;
                if (player != null) {
                    long d = player.getDuration();
                    if (d > 0) player.seekTo(d * s.getProgress() / 1000L);
                }
                scheduleAutoHide();
            }
        });
        bottomRow.addView(seekBar, new LinearLayout.LayoutParams(0, -2, 1f));

        durationView = timeText();
        bottomRow.addView(durationView, new LinearLayout.LayoutParams(-2, -2));

        IconView resizeBtn = icon(IconView.RESIZE, dp(24));
        resizeBtn.setOnTouchListener(new ResizeTouch());
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(dp(24), dp(24));
        rlp.leftMargin = dp(4);
        bottomRow.addView(resizeBtn, rlp);

        controls.addView(bottomRow, new FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM));
    }

    private IconView icon(int type, int size) {
        IconView v = new IconView(ctx, type);
        v.setClickable(true);
        return v;
    }

    private TextView timeText() {
        TextView t = new TextView(ctx);
        t.setTextColor(Color.WHITE);
        t.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 11f);
        t.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        t.setShadowLayer(3f, 0f, 1f, Color.argb(160, 0, 0, 0));
        t.setText("00:00");
        return t;
    }

    // ------------------------------------------------------------------
    // Behaviour
    // ------------------------------------------------------------------

    private void setControlsVisible(boolean visible) {
        controlsVisible = visible;
        if (controls == null) return;
        if (locked) {
            controls.setVisibility(View.VISIBLE);
            controls.setBackgroundColor(Color.TRANSPARENT);
            topRow.setVisibility(View.VISIBLE);
            for (int i = 0; i < topRow.getChildCount(); i++) {
                View c = topRow.getChildAt(i);
                c.setVisibility(c == lockBtn ? (visible ? View.VISIBLE : View.GONE) : View.INVISIBLE);
            }
            centerRow.setVisibility(View.GONE);
            bottomRow.setVisibility(View.GONE);
        } else {
            for (int i = 0; i < topRow.getChildCount(); i++) topRow.getChildAt(i).setVisibility(View.VISIBLE);
            controls.setBackgroundColor(Color.argb(95, 0, 0, 0));
            controls.setVisibility(visible ? View.VISIBLE : View.GONE);
            topRow.setVisibility(View.VISIBLE);
            centerRow.setVisibility(View.VISIBLE);
            bottomRow.setVisibility(View.VISIBLE);
        }
        if (visible) scheduleAutoHide();
    }

    private void scheduleAutoHide() {
        handler.removeCallbacks(autoHide);
        handler.postDelayed(autoHide, locked ? 2000 : 3500);
    }

    private void setLocked(boolean lock) {
        locked = lock;
        lockBtn.setType(lock ? IconView.LOCK : IconView.UNLOCK);
        setControlsVisible(true);
    }

    private void onTap() {
        if (locked) {
            setControlsVisible(true); // shows only the lock button
        } else {
            setControlsVisible(!controlsVisible);
        }
    }

    private void togglePlay() {
        if (player == null) return;
        if (player.isPlaying()) {
            player.pause();
        } else {
            if (player.getPlaybackState() == Player.STATE_ENDED) player.seekTo(0);
            if (player.getPlaybackState() == Player.STATE_IDLE) player.prepare();
            player.play();
        }
        scheduleAutoHide();
    }

    private void seekBy(long delta) {
        if (player == null) return;
        long pos = Math.max(0, player.getCurrentPosition() + delta);
        long d = player.getDuration();
        if (d > 0 && pos > d) pos = d;
        player.seekTo(pos);
        updateProgress();
        scheduleAutoHide();
    }

    private void toggleMute() {
        if (player == null) return;
        float v = player.getVolume();
        if (v > 0f) {
            volumeBeforeMute = v;
            player.setVolume(0f);
        } else {
            player.setVolume(volumeBeforeMute > 0f ? volumeBeforeMute : 1f);
        }
        updateVolumeIcon();
        scheduleAutoHide();
    }

    private void updateVolumeIcon() {
        if (volumeBtn != null && player != null) {
            volumeBtn.setType(player.getVolume() > 0f ? IconView.VOLUME : IconView.MUTE);
        }
    }

    private void updatePlayIcon() {
        if (playBtn == null || player == null) return;
        boolean playing = player.getPlayWhenReady()
                && player.getPlaybackState() != Player.STATE_ENDED
                && player.getPlaybackState() != Player.STATE_IDLE;
        playBtn.setType(playing ? IconView.PAUSE : IconView.PLAY);
    }

    private void updateProgress() {
        if (player == null || seekBar == null) return;
        long d = player.getDuration();
        // Live streams usually have a time window (DVR) with a real length: show its duration
        // and progress like a normal video and allow seeking inside it. Only a stream without
        // any known length shows "LIVE".
        boolean noLength = d == C.TIME_UNSET || d <= 0;
        long pos = Math.max(0, player.getCurrentPosition());
        if (noLength) {
            seekBar.setEnabled(false);
            seekBar.setProgress(1000);
            positionView.setText(format(pos));
            durationView.setText("LIVE");
            durationView.setTextColor(Color.rgb(255, 90, 90));
            return;
        }
        seekBar.setEnabled(true);
        durationView.setTextColor(Color.WHITE);
        durationView.setText(format(d));
        if (!userSeeking) {
            positionView.setText(format(pos));
            seekBar.setProgress((int) Math.min(1000, pos * 1000L / d));
            long buf = player.getBufferedPosition();
            seekBar.setSecondaryProgress((int) Math.min(1000, Math.max(0, buf) * 1000L / d));
        }
    }

    private static String format(long ms) {
        long s = Math.max(0, ms / 1000);
        long h = s / 3600, m = (s % 3600) / 60, sec = s % 60;
        if (h > 0) return String.format(Locale.US, "%d:%02d:%02d", h, m, sec);
        return String.format(Locale.US, "%02d:%02d", m, sec);
    }

    // ------------------------------------------------------------------
    // Size & position
    // ------------------------------------------------------------------

    private DisplayMetrics screen() {
        DisplayMetrics dm = new DisplayMetrics();
        try {
            wm.getDefaultDisplay().getRealMetrics(dm);
        } catch (Exception e) {
            dm = ctx.getResources().getDisplayMetrics();
        }
        return dm;
    }

    private int defaultWidth() {
        DisplayMetrics dm = screen();
        // Settings > Floating view default size: 0 small, 1 medium, 2 large (old default)
        int size = prefs().getInt(MainActivity.PREF_SETTING_FLOAT_SIZE, 2);
        float factor = size == 0 ? 0.55f : (size == 1 ? 0.68f : 0.82f);
        return Math.round(Math.min(dm.widthPixels, dm.heightPixels) * factor);
    }

    private android.content.SharedPreferences prefs() {
        return ctx.getSharedPreferences("RasVibePrefs", Context.MODE_PRIVATE);
    }

    /** Starting corner from Settings (0 bottom center = old default). */
    private void applyDefaultPosition(DisplayMetrics dm) {
        int pos = prefs().getInt(MainActivity.PREF_SETTING_FLOAT_POSITION, 0);
        int margin = dp(12);
        int top = dp(48);
        int bottom = dm.heightPixels - lp.height - dp(72);
        switch (pos) {
            case 1: lp.x = margin; lp.y = top; break;
            case 2: lp.x = dm.widthPixels - lp.width - margin; lp.y = top; break;
            case 3: lp.x = margin; lp.y = bottom; break;
            case 4: lp.x = dm.widthPixels - lp.width - margin; lp.y = bottom; break;
            default:
                lp.x = (dm.widthPixels - lp.width) / 2;
                lp.y = Math.max(dp(24), Math.round(dm.heightPixels * 0.58f) - lp.height / 2);
                break;
        }
    }

    /** Settings > Remember last size & position: store where the window was left. */
    private void savePlacement() {
        if (lp == null) return;
        try {
            if (!prefs().getBoolean(MainActivity.PREF_SETTING_FLOAT_REMEMBER, false)) return;
            prefs().edit()
                    .putBoolean("float_saved", true)
                    .putInt("float_saved_x", lp.x)
                    .putInt("float_saved_y", lp.y)
                    .putInt("float_saved_w", lp.width)
                    .putInt("float_saved_h", lp.height)
                    .putBoolean("float_saved_user_sized", userSized)
                    .apply();
        } catch (Exception ignored) {}
    }

    private void restorePlacement() {
        android.content.SharedPreferences sp = prefs();
        if (!sp.getBoolean(MainActivity.PREF_SETTING_FLOAT_REMEMBER, false) || !sp.getBoolean("float_saved", false)) return;
        if (sp.getBoolean("float_saved_user_sized", false)) {
            int w = sp.getInt("float_saved_w", lp.width), h = sp.getInt("float_saved_h", lp.height);
            if (w > dp(100) && h > dp(60)) {
                lp.width = w;
                lp.height = h;
                userSized = true;
            }
        }
        lp.x = sp.getInt("float_saved_x", lp.x);
        lp.y = sp.getInt("float_saved_y", lp.y);
    }

    private void applySize(int width) {
        if (lp == null || root == null || !showing) return;
        DisplayMetrics dm = screen();
        int minW = dp(220);
        int maxW = dm.widthPixels;
        int w = Math.max(minW, Math.min(maxW, width));
        int h = Math.round(w / aspect);
        if (h > dm.heightPixels * 0.9f) {
            h = Math.round(dm.heightPixels * 0.9f);
            w = Math.round(h * aspect);
        }
        lp.width = w;
        lp.height = h;
        clampPosition();
        try {
            wm.updateViewLayout(windowRoot, lp);
        } catch (Exception ignored) {}
        syncContentSize();
    }

    /**
     * Free resize from the bottom-right corner: the top-left corner stays where it is,
     * width follows the finger left/right and height follows it up/down.
     */
    private void applyFreeSize(int width, int height) {
        if (lp == null || root == null || !showing) return;
        DisplayMetrics dm = screen();
        int minW = dp(160), minH = dp(96);
        int maxW = Math.max(minW, dm.widthPixels - lp.x);
        int maxH = Math.max(minH, dm.heightPixels - lp.y);
        lp.width = Math.max(minW, Math.min(maxW, width));
        lp.height = Math.max(minH, Math.min(maxH, height));
        clampPosition();
        try {
            wm.updateViewLayout(windowRoot, lp);
        } catch (Exception ignored) {}
        syncContentSize();
    }

    /**
     * Makes the rounded card and the video exactly as big as the window, so the picture covers
     * the whole window (top to bottom, left to right) after every resize.
     */
    private void syncContentSize() {
        if (root == null || lp == null || lp.width <= 0 || lp.height <= 0) return;
        android.view.ViewGroup.LayoutParams cur = root.getLayoutParams();
        if (cur == null || cur.width != lp.width || cur.height != lp.height) {
            root.setLayoutParams(new FrameLayout.LayoutParams(lp.width, lp.height, Gravity.TOP | Gravity.START));
        }
        root.requestLayout();
        root.invalidateOutline();
        root.invalidate();
        applyVideoTransform();
        handler.post(this::applyVideoTransform); // again after the new size is laid out
    }

    // Last layout given to the video view (avoids relayout loops)
    private int lastVW = Integer.MIN_VALUE, lastVH, lastVL, lastVT;

    /**
     * Zooms the picture (like a two-finger pinch zoom) so it covers the whole window at any
     * width/height: no stretching, no transparent or black strips; edges are cropped instead.
     * Done with plain layout: the TextureView is sized to the picture's own shape, big enough to
     * cover the window both ways, and centred with negative margins. The rounded card clips the
     * overflow. Window size is read from the window params, so it is right even mid-resize.
     */
    private void applyVideoTransform() {
        if (videoView == null || root == null) return;
        int vw = (lp != null && lp.width > 0) ? lp.width : root.getWidth();
        int vh = (lp != null && lp.height > 0) ? lp.height : root.getHeight();
        if (vw <= 0 || vh <= 0) return;
        videoView.setTransform(null);
        float a = sourceAspect();
        if (a <= 0.2f || a >= 5f) {
            // Picture size not known yet: simply fill the card
            resetVideoScale();
            setVideoLayout(-1, -1, 0, 0);
            return;
        }
        if (fill != null) {
            cropCx = Math.min(cropCx, Math.max(0.6f, Math.min(1f, fill.cropX())));
            cropCy = Math.min(cropCy, Math.max(0.6f, Math.min(1f, fill.cropY())));
        }
        float cx = cropCx, cy = cropCy;
        // Before the first resize the window takes the real picture's shape
        float contentAspect = a * cx / cy;
        if (!userSized && lp != null && contentAspect >= 0.4f && contentAspect <= 2.6f
                && Math.abs(contentAspect - aspect) > 0.01f) {
            aspect = contentAspect;
            applySize(lp.width);   // comes back here through syncContentSize()
            return;
        }
        // The video surface keeps ONE fixed size with exactly the picture's shape. RasVibe's
        // brightness effect draws every frame into the surface "fit inside" its size, so a surface
        // with a different shape (or one that changes size while resizing) gets black/empty bars
        // baked into the frame itself. With a fixed, same-shape surface there are never bars.
        int baseW = fixedSurfaceWidth();
        int baseH = Math.max(1, Math.round(baseW / a));
        setVideoLayout(baseW, baseH, 0, 0);
        // Then the whole view is zoomed (uniformly, like a pinch zoom) until the real picture
        // covers the window both ways, and centred. The rounded card clips the overflow.
        float need = Math.max(vw / cx, vh * a / cy) + 2f;   // displayed frame width (+2px seams)
        float scale = need / baseW;
        float dispH = baseH * scale;
        videoView.setPivotX(0f);
        videoView.setPivotY(0f);
        videoView.setScaleX(scale);
        videoView.setScaleY(scale);
        videoView.setTranslationX((vw - need) / 2f);
        videoView.setTranslationY((vh - dispH) / 2f);
        root.invalidate();
    }

    /** Real shape of the video as decoded (not the processed/drawn size). */
    private float sourceAspect() {
        if (player == null) return -1f;
        try {
            Format f = videoFormat();
            if (f != null && f.width > 0 && f.height > 0) {
                int w = f.width, h = f.height;
                if (f.rotationDegrees == 90 || f.rotationDegrees == 270) {
                    int t = w; w = h; h = t;
                }
                float r = (w * (f.pixelWidthHeightRatio > 0 ? f.pixelWidthHeightRatio : 1f)) / (float) h;
                if (r > 0.2f && r < 5f) return r;
            }
        } catch (Exception ignored) {}
        VideoSize vs = player.getVideoSize();
        if (vs.width > 0 && vs.height > 0) {
            int w = vs.width, h = vs.height;
            if (vs.unappliedRotationDegrees == 90 || vs.unappliedRotationDegrees == 270) {
                int t = w; w = h; h = t;
            }
            return (w * (vs.pixelWidthHeightRatio > 0 ? vs.pixelWidthHeightRatio : 1f)) / (float) h;
        }
        return -1f;
    }

    /** Decoded video format (only an ExoPlayer knows it). */
    private Format videoFormat() {
        Player p = player;
        if (p instanceof androidx.media3.exoplayer.ExoPlayer) {
            try { return ((androidx.media3.exoplayer.ExoPlayer) p).getVideoFormat(); } catch (Exception ignored) {}
        }
        return null;
    }

    /** Fixed surface width: the video's own width, kept between 640 and 1920 px. */
    private int fixedSurfaceWidth() {
        int w = 0;
        try {
            Format f = videoFormat();
            if (f != null && f.width > 0 && f.height > 0) {
                w = (f.rotationDegrees == 90 || f.rotationDegrees == 270) ? f.height : f.width;
            }
        } catch (Exception ignored) {}
        if (w <= 0) w = defaultWidth();
        return Math.max(640, Math.min(1920, w));
    }

    private void resetVideoScale() {
        if (videoView == null) return;
        videoView.setScaleX(1f);
        videoView.setScaleY(1f);
        videoView.setTranslationX(0f);
        videoView.setTranslationY(0f);
    }

    private void setVideoLayout(int w, int h, int left, int top) {
        if (videoView == null) return;
        if (w == lastVW && h == lastVH && left == lastVL && top == lastVT) return;
        lastVW = w; lastVH = h; lastVL = left; lastVT = top;
        FrameLayout.LayoutParams p = new FrameLayout.LayoutParams(w, h, Gravity.TOP | Gravity.START);
        if (w > 0) {
            p.leftMargin = left;
            p.topMargin = top;
        }
        videoView.setLayoutParams(p);
        videoView.requestLayout();
        if (root != null) root.invalidate();
    }

    /** The window may be pushed up to half of its size outside any screen edge (never more). */
    private void clampPosition() {
        DisplayMetrics dm = screen();
        int halfW = lp.width / 2, halfH = lp.height / 2;
        lp.x = Math.max(-halfW, Math.min(lp.x, dm.widthPixels - lp.width + halfW));
        lp.y = Math.max(-halfH, Math.min(lp.y, dm.heightPixels - lp.height + halfH));
    }

    private class DragTouch implements View.OnTouchListener {
        private float downX, downY;
        private int startX, startY;
        private boolean dragging;
        private final int slop = ViewConfiguration.get(ctx).getScaledTouchSlop();

        @SuppressLint("ClickableViewAccessibility")
        @Override
        public boolean onTouch(View v, MotionEvent e) {
            if (lp == null) return false;
            switch (e.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    downX = e.getRawX();
                    downY = e.getRawY();
                    startX = lp.x;
                    startY = lp.y;
                    dragging = false;
                    return true;
                case MotionEvent.ACTION_MOVE:
                    float dx = e.getRawX() - downX, dy = e.getRawY() - downY;
                    if (!dragging && (Math.abs(dx) > slop || Math.abs(dy) > slop)) dragging = true;
                    if (dragging) {
                        lp.x = startX + Math.round(dx);
                        lp.y = startY + Math.round(dy);
                        clampPosition();
                        try {
                            wm.updateViewLayout(windowRoot, lp);
                        } catch (Exception ignored) {}
                    }
                    return true;
                case MotionEvent.ACTION_UP:
                    if (!dragging) onTap();
                    else {
                        savePlacement();
                        if (controlsVisible) scheduleAutoHide();
                    }
                    dragging = false;
                    return true;
                case MotionEvent.ACTION_CANCEL:
                    dragging = false;
                    return true;
            }
            return false;
        }
    }

    private class ResizeTouch implements View.OnTouchListener {
        private float downX, downY;
        private int startW, startH;

        @SuppressLint("ClickableViewAccessibility")
        @Override
        public boolean onTouch(View v, MotionEvent e) {
            if (lp == null) return false;
            switch (e.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    downX = e.getRawX();
                    downY = e.getRawY();
                    startW = lp.width;
                    startH = lp.height;
                    handler.removeCallbacks(autoHide);
                    return true;
                case MotionEvent.ACTION_MOVE:
                    // Right/left changes only the width, down/up changes only the height
                    float dx = e.getRawX() - downX;
                    float dy = e.getRawY() - downY;
                    userSized = true;
                    applyFreeSize(Math.round(startW + dx), Math.round(startH + dy));
                    return true;
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    savePlacement();
                    scheduleAutoHide();
                    return true;
            }
            return false;
        }
    }

    private int dp(float v) {
        return Math.round(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, ctx.getResources().getDisplayMetrics()));
    }

    // ------------------------------------------------------------------
    // Icons drawn in code (same look as the screenshot: white, with a soft shadow)
    // ------------------------------------------------------------------

    static final class IconView extends View {
        static final int CLOSE = 0, VOLUME = 1, MUTE = 2, FULLSCREEN = 3, LOCK = 4, UNLOCK = 5,
                REWIND = 6, FORWARD = 7, PLAY = 8, PAUSE = 9, RESIZE = 10;

        private int type;
        private final Paint stroke = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint dark = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path path = new Path();
        private final RectF rect = new RectF();

        IconView(Context c, int type) {
            super(c);
            this.type = type;
            setLayerType(LAYER_TYPE_SOFTWARE, null); // needed for the shadow
            int shadow = Color.argb(150, 0, 0, 0);
            stroke.setColor(Color.WHITE);
            stroke.setStyle(Paint.Style.STROKE);
            stroke.setStrokeCap(Paint.Cap.ROUND);
            stroke.setStrokeJoin(Paint.Join.ROUND);
            stroke.setShadowLayer(3f, 0f, 1f, shadow);
            fill.setColor(Color.WHITE);
            fill.setStyle(Paint.Style.FILL);
            fill.setShadowLayer(3f, 0f, 1f, shadow);
            dark.setColor(Color.rgb(20, 20, 20));
            dark.setStyle(Paint.Style.FILL);
        }

        void setType(int t) {
            if (type != t) {
                type = t;
                invalidate();
            }
        }

        private float X(float f) { return getWidth() * f; }
        private float Y(float f) { return getHeight() * f; }

        @Override
        protected void onDraw(Canvas c) {
            float s = Math.min(getWidth(), getHeight());
            stroke.setStrokeWidth(s * 0.085f);
            path.reset();
            switch (type) {
                case CLOSE:
                    c.drawLine(X(0.25f), Y(0.25f), X(0.75f), Y(0.75f), stroke);
                    c.drawLine(X(0.75f), Y(0.25f), X(0.25f), Y(0.75f), stroke);
                    break;
                case VOLUME:
                case MUTE:
                    path.moveTo(X(0.14f), Y(0.38f));
                    path.lineTo(X(0.30f), Y(0.38f));
                    path.lineTo(X(0.50f), Y(0.20f));
                    path.lineTo(X(0.50f), Y(0.80f));
                    path.lineTo(X(0.30f), Y(0.62f));
                    path.lineTo(X(0.14f), Y(0.62f));
                    path.close();
                    c.drawPath(path, fill);
                    if (type == VOLUME) {
                        rect.set(X(0.36f), Y(0.36f), X(0.64f), Y(0.64f));
                        c.drawArc(rect, -50, 100, false, stroke);
                        rect.set(X(0.28f), Y(0.22f), X(0.86f), Y(0.78f));
                        c.drawArc(rect, -50, 100, false, stroke);
                    } else {
                        c.drawLine(X(0.62f), Y(0.38f), X(0.86f), Y(0.62f), stroke);
                        c.drawLine(X(0.86f), Y(0.38f), X(0.62f), Y(0.62f), stroke);
                    }
                    break;
                case FULLSCREEN: {
                    float a = 0.24f, b = 0.76f, l = 0.16f;
                    c.drawLine(X(a), Y(a + l), X(a), Y(a), stroke);
                    c.drawLine(X(a), Y(a), X(a + l), Y(a), stroke);
                    c.drawLine(X(b - l), Y(a), X(b), Y(a), stroke);
                    c.drawLine(X(b), Y(a), X(b), Y(a + l), stroke);
                    c.drawLine(X(a), Y(b - l), X(a), Y(b), stroke);
                    c.drawLine(X(a), Y(b), X(a + l), Y(b), stroke);
                    c.drawLine(X(b - l), Y(b), X(b), Y(b), stroke);
                    c.drawLine(X(b), Y(b), X(b), Y(b - l), stroke);
                    break;
                }
                case LOCK:
                case UNLOCK:
                    // shackle
                    rect.set(X(0.34f), Y(0.16f), X(0.66f), Y(0.50f));
                    if (type == LOCK) {
                        c.drawArc(rect, 180, 180, false, stroke);
                        c.drawLine(X(0.34f), Y(0.33f), X(0.34f), Y(0.46f), stroke);
                        c.drawLine(X(0.66f), Y(0.33f), X(0.66f), Y(0.46f), stroke);
                    } else {
                        rect.offset(X(0.14f), -Y(0.04f));
                        c.drawArc(rect, 180, 180, false, stroke);
                        c.drawLine(X(0.80f), Y(0.29f), X(0.80f), Y(0.36f), stroke);
                        c.drawLine(X(0.48f), Y(0.29f), X(0.48f), Y(0.46f), stroke);
                    }
                    // body
                    rect.set(X(0.24f), Y(0.44f), X(0.76f), Y(0.86f));
                    c.drawRoundRect(rect, s * 0.07f, s * 0.07f, fill);
                    c.drawCircle(X(0.5f), Y(0.64f), s * 0.065f, dark);
                    break;
                case REWIND:
                    path.moveTo(X(0.50f), Y(0.28f));
                    path.lineTo(X(0.50f), Y(0.72f));
                    path.lineTo(X(0.18f), Y(0.50f));
                    path.close();
                    path.moveTo(X(0.84f), Y(0.28f));
                    path.lineTo(X(0.84f), Y(0.72f));
                    path.lineTo(X(0.52f), Y(0.50f));
                    path.close();
                    c.drawPath(path, fill);
                    break;
                case FORWARD:
                    path.moveTo(X(0.16f), Y(0.28f));
                    path.lineTo(X(0.16f), Y(0.72f));
                    path.lineTo(X(0.48f), Y(0.50f));
                    path.close();
                    path.moveTo(X(0.50f), Y(0.28f));
                    path.lineTo(X(0.50f), Y(0.72f));
                    path.lineTo(X(0.82f), Y(0.50f));
                    path.close();
                    c.drawPath(path, fill);
                    break;
                case PLAY:
                case PAUSE:
                    c.drawCircle(X(0.5f), Y(0.5f), s * 0.46f, fill);
                    if (type == PAUSE) {
                        rect.set(X(0.37f), Y(0.33f), X(0.45f), Y(0.67f));
                        c.drawRoundRect(rect, s * 0.02f, s * 0.02f, dark);
                        rect.set(X(0.55f), Y(0.33f), X(0.63f), Y(0.67f));
                        c.drawRoundRect(rect, s * 0.02f, s * 0.02f, dark);
                    } else {
                        path.moveTo(X(0.41f), Y(0.31f));
                        path.lineTo(X(0.41f), Y(0.69f));
                        path.lineTo(X(0.70f), Y(0.50f));
                        path.close();
                        c.drawPath(path, dark);
                    }
                    break;
                case RESIZE:
                    c.drawLine(X(0.80f), Y(0.30f), X(0.80f), Y(0.80f), stroke);
                    c.drawLine(X(0.80f), Y(0.80f), X(0.30f), Y(0.80f), stroke);
                    c.drawLine(X(0.60f), Y(0.48f), X(0.60f), Y(0.60f), stroke);
                    c.drawLine(X(0.60f), Y(0.60f), X(0.48f), Y(0.60f), stroke);
                    break;
            }
        }
    }
}
