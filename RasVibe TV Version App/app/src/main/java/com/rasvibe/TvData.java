package com.rasvibe;

import android.os.Handler;
import android.os.Looper;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Calendar;
import java.util.Collections;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TimeZone;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;

/**
 * Reads the TV Home data straight from Firebase "App Data" every time (nothing is saved):
 * My Live Event / Movie List = "Link 1", "Link 2"... (all are read and joined, in number order)
 * Auto Live Event / Category / Live TV Channels = name -> {Link, Logo, Order} (sorted by Order).
 */
final class TvData {

    static final class Source {
        String name = "", link = "", logo = "";
        double order = 9999;
    }

    static final class Match {
        String eventTitle = "", matchTime = "", team1 = "", team2 = "", logo1 = "", logo2 = "", streamLink = "";
        boolean hot;
        long start;
        String title() {
            String teams = team1.isEmpty() && team2.isEmpty() ? "" : (team1 + " vs " + team2);
            if (eventTitle.isEmpty()) return teams.isEmpty() ? "Live Match" : teams;
            return teams.isEmpty() ? eventTitle : eventTitle + " - " + teams;
        }
        long maxDuration() {
            String l = eventTitle.toUpperCase(Locale.US);
            if (l.contains("TEST")) return 432000000L;
            if (l.contains("ODI")) return 36000000L;
            return 10800000L;
        }
        boolean isTest() { return eventTitle.toUpperCase(Locale.US).contains("TEST"); }
        /** 0 live, 1 upcoming, 2 finished */
        int state(long now) {
            if (start <= 0) return 1;
            long diff = start - now;
            if (diff <= 0) return (-diff <= maxDuration()) ? 0 : 2;
            return 1;
        }
        boolean expired(long now) {
            return start > 0 && now - (start + maxDuration()) > 2L * 60 * 60 * 1000;
        }
    }

    static final class Channel {
        String name = "", url = "", logo = "", group = "Others", source = "", sourceLogo = "";
    }

    static final class Movie {
        String id = "", title = "", details = "", img = "", link = "", date = "";
    }

    interface Listener {
        /** Firebase itself answered: categories, live TV and the auto-event providers are known now. */
        void onStructure(List<Source> categories, List<Source> liveTv, List<Source> autoSources,
                         Map<String, List<Source>> extraBuckets);
        void onMatches(List<Match> matches);
        void onAutoEvents(List<Channel> channels);
        void onMovies(List<Movie> movies);
        void onFailed(String message);
    }

    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static final String UA = "Mozilla/5.0 (Linux; Android 11) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0 Safari/537.36";
    private static final Set<String> KNOWN = new HashSet<>(Arrays.asList(
            "my live event", "auto live event", "category", "live tv channels", "movie list"));

    private final OkHttpClient client = new OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(25, TimeUnit.SECONDS)
            .followRedirects(true)
            .build();
    private final ExecutorService pool = Executors.newFixedThreadPool(6);
    private volatile int generation = 0;

    void cancel() { generation++; }

    void load(final Listener l) {
        final int gen = ++generation;
        pool.execute(() -> {
            JSONObject appData;
            try {
                String url = AppConfig.FIREBASE_DATABASE_URL.replace("/.json", "/App%20Data.json");
                String text = get(url);
                appData = new JSONObject(text);
            } catch (Exception e) {
                post(gen, () -> l.onFailed("Firebase-এর সাথে সংযোগ হয়নি। ইন্টারনেট দেখে আবার চেষ্টা করুন।"));
                return;
            }
            JSONObject myLive = null, auto = null, cat = null, tv = null, movies = null;
            Map<String, List<Source>> extra = new LinkedHashMap<>();
            for (Iterator<String> it = appData.keys(); it.hasNext(); ) {
                String key = it.next();
                Object v = appData.opt(key);
                if (!(v instanceof JSONObject)) continue;
                JSONObject o = (JSONObject) v;
                switch (key.trim().toLowerCase(Locale.US)) {
                    case "my live event": myLive = o; break;
                    case "auto live event": auto = o; break;
                    case "category": cat = o; break;
                    case "live tv channels": tv = o; break;
                    case "movie list": movies = o; break;
                    default:
                        List<Source> s = sources(o);
                        if (!s.isEmpty()) extra.put(key, s);
                }
            }
            final List<Source> cats = sources(cat), tvs = sources(tv), autos = sources(auto);
            post(gen, () -> l.onStructure(cats, tvs, autos, extra));

            final List<String> matchLinks = links(myLive), movieLinks = links(movies);
            pool.execute(() -> {
                List<Match> m = loadMatches(matchLinks);
                post(gen, () -> l.onMatches(m));
            });
            pool.execute(() -> {
                List<Channel> c = loadAuto(autos);
                post(gen, () -> l.onAutoEvents(c));
            });
            pool.execute(() -> {
                List<Movie> mv = loadMovies(movieLinks);
                post(gen, () -> l.onMovies(mv));
            });
        });
    }

    /** One M3U playlist (Category / Playlist> links), read fresh. Calls back on the main thread; null = failed. */
    void loadPlaylist(final String url, final PlaylistCallback cb) {
        final int gen = generation;
        pool.execute(() -> {
            String err = null;
            List<Channel> list = null;
            try {
                String text = get(url);
                if (!text.contains("#EXTINF")) err = "এই প্লেলিস্টে এখন কোনো চ্যানেল নেই।";
                else list = parseM3u(text, "", "");
            } catch (HttpError e) {
                err = "এই প্লেলিস্টের সার্ভার এখন বন্ধ (HTTP " + e.code + ")। পরে আবার চেষ্টা করুন।";
            } catch (Exception e) {
                err = "প্লেলিস্ট লোড হয়নি। ইন্টারনেট সংযোগ দেখুন।";
            }
            final List<Channel> fl = list;
            final String fe = err;
            MAIN.post(() -> cb.done(fl, fe));
        });
    }

    interface PlaylistCallback { void done(List<Channel> channels, String error); }

    private void post(int gen, Runnable r) {
        MAIN.post(() -> { if (gen == generation) r.run(); });
    }

    static final class HttpError extends Exception {
        final int code;
        HttpError(int c) { super("HTTP " + c); code = c; }
    }

    private String get(String url) throws Exception {
        Request req = new Request.Builder().url(url)
                .header("User-Agent", UA)
                .header("Cache-Control", "no-cache, no-store")
                .header("Pragma", "no-cache")
                .build();
        try (Response r = client.newCall(req).execute()) {
            if (!r.isSuccessful()) throw new HttpError(r.code());
            return r.body() == null ? "" : r.body().string();
        }
    }

    // ---------------- Firebase node helpers ----------------

    private static String optAny(JSONObject o, String key) {
        for (Iterator<String> it = o.keys(); it.hasNext(); ) {
            String k = it.next();
            if (k.trim().equalsIgnoreCase(key)) {
                Object v = o.opt(k);
                return v == null || v == JSONObject.NULL ? "" : String.valueOf(v).trim();
            }
        }
        return "";
    }

    static List<Source> sources(JSONObject node) {
        List<Source> out = new ArrayList<>();
        if (node == null) return out;
        for (Iterator<String> it = node.keys(); it.hasNext(); ) {
            String name = it.next();
            Object v = node.opt(name);
            if (!(v instanceof JSONObject)) continue;
            JSONObject o = (JSONObject) v;
            Source s = new Source();
            s.name = name.trim();
            s.link = optAny(o, "Link");
            s.logo = optAny(o, "Logo");
            try { s.order = Double.parseDouble(optAny(o, "Order")); } catch (Exception ignored) {}
            if (!s.link.isEmpty()) out.add(s);
        }
        Collections.sort(out, (a, b) -> {
            int c = Double.compare(a.order, b.order);
            return c != 0 ? c : a.name.compareToIgnoreCase(b.name);
        });
        return out;
    }

    static List<String> links(JSONObject node) {
        List<String[]> pairs = new ArrayList<>();
        if (node != null) {
            for (Iterator<String> it = node.keys(); it.hasNext(); ) {
                String k = it.next();
                Object v = node.opt(k);
                if (v instanceof String && ((String) v).trim().startsWith("http")) {
                    pairs.add(new String[]{k, ((String) v).trim()});
                }
            }
        }
        Collections.sort(pairs, (a, b) -> {
            int c = Integer.compare(num(a[0]), num(b[0]));
            return c != 0 ? c : a[0].compareToIgnoreCase(b[0]);
        });
        List<String> out = new ArrayList<>();
        for (String[] p : pairs) out.add(p[1]);
        return out;
    }

    private static int num(String s) {
        Matcher m = Pattern.compile("(\\d+)").matcher(s);
        int n = Integer.MAX_VALUE;
        while (m.find()) { try { n = Integer.parseInt(m.group(1)); } catch (Exception ignored) {} }
        return n;
    }

    /** Fetches all links at the same time; results keep the Link 1, Link 2... order. Failed links give null. */
    private List<String> getAll(List<String> urls) {
        List<Future<String>> fs = new ArrayList<>();
        ExecutorService p = Executors.newFixedThreadPool(Math.max(1, Math.min(6, urls.size())));
        for (String u : urls) fs.add(p.submit(() -> { try { return get(u); } catch (Exception e) { return null; } }));
        List<String> out = new ArrayList<>();
        for (Future<String> f : fs) {
            try { out.add(f.get(40, TimeUnit.SECONDS)); } catch (Exception e) { out.add(null); }
        }
        p.shutdownNow();
        return out;
    }

    // ---------------- My Live Event ----------------

    private List<Match> loadMatches(List<String> urls) {
        List<Match> all = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        long now = System.currentTimeMillis();
        for (String text : getAll(urls)) {
            if (text == null) continue;
            try {
                JSONArray arr = arrayOf(text, "matches");
                for (int i = 0; i < arr.length(); i++) {
                    JSONObject o = arr.optJSONObject(i);
                    if (o == null) continue;
                    Match m = new Match();
                    m.eventTitle = o.optString("eventTitle", "").trim();
                    m.matchTime = o.optString("matchTime", "").trim();
                    m.team1 = o.optString("team1Title", "").trim();
                    m.team2 = o.optString("team2Title", "").trim();
                    m.logo1 = o.optString("team1Logo", "").trim();
                    m.logo2 = o.optString("team2Logo", "").trim();
                    m.streamLink = o.optString("streamLink", "").trim();
                    Object hot = o.opt("isHot");
                    m.hot = hot instanceof Boolean ? (Boolean) hot : "true".equalsIgnoreCase(String.valueOf(hot));
                    m.start = parseTime(m.matchTime);
                    if (m.streamLink.isEmpty() || m.expired(now)) continue;
                    if (!seen.add(m.title() + "|" + m.matchTime)) continue;
                    all.add(m);
                }
            } catch (Exception ignored) {}
        }
        sortMatches(all, now);
        return all;
    }

    private static JSONArray arrayOf(String text, String key) throws Exception {
        String t = text.trim();
        if (t.startsWith("[")) return new JSONArray(t);
        JSONObject o = new JSONObject(t);
        JSONArray a = o.optJSONArray(key);
        if (a != null) return a;
        for (Iterator<String> it = o.keys(); it.hasNext(); ) {
            JSONArray x = o.optJSONArray(it.next());
            if (x != null) return x;
        }
        return new JSONArray();
    }

    private static final Pattern TIME = Pattern.compile(
            "^(\\d{4})-(\\d{1,2})-(\\d{1,2})[T ](\\d{1,2}):(\\d{2})(?::(\\d{2}))?(?:\\.\\d+)?\\s*(Z|[+-]\\d{2}:?\\d{2})?$");

    static long parseTime(String s) {
        if (s == null) return 0;
        Matcher m = TIME.matcher(s.trim());
        if (!m.matches()) return 0;
        try {
            String zone = m.group(7);
            Calendar c = Calendar.getInstance(zone == null ? TimeZone.getDefault() : TimeZone.getTimeZone("UTC"));
            c.clear();
            c.set(Integer.parseInt(m.group(1)), Integer.parseInt(m.group(2)) - 1, Integer.parseInt(m.group(3)),
                    Integer.parseInt(m.group(4)), Integer.parseInt(m.group(5)),
                    m.group(6) == null ? 0 : Integer.parseInt(m.group(6)));
            long t = c.getTimeInMillis();
            if (zone != null && !zone.equals("Z")) {
                String z = zone.replace(":", "");
                int sign = z.charAt(0) == '-' ? -1 : 1;
                int hh = Integer.parseInt(z.substring(1, 3)), mm = Integer.parseInt(z.substring(3, 5));
                t -= sign * (hh * 3600000L + mm * 60000L);
            }
            return t;
        } catch (Exception e) {
            return 0;
        }
    }

    private static final String[] CRICKET_TEAMS = {"BANGLADESH", "INDIA", "PAKISTAN", "AUSTRALIA", "ENGLAND", "SOUTH AFRICA",
            "NEW ZEALAND", "SRI LANKA", "AFGHANISTAN", "WEST INDIES"};
    private static final String[] FOOTBALL_TEAMS = {"ARGENTINA", "BRAZIL", "PORTUGAL", "SPAIN", "FRANCE", "GERMANY", "ENGLAND",
            "ITALY", "NETHERLANDS", "BELGIUM", "CROATIA", "REAL MADRID", "BARCELONA", "ATLÉTICO MADRID", "ATLETICO MADRID",
            "MANCHESTER CITY", "MANCHESTER UNITED", "ARSENAL", "LIVERPOOL", "CHELSEA", "TOTTENHAM", "NEWCASTLE", "BAYERN",
            "DORTMUND", "PSG", "PARIS SAINT-GERMAIN", "JUVENTUS", "INTER", "AC MILAN", "NAPOLI", "AL-NASSR", "AL NASSR",
            "AL-HILAL", "AL HILAL", "INTER MIAMI"};
    private static final String[] FOOTBALL_LEAGUES = {"PREMIER LEAGUE", "EPL", "LALIGA", "LA LIGA", "SERIE A", "BUNDESLIGA",
            "LIGUE 1", "UCL", "UEFA CHAMPIONS LEAGUE", "EUROPA LEAGUE", "CONFERENCE LEAGUE", "NATIONS LEAGUE", "FA CUP",
            "CARABAO", "EFL CUP", "COPA DEL REY", "COPPA ITALIA", "DFB POKAL", "SUPERCOPA", "WORLD CUP", "CLUB WORLD CUP",
            "EURO 20", "EUROS", "COPA AMERICA", "COPA AMÉRICA", "SAUDI PRO LEAGUE", "MLS"};
    private static final Pattern CRICKET = Pattern.compile("\\bCRICKET\\b|\\bT20|\\bT10\\b|\\bODI\\b|\\bBPL\\b|\\bIPL\\b|\\bPSL\\b|\\bBBL\\b|BIG BASH|\\bICC\\b");

    private static String sport(Match m) {
        int i = m.eventTitle.indexOf('|');
        return i > 0 ? m.eventTitle.substring(0, i).trim().toUpperCase(Locale.US) : "";
    }
    private static boolean any(String text, String[] list) {
        for (String s : list) if (text.contains(s)) return true;
        return false;
    }
    private static boolean isCricket(Match m) {
        String s = sport(m);
        if (!s.isEmpty()) return s.equals("CRICKET");
        return CRICKET.matcher(m.eventTitle.toUpperCase(Locale.US)).find();
    }
    private static boolean isFootball(Match m) {
        String s = sport(m);
        if (!s.isEmpty()) return s.equals("FOOTBALL") || s.equals("SOCCER");
        String t = m.eventTitle.toUpperCase(Locale.US);
        return !t.matches(".*(AMERICAN FOOTBALL|\\bNFL\\b).*") && (t.contains("FOOTBALL") || t.contains("SOCCER"));
    }
    private static boolean isPopularFootball(Match m) {
        if (!isFootball(m)) return false;
        String league = m.eventTitle.toUpperCase(Locale.US);
        if (Pattern.compile("\\bAFC\\b|\\bCAF\\b|CONCACAF").matcher(league).find()) return false;
        if (any(league, FOOTBALL_LEAGUES)) return true;
        String teams = (m.team1 + " | " + m.team2).toUpperCase(Locale.US);
        if (Pattern.compile("\\bU\\s?(15|16|17|18|19|20|21|23)\\b").matcher(teams + " " + league).find()) return false;
        return any(teams, FOOTBALL_TEAMS);
    }
    private static int tier(Match m) { return isCricket(m) ? 2 : isPopularFootball(m) ? 1 : 0; }
    private static int score(Match m) {
        String teams = (m.team1 + " " + m.team2).toUpperCase(Locale.US);
        if (isCricket(m)) return any(teams, CRICKET_TEAMS) ? 2 : 0;
        if (isFootball(m)) return any(teams, FOOTBALL_TEAMS) ? 1 : 0;
        return 0;
    }

    /** Same order as the HTML page: cricket, popular football, others; then live, upcoming, finished. */
    static void sortMatches(List<Match> list, long now) {
        Collections.sort(list, (a, b) -> {
            int ta = tier(a), tb = tier(b);
            if (ta != tb) return tb - ta;
            int sa = a.state(now), sb = b.state(now);
            if (sa != sb) return sa - sb;
            int pa = score(a), pb = score(b);
            if (pa != pb) return pb - pa;
            if (a.hot != b.hot) return a.hot ? -1 : 1;
            return sa == 2 ? Long.compare(b.start, a.start) : Long.compare(a.start, b.start);
        });
    }

    // ---------------- Auto Live Event (M3U) ----------------

    private List<Channel> loadAuto(List<Source> sources) {
        List<String> urls = new ArrayList<>();
        for (Source s : sources) urls.add(s.link);
        List<String> texts = getAll(urls);
        List<Channel> out = new ArrayList<>();
        for (int i = 0; i < sources.size(); i++) {
            String t = texts.get(i);
            if (t == null || !t.contains("#EXTINF")) continue;
            out.addAll(parseM3u(t, sources.get(i).name, sources.get(i).logo));
        }
        return out;
    }

    private static String attr(String line, String name) {
        Matcher m = Pattern.compile(name + "=\"(.*?)\"").matcher(line);
        return m.find() ? m.group(1).trim() : "";
    }

    /** M3U with #EXTVLCOPT / #EXTHTTP / #KODIPROP; the result link uses the player's "url|Header=..." form. */
    static List<Channel> parseM3u(String data, String source, String sourceLogo) {
        List<Channel> out = new ArrayList<>();
        String[] lines = data.split("\\r?\\n");
        Channel cur = null;
        Map<String, String> headers = new LinkedHashMap<>();
        String license = "", licenseType = "";
        for (String raw : lines) {
            String line = raw.trim();
            if (line.isEmpty()) continue;
            if (line.startsWith("#EXTINF")) {
                cur = new Channel();
                headers = new LinkedHashMap<>();
                license = "";
                licenseType = "";
                int q = line.lastIndexOf('"');
                int comma = line.indexOf(',', Math.max(q, 0));
                if (comma < 0) comma = line.lastIndexOf(',');
                cur.name = comma >= 0 ? line.substring(comma + 1).trim() : "";
                String g = attr(line, "group-title");
                cur.group = g.isEmpty() ? "Others" : g;
                cur.logo = attr(line, "tvg-logo");
                cur.source = source;
                cur.sourceLogo = sourceLogo;
                continue;
            }
            if (cur == null) continue;
            String low = line.toLowerCase(Locale.US);
            if (line.startsWith("#")) {
                if (low.startsWith("#extvlcopt:")) {
                    String kv = line.substring(11);
                    int eq = kv.indexOf('=');
                    if (eq > 0) {
                        String k = kv.substring(0, eq).trim().toLowerCase(Locale.US), v = kv.substring(eq + 1).trim();
                        if (k.equals("http-user-agent")) headers.put("User-Agent", v);
                        else if (k.equals("http-referrer") || k.equals("http-referer")) headers.put("Referer", v);
                        else if (k.equals("http-origin")) headers.put("Origin", v);
                        else if (k.equals("http-cookie")) headers.put("Cookie", v);
                    }
                } else if (low.startsWith("#exthttp:")) {
                    try {
                        JSONObject h = new JSONObject(line.substring(9).trim());
                        for (Iterator<String> it = h.keys(); it.hasNext(); ) {
                            String k = it.next();
                            String v = h.optString(k, "").trim();
                            if (v.isEmpty()) continue;
                            String kl = k.toLowerCase(Locale.US);
                            if (kl.equals("cookie")) headers.put("Cookie", v);
                            else if (kl.equals("user-agent")) headers.put("User-Agent", v);
                            else if (kl.equals("referer") || kl.equals("referrer")) headers.put("Referer", v);
                            else if (kl.equals("origin")) headers.put("Origin", v);
                            else headers.put(k, v);
                        }
                    } catch (Exception ignored) {}
                } else if (low.contains("license_type=")) {
                    licenseType = line.substring(low.indexOf("license_type=") + 13).trim().toLowerCase(Locale.US);
                }
                if (low.contains("license_key=")) license = line.substring(low.indexOf("license_key=") + 12).trim();
                if (line.contains("Edge-Cache-Cookie=") && !headers.containsKey("Cookie")) {
                    String v = line.split("Edge-Cache-Cookie=", 2)[1].split("[ \"']")[0];
                    headers.put("Cookie", "Edge-Cache-Cookie=" + v);
                }
                continue;
            }
            if (!low.startsWith("http")) continue;
            StringBuilder url = new StringBuilder(line);
            String lineLow = line.toLowerCase(Locale.US);
            for (Map.Entry<String, String> e : headers.entrySet()) {
                if (lineLow.contains("|" + e.getKey().toLowerCase(Locale.US) + "=")) continue;
                url.append('|').append(e.getKey()).append('=').append(e.getValue());
            }
            if (!license.isEmpty() && !lineLow.contains("drmlicense=")) {
                boolean widevine = licenseType.contains("widevine") || license.startsWith("http");
                url.append("|drmScheme=").append(widevine ? "widevine" : "clearkey").append("&drmLicense=").append(license);
            }
            cur.url = url.toString();
            if (cur.name.isEmpty()) cur.name = "Channel " + (out.size() + 1);
            out.add(cur);
            cur = null;
        }
        return out;
    }

    // ---------------- Movie List ----------------

    private List<Movie> loadMovies(List<String> urls) {
        List<Movie> out = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        for (String text : getAll(urls)) {
            if (text == null) continue;
            try {
                JSONArray arr = arrayOf(text, "movies");
                for (int i = 0; i < arr.length(); i++) {
                    JSONObject o = arr.optJSONObject(i);
                    if (o == null) continue;
                    Movie m = new Movie();
                    m.id = o.optString("id", "").trim();
                    m.title = o.optString("title", "").trim();
                    m.details = o.optString("details", "").trim();
                    m.img = o.optString("img", o.optString("thumbnail", "")).trim().replace(" ", "%20");
                    m.link = o.optString("link", "").trim();
                    m.date = o.optString("date", "").trim();
                    if (m.title.isEmpty() || m.link.isEmpty()) continue;
                    if (!seen.add(m.title + "|" + m.link)) continue;
                    out.add(m);
                }
            } catch (Exception ignored) {}
        }
        return out;
    }
}
