package com.rasvibe;

import android.graphics.Bitmap;
import android.os.Build;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.Looper;
import android.view.Gravity;
import android.view.PixelCopy;
import android.view.SurfaceView;
import android.view.TextureView;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;

import androidx.media3.common.Player;
import androidx.media3.common.VideoSize;
import androidx.media3.common.util.UnstableApi;
import androidx.media3.ui.AspectRatioFrameLayout;
import androidx.media3.ui.PlayerView;

/**
 * Makes a small player (mini player / floating window) fully filled by the picture:
 *  - the video always covers its box (no side or top/bottom gaps, never stretched)
 *  - black bars burned into the video itself (cinema letterbox / pillarbox) are
 *    detected from real frames and cropped away, so only the actual picture shows.
 * The PlayerView is sized and positioned inside its parent box; the box clips it.
 */
@UnstableApi
public final class VideoFillHelper {

    public interface Listener {
        /** Aspect ratio (w/h) of the real picture after removing burned-in bars. */
        void onContentAspect(float aspect);
    }

    private static final int GRID = 64;          // frame is sampled as a 64x64 grid
    private static final int HISTORY = 3;        // samples that must agree before cropping
    private static final int BAR_LUMA = 38;      // a row/column brighter than this is picture
    private static final int MIN_CROP = 2;       // ignore crops under ~3%
    private static final int MAX_CROP = 20;      // never crop more than ~31% per side

    /** Where the frames and the player come from. */
    public interface Source {
        Player player();
        View surface();
    }

    private final View playerView;   // the view that is sized/positioned (PlayerView or TextureView)
    private final Source source;
    private final Listener listener;
    private final Handler main = new Handler(Looper.getMainLooper());
    private HandlerThread copyThread;
    private Handler copyHandler;

    private boolean active;
    private Bitmap sampleBmp;
    private final int[] px = new int[GRID * GRID];
    private final int[][] history = new int[HISTORY][4];
    private int historyCount;
    // applied crop in grid cells: top, bottom, left, right
    private int cTop, cBottom, cLeft, cRight;
    private float lastAspect = -1f;
    private int lastW = -1, lastH = -1, lastL = Integer.MIN_VALUE, lastT = Integer.MIN_VALUE;
    private long samples;
    // Exact box size given by the owner (floating window); used when the box's own layout lags behind
    private int boxW = 0, boxH = 0;

    /** The owner resized the box: refit the picture to cover exactly bw x bh right away. */
    public void relayoutFor(int bw, int bh) {
        boxW = bw;
        boxH = bh;
        lastW = lastH = -1;
        lastL = lastT = Integer.MIN_VALUE;
        applyLayout();
        main.post(this::applyLayout);
    }

    private final View.OnLayoutChangeListener boxListener =
            (v, l, t, r, b, ol, ot, orr, ob) -> {
                if ((r - l) != (orr - ol) || (b - t) != (ob - ot)) main.post(this::applyLayout);
            };

    private final Player.Listener playerListener = new Player.Listener() {
        @Override
        public void onVideoSizeChanged(VideoSize videoSize) {
            resetCrop();
            applyLayout();
            scheduleSample(400);
        }

        @Override
        public void onMediaItemTransition(androidx.media3.common.MediaItem mediaItem, int reason) {
            resetCrop();
            applyLayout();
            scheduleSample(800);
        }
    };
    private Player listenedPlayer;

    private final Runnable sampler = this::sampleFrame;

    public VideoFillHelper(final PlayerView pv, Listener listener) {
        this(pv, new Source() {
            @Override public Player player() { return pv.getPlayer(); }
            @Override public View surface() { return pv.getVideoSurfaceView(); }
        }, listener);
    }

    public VideoFillHelper(View target, Source source, Listener listener) {
        this(target, source, listener, false);
    }

    /**
     * measureOnly = true: only detect the burned-in bars and report them (cropX()/cropY() and the
     * crop listener); the owner zooms the picture itself and its view is never resized here.
     */
    public VideoFillHelper(View target, Source source, Listener listener, boolean measureOnly) {
        this.playerView = target;
        this.source = source;
        this.listener = listener;
        this.measureOnly = measureOnly;
    }

    private final boolean measureOnly;
    private Runnable cropListener;

    public void setCropListener(Runnable r) {
        cropListener = r;
    }

    /** Part of the frame width that is real picture (1 = no side bars). */
    public float cropX() {
        return (GRID - cLeft - cRight) / (float) GRID;
    }

    /** Part of the frame height that is real picture (1 = no top/bottom bars). */
    public float cropY() {
        return (GRID - cTop - cBottom) / (float) GRID;
    }

    private void setResize(int mode) {
        if (playerView instanceof PlayerView) ((PlayerView) playerView).setResizeMode(mode);
    }

    public boolean isActive() {
        return active;
    }

    public void start() {
        if (active || playerView == null) return;
        active = true;
        resetCrop();
        ViewGroup box = box();
        if (box != null) box.addOnLayoutChangeListener(boxListener);
        attachPlayer();
        setResize(AspectRatioFrameLayout.RESIZE_MODE_FIT);
        applyLayout();
        scheduleSample(300);
    }

    /** Stops cropping and gives the PlayerView back its normal full-size layout. */
    public void stop() {
        if (!active) return;
        active = false;
        main.removeCallbacksAndMessages(null);
        ViewGroup box = box();
        if (box != null) box.removeOnLayoutChangeListener(boxListener);
        if (listenedPlayer != null) {
            try { listenedPlayer.removeListener(playerListener); } catch (Exception ignored) {}
            listenedPlayer = null;
        }
        if (copyThread != null) {
            copyThread.quitSafely();
            copyThread = null;
            copyHandler = null;
        }
        if (!measureOnly && playerView != null && playerView.getParent() instanceof FrameLayout) {
            playerView.setLayoutParams(new FrameLayout.LayoutParams(-1, -1));
        }
        lastW = lastH = -1;
        lastL = lastT = Integer.MIN_VALUE;
    }

    private ViewGroup box() {
        return playerView != null && playerView.getParent() instanceof ViewGroup
                ? (ViewGroup) playerView.getParent() : null;
    }

    private void attachPlayer() {
        Player p = source.player();
        if (p == listenedPlayer) return;
        if (listenedPlayer != null) {
            try { listenedPlayer.removeListener(playerListener); } catch (Exception ignored) {}
        }
        listenedPlayer = p;
        if (p != null) p.addListener(playerListener);
    }

    private void resetCrop() {
        cTop = cBottom = cLeft = cRight = 0;
        historyCount = 0;
        samples = 0;
    }

    private float videoAspect() {
        Player p = source.player();
        if (p == null) return -1f;
        VideoSize vs = p.getVideoSize();
        if (vs.width <= 0 || vs.height <= 0) return -1f;
        int w = vs.width, h = vs.height;
        if (vs.unappliedRotationDegrees == 90 || vs.unappliedRotationDegrees == 270) {
            int t = w; w = h; h = t;
        }
        float r = (w * (vs.pixelWidthHeightRatio > 0 ? vs.pixelWidthHeightRatio : 1f)) / (float) h;
        return (r > 0.2f && r < 5f) ? r : -1f;
    }

    /** Sizes the PlayerView so the real picture (bars removed) covers the whole box. */
    private void applyLayout() {
        if (!active) return;
        if (measureOnly) {
            float ma = videoAspect();
            if (ma > 0) {
                float contentAspect = ma * cropX() / cropY();
                if (listener != null && Math.abs(contentAspect - lastAspect) > 0.01f) {
                    lastAspect = contentAspect;
                    listener.onContentAspect(contentAspect);
                }
            }
            if (cropListener != null) cropListener.run();
            return;
        }
        ViewGroup box = box();
        if (box == null || !(playerView.getParent() instanceof FrameLayout)) return;
        int bw = boxW > 0 ? boxW : box.getWidth();
        int bh = boxH > 0 ? boxH : box.getHeight();
        float a = videoAspect();
        if (bw <= 0 || bh <= 0 || a <= 0) {
            // Unknown size yet: plain cover
            setResize(AspectRatioFrameLayout.RESIZE_MODE_ZOOM);
            if (lastW != -2) {
                playerView.setLayoutParams(new FrameLayout.LayoutParams(-1, -1));
                lastW = -2;
            }
            return;
        }
        setResize(AspectRatioFrameLayout.RESIZE_MODE_FIT);
        float cx = (GRID - cLeft - cRight) / (float) GRID;
        float cy = (GRID - cTop - cBottom) / (float) GRID;
        float vw = Math.max(bw / cx, bh * a / cy);
        float vh = vw / a;
        // centre of the real picture inside the full frame
        float ccx = (cLeft + (GRID - cLeft - cRight) / 2f) / GRID * vw;
        float ccy = (cTop + (GRID - cTop - cBottom) / 2f) / GRID * vh;
        int w = Math.round(vw) + 2, h = Math.round(vh) + 2;   // +2px hides sub-pixel seams
        int left = Math.round(bw / 2f - ccx) - 1;
        int top = Math.round(bh / 2f - ccy) - 1;
        if (w != lastW || h != lastH || left != lastL || top != lastT) {
            FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(w, h, Gravity.TOP | Gravity.START);
            lp.leftMargin = left;
            lp.topMargin = top;
            playerView.setLayoutParams(lp);
            lastW = w; lastH = h; lastL = left; lastT = top;
        }
        float contentAspect = a * cx / cy;
        if (listener != null && Math.abs(contentAspect - lastAspect) > 0.01f) {
            lastAspect = contentAspect;
            listener.onContentAspect(contentAspect);
        }
    }

    private void scheduleSample(long delay) {
        if (!active) return;
        main.removeCallbacks(sampler);
        main.postDelayed(sampler, delay);
    }

    private void sampleFrame() {
        if (!active) return;
        attachPlayer();
        applyLayout();
        Player p = source.player();
        if (p == null || videoAspect() <= 0 || !p.isPlaying()) {
            scheduleSample(1200);
            return;
        }
        View surface = source.surface();
        try {
            if (surface instanceof TextureView) {
                TextureView tv = (TextureView) surface;
                if (tv.isAvailable()) {
                    Bitmap b = tv.getBitmap(GRID, GRID);
                    if (b != null) {
                        analyse(b);
                        b.recycle();
                    }
                }
                scheduleSample(nextDelay());
            } else if (surface instanceof SurfaceView && Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                SurfaceView sv = (SurfaceView) surface;
                if (sv.getHolder() == null || sv.getHolder().getSurface() == null
                        || !sv.getHolder().getSurface().isValid()) {
                    scheduleSample(1200);
                    return;
                }
                if (copyThread == null) {
                    copyThread = new HandlerThread("RasVibeFill");
                    copyThread.start();
                    copyHandler = new Handler(copyThread.getLooper());
                }
                if (sampleBmp == null) sampleBmp = Bitmap.createBitmap(GRID, GRID, Bitmap.Config.ARGB_8888);
                final Bitmap target = sampleBmp;
                PixelCopy.request(sv, target, result -> main.post(() -> {
                    if (!active) return;
                    if (result == PixelCopy.SUCCESS) analyse(target);
                    scheduleSample(nextDelay());
                }), copyHandler);
            } else {
                scheduleSample(3000);
            }
        } catch (Throwable t) {
            scheduleSample(3000);
        }
    }

    private long nextDelay() {
        return samples < 6 ? 500 : 2000;
    }

    private void analyse(Bitmap b) {
        samples++;
        b.getPixels(px, 0, GRID, 0, 0, GRID, GRID);
        int[] rowMax = new int[GRID];
        int[] colMax = new int[GRID];
        int bright = 0;
        for (int y = 0; y < GRID; y++) {
            for (int x = 0; x < GRID; x++) {
                int c = px[y * GRID + x];
                int l = (((c >> 16) & 0xff) * 3 + ((c >> 8) & 0xff) * 6 + (c & 0xff)) / 10;
                if (l > rowMax[y]) rowMax[y] = l;
                if (l > colMax[x]) colMax[x] = l;
                if (l > BAR_LUMA) bright++;
            }
        }
        // Frame too dark to judge (fade, night scene, protected video): skip
        if (bright < GRID * GRID / 6) return;

        int top = 0, bottom = 0, left = 0, right = 0;
        while (top < GRID && rowMax[top] <= BAR_LUMA) top++;
        while (bottom < GRID - top && rowMax[GRID - 1 - bottom] <= BAR_LUMA) bottom++;
        while (left < GRID && colMax[left] <= BAR_LUMA) left++;
        while (right < GRID - left && colMax[GRID - 1 - right] <= BAR_LUMA) right++;
        if (top + bottom > GRID * 0.6f || left + right > GRID * 0.6f) return;

        int slot = historyCount % HISTORY;
        history[slot][0] = top;
        history[slot][1] = bottom;
        history[slot][2] = left;
        history[slot][3] = right;
        historyCount++;
        if (historyCount < HISTORY) return;

        // Only crop what every recent frame agrees is a black bar
        int[] m = {GRID, GRID, GRID, GRID};
        for (int i = 0; i < HISTORY; i++) {
            for (int k = 0; k < 4; k++) m[k] = Math.min(m[k], history[i][k]);
        }
        for (int k = 0; k < 4; k++) {
            if (m[k] < MIN_CROP) m[k] = 0;
            else m[k] = Math.min(MAX_CROP, m[k] + 1); // +1 cell eats the soft bar edge
        }
        // Letterbox bars are symmetric; use the smaller side for both to stay safe
        int tb = Math.min(m[0], m[1]);
        int lr = Math.min(m[2], m[3]);
        if (tb != cTop || tb != cBottom || lr != cLeft || lr != cRight) {
            cTop = cBottom = tb;
            cLeft = cRight = lr;
            applyLayout();
        }
    }
}
