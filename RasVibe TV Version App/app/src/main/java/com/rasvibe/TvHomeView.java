package com.rasvibe;

import android.annotation.SuppressLint;
import android.app.AlertDialog;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.text.style.ForegroundColorSpan;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewParent;
import android.view.ViewTreeObserver;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeSet;

/**
 * Android TV Home built with native views (no WebView). Look follows "RasVibe TV UI.html";
 * My Live Events and Popular Live Events (Auto) follow the sections of "RasVibe Home UI.html".
 * Every launch reads Firebase and every linked list again; only pictures are kept (TvImageLoader).
 */
@SuppressLint("ViewConstructor")
final class TvHomeView extends FrameLayout {

    interface Host {
        void play(String payload);
        void openSettings();
        void openMenu();
        void openFavorites();
        void openDownloads();
        String favoritesJson();
        void saveFavorites(String json);
        void download(String json);
        void toast(String msg);
        void onHomeReady();
        void onHomeFailed();
    }

    // ---- colors (RasVibe TV UI.html / RasVibe Home UI.html) ----
    private static final int BG = Color.parseColor("#090d16");
    private static final int SURFACE = Color.parseColor("#121826");
    private static final int ACCENT = Color.parseColor("#3b82f6");
    private static final int TEXT2 = Color.parseColor("#94a3b8");
    private static final int GREEN = Color.parseColor("#10b981");
    private static final int RED = Color.parseColor("#f43f5e");
    private static final int ORANGE = Color.parseColor("#f59e0b");
    private static final int SKY = Color.parseColor("#38bdf8");
    private static final int CARD_BORDER = Color.argb(20, 255, 255, 255);

    private static final int PAGE_HOME = 0, PAGE_LIVE = 1, PAGE_MOVIES = 2, PAGE_TV = 3, PAGE_PLAYLISTS = 4,
            PAGE_PLAYLIST = 5, PAGE_SEARCH = 6;
    private static final int BATCH = 60;

    private final Host host;
    private final TvData data = new TvData();
    private final Handler ui = new Handler(Looper.getMainLooper());

    private LinearLayout rail;
    private final List<TextView> railItems = new ArrayList<>();
    private FrameLayout content;
    private int page = PAGE_HOME;
    private int pageBeforePlaylist = PAGE_HOME;
    private View lastFocused;

    // data of this launch only (kept in memory, never saved)
    private boolean structureReady, failed;
    private String failMessage = "";
    private List<TvData.Source> categories = new ArrayList<>(), liveTv = new ArrayList<>(), autoSources = new ArrayList<>();
    private Map<String, List<TvData.Source>> extraBuckets = new LinkedHashMap<>();
    private List<TvData.Match> matches;      // null = still loading
    private List<TvData.Channel> autoEvents; // null = still loading
    private List<TvData.Movie> movies;       // null = still loading

    // home page parts
    private ScrollView homeScroll;
    private LinearLayout heroBox, liveSection, autoSection, catSection, movieSection, tvSection, extraSection;
    private String liveFilter = "All", autoFilter = "All";
    private Object heroItem;

    private final List<Object[]> timers = new ArrayList<>(); // {TextView, Match}
    private final SimpleDateFormat timeFmt = new SimpleDateFormat("hh:mm a", Locale.US);
    private final SimpleDateFormat dateFmt = new SimpleDateFormat("dd/MM/yyyy", Locale.US);

    TvHomeView(Context c, Host host) {
        super(c);
        this.host = host;
        setBackgroundColor(BG);
        setDescendantFocusability(FOCUS_AFTER_DESCENDANTS);

        LinearLayout root = new LinearLayout(c);
        root.setOrientation(LinearLayout.HORIZONTAL);
        addView(root, new LayoutParams(-1, -1));

        buildRail();
        root.addView(rail, new LinearLayout.LayoutParams(dp(200), -1));

        content = new FrameLayout(c);
        root.addView(content, new LinearLayout.LayoutParams(0, -1, 1f));

        getViewTreeObserver().addOnGlobalFocusChangeListener((oldF, newF) -> {
            if (newF != null && isInsideMe(newF) && isInside(newF, content)) lastFocused = newF;
        });
        showLoadingPage();
    }

    // =====================================================================
    // public API (MainActivity)
    // =====================================================================

    /** Reads everything fresh from Firebase (called on every app start / retry). */
    void load() {
        structureReady = false;
        failed = false;
        matches = null;
        autoEvents = null;
        movies = null;
        homeScroll = null;
        showLoadingPage();
        data.load(new TvData.Listener() {
            @Override public void onStructure(List<TvData.Source> cats, List<TvData.Source> tv,
                                              List<TvData.Source> autos, Map<String, List<TvData.Source>> extra) {
                structureReady = true;
                categories = cats; liveTv = tv; autoSources = autos; extraBuckets = extra;
                if (page != PAGE_PLAYLIST) showPage(page, false);
                host.onHomeReady();
                ui.postDelayed(() -> { if (!hasFocusInside()) focusHome(); }, 300);
            }
            @Override public void onMatches(List<TvData.Match> m) {
                matches = m;
                fillLiveSection();
                fillHero();
                if (page == PAGE_LIVE) showPage(PAGE_LIVE, false);
            }
            @Override public void onAutoEvents(List<TvData.Channel> c) {
                autoEvents = c;
                fillAutoSection();
            }
            @Override public void onMovies(List<TvData.Movie> mv) {
                movies = mv;
                fillMovieSection();
                fillHero();
                if (page == PAGE_MOVIES) showPage(PAGE_MOVIES, false);
            }
            @Override public void onFailed(String message) {
                failed = true;
                failMessage = message;
                showFailedPage();
                host.onHomeFailed();
            }
        });
    }

    boolean moviesReady() { return movies != null; }

    boolean playMovieById(String id) {
        if (movies == null || id == null) return false;
        for (TvData.Movie m : movies) {
            if (id.equals(m.id)) { playMovie(m); return true; }
        }
        return false;
    }

    void openSearch() { showPage(PAGE_SEARCH, true); }

    /** A "Playlist>" link or a Category: channels are read fresh from the playlist link. */
    void openPlaylist(String url, String title) {
        if (page != PAGE_PLAYLIST) pageBeforePlaylist = page;
        page = PAGE_PLAYLIST;
        highlightRail(-1);
        content.removeAllViews();
        timers.clear();
        content.addView(buildPlaylistPage(url, title == null || title.isEmpty() ? "Playlist" : title));
    }

    /** Back on the Home: true when the page handled it (closed a page / went back up). */
    boolean handleBack() {
        if (page == PAGE_PLAYLIST) {
            showPage(pageBeforePlaylist, true);
            return true;
        }
        if (page != PAGE_HOME) {
            showPage(PAGE_HOME, true);
            return true;
        }
        if (homeScroll != null && homeScroll.isAttachedToWindow() && homeScroll.getScrollY() > dp(40)) {
            homeScroll.smoothScrollTo(0, 0);
            ui.postDelayed(() -> focusFirstIn(content), 250);
            return true;
        }
        return false;
    }

    /** Gives the remote back to the page (after the video, a closed page or menu). */
    void focusHome() {
        if (getVisibility() != VISIBLE) return;
        if (lastFocused != null && lastFocused.isShown() && isInsideMe(lastFocused) && lastFocused.requestFocus()) return;
        if (!focusFirstIn(content) && !railItems.isEmpty()) railItems.get(1).requestFocus();
    }

    /** The remote must stay inside the Home: never jump to a hidden view behind it. */
    @Override
    public View focusSearch(View focused, int direction) {
        View r = super.focusSearch(focused, direction);
        if (r == null || !isInsideMe(r)) return focused;
        return r;
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        ui.removeCallbacks(tick);
        ui.postDelayed(tick, 1000);
    }

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        ui.removeCallbacks(tick);
    }

    private final Runnable tick = new Runnable() {
        @Override public void run() {
            if (getVisibility() == VISIBLE) {
                long now = System.currentTimeMillis();
                for (java.util.Iterator<Object[]> it = timers.iterator(); it.hasNext(); ) {
                    Object[] t = it.next();
                    TextView tv = (TextView) t[0];
                    if (!isInside(tv, TvHomeView.this)) { it.remove(); continue; }
                    if (tv.isShown()) updateTimer(tv, (TvData.Match) t[1], now);
                }
            }
            ui.postDelayed(this, 1000);
        }
    };

    // =====================================================================
    // rail
    // =====================================================================

    private void buildRail() {
        rail = new LinearLayout(getContext());
        rail.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable bg = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{Color.parseColor("#0d1322"), Color.parseColor("#080c14")});
        rail.setBackground(bg);
        rail.setPadding(dp(12), dp(20), dp(12), dp(16));

        LinearLayout brand = new LinearLayout(getContext());
        brand.setGravity(Gravity.CENTER_VERTICAL);
        brand.setPadding(dp(8), 0, 0, dp(20));
        TextView logo = text("R", 18, Color.WHITE, true);
        logo.setGravity(Gravity.CENTER);
        logo.setBackground(round(Color.parseColor("#2563eb"), 8, 0, 0));
        brand.addView(logo, new LinearLayout.LayoutParams(dp(34), dp(34)));
        TextView name = text("RasVibe", 18, Color.parseColor("#93c5fd"), true);
        name.setPadding(dp(10), 0, 0, 0);
        brand.addView(name);
        rail.addView(brand);

        String[][] items = {{"🔍", "Search"}, {"🏠", "Home"}, {"🏏", "Live Sports"}, {"🎬", "Movies"},
                {"📺", "Live TV"}, {"📂", "Playlists"}, {"❤", "Favorites"}, {"⬇", "Downloads"},
                {"⚙", "Settings"}, {"☰", "More"}};
        for (int i = 0; i < items.length; i++) {
            final int idx = i;
            TextView t = text(items[i][0] + "   " + items[i][1], 14, TEXT2, true);
            t.setPadding(dp(14), dp(10), dp(10), dp(10));
            t.setSingleLine(true);
            t.setFocusable(true);
            t.setClickable(true);
            t.setBackground(round(Color.TRANSPARENT, 10, 0, 0));
            t.setOnClickListener(v -> onRail(idx));
            t.setOnFocusChangeListener((v, has) -> styleRail((TextView) v, idx, has));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
            lp.bottomMargin = dp(5);
            rail.addView(t, lp);
            railItems.add(t);
        }
        highlightRail(1);
    }

    private int railActive = 1;

    private void styleRail(TextView t, int idx, boolean focused) {
        if (focused) {
            t.setBackground(round(ACCENT, 10, 2, Color.WHITE));
            t.setTextColor(Color.WHITE);
            t.animate().scaleX(1.03f).scaleY(1.03f).translationX(dp(3)).setDuration(150).start();
        } else {
            boolean active = idx == railActive;
            t.setBackground(active ? round(Color.argb(38, 59, 130, 246), 10, 1, Color.argb(102, 59, 130, 246))
                    : round(Color.TRANSPARENT, 10, 0, 0));
            t.setTextColor(active ? Color.parseColor("#93c5fd") : TEXT2);
            t.animate().scaleX(1f).scaleY(1f).translationX(0).setDuration(150).start();
        }
    }

    private void highlightRail(int idx) {
        railActive = idx;
        for (int i = 0; i < railItems.size(); i++) styleRail(railItems.get(i), i, railItems.get(i).isFocused());
    }

    private void onRail(int idx) {
        switch (idx) {
            case 0: showPage(PAGE_SEARCH, true); break;
            case 1: showPage(PAGE_HOME, true); break;
            case 2: showPage(PAGE_LIVE, true); break;
            case 3: showPage(PAGE_MOVIES, true); break;
            case 4: showPage(PAGE_TV, true); break;
            case 5: showPage(PAGE_PLAYLISTS, true); break;
            case 6: host.openFavorites(); break;
            case 7: host.openDownloads(); break;
            case 8: host.openSettings(); break;
            case 9: host.openMenu(); break;
            default: break;
        }
    }

    // =====================================================================
    // pages
    // =====================================================================

    private void showLoadingPage() {
        content.removeAllViews();
        LinearLayout box = new LinearLayout(getContext());
        box.setOrientation(LinearLayout.VERTICAL);
        box.setGravity(Gravity.CENTER);
        ProgressBar p = new ProgressBar(getContext());
        p.setIndeterminateTintList(ColorStateList.valueOf(Color.parseColor("#60a5fa")));
        box.addView(p, new LinearLayout.LayoutParams(dp(44), dp(44)));
        TextView t = text("Loading...", 14, Color.WHITE, true);
        t.setPadding(0, dp(12), 0, 0);
        box.addView(t);
        content.addView(box, new LayoutParams(-1, -1));
    }

    private void showFailedPage() {
        content.removeAllViews();
        LinearLayout box = new LinearLayout(getContext());
        box.setOrientation(LinearLayout.VERTICAL);
        box.setGravity(Gravity.CENTER);
        TextView h = text("Home লোড হয়নি", 20, Color.WHITE, true);
        box.addView(h);
        TextView m = text(failMessage, 14, TEXT2, false);
        m.setGravity(Gravity.CENTER);
        m.setPadding(dp(30), dp(10), dp(30), dp(20));
        box.addView(m);
        TextView retry = button("⟳  Retry");
        retry.setOnClickListener(v -> load());
        box.addView(retry);
        content.addView(box, new LayoutParams(-1, -1));
        retry.post(retry::requestFocus);
    }

    private void showPage(int p, boolean focus) {
        if (failed && p != PAGE_SEARCH) { showFailedPage(); return; }
        if (!structureReady) { page = p; showLoadingPage(); return; }
        page = p;
        int rail = p == PAGE_SEARCH ? 0 : p == PAGE_HOME ? 1 : p == PAGE_LIVE ? 2 : p == PAGE_MOVIES ? 3
                : p == PAGE_TV ? 4 : p == PAGE_PLAYLISTS ? 5 : -1;
        highlightRail(rail);
        content.removeAllViews();
        timers.clear();
        View v;
        switch (p) {
            case PAGE_LIVE: v = buildLivePage(); break;
            case PAGE_MOVIES: v = buildMoviesPage(); break;
            case PAGE_TV: v = buildChannelGridPage("📺  Live TV Channels", sourcesAsChannels(liveTv)); break;
            case PAGE_PLAYLISTS: v = buildPlaylistsPage(); break;
            case PAGE_SEARCH: v = buildSearchPage(); break;
            default: v = buildHomePage(); break;
        }
        content.addView(v, new LayoutParams(-1, -1));
        if (focus) {
            lastFocused = null;
            content.post(() -> {
                if (page == PAGE_SEARCH && searchInput != null) searchInput.requestFocus();
                else focusFirstIn(content);
            });
        }
    }

    private ScrollView pageScroll(LinearLayout inner) {
        ScrollView s = new ScrollView(getContext());
        s.setFillViewport(true);
        s.setVerticalScrollBarEnabled(false);
        s.setClipToPadding(false);
        inner.setOrientation(LinearLayout.VERTICAL);
        inner.setPadding(dp(28), dp(20), dp(28), dp(50));
        s.addView(inner, new ScrollView.LayoutParams(-1, -2));
        return s;
    }

    // ---------------- HOME ----------------

    private View buildHomePage() {
        LinearLayout inner = new LinearLayout(getContext());
        homeScroll = pageScroll(inner);
        heroBox = vbox(); liveSection = vbox(); autoSection = vbox(); catSection = vbox();
        movieSection = vbox(); tvSection = vbox(); extraSection = vbox();
        inner.addView(heroBox);
        inner.addView(liveSection);
        inner.addView(autoSection);
        inner.addView(catSection);
        inner.addView(movieSection);
        inner.addView(tvSection);
        inner.addView(extraSection);
        fillHero();
        fillLiveSection();
        fillAutoSection();
        fillCategorySection();
        fillMovieSection();
        fillTvSection();
        fillExtraSection();
        return homeScroll;
    }

    private void fillHero() {
        if (heroBox == null) return;
        Object item = null;
        if (matches != null) {
            long now = System.currentTimeMillis();
            for (TvData.Match m : matches) if (m.state(now) == 0) { item = m; break; }
        }
        if (item == null && movies != null && !movies.isEmpty()) item = movies.get(0);
        if (item == null) { heroBox.removeAllViews(); heroItem = null; return; }
        boolean hadFocus = hasFocusIn(heroBox);
        setHero(item);
        if (hadFocus) focusFirstIn(heroBox);
    }

    private void setHero(Object item) {
        if (heroBox == null || item == heroItem) return;
        heroItem = item;
        heroBox.removeAllViews();
        FrameLayout hero = new FrameLayout(getContext());
        hero.setBackground(round(Color.parseColor("#1e293b"), 16, 2, CARD_BORDER));
        hero.setClipToOutline(true);
        ImageView bg = new ImageView(getContext());
        bg.setScaleType(ImageView.ScaleType.CENTER_CROP);
        bg.setAlpha(0.45f);
        hero.addView(bg, new LayoutParams(-1, -1));
        View shade = new View(getContext());
        shade.setBackground(new GradientDrawable(GradientDrawable.Orientation.BOTTOM_TOP,
                new int[]{BG, Color.argb(153, 9, 13, 22), Color.argb(26, 9, 13, 22)}));
        hero.addView(shade, new LayoutParams(-1, -1));

        LinearLayout info = vbox();
        info.setPadding(dp(28), dp(20), dp(28), dp(22));
        String badge, title, desc, img;
        if (item instanceof TvData.Match) {
            TvData.Match m = (TvData.Match) item;
            badge = "● LIVE NOW";
            title = (m.team1.isEmpty() ? "" : m.team1 + " vs " + m.team2);
            if (title.isEmpty()) title = m.eventTitle;
            desc = m.eventTitle;
            img = !m.logo1.isEmpty() ? m.logo1 : m.logo2;
        } else {
            TvData.Movie mv = (TvData.Movie) item;
            badge = "FEATURED";
            title = mv.title;
            desc = mv.details.replace("\n", "  •  ");
            img = mv.img;
        }
        TvImageLoader.load(bg, img, dp(700));
        TextView b = text(badge, 11, Color.WHITE, true);
        b.setBackground(round(Color.parseColor("#ef4444"), 6, 0, 0));
        b.setPadding(dp(10), dp(4), dp(10), dp(4));
        info.addView(b, wrap());
        TextView t = text(title, 24, Color.WHITE, true);
        t.setMaxLines(2);
        t.setEllipsize(TextUtils.TruncateAt.END);
        t.setPadding(0, dp(8), 0, dp(6));
        t.setShadowLayer(8, 0, 2, Color.BLACK);
        info.addView(t);
        TextView d = text(desc, 13, Color.parseColor("#cbd5e1"), false);
        d.setMaxLines(2);
        d.setEllipsize(TextUtils.TruncateAt.END);
        info.addView(d);
        TextView watch = text("▶  Watch Now", 14, Color.parseColor("#0f172a"), true);
        watch.setPadding(dp(22), dp(10), dp(22), dp(10));
        watch.setBackground(round(Color.WHITE, 8, 2, Color.TRANSPARENT));
        watch.setFocusable(true);
        watch.setClickable(true);
        watch.setOnFocusChangeListener((v, has) -> {
            ((TextView) v).setTextColor(has ? Color.WHITE : Color.parseColor("#0f172a"));
            v.setBackground(has ? round(ACCENT, 8, 2, Color.WHITE) : round(Color.WHITE, 8, 2, Color.TRANSPARENT));
            v.animate().scaleX(has ? 1.06f : 1f).scaleY(has ? 1.06f : 1f).setDuration(150).start();
        });
        final Object it = item;
        watch.setOnClickListener(v -> {
            if (it instanceof TvData.Match) playMatch((TvData.Match) it); else playMovie((TvData.Movie) it);
        });
        LinearLayout.LayoutParams wl = wrap();
        wl.topMargin = dp(14);
        info.addView(watch, wl);
        LayoutParams il = new LayoutParams(-1, -2, Gravity.BOTTOM);
        hero.addView(info, il);

        LinearLayout.LayoutParams hl = new LinearLayout.LayoutParams(-1, dp(250));
        hl.bottomMargin = dp(26);
        heroBox.addView(hero, hl);
    }

    // ---- My Live Events (same look as the HTML section) ----

    private void fillLiveSection() {
        if (liveSection == null) return;
        boolean hadFocus = hasFocusIn(liveSection);
        liveSection.removeAllViews();
        if (matches != null && validMatches().isEmpty()) return; // HTML hides the whole section
        liveSection.addView(liveHeader("MY LIVE EVENTS"));
        if (matches == null) { liveSection.addView(note("Loading live events...")); return; }
        HorizontalScrollView chips = chipRow(liveChips(), liveFilter, f -> { liveFilter = f; fillLiveSection(); focusChip(liveSection, f); });
        liveSection.addView(chips);
        List<TvData.Match> list = filteredMatches(liveFilter);
        if (list.isEmpty()) {
            liveSection.addView(note("No " + liveFilter + " matches found."));
        } else {
            LinearLayout row = hrowInner();
            for (TvData.Match m : list) row.addView(matchCard(m), cardLp(dp(310), dp(132)));
            liveSection.addView(hscroll(row));
        }
        spacer(liveSection, 14);
        if (hadFocus) focusFirstIn(liveSection);
    }

    private List<TvData.Match> validMatches() {
        List<TvData.Match> out = new ArrayList<>();
        if (matches == null) return out;
        long now = System.currentTimeMillis();
        for (TvData.Match m : matches) if (!m.expired(now)) out.add(m);
        return out;
    }

    private List<TvData.Match> filteredMatches(String f) {
        List<TvData.Match> out = new ArrayList<>();
        long now = System.currentTimeMillis();
        for (TvData.Match m : validMatches()) {
            int s = m.state(now);
            if (f.equals("All") || (f.equals("Live") && s == 0) || (f.equals("Upcoming") && s == 1)
                    || (f.equals("Recent") && s == 2) || (f.equals("Hot Matches") && m.hot)) out.add(m);
        }
        return out;
    }

    private LinkedHashMap<String, Integer> liveChips() {
        LinkedHashMap<String, Integer> c = new LinkedHashMap<>();
        for (String k : new String[]{"All", "Live", "Upcoming", "Recent", "Hot Matches"}) c.put(k, filteredMatches(k).size());
        return c;
    }

    // ---- Popular Live Events (Auto) ----

    private void fillAutoSection() {
        if (autoSection == null) return;
        boolean hadFocus = hasFocusIn(autoSection);
        autoSection.removeAllViews();
        autoSection.addView(liveHeader("POPULAR LIVE EVENTS (AUTO)"));
        if (autoEvents == null) { autoSection.addView(note("Checking live events...")); return; }
        if (autoEvents.isEmpty()) {
            autoSection.addView(note("বর্তমানে কোনো লাইভ ইভেন্ট উপলব্ধ নেই"));
            spacer(autoSection, 14);
            return;
        }
        LinkedHashMap<String, Integer> chips = new LinkedHashMap<>();
        chips.put("All", autoEvents.size());
        TreeSet<String> others = new TreeSet<>();
        Map<String, Integer> counts = new LinkedHashMap<>();
        for (TvData.Channel c : autoEvents) {
            Integer n = counts.get(c.group);
            counts.put(c.group, n == null ? 1 : n + 1);
            if (!c.group.equals("Cricket") && !c.group.equals("Football")) others.add(c.group);
        }
        for (String k : new String[]{"Cricket", "Football"}) if (counts.containsKey(k)) chips.put(k, counts.get(k));
        for (String k : others) chips.put(k, counts.get(k));
        if (!chips.containsKey(autoFilter)) autoFilter = "All";
        autoSection.addView(chipRow(chips, autoFilter, f -> { autoFilter = f; fillAutoSection(); focusChip(autoSection, f); }));
        LinearLayout row = hrowInner();
        for (TvData.Channel c : autoEvents) {
            if (!autoFilter.equals("All") && !autoFilter.equals(c.group)) continue;
            row.addView(autoCard(c), cardLp(dp(250), dp(104)));
        }
        autoSection.addView(hscroll(row));
        spacer(autoSection, 14);
        if (hadFocus) focusFirstIn(autoSection);
    }

    private void fillCategorySection() {
        if (catSection == null) return;
        catSection.removeAllViews();
        if (categories.isEmpty()) return;
        catSection.addView(sectionTitle("📂  Categories", categories.size()));
        LinearLayout row = hrowInner();
        for (TvData.Source s : categories) row.addView(categoryCard(s), cardLp(dp(220), dp(66)));
        catSection.addView(hscroll(row));
        spacer(catSection, 18);
    }

    private void fillMovieSection() {
        if (movieSection == null) return;
        boolean hadFocus = hasFocusIn(movieSection);
        movieSection.removeAllViews();
        if (movies != null && movies.isEmpty()) return;
        movieSection.addView(sectionTitle("🎬  Movies", movies == null ? -1 : movies.size()));
        if (movies == null) { movieSection.addView(note("Loading movies...")); return; }
        LinearLayout row = hrowInner();
        int n = Math.min(30, movies.size());
        for (int i = 0; i < n; i++) row.addView(posterCard(movies.get(i), true), cardLp(dp(150), dp(225)));
        if (movies.size() > n) {
            TextView all = text("See all\n" + movies.size() + " ›", 15, Color.WHITE, true);
            all.setGravity(Gravity.CENTER);
            all.setBackground(round(SURFACE, 12, 2, CARD_BORDER));
            focusFx(all, 12);
            all.setOnClickListener(v -> showPage(PAGE_MOVIES, true));
            row.addView(all, cardLp(dp(150), dp(225)));
        }
        movieSection.addView(hscroll(row));
        spacer(movieSection, 18);
        if (hadFocus) focusFirstIn(movieSection);
    }

    private void fillTvSection() {
        if (tvSection == null) return;
        tvSection.removeAllViews();
        if (liveTv.isEmpty()) return;
        tvSection.addView(sectionTitle("📺  Live TV Channels", liveTv.size()));
        LinearLayout row = hrowInner();
        for (TvData.Channel c : sourcesAsChannels(liveTv)) row.addView(channelCard(c), cardLp(dp(220), dp(124)));
        tvSection.addView(hscroll(row));
        spacer(tvSection, 18);
    }

    private void fillExtraSection() {
        if (extraSection == null) return;
        extraSection.removeAllViews();
        for (Map.Entry<String, List<TvData.Source>> e : extraBuckets.entrySet()) {
            extraSection.addView(sectionTitle("📁  " + e.getKey(), e.getValue().size()));
            LinearLayout row = hrowInner();
            for (TvData.Source s : e.getValue()) row.addView(categoryCard(s), cardLp(dp(220), dp(66)));
            extraSection.addView(hscroll(row));
            spacer(extraSection, 18);
        }
    }

    // ---------------- other pages ----------------

    private View buildLivePage() {
        LinearLayout inner = new LinearLayout(getContext());
        ScrollView s = pageScroll(inner);
        inner.addView(liveHeader("MY LIVE EVENTS"));
        if (matches == null) { inner.addView(note("Loading live events...")); return s; }
        if (validMatches().isEmpty()) { inner.addView(note("এখন কোনো লাইভ ম্যাচ নেই।")); return s; }
        inner.addView(chipRow(liveChips(), liveFilter, f -> { liveFilter = f; showPage(PAGE_LIVE, false); focusChip(content, f); }));
        List<TvData.Match> list = filteredMatches(liveFilter);
        if (list.isEmpty()) { inner.addView(note("No " + liveFilter + " matches found.")); return s; }
        addGrid(inner, list, dp(310), dp(132), (m, i) -> matchCard(m));
        if (autoEvents != null && !autoEvents.isEmpty()) {
            spacer(inner, 18);
            inner.addView(liveHeader("POPULAR LIVE EVENTS (AUTO)"));
            addGrid(inner, autoEvents, dp(250), dp(104), (c, i) -> autoCard(c));
        }
        return s;
    }

    private View buildMoviesPage() {
        LinearLayout inner = new LinearLayout(getContext());
        ScrollView s = pageScroll(inner);
        inner.addView(sectionTitle("🎬  Movies", movies == null ? -1 : movies.size()));
        if (movies == null) { inner.addView(note("Loading movies...")); return s; }
        if (movies.isEmpty()) { inner.addView(note("এখন কোনো মুভি পাওয়া যায়নি।")); return s; }
        addGrid(inner, movies, dp(150), dp(225), (m, i) -> posterCard(m, false));
        return s;
    }

    private View buildChannelGridPage(String title, List<TvData.Channel> list) {
        LinearLayout inner = new LinearLayout(getContext());
        ScrollView s = pageScroll(inner);
        inner.addView(sectionTitle(title, list.size()));
        if (list.isEmpty()) { inner.addView(note("কোনো চ্যানেল নেই।")); return s; }
        addGrid(inner, list, dp(220), dp(124), (c, i) -> channelCard(c));
        return s;
    }

    private View buildPlaylistsPage() {
        LinearLayout inner = new LinearLayout(getContext());
        ScrollView s = pageScroll(inner);
        inner.addView(sectionTitle("📂  Playlists", categories.size()));
        addGrid(inner, categories, dp(220), dp(66), (c, i) -> categoryCard(c));
        for (Map.Entry<String, List<TvData.Source>> e : extraBuckets.entrySet()) {
            spacer(inner, 18);
            inner.addView(sectionTitle("📁  " + e.getKey(), e.getValue().size()));
            addGrid(inner, e.getValue(), dp(220), dp(66), (c, i) -> categoryCard(c));
        }
        return s;
    }

    private String playlistGroup = "All";

    private View buildPlaylistPage(String url, String title) {
        LinearLayout inner = new LinearLayout(getContext());
        ScrollView s = pageScroll(inner);
        TextView back = button("‹  Back");
        back.setOnClickListener(v -> handleBack());
        inner.addView(back, wrap());
        spacer(inner, 10);
        inner.addView(sectionTitle("📂  " + title, -1));
        LinearLayout body = vbox();
        inner.addView(body);
        body.addView(note("Loading playlist..."));
        playlistGroup = "All";
        data.loadPlaylist(url, (list, error) -> {
            if (page != PAGE_PLAYLIST || !s.isAttachedToWindow()) return;
            body.removeAllViews();
            if (list == null) { body.addView(note(error)); return; }
            renderPlaylist(body, list);
            body.post(() -> { if (!hasFocusIn(body)) focusFirstIn(body); });
        });
        content.post(back::requestFocus);
        return s;
    }

    private void renderPlaylist(LinearLayout body, List<TvData.Channel> list) {
        body.removeAllViews();
        LinkedHashMap<String, Integer> chips = new LinkedHashMap<>();
        chips.put("All", list.size());
        TreeSet<String> groups = new TreeSet<>();
        for (TvData.Channel c : list) groups.add(c.group);
        for (String g : groups) {
            int n = 0;
            for (TvData.Channel c : list) if (c.group.equals(g)) n++;
            chips.put(g, n);
        }
        if (groups.size() > 1) {
            body.addView(chipRow(chips, playlistGroup, f -> {
                playlistGroup = f;
                renderPlaylist(body, list);
                focusChip(body, f);
            }));
        }
        List<TvData.Channel> shown = new ArrayList<>();
        for (TvData.Channel c : list) if (playlistGroup.equals("All") || playlistGroup.equals(c.group)) shown.add(c);
        addGrid(body, shown, dp(220), dp(124), (c, i) -> channelCard(c));
    }

    // ---------------- search ----------------

    private EditText searchInput;
    private LinearLayout searchResults;
    private final Runnable runSearch = this::doSearch;

    private View buildSearchPage() {
        LinearLayout inner = new LinearLayout(getContext());
        ScrollView s = pageScroll(inner);
        inner.addView(sectionTitle("🔍  Search", -1));
        searchInput = new EditText(getContext());
        searchInput.setSingleLine(true);
        searchInput.setHint("Search movies, channels, matches...");
        searchInput.setHintTextColor(TEXT2);
        searchInput.setTextColor(Color.WHITE);
        searchInput.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        searchInput.setPadding(dp(16), dp(12), dp(16), dp(12));
        searchInput.setImeOptions(EditorInfo.IME_ACTION_SEARCH);
        searchInput.setBackground(round(SURFACE, 10, 2, CARD_BORDER));
        searchInput.setOnFocusChangeListener((v, has) ->
                v.setBackground(round(SURFACE, 10, 2, has ? Color.parseColor("#60a5fa") : CARD_BORDER)));
        searchInput.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence a, int b, int c, int d) {}
            @Override public void onTextChanged(CharSequence a, int b, int c, int d) {}
            @Override public void afterTextChanged(Editable e) { ui.removeCallbacks(runSearch); ui.postDelayed(runSearch, 400); }
        });
        searchInput.setOnEditorActionListener((v, actionId, ev) -> {
            hideKeyboard();
            doSearch();
            searchResults.post(() -> focusFirstIn(searchResults));
            return true;
        });
        searchInput.setOnClickListener(v -> showKeyboard());
        inner.addView(searchInput, new LinearLayout.LayoutParams(-1, -2));
        spacer(inner, 16);
        searchResults = vbox();
        inner.addView(searchResults);
        searchResults.addView(note("নাম লিখুন — মুভি, চ্যানেল ও ম্যাচ খোঁজা হবে।"));
        return s;
    }

    private void doSearch() {
        if (searchResults == null || searchInput == null) return;
        String q = searchInput.getText().toString().trim().toLowerCase(Locale.ROOT);
        searchResults.removeAllViews();
        timers.clear();
        if (q.length() < 2) { searchResults.addView(note("কমপক্ষে ২টি অক্ষর লিখুন।")); return; }
        boolean any = false;
        List<TvData.Match> ms = new ArrayList<>();
        for (TvData.Match m : validMatches()) if (m.title().toLowerCase(Locale.ROOT).contains(q)) ms.add(m);
        if (!ms.isEmpty()) { any = true; searchResults.addView(sectionTitle("🏏  Matches", ms.size()));
            addGrid(searchResults, ms, dp(310), dp(132), (m, i) -> matchCard(m)); spacer(searchResults, 14); }
        List<TvData.Channel> ch = new ArrayList<>();
        for (TvData.Channel c : sourcesAsChannels(liveTv)) if (c.name.toLowerCase(Locale.ROOT).contains(q)) ch.add(c);
        if (autoEvents != null) for (TvData.Channel c : autoEvents) if (c.name.toLowerCase(Locale.ROOT).contains(q)) ch.add(c);
        if (!ch.isEmpty()) { any = true; searchResults.addView(sectionTitle("📺  Channels", ch.size()));
            addGrid(searchResults, ch, dp(220), dp(124), (c, i) -> channelCard(c)); spacer(searchResults, 14); }
        List<TvData.Source> cs = new ArrayList<>();
        for (TvData.Source c : categories) if (c.name.toLowerCase(Locale.ROOT).contains(q)) cs.add(c);
        if (!cs.isEmpty()) { any = true; searchResults.addView(sectionTitle("📂  Playlists", cs.size()));
            addGrid(searchResults, cs, dp(220), dp(66), (c, i) -> categoryCard(c)); spacer(searchResults, 14); }
        if (movies != null) {
            List<TvData.Movie> mv = new ArrayList<>();
            for (TvData.Movie m : movies) {
                if (m.title.toLowerCase(Locale.ROOT).contains(q)) { mv.add(m); if (mv.size() >= 300) break; }
            }
            if (!mv.isEmpty()) { any = true; searchResults.addView(sectionTitle("🎬  Movies", mv.size()));
                addGrid(searchResults, mv, dp(150), dp(225), (m, i) -> posterCard(m, false)); }
        }
        if (!any) searchResults.addView(note("\"" + q + "\" — কিছু পাওয়া যায়নি।"));
    }

    private void showKeyboard() {
        InputMethodManager imm = (InputMethodManager) getContext().getSystemService(Context.INPUT_METHOD_SERVICE);
        if (imm != null && searchInput != null) imm.showSoftInput(searchInput, InputMethodManager.SHOW_IMPLICIT);
    }

    private void hideKeyboard() {
        InputMethodManager imm = (InputMethodManager) getContext().getSystemService(Context.INPUT_METHOD_SERVICE);
        if (imm != null) imm.hideSoftInputFromWindow(getWindowToken(), 0);
    }

    // =====================================================================
    // cards
    // =====================================================================

    private View matchCard(TvData.Match m) {
        FrameLayout card = new FrameLayout(getContext());
        card.setBackground(round(Color.parseColor("#182234"), 14, 2, Color.parseColor("#2d4263")));
        card.setClipToOutline(true);
        LinearLayout col = vbox();
        col.setPadding(dp(10), dp(10), dp(10), dp(8));
        TextView league = text(m.eventTitle, 12, SKY, true);
        league.setGravity(Gravity.CENTER);
        league.setSingleLine(true);
        league.setEllipsize(TextUtils.TruncateAt.END);
        league.setPadding(dp(36), 0, dp(36), dp(6));
        col.addView(league, new LinearLayout.LayoutParams(-1, -2));

        LinearLayout row = new LinearLayout(getContext());
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.addView(team(m.team1, m.logo1), new LinearLayout.LayoutParams(0, -2, 0.35f));
        LinearLayout status = vbox();
        status.setGravity(Gravity.CENTER);
        TextView timer = text("--:--:--", 11, Color.WHITE, true);
        timer.setGravity(Gravity.CENTER);
        timer.setMaxLines(2);
        status.addView(timer, new LinearLayout.LayoutParams(-1, -2));
        if (m.start > 0) {
            Date d = new Date(m.start);
            TextView st = text(timeFmt.format(d), 11, Color.WHITE, false);
            st.setGravity(Gravity.CENTER);
            status.addView(st, new LinearLayout.LayoutParams(-1, -2));
            TextView sd = text(dateFmt.format(d), 10, TEXT2, false);
            sd.setGravity(Gravity.CENTER);
            status.addView(sd, new LinearLayout.LayoutParams(-1, -2));
        }
        row.addView(status, new LinearLayout.LayoutParams(0, -2, 0.30f));
        row.addView(team(m.team2, m.logo2), new LinearLayout.LayoutParams(0, -2, 0.35f));
        col.addView(row, new LinearLayout.LayoutParams(-1, -2));
        card.addView(col, new LayoutParams(-1, -1));

        if (m.hot) {
            TextView hot = text("HOT 🔥", 10, Color.WHITE, true);
            hot.setPadding(dp(7), dp(3), dp(7), dp(3));
            GradientDrawable hb = new GradientDrawable();
            hb.setColor(RED);
            float r = dp(14), r2 = dp(6);
            hb.setCornerRadii(new float[]{0, 0, r, r, 0, 0, r2, r2});
            hot.setBackground(hb);
            card.addView(hot, new LayoutParams(-2, -2, Gravity.TOP | Gravity.END));
        }
        addPlayIndicator(card);
        updateTimer(timer, m, System.currentTimeMillis());
        timers.add(new Object[]{timer, m});
        focusFx(card, 14);
        card.setOnClickListener(v -> playMatch(m));
        card.setOnFocusChangeListener(chain(card, v -> { if (page == PAGE_HOME) setHero(m); }));
        return card;
    }

    private View team(String name, String logo) {
        LinearLayout t = vbox();
        t.setGravity(Gravity.CENTER_HORIZONTAL);
        FrameLayout box = new FrameLayout(getContext());
        GradientDrawable c = new GradientDrawable();
        c.setShape(GradientDrawable.OVAL);
        c.setColor(Color.WHITE);
        c.setStroke(dp(2), SKY);
        box.setBackground(c);
        box.setClipToOutline(true);
        ImageView iv = new ImageView(getContext());
        iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
        box.addView(iv, new LayoutParams(-1, -1));
        TvImageLoader.load(iv, logo, dp(64));
        t.addView(box, new LinearLayout.LayoutParams(dp(46), dp(46)));
        TextView n = text(name, 12, Color.parseColor("#f8fafc"), true);
        n.setSingleLine(true);
        n.setEllipsize(TextUtils.TruncateAt.END);
        n.setGravity(Gravity.CENTER);
        n.setPadding(dp(2), dp(4), dp(2), 0);
        t.addView(n, new LinearLayout.LayoutParams(-1, -2));
        return t;
    }

    /** Same texts and colors as updateTimers() in the HTML page. */
    private void updateTimer(TextView t, TvData.Match m, long now) {
        if (m.start <= 0) { t.setText("--:--:--"); t.setTextColor(Color.WHITE); return; }
        long diff = m.start - now;
        long elapsed = Math.abs(diff);
        if (diff < 0) {
            if (m.isTest()) {
                long day = elapsed / 86400000L + 1, mod = elapsed % 86400000L;
                if (day <= 5 && mod <= 21600000L) setLive(t, "Day " + day + " | Live Session");
                else if (day <= 5) { t.setText("Day " + Math.min(day, 5) + " | Stumps / Break"); t.setTextColor(ORANGE); }
                else { t.setText("Finished"); t.setTextColor(Color.WHITE); }
            } else if (elapsed <= m.maxDuration()) {
                long h = elapsed / 3600000L, mi = (elapsed % 3600000L) / 60000L, s = (elapsed % 60000L) / 1000L;
                setLive(t, "Live | Playing " + h + "h " + mi + "m " + s + "s");
            } else {
                t.setText("Finished");
                t.setTextColor(Color.WHITE);
            }
        } else {
            long h = diff / 3600000L, mi = (diff % 3600000L) / 60000L, s = (diff % 60000L) / 1000L;
            if (h > 24) { t.setText("Start in: " + (h / 24) + "d " + (h % 24) + "h"); t.setTextColor(ORANGE); }
            else if (h >= 1) { t.setText("Start in: " + h + "h " + mi + "m"); t.setTextColor(ORANGE); }
            else { t.setText("Start in: " + h + "h " + mi + "m " + s + "s"); t.setTextColor(GREEN); }
        }
    }

    private void setLive(TextView t, String s) {
        SpannableStringBuilder b = new SpannableStringBuilder("● " + s);
        boolean blink = (System.currentTimeMillis() / 1000) % 2 == 0;
        b.setSpan(new ForegroundColorSpan(blink ? RED : Color.TRANSPARENT), 0, 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        t.setText(b);
        t.setTextColor(RED);
    }

    private View autoCard(TvData.Channel c) {
        FrameLayout card = new FrameLayout(getContext());
        card.setBackground(round(Color.parseColor("#21262d"), 12, 0, 0));
        card.setClipToOutline(true);
        TextView initial = text(initialOf(c.name), 26, Color.parseColor("#475569"), true);
        initial.setGravity(Gravity.CENTER);
        card.addView(initial, new LayoutParams(-1, -1));
        ImageView iv = new ImageView(getContext());
        iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
        card.addView(iv, new LayoutParams(-1, -1));
        TvImageLoader.load(iv, c.logo, dp(260));

        FrameLayout icon = new FrameLayout(getContext());
        GradientDrawable ic = new GradientDrawable();
        ic.setShape(GradientDrawable.OVAL);
        ic.setColor(Color.WHITE);
        icon.setBackground(ic);
        icon.setClipToOutline(true);
        ImageView sIv = new ImageView(getContext());
        sIv.setScaleType(ImageView.ScaleType.CENTER_CROP);
        icon.addView(sIv, new LayoutParams(-1, -1));
        TvImageLoader.load(sIv, c.sourceLogo, dp(40));
        LayoutParams il = new LayoutParams(dp(22), dp(22), Gravity.TOP | Gravity.START);
        il.setMargins(dp(6), dp(6), 0, 0);
        card.addView(icon, il);

        LinearLayout strip = vbox();
        View line = new View(getContext());
        line.setBackgroundColor(Color.argb(38, 255, 255, 255));
        strip.addView(line, new LinearLayout.LayoutParams(-1, 1));
        TextView title = text(c.name, 12, Color.WHITE, true);
        title.setSingleLine(true);
        title.setEllipsize(TextUtils.TruncateAt.END);
        title.setPadding(dp(8), dp(4), dp(8), dp(5));
        strip.addView(title);
        strip.setBackgroundColor(Color.argb(170, 13, 17, 23));
        card.addView(strip, new LayoutParams(-1, -2, Gravity.BOTTOM));
        addPlayIndicator(card);
        focusFx(card, 12);
        card.setOnClickListener(v -> playChannel(c));
        attachOptions(card, () -> channelOptions(c));
        return card;
    }

    private View categoryCard(TvData.Source s) {
        LinearLayout card = new LinearLayout(getContext());
        card.setGravity(Gravity.CENTER_VERTICAL);
        card.setPadding(dp(12), 0, dp(12), 0);
        card.setBackground(round(Color.parseColor("#161b22"), 12, 2, Color.parseColor("#30363d")));
        FrameLayout icon = new FrameLayout(getContext());
        GradientDrawable ic = new GradientDrawable();
        ic.setShape(GradientDrawable.OVAL);
        ic.setColor(Color.WHITE);
        icon.setBackground(ic);
        icon.setClipToOutline(true);
        TextView ini = text(initialOf(s.name), 16, Color.parseColor("#0f172a"), true);
        ini.setGravity(Gravity.CENTER);
        icon.addView(ini, new LayoutParams(-1, -1));
        ImageView iv = new ImageView(getContext());
        iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
        icon.addView(iv, new LayoutParams(-1, -1));
        TvImageLoader.load(iv, s.logo, dp(60));
        card.addView(icon, new LinearLayout.LayoutParams(dp(40), dp(40)));
        TextView n = text(s.name, 15, Color.WHITE, true);
        n.setSingleLine(true);
        n.setEllipsize(TextUtils.TruncateAt.END);
        n.setPadding(dp(12), 0, 0, 0);
        card.addView(n, new LinearLayout.LayoutParams(0, -2, 1f));
        focusFx(card, 12);
        card.setOnClickListener(v -> openPlaylist(s.link, s.name));
        return card;
    }

    private View posterCard(TvData.Movie m, boolean heroOnFocus) {
        FrameLayout card = new FrameLayout(getContext());
        card.setBackground(round(SURFACE, 12, 2, CARD_BORDER));
        card.setClipToOutline(true);
        ImageView iv = new ImageView(getContext());
        iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
        iv.setBackgroundColor(Color.parseColor("#1e293b"));
        card.addView(iv, new LayoutParams(-1, -1));
        TvImageLoader.load(iv, m.img, dp(240));
        View shade = new View(getContext());
        shade.setBackground(new GradientDrawable(GradientDrawable.Orientation.BOTTOM_TOP,
                new int[]{Color.argb(242, 10, 14, 23), Color.argb(102, 10, 14, 23), Color.TRANSPARENT}));
        card.addView(shade, new LayoutParams(-1, -1));
        LinearLayout info = vbox();
        info.setPadding(dp(10), 0, dp(10), dp(10));
        TextView t = text(m.title, 13, Color.WHITE, true);
        t.setMaxLines(2);
        t.setEllipsize(TextUtils.TruncateAt.END);
        info.addView(t);
        if (!m.date.isEmpty()) {
            TextView sub = text(m.date, 11, TEXT2, false);
            sub.setSingleLine(true);
            info.addView(sub);
        }
        card.addView(info, new LayoutParams(-1, -2, Gravity.BOTTOM));
        if (isFav(false, m.title, m.link)) {
            TextView fav = text("❤", 13, RED, true);
            fav.setPadding(dp(6), dp(3), dp(6), dp(3));
            fav.setBackground(round(Color.argb(170, 0, 0, 0), 8, 0, 0));
            LayoutParams fl = new LayoutParams(-2, -2, Gravity.TOP | Gravity.END);
            fl.setMargins(0, dp(6), dp(6), 0);
            card.addView(fav, fl);
        }
        focusFx(card, 12);
        card.setOnClickListener(v -> playMovie(m));
        if (heroOnFocus) card.setOnFocusChangeListener(chain(card, v -> setHero(m)));
        attachOptions(card, () -> movieOptions(m));
        return card;
    }

    private View channelCard(TvData.Channel c) {
        FrameLayout card = new FrameLayout(getContext());
        card.setBackground(round(SURFACE, 12, 2, CARD_BORDER));
        card.setClipToOutline(true);
        TextView ini = text(initialOf(c.name), 28, Color.parseColor("#475569"), true);
        ini.setGravity(Gravity.CENTER);
        LayoutParams il = new LayoutParams(-1, -1);
        il.bottomMargin = dp(26);
        card.addView(ini, il);
        ImageView iv = new ImageView(getContext());
        iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
        iv.setPadding(dp(18), dp(12), dp(18), dp(4));
        LayoutParams ivl = new LayoutParams(-1, -1);
        ivl.bottomMargin = dp(26);
        card.addView(iv, ivl);
        TvImageLoader.load(iv, c.logo, dp(220));
        TextView badge = text("LIVE", 9, Color.WHITE, true);
        badge.setPadding(dp(6), dp(2), dp(6), dp(2));
        badge.setBackground(round(Color.argb(230, 239, 68, 68), 4, 0, 0));
        LayoutParams bl = new LayoutParams(-2, -2, Gravity.TOP | Gravity.START);
        bl.setMargins(dp(8), dp(8), 0, 0);
        card.addView(badge, bl);
        TextView t = text(c.name, 12, Color.WHITE, true);
        t.setSingleLine(true);
        t.setEllipsize(TextUtils.TruncateAt.END);
        t.setPadding(dp(10), dp(5), dp(10), dp(6));
        t.setBackgroundColor(Color.argb(200, 10, 14, 23));
        card.addView(t, new LayoutParams(-1, -2, Gravity.BOTTOM));
        if (isFav(true, c.name, c.url)) {
            TextView fav = text("❤", 12, RED, true);
            LayoutParams fl = new LayoutParams(-2, -2, Gravity.TOP | Gravity.END);
            fl.setMargins(0, dp(6), dp(8), 0);
            card.addView(fav, fl);
        }
        addPlayIndicator(card);
        focusFx(card, 12);
        card.setOnClickListener(v -> playChannel(c));
        attachOptions(card, () -> channelOptions(c));
        return card;
    }

    private void addPlayIndicator(FrameLayout card) {
        TextView p = text("▶", 15, Color.WHITE, true);
        p.setGravity(Gravity.CENTER);
        GradientDrawable c = new GradientDrawable();
        c.setShape(GradientDrawable.OVAL);
        c.setColor(Color.argb(242, 229, 9, 53));
        p.setBackground(c);
        p.setAlpha(0f);
        p.setTag("play");
        card.addView(p, new LayoutParams(dp(38), dp(38), Gravity.CENTER));
    }

    // =====================================================================
    // actions (same payloads as the TV HTML page sent)
    // =====================================================================

    private void playMatch(TvData.Match m) {
        String raw = m.streamLink.trim();
        if (raw.isEmpty()) return;
        if (raw.contains("Playlist>")) {
            String url = raw.substring(raw.indexOf("Playlist>") + 9).trim();
            openPlaylist(url, m.title());
            return;
        }
        try {
            String title = (!m.team1.isEmpty() && !m.team2.isEmpty()) ? m.team1 + " vs " + m.team2
                    : (m.eventTitle.isEmpty() ? "Live Match" : m.eventTitle);
            JSONObject o = new JSONObject();
            o.put("title", title);
            o.put("thumbnail", m.logo1);
            if (raw.contains(",,")) o.put("links", raw); else o.put("videoUrl", raw);
            host.play(o.toString());
        } catch (Exception ignored) {}
    }

    private void playChannel(TvData.Channel c) {
        if (c.url.isEmpty()) return;
        try {
            JSONObject o = new JSONObject();
            o.put("title", c.name);
            o.put("thumbnail", c.logo);
            o.put("videoUrl", c.url);
            host.play(o.toString());
        } catch (Exception ignored) {}
    }

    /** "Label,,url,)Label,,url" or one url, like parseVideoLinks() of the HTML page. */
    private static List<String[]> videoLinks(String raw) {
        List<String[]> out = new ArrayList<>();
        if (raw == null) return out;
        String in = raw.trim();
        if (in.isEmpty()) return out;
        String[] parts = in.split("\\s*,\\s*\\)\\s*");
        for (int i = 0; i < parts.length; i++) {
            String p = parts[i].trim();
            if (p.isEmpty()) continue;
            int sep = p.indexOf(",,");
            if (sep >= 0) {
                String label = p.substring(0, sep).trim(), url = p.substring(sep + 2).trim();
                if (url.toLowerCase(Locale.ROOT).startsWith("http"))
                    out.add(new String[]{label.isEmpty() ? "Link " + (i + 1) : label, url});
            } else if (p.toLowerCase(Locale.ROOT).startsWith("http")) {
                out.add(new String[]{"Watch Now", p});
            }
        }
        return out;
    }

    private static String videoUrl(String raw) {
        String[] parts = raw.split("\\|");
        StringBuilder h = new StringBuilder();
        for (int i = 1; i < parts.length; i++) {
            String p = parts[i].trim();
            if (p.isEmpty()) continue;
            if (h.length() > 0) h.append('&');
            h.append(p);
        }
        String base = parts.length > 0 ? parts[0].trim() : "";
        return h.length() > 0 ? base + "|" + h : base;
    }

    private void playMovie(TvData.Movie m) {
        List<String[]> links = videoLinks(m.link);
        if (links.isEmpty()) { host.toast("এই মুভির কোনো লিংক নেই"); return; }
        try {
            JSONObject o = new JSONObject();
            o.put("title", m.title);
            o.put("thumbnail", m.img);
            o.put("videoUrl", videoUrl(links.get(0)[1]));
            o.put("isMovie", true);
            o.put("rawLinks", m.link);
            if (links.size() > 1) {
                StringBuilder b = new StringBuilder();
                for (int i = 0; i < links.size(); i++) {
                    if (i > 0) b.append(",)");
                    b.append(links.get(i)[0].replace(",)", " ").replace(",,", " ").trim()).append(",,").append(videoUrl(links.get(i)[1]));
                }
                o.put("links", b.toString());
            }
            host.play(o.toString());
        } catch (Exception ignored) {}
    }

    private interface Opt { void show(); }

    private void attachOptions(View card, Opt opt) {
        card.setOnLongClickListener(v -> { opt.show(); return true; });
        card.setOnKeyListener((v, keyCode, e) -> {
            if (keyCode == KeyEvent.KEYCODE_MENU && e.getAction() == KeyEvent.ACTION_UP) { opt.show(); return true; }
            return keyCode == KeyEvent.KEYCODE_MENU;
        });
    }

    private void movieOptions(TvData.Movie m) {
        boolean fav = isFav(false, m.title, m.link);
        List<String[]> links = videoLinks(m.link);
        List<String> items = new ArrayList<>();
        items.add("▶  Play");
        items.add(fav ? "💔  Remove from Favorites" : "❤  Add to Favorites");
        for (String[] l : links) items.add("⬇  Download — " + l[0]);
        new AlertDialog.Builder(getContext())
                .setTitle(m.title)
                .setItems(items.toArray(new String[0]), (d, which) -> {
                    if (which == 0) playMovie(m);
                    else if (which == 1) toggleFav(false, m.title, m.img, m.link, m.details, m.date, m.id);
                    else {
                        String[] l = links.get(which - 2);
                        try {
                            JSONObject o = new JSONObject();
                            o.put("title", m.title + (links.size() > 1 ? " (" + l[0] + ")" : ""));
                            o.put("thumbnail", m.img);
                            o.put("url", l[1]);
                            host.download(o.toString());
                        } catch (Exception ignored) {}
                    }
                })
                .show();
    }

    private void channelOptions(TvData.Channel c) {
        boolean fav = isFav(true, c.name, c.url);
        new AlertDialog.Builder(getContext())
                .setTitle(c.name)
                .setItems(new String[]{"▶  Play", fav ? "💔  Remove from Favorites" : "❤  Add to Favorites"}, (d, which) -> {
                    if (which == 0) playChannel(c);
                    else toggleFav(true, c.name, c.logo, c.url, "24/7 Live", "", "");
                })
                .show();
    }

    // ---- favorites: same records as the TV HTML page (shared with the native Favorites page) ----

    private JSONArray favs() {
        try { return new JSONArray(host.favoritesJson()); } catch (Exception e) { return new JSONArray(); }
    }

    private static String favKey(boolean channel, String title, String link) {
        return (channel ? "ch|" : "mv|") + title + "|" + link;
    }

    private boolean isFav(boolean channel, String title, String link) {
        JSONArray a = favs();
        String k = favKey(channel, title, link);
        for (int i = 0; i < a.length(); i++) {
            JSONObject f = a.optJSONObject(i);
            if (f == null) continue;
            boolean ch = "channel".equals(f.optString("type"));
            if (favKey(ch, f.optString("title"), f.optString("link")).equals(k)) return true;
        }
        return false;
    }

    private void toggleFav(boolean channel, String title, String img, String link, String details, String date, String id) {
        JSONArray a = favs();
        JSONArray out = new JSONArray();
        String k = favKey(channel, title, link);
        boolean removed = false;
        for (int i = 0; i < a.length(); i++) {
            JSONObject f = a.optJSONObject(i);
            if (f == null) continue;
            boolean ch = "channel".equals(f.optString("type"));
            if (favKey(ch, f.optString("title"), f.optString("link")).equals(k)) { removed = true; continue; }
            out.put(f);
        }
        if (!removed) {
            try {
                JSONObject rec = new JSONObject();
                rec.put("id", channel ? "ch_" + System.currentTimeMillis() : (id.isEmpty() ? "mv_" + System.currentTimeMillis() : id));
                rec.put("title", title);
                rec.put("img", img);
                rec.put("link", link);
                rec.put("details", details);
                if (channel) rec.put("type", "channel"); else rec.put("date", date);
                JSONArray withNew = new JSONArray();
                withNew.put(rec);
                for (int i = 0; i < out.length(); i++) withNew.put(out.get(i));
                out = withNew;
            } catch (Exception ignored) {}
        }
        host.saveFavorites(out.toString());
        host.toast(removed ? "Removed from Favorites" : "❤ Added to Favorites");
    }

    // =====================================================================
    // building blocks
    // =====================================================================

    private interface CardFactory<T> { View make(T item, int index); }

    /** Grid that adds BATCH cards at a time; more are added when the remote reaches the last rows. */
    private <T> void addGrid(LinearLayout parent, List<T> items, int cardW, int cardH, CardFactory<T> f) {
        int avail = getResources().getDisplayMetrics().widthPixels - dp(200) - dp(56);
        int gap = dp(16);
        final int cols = Math.max(1, (avail + gap) / (cardW + gap));
        LinearLayout grid = vbox();
        parent.addView(grid, new LinearLayout.LayoutParams(-1, -2));
        final int[] added = {0};
        final Runnable[] more = new Runnable[1];
        more[0] = () -> {
            int end = Math.min(items.size(), added[0] + BATCH);
            LinearLayout row = null;
            for (int i = added[0]; i < end; i++) {
                if (i % cols == 0 || row == null) {
                    row = new LinearLayout(getContext());
                    row.setClipChildren(false);
                    row.setPadding(dp(4), dp(8), dp(4), dp(8));
                    grid.addView(row, new LinearLayout.LayoutParams(-1, -2));
                }
                View card = f.make(items.get(i), i);
                final int index = i;
                OnFocusChangeListener old = card.getOnFocusChangeListener();
                card.setOnFocusChangeListener((v, has) -> {
                    if (old != null) old.onFocusChange(v, has);
                    if (has && index >= added[0] - cols * 2 && added[0] < items.size()) grid.post(more[0]);
                });
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(cardW, cardH);
                lp.rightMargin = gap;
                row.addView(card, lp);
            }
            added[0] = end;
        };
        more[0].run();
    }

    private interface ChipClick { void on(String filter); }

    private HorizontalScrollView chipRow(LinkedHashMap<String, Integer> chips, String active, ChipClick click) {
        LinearLayout row = hrowInner();
        row.setPadding(dp(4), dp(4), dp(4), dp(10));
        for (Map.Entry<String, Integer> e : chips.entrySet()) {
            final String key = e.getKey();
            boolean on = key.equals(active);
            TextView chip = text(key + " (" + e.getValue() + ")", 12, on ? Color.WHITE : GREEN, true);
            chip.setPadding(dp(14), dp(5), dp(14), dp(5));
            chip.setTag("chip:" + key);
            chip.setBackground(round(on ? GREEN : Color.parseColor("#161b22"), 12, 2, GREEN));
            chip.setFocusable(true);
            chip.setClickable(true);
            chip.setOnFocusChangeListener((v, has) -> {
                v.setBackground(round(on ? GREEN : (has ? Color.parseColor("#0f3b2e") : Color.parseColor("#161b22")),
                        12, 2, has ? Color.WHITE : GREEN));
                v.animate().scaleX(has ? 1.08f : 1f).scaleY(has ? 1.08f : 1f).setDuration(120).start();
            });
            chip.setOnClickListener(v -> click.on(key));
            LinearLayout.LayoutParams lp = wrap();
            lp.rightMargin = dp(10);
            row.addView(chip, lp);
        }
        return hscroll(row);
    }

    private void focusChip(View root, String key) {
        root.post(() -> {
            View v = root.findViewWithTag("chip:" + key);
            if (v != null) v.requestFocus();
        });
    }

    private View liveHeader(String title) {
        LinearLayout h = new LinearLayout(getContext());
        h.setGravity(Gravity.CENTER_VERTICAL);
        h.setPadding(dp(4), dp(4), 0, dp(8));
        TextView t = text(title, 16, GREEN, true);
        h.addView(t);
        LinearLayout pill = new LinearLayout(getContext());
        pill.setGravity(Gravity.CENTER_VERTICAL);
        pill.setPadding(dp(8), dp(3), dp(9), dp(3));
        pill.setBackground(round(Color.argb(38, 244, 63, 94), 12, 1, Color.argb(115, 244, 63, 94)));
        View dot = new View(getContext());
        GradientDrawable d = new GradientDrawable();
        d.setShape(GradientDrawable.OVAL);
        d.setColor(RED);
        dot.setBackground(d);
        pill.addView(dot, new LinearLayout.LayoutParams(dp(7), dp(7)));
        dot.animate().alpha(0.2f).setDuration(600).withEndAction(new Runnable() {
            @Override public void run() {
                if (!dot.isAttachedToWindow()) return;
                dot.animate().alpha(dot.getAlpha() < 0.5f ? 1f : 0.2f).setDuration(600).withEndAction(this).start();
            }
        }).start();
        TextView lt = text("LIVE", 11, RED, true);
        lt.setPadding(dp(6), 0, 0, 0);
        pill.addView(lt);
        LinearLayout.LayoutParams pl = wrap();
        pl.leftMargin = dp(10);
        h.addView(pill, pl);
        return h;
    }

    private View sectionTitle(String title, int count) {
        LinearLayout h = new LinearLayout(getContext());
        h.setGravity(Gravity.CENTER_VERTICAL);
        h.setPadding(dp(4), dp(4), 0, dp(10));
        h.addView(text(title, 18, Color.parseColor("#f1f5f9"), true));
        if (count >= 0) {
            TextView c = text(String.valueOf(count), 11, Color.parseColor("#20d68a"), true);
            c.setPadding(dp(8), dp(2), dp(8), dp(2));
            c.setBackground(round(Color.parseColor("#1c2638"), 11, 1, Color.parseColor("#2c3a50")));
            LinearLayout.LayoutParams lp = wrap();
            lp.leftMargin = dp(10);
            h.addView(c, lp);
        }
        return h;
    }

    private TextView note(String s) {
        TextView t = text(s, 13, Color.parseColor("#8b949e"), false);
        t.setPadding(dp(6), dp(8), dp(6), dp(14));
        return t;
    }

    private TextView button(String s) {
        TextView b = text(s, 14, Color.WHITE, true);
        b.setPadding(dp(22), dp(10), dp(22), dp(10));
        b.setGravity(Gravity.CENTER);
        b.setBackground(round(SURFACE, 10, 2, CARD_BORDER));
        b.setFocusable(true);
        b.setClickable(true);
        b.setOnFocusChangeListener((v, has) -> {
            v.setBackground(has ? round(ACCENT, 10, 2, Color.WHITE) : round(SURFACE, 10, 2, CARD_BORDER));
            v.animate().scaleX(has ? 1.05f : 1f).scaleY(has ? 1.05f : 1f).setDuration(120).start();
        });
        return b;
    }

    /** Focused card: white border, blue glow, a little bigger (like .tv-focusable:focus). */
    private void focusFx(View card, int radius) {
        card.setFocusable(true);
        card.setClickable(true);
        GradientDrawable ring = new GradientDrawable();
        ring.setCornerRadius(dp(radius));
        ring.setColor(Color.TRANSPARENT);
        ring.setStroke(dp(3), Color.WHITE);
        card.setOnFocusChangeListener((v, has) -> applyFocus(v, has, ring));
    }

    private void applyFocus(View v, boolean has, GradientDrawable ring) {
        v.setForeground(has ? ring : null);
        v.animate().scaleX(has ? 1.07f : 1f).scaleY(has ? 1.07f : 1f).setDuration(160).start();
        v.setElevation(has ? dp(14) : 0);
        v.setTranslationZ(has ? dp(4) : 0);
        if (Build.VERSION.SDK_INT >= 28) {
            v.setOutlineSpotShadowColor(has ? Color.parseColor("#3b82f6") : Color.BLACK);
            v.setOutlineAmbientShadowColor(has ? Color.parseColor("#3b82f6") : Color.BLACK);
        }
        if (v instanceof ViewGroup) {
            View p = ((ViewGroup) v).findViewWithTag("play");
            if (p != null) p.animate().alpha(has ? 1f : 0f).setDuration(160).start();
        }
    }

    /** Keeps the focus look and adds an extra action when the card gets the focus. */
    private OnFocusChangeListener chain(View card, View.OnClickListener onFocus) {
        OnFocusChangeListener base = card.getOnFocusChangeListener();
        return (v, has) -> {
            if (base != null) base.onFocusChange(v, has);
            if (has) onFocus.onClick(v);
        };
    }

    private LinearLayout vbox() {
        LinearLayout l = new LinearLayout(getContext());
        l.setOrientation(LinearLayout.VERTICAL);
        l.setClipChildren(false);
        l.setClipToPadding(false);
        return l;
    }

    private LinearLayout hrowInner() {
        LinearLayout row = new LinearLayout(getContext());
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setClipChildren(false);
        row.setClipToPadding(false);
        row.setPadding(dp(6), dp(10), dp(30), dp(14));
        return row;
    }

    private HorizontalScrollView hscroll(LinearLayout row) {
        HorizontalScrollView h = new HorizontalScrollView(getContext());
        h.setHorizontalScrollBarEnabled(false);
        h.setClipChildren(false);
        h.setClipToPadding(false);
        h.setSmoothScrollingEnabled(true);
        h.addView(row, new HorizontalScrollView.LayoutParams(-2, -2));
        return h;
    }

    private LinearLayout.LayoutParams cardLp(int w, int h) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(w, h);
        lp.rightMargin = dp(16);
        return lp;
    }

    private static LinearLayout.LayoutParams wrap() { return new LinearLayout.LayoutParams(-2, -2); }

    private void spacer(LinearLayout l, int h) {
        View v = new View(getContext());
        l.addView(v, new LinearLayout.LayoutParams(1, dp(h)));
    }

    private TextView text(String s, int sp, int color, boolean bold) {
        TextView t = new TextView(getContext());
        t.setText(s == null ? "" : s);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        t.setTextColor(color);
        if (bold) t.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        t.setIncludeFontPadding(true);
        return t;
    }

    private GradientDrawable round(int color, int radiusDp, int strokeDp, int strokeColor) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(dp(radiusDp));
        if (strokeDp > 0) g.setStroke(dp(strokeDp), strokeColor);
        return g;
    }

    private static String initialOf(String s) {
        if (s == null || s.trim().isEmpty()) return "▶";
        return s.trim().substring(0, 1).toUpperCase(Locale.ROOT);
    }

    private List<TvData.Channel> sourcesAsChannels(List<TvData.Source> list) {
        List<TvData.Channel> out = new ArrayList<>();
        for (TvData.Source s : list) {
            TvData.Channel c = new TvData.Channel();
            c.name = s.name;
            c.url = s.link;
            c.logo = s.logo;
            out.add(c);
        }
        return out;
    }

    private boolean focusFirstIn(View root) {
        ArrayList<View> list = new ArrayList<>();
        root.addFocusables(list, View.FOCUS_DOWN);
        for (View v : list) if (v.isShown() && v.requestFocus()) return true;
        return false;
    }

    private boolean hasFocusIn(View root) {
        View f = findFocus();
        return f != null && root != null && isInside(f, root);
    }

    private boolean hasFocusInside() { return findFocus() != null; }

    private boolean isInsideMe(View v) { return isInside(v, this); }

    private static boolean isInside(View v, View root) {
        if (v == null || root == null) return false;
        if (v == root) return true;
        ViewParent p = v.getParent();
        while (p != null) {
            if (p == root) return true;
            p = p.getParent();
        }
        return false;
    }

    private int dp(int v) {
        return Math.round(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, getResources().getDisplayMetrics()));
    }

}
