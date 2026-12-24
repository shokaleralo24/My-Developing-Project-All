#!/usr/bin/env python3
# অ্যাপের মুভি playlist থেকে ওয়েবসাইটের মুভি পেজের ডাটা বানায়।
# শুধু id, নাম, ক্যাটাগরি, সাল আর পোস্টার আছে কি না রাখা হয়। ভিডিও বা ছবির আসল লিংক কখনো ওয়েবসাইটে যায় না;
# পোস্টার আসে https://api.rasvibe.xyz/poster/<id> দিয়ে (আমাদের ডোমেইন)।
import json, re, sys, html, datetime, urllib.request, urllib.parse

# অ্যাপ (RasVibe Home UI.html-এর MOVIE_JSON_URLS) যেখান থেকে মুভি নেয়, সেখান থেকেই; না পেলে backup snapshot
SRCS = [
    "https://raw.githubusercontent.com/app501733661143-netizen/Movie-Playlist-To-json/refs/heads/main/movies.json",
    "https://raw.githubusercontent.com/shokaleralo24/RasVibe-App-All-Data/main/data/movies_backup.json",
]
SITE = "site"
STATIC_COUNT = 300

CAT_FIX = {
    "Hollywood 0.2 (English)": "Hollywood (English)",
    "Gaulywood (Franch)": "Gaulywood (French)",
    "Bangla Dubbed(Any Movie)": "Bangla Dubbed (Any Movie)",
    "Satyajit Ray Films(All Movie)": "Satyajit Ray Films",
}
IMG_EXT = re.compile(r"\.(jpe?g|png|webp|gif|bmp|avif)(\?|$)", re.I)

def clean(s, n=200):
    return re.sub(r"\s+", " ", re.sub(r"[\x00-\x1f]", " ", str(s or ""))).strip()[:n]

def clean_name(t):
    # worker-site/index.js-এর cleanName-এর মতোই: "Tandob (2026) Bengali WEB-Rip 720p" -> "Tandob (2026)"
    t = str(t or "").strip()
    if not re.search(r"\s", t) and "." in t:
        t = re.sub(r"[._]+", " ", t)
    m = re.match(r"^(.*?\((?:19|20)\d{2}\))", t)
    if m:
        n = m.group(1)
    else:
        m = re.match(r"^(.+?)\s((?:19|20)\d{2})\b", t)
        n = m.group(1) + " (" + m.group(2) + ")" if m else re.split(r"\b(?:WEB[- ]?(?:DL|Rip)|HDRip|BluRay|ORG|720p|1080p|480p|HDTC|HDCAM|NF|AMZN)\b", t, maxsplit=1, flags=re.I)[0]
    n = re.sub(r"\s+", " ", n).strip()
    return n if len(n) >= 2 else t

def slug(t):
    return re.sub(r"[^a-z0-9]+", "-", str(t).lower().replace("&", " and ")).strip("-")[:70].rstrip("-")

def movie_path(mid, title):
    s = re.sub(r"[^a-z0-9]+", "-", clean_name(title).lower().replace("&", " and ")).strip("-")[:70].rstrip("-")
    return "/movie/" + urllib.parse.quote(mid) + ("-" + s if s else "")

def main():
    data, ok = [], 0
    for src in SRCS:   # প্রথমটা আগে (একই id হলে সেটাই থাকবে), একটা না পেলেও বাকিগুলো দিয়ে চলবে
        try:
            req = urllib.request.Request(src, headers={"User-Agent": "RasVibeSiteBuild/1.0"})
            part = json.loads(urllib.request.urlopen(req, timeout=120).read().decode("utf-8"))
            if isinstance(part, list):
                data.extend(part); ok += 1
                print("source ok:", src, len(part))
        except Exception as e:
            print("::warning::movie source unavailable:", src, e)
    if not ok:
        sys.exit("কোনো মুভি সোর্স পাওয়া যায়নি — deploy বন্ধ")
    cats, cat_idx, items, seen = [], {}, [], set()
    for o in data:
        mid = clean(o.get("id"), 32)
        title = clean(o.get("title"))
        if not re.fullmatch(r"[A-Za-z0-9_-]{1,32}", mid) or not title or mid in seen:
            continue
        if "://" in title:
            continue
        seen.add(mid)
        img = str(o.get("img") or "").split("|")[0]
        inner = urllib.parse.parse_qs(urllib.parse.urlparse(img).query).get("url", [""])[0] if "url=" in img else img
        path = urllib.parse.unquote(urllib.parse.urlparse(inner).path) if "://" in inner else ""
        parts = [p for p in path.split("/") if p]
        dm = re.search(r"Category:\s*([^\n]+)", str(o.get("details") or ""))
        if dm:
            cat = dm.group(1).strip(); parts = []
        else:
            cat = CAT_FIX.get(parts[0], parts[0]) if parts else "Others"
        cat = clean(cat, 60) or "Others"
        y = re.search(r"\((19|20)\d{2}\)", title) or re.search(r"\b(19|20)\d{2}\b", title)
        year = re.search(r"(19|20)\d{2}", y.group(0)).group(0) if y else ""
        if not year and len(parts) > 1 and re.fullmatch(r"(19|20)\d{2}", parts[1]):
            year = parts[1]
        if cat not in cat_idx:
            cat_idx[cat] = len(cats); cats.append(cat)
        items.append([mid, title, cat_idx[cat], year, 1 if IMG_EXT.search(img) else 0])
    items.sort(key=lambda r: (int(r[0]) if r[0].isdigit() else -1), reverse=True)
    if len(items) < 100:
        sys.exit("মুভি লিস্ট খুব ছোট (%d) — deploy বন্ধ" % len(items))
    today = datetime.datetime.now(datetime.timezone.utc).strftime("%Y-%m-%d")
    out = {"updated": today, "cats": cats, "items": items}
    s = json.dumps(out, ensure_ascii=False, separators=(",", ":"))
    assert "http" not in s.replace("https://api.rasvibe.xyz", ""), "লিংক ঢুকে গেছে!"
    open(f"{SITE}/movies-data.json", "w", encoding="utf-8").write(s)

    # Google-এর জন্য নতুন ৩০০টি মুভির নাম সরাসরি HTML-এ
    li = []
    for mid, title, ci, year, _ in items[:STATIC_COUNT]:
        li.append('<a class="mv" href="%s" data-id="%s"><span class="pt"></span><b>%s</b><i>%s%s</i></a>' % (
            movie_path(mid, title), mid, html.escape(clean_name(title)), html.escape(cats[ci]), (" · " + year) if year else ""))
    # ক্যাটাগরি পেজের লিংক (Google যাতে সব মুভি পেজ খুঁজে পায়)
    cnt = {}
    for r in items:
        cnt[r[2]] = cnt.get(r[2], 0) + 1
    cl = ['<a href="/movies/%s">%s <em>%s</em></a>' % (slug(c), html.escape(c), "{:,}".format(cnt.get(i, 0)))
          for i, c in sorted(enumerate(cats), key=lambda x: -cnt.get(x[0], 0))]
    p = f"{SITE}/movies.html"
    t = open(p, encoding="utf-8").read()
    t = re.sub(r"<!--MOVIES_STATIC-->.*?<!--/MOVIES_STATIC-->", lambda m: "<!--MOVIES_STATIC-->" + "".join(li) + "<!--/MOVIES_STATIC-->", t, flags=re.S)
    t = re.sub(r"<!--CATS_STATIC-->.*?<!--/CATS_STATIC-->", lambda m: "<!--CATS_STATIC-->" + "".join(cl) + "<!--/CATS_STATIC-->", t, flags=re.S)
    t = t.replace("{{COUNT}}", "{:,}".format(len(items)))
    open(p, "w", encoding="utf-8").write(t)

    sm = f"{SITE}/sitemap.xml"
    x = open(sm, encoding="utf-8").read()
    x = re.sub(r"(<loc>https://rasvibe\.xyz/movies</loc>\s*<lastmod>)[^<]*", r"\g<1>" + today, x)
    open(sm, "w", encoding="utf-8").write(x)
    print("movies:", len(items), "cats:", len(cats), "bytes:", len(s.encode()))

if __name__ == "__main__":
    main()
