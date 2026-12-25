// rasvibe.xyz Worker: ওয়েবসাইটের ফাইল (site/) সার্ভ করে, আর Google-এর জন্য:
//  1) http:// ও www. → https://rasvibe.xyz (একটাই ঠিকানা, duplicate নয়)
//  2) /movie/<id>-<name> — প্রতিটি মুভির আলাদা English পেজ (ভিডিও লিংক ছাড়া)
//  3) /sitemap-movies.xml — সব মুভি ও ক্যাটাগরি পেজের sitemap
//  4) /movies/<category>[/page/<n>] — প্রতিটি ক্যাটাগরির English তালিকা পেজ (Google যাতে সব মুভি পেজ খুঁজে পায়)
const HOST = "rasvibe.xyz";
const API = "https://api.rasvibe.xyz";
let DATA = null, DATA_AT = 0, BYID = null;

const esc = s => String(s ?? "").replace(/[&<>"']/g, c => ({ "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;", "'": "&#39;" }[c]));
export const slug = t => String(t || "").toLowerCase().replace(/&/g, " and ").replace(/[^a-z0-9]+/g, "-").replace(/^-+|-+$/g, "").slice(0, 70).replace(/-+$/, "");
export const cleanName = t0 => {
  let t = String(t0 || "").trim();
  if (!/\s/.test(t) && t.includes(".")) t = t.replace(/[._]+/g, " ");
  const m = t.match(/^(.*?\((?:19|20)\d{2}\))/) || t.match(/^(.+?)\s((?:19|20)\d{2})\b/);
  let n = m ? (m[2] ? m[1] + " (" + m[2] + ")" : m[1]) : t.split(/\b(?:WEB[- ]?(?:DL|Rip)|HDRip|BluRay|ORG|720p|1080p|480p|HDTC|HDCAM|NF|AMZN)\b/i)[0];
  n = n.replace(/\s+/g, " ").trim();
  return n.length >= 2 ? n : t;
};
const langOf = c => { const m = String(c).match(/\(([^)]+)\)/); return m && !/any|all|mixed/i.test(m[1]) ? m[1] : ""; };
const pathFor = r => { const s = slug(cleanName(r[1])); return "/movie/" + encodeURIComponent(r[0]) + (s ? "-" + s : ""); };

const PER = 120;
const catPath = (c, n) => "/movies/" + slug(c) + (n > 1 ? "/page/" + n : "");
const CAT_INFO = {
  "Hollywood (English)": "Hollywood English movies",
  "Bollywood (Hindi)": "Bollywood Hindi movies",
  "Kollywood (Tamil)": "Tamil and South Indian movies",
  "Hindi Dubbed Movies (All)": "Hindi dubbed movies",
  "Tollywood (Kolkata)": "Kolkata Bangla movies",
  "Dhallywood (Bangladeshi)": "Bangladeshi Bangla movies",
  "Bangla Dubbed (Any Movie)": "Bangla dubbed movies",
  "Hallywood (Korean)": "Korean movies",
  "Chinawood (China)": "Chinese movies",
  "Gaulywood (French)": "French movies",
};
function catPage(d, ci, n) {
  const cat = d.cats[ci], list = d.items.filter(r => r[2] === ci), pages = Math.max(1, Math.ceil(list.length / PER));
  if (n < 1 || n > pages) return null;
  const nice = CAT_INFO[cat] || cat, url = "https://" + HOST + catPath(cat, n), part = list.slice((n - 1) * PER, n * PER);
  const title = `${nice} list${n > 1 ? " – page " + n : ""} (${list.length.toLocaleString("en-US")} titles) | RasVibe App`;
  const desc = `Browse ${list.length.toLocaleString("en-US")} ${nice.toLowerCase()} available in the free RasVibe Android & Smart TV app${n > 1 ? " (page " + n + " of " + pages + ")" : ""}. Tap any title to open it in RasVibe.`;
  const ld = [{ "@context": "https://schema.org", "@type": "CollectionPage", name: nice, url, isPartOf: { "@type": "WebSite", name: "RasVibe", url: "https://" + HOST + "/" } },
    { "@context": "https://schema.org", "@type": "BreadcrumbList", itemListElement: [
      { "@type": "ListItem", position: 1, name: "RasVibe", item: "https://" + HOST + "/" },
      { "@type": "ListItem", position: 2, name: "Movies", item: "https://" + HOST + "/movies" },
      { "@type": "ListItem", position: 3, name: cat, item: "https://" + HOST + catPath(cat, 1) }] }];
  const others = d.cats.map((c, i) => i === ci ? "" : `<a href="${catPath(c, 1)}">${esc(c)}</a>`).join("");
  const nav = pages > 1 ? `<div class="pg">${n > 1 ? `<a href="${catPath(cat, n - 1)}" rel="prev">← Previous</a>` : ""}${Array.from({ length: pages }, (_, k) => k + 1).map(k => k === n ? `<b>${k}</b>` : `<a href="${catPath(cat, k)}">${k}</a>`).join("")}${n < pages ? `<a href="${catPath(cat, n + 1)}" rel="next">Next →</a>` : ""}</div>` : "";
  return `<!DOCTYPE html><html lang="en"><head><meta charset="UTF-8"><meta name="viewport" content="width=device-width, initial-scale=1">
<meta name="theme-color" content="#07080c"><meta name="referrer" content="no-referrer">
<title>${esc(title)}</title><meta name="description" content="${esc(desc)}"><meta name="robots" content="index, follow, max-image-preview:large">
<link rel="canonical" href="${url}"><link rel="icon" href="/favicon-192.png">
<meta property="og:type" content="website"><meta property="og:site_name" content="RasVibe"><meta property="og:url" content="${url}"><meta property="og:title" content="${esc(nice)} – RasVibe"><meta property="og:description" content="${esc(desc)}"><meta property="og:image" content="https://${HOST}/og-cover.jpg">
<script type="application/ld+json">${JSON.stringify(ld).replace(/</g, "\\u003c")}</script>
<style>*{box-sizing:border-box}body{margin:0;background:#07080c;color:#eef0f6;font:16px/1.6 system-ui,-apple-system,"Segoe UI",Roboto,sans-serif}
a{color:inherit}.w{max-width:1100px;margin:0 auto;padding:18px}header{display:flex;align-items:center;justify-content:space-between;gap:10px}
.brand{display:flex;align-items:center;gap:10px;text-decoration:none;font-weight:800;font-size:20px}.brand img{width:36px;height:36px;border-radius:10px}
nav a{color:#9aa1b2;text-decoration:none;margin-left:14px;font-size:14px}.crumb{font-size:13px;color:#9aa1b2;margin:18px 0 8px}.crumb a{color:#9aa1b2}
h1{font-size:26px;line-height:1.25;margin:0 0 6px}p{color:#c8ccd8}.grid{display:grid;grid-template-columns:repeat(auto-fill,minmax(140px,1fr));gap:12px;margin-top:16px}
.grid a{text-decoration:none;background:#11131b;border:1px solid #1f2330;border-radius:12px;overflow:hidden;font-size:13px}.grid span{display:block;aspect-ratio:2/3;background:#151823 center/cover}.grid b{display:block;padding:8px 8px 2px;font-weight:600;line-height:1.35}.grid i{display:block;font-style:normal;color:#7d8496;font-size:12px;padding:0 8px 8px}
.pg{display:flex;flex-wrap:wrap;gap:6px;margin:22px 0}.pg a,.pg b{padding:6px 11px;border:1px solid #2a2f3d;border-radius:9px;text-decoration:none;font-size:14px}.pg b{background:#e50914;border-color:#e50914}
.oc{display:flex;flex-wrap:wrap;gap:6px}.oc a{font-size:13px;color:#9aa1b2;text-decoration:none;border:1px solid #2a2f3d;border-radius:999px;padding:4px 10px}h2{font-size:18px;margin:28px 0 10px}
.btn{display:inline-block;padding:11px 18px;border-radius:12px;font-weight:700;text-decoration:none;background:linear-gradient(135deg,#ff3b4f,#e50914);color:#fff}
footer{color:#7d8496;font-size:13px;text-align:center;margin:36px 0 10px}footer a{color:#9aa1b2;margin:0 8px}</style></head><body><div class="w">
<header><a class="brand" href="/"><img src="/favicon-192.png" alt="RasVibe logo" width="36" height="36">RasVibe</a><nav><a href="/movies">Movies</a><a href="/policy">About</a><a href="/RasVibe.apk">Download</a></nav></header>
<div class="crumb"><a href="/">RasVibe</a> › <a href="/movies">Movies</a> › ${esc(cat)}${n > 1 ? " › Page " + n : ""}</div>
<h1>${esc(nice)}${n > 1 ? " – page " + n : ""}</h1>
<p>${esc(desc)} No video files are hosted on this website; titles play only inside the RasVibe app.</p>
<a class="btn" href="/RasVibe.apk">⬇ Download RasVibe APK</a>
<div class="grid">${part.map(x => `<a href="${pathFor(x)}"><span ${x[4] ? `style="background-image:url('${API}/poster/${encodeURIComponent(x[0])}')"` : ""}></span><b>${esc(cleanName(x[1]))}</b><i>${x[3] || "&nbsp;"}</i></a>`).join("")}</div>
${nav}
<h2>Other categories</h2><div class="oc">${others}</div>
<footer><a href="/">Home</a><a href="/movies">All movies</a><a href="/policy">Policy & Privacy</a><br>© RasVibe · Streaming only in the app. No video files are hosted on this website.</footer>
</div></body></html>`;
}

async function data(env, url) {
  if (DATA && Date.now() - DATA_AT < 600000) return DATA;
  const r = await env.ASSETS.fetch(new Request(new URL("/movies-data.json", url)));
  if (!r.ok) throw new Error("data " + r.status);
  DATA = await r.json(); DATA_AT = Date.now();
  BYID = new Map(); DATA.items.forEach((it, i) => BYID.set(String(it[0]), i));
  return DATA;
}

function moviePage(d, i) {
  const r = d.items[i], cat = d.cats[r[2]] || "Movies", name = cleanName(r[1]), lang = langOf(cat);
  const url = "https://" + HOST + pathFor(r), poster = API + "/poster/" + encodeURIComponent(r[0]);
  const kind = /series|s\d{2}/i.test(r[1] + " " + cat) ? "series" : "movie";
  const title = `${name}${lang ? " – " + lang + " " + (kind === "series" ? "Series" : "Movie") : ""} | RasVibe App`;
  const desc = `${name}${r[3] && !name.includes(r[3]) ? " (" + r[3] + ")" : ""} is available in the RasVibe app under ${cat}. RasVibe is a free Android & Smart TV app for movies, series, live TV and live sports. Open ${name} in RasVibe or download the RasVibe APK.`;
  const rel = [];
  for (let k = Math.max(0, i - 40); k < d.items.length && rel.length < 12; k++) if (k !== i && d.items[k][2] === r[2]) rel.push(d.items[k]);
  const ld = [{ "@context": "https://schema.org", "@type": kind === "series" ? "TVSeries" : "Movie", name, url, ...(r[4] ? { image: poster } : {}), ...(r[3] ? { dateCreated: r[3] } : {}), genre: cat, ...(lang ? { inLanguage: lang } : {}) },
    { "@context": "https://schema.org", "@type": "BreadcrumbList", itemListElement: [
      { "@type": "ListItem", position: 1, name: "RasVibe", item: "https://" + HOST + "/" },
      { "@type": "ListItem", position: 2, name: "Movies", item: "https://" + HOST + "/movies" },
      { "@type": "ListItem", position: 3, name, item: url }] }];
  return `<!DOCTYPE html><html lang="en"><head><meta charset="UTF-8"><meta name="viewport" content="width=device-width, initial-scale=1">
<meta name="theme-color" content="#07080c"><meta name="referrer" content="no-referrer">
<title>${esc(title)}</title><meta name="description" content="${esc(desc)}"><meta name="robots" content="index, follow, max-image-preview:large">
<link rel="canonical" href="${url}"><link rel="icon" href="/favicon-192.png">
<meta property="og:type" content="video.movie"><meta property="og:site_name" content="RasVibe"><meta property="og:url" content="${url}">
<meta property="og:title" content="${esc(name)} – RasVibe"><meta property="og:description" content="${esc(desc)}"><meta property="og:image" content="${r[4] ? poster : "https://" + HOST + "/og-cover.jpg"}">
<meta name="twitter:card" content="summary_large_image">
<script type="application/ld+json">${JSON.stringify(ld).replace(/</g, "\\u003c")}</script>
<style>*{box-sizing:border-box}body{margin:0;background:#07080c;color:#eef0f6;font:16px/1.6 system-ui,-apple-system,"Segoe UI",Roboto,sans-serif}
a{color:inherit}.w{max-width:980px;margin:0 auto;padding:18px}header{display:flex;align-items:center;justify-content:space-between;gap:10px}
.brand{display:flex;align-items:center;gap:10px;text-decoration:none;font-weight:800;font-size:20px}.brand img{width:36px;height:36px;border-radius:10px}
nav a{color:#9aa1b2;text-decoration:none;margin-left:14px;font-size:14px}.crumb{font-size:13px;color:#9aa1b2;margin:18px 0 8px}.crumb a{color:#9aa1b2}
.hero{display:grid;grid-template-columns:240px 1fr;gap:24px;align-items:start}.ps{aspect-ratio:2/3;border-radius:16px;background:#151823 center/cover;width:100%}
h1{font-size:28px;line-height:1.25;margin:0 0 6px}.meta{color:#9aa1b2;font-size:14px;margin-bottom:14px}.full{font-size:13px;color:#7d8496}
.btn{display:inline-flex;align-items:center;justify-content:center;gap:8px;padding:13px 20px;border-radius:14px;font-weight:700;text-decoration:none;margin:6px 8px 0 0}
.p{background:linear-gradient(135deg,#ff3b4f,#e50914);color:#fff}.g{border:1px solid #2a2f3d;background:rgba(255,255,255,.05)}
p{color:#c8ccd8}h2{font-size:19px;margin:30px 0 12px}.rel{display:grid;grid-template-columns:repeat(auto-fill,minmax(140px,1fr));gap:12px}
.rel a{text-decoration:none;background:#11131b;border:1px solid #1f2330;border-radius:12px;overflow:hidden;font-size:13px}.rel span{display:block;aspect-ratio:2/3;background:#151823 center/cover}.rel b{display:block;padding:8px;font-weight:600;line-height:1.35}
footer{color:#7d8496;font-size:13px;text-align:center;margin:36px 0 10px}footer a{color:#9aa1b2;margin:0 8px}
@media(max-width:640px){.hero{grid-template-columns:1fr}.ps{max-width:240px;margin:0 auto}h1{font-size:23px}}</style></head><body><div class="w">
<header><a class="brand" href="/"><img src="/favicon-192.png" alt="RasVibe logo" width="36" height="36">RasVibe</a><nav><a href="/movies">Movies</a><a href="/policy">About</a><a href="/RasVibe.apk">Download</a></nav></header>
<div class="crumb"><a href="/">RasVibe</a> › <a href="/movies">Movies</a> › ${esc(cat)}</div>
<div class="hero"><div class="ps" role="img" aria-label="${esc(name)} poster" ${r[4] ? `style="background-image:url('${poster}')"` : ""}></div><div>
<h1>${esc(name)}</h1><div class="meta">${esc(cat)}${r[3] ? " · " + r[3] : ""} · ${kind === "series" ? "Series" : "Movie"}</div>
<p>${esc(desc)}</p>
<a class="btn p" href="rasvibe://open?id=${encodeURIComponent(r[0])}" id="open">▶ Open in RasVibe app</a><a class="btn g" href="/RasVibe.apk">⬇ Download RasVibe APK</a>
<p style="font-size:13px;color:#7d8496">RasVibe অ্যাপে এই মুভিটি দেখতে "Open in RasVibe app" চাপুন। অ্যাপ না থাকলে আগে RasVibe APK ডাউনলোড করুন।</p>
</div></div>
${rel.length ? `<h2>More ${esc(cat)} on RasVibe</h2><div class="rel">${rel.map(x => `<a href="${pathFor(x)}"><span ${x[4] ? `style="background-image:url('${API}/poster/${encodeURIComponent(x[0])}')"` : ""}></span><b>${esc(cleanName(x[1]))}</b></a>`).join("")}</div>` : ""}
<footer><a href="/">Home</a><a href="/movies">All movies</a><a href="/policy">Policy & Privacy</a><br>© RasVibe · Streaming only in the app. No video files are hosted on this website.</footer>
</div></body></html>`;
}

function sitemap(d) {
  const urls = [];
  d.cats.forEach((c, ci) => { const n = Math.ceil(d.items.filter(r => r[2] === ci).length / PER); for (let k = 1; k <= n; k++) urls.push(`<url><loc>https://${HOST}${esc(catPath(c, k))}</loc></url>`); });
  d.items.forEach(r => urls.push(`<url><loc>https://${HOST}${esc(pathFor(r))}</loc></url>`));
  return `<?xml version="1.0" encoding="UTF-8"?>\n<urlset xmlns="http://www.sitemaps.org/schemas/sitemap/0.9">\n${urls.join("\n")}\n</urlset>\n`;
}

export default {
  async fetch(request, env) {
    const url = new URL(request.url);
    const h = url.hostname.toLowerCase();
    if ((h === HOST || h === "www." + HOST) && (url.protocol === "http:" || h !== HOST)) {
      url.protocol = "https:"; url.hostname = HOST; url.port = "";
      return Response.redirect(url.toString(), 301);
    }
    // APK লিংক: নামের বড়/ছোট হাতের অক্ষর যা-ই হোক, যে নামে ফাইল আছে সেটাই দেয়
    //   /RasVibe.apk, /RasVibe Mobile.apk         → "RasVibe Mobile.apk"
    //   /RasVibe-TV.apk, /Rasvibe TV.apk (যে কোনো case) → "RasVibe TV.apk"
    const MOBILE_APK = ["/RasVibe%20Mobile.apk", "/Rasvibe%20Mobile.apk"];
    const TV_APK = ["/RasVibe%20TV.apk", "/Rasvibe%20TV.apk"];
    const APK_MAP = { "/rasvibe.apk": MOBILE_APK, "/rasvibe mobile.apk": MOBILE_APK, "/rasvibe-tv.apk": TV_APK, "/rasvibe tv.apk": TV_APK };
    let apkKey = "";
    try { apkKey = decodeURIComponent(url.pathname).toLowerCase(); } catch (e) {}
    // Windows installer ২৫ MB-এর বেশি, তাই public repo-র Release-এ থাকে।
    // Redirect না করে Worker নিজেই ফাইলটা stream করে দেয়: ব্যবহারকারী শুধু rasvibe.xyz-এর লিংক দেখে,
    // GitHub-এর কোনো লিংক দেখা যায় না। Range (resume) সাপোর্ট আছে। পুরোনো .zip/.exe লিংকও installer দেয়।
    if (["/rasvibe windows setup.exe", "/rasvibe-windows-setup.exe", "/rasvibe windows.exe", "/rasvibe windows.zip", "/rasvibe-windows.zip", "/windows"].includes(apkKey)) {
      if (apkKey !== "/rasvibe windows setup.exe") {
        return Response.redirect(`https://${HOST}/RasVibe%20Windows%20Setup.exe`, 302);
      }
      if (request.method !== "GET" && request.method !== "HEAD") return new Response("Method not allowed", { status: 405 });
      const fwd = new Headers({ "user-agent": "RasVibe-Site" });
      const range = request.headers.get("range");
      if (range) fwd.set("range", range);
      const up = await fetch("https://github.com/shokaleralo24/RasVibe-App-All-Data/releases/download/windows/RasVibe-Windows-Setup.exe",
        { method: request.method, headers: fwd, redirect: "follow" });
      if (!up.ok && up.status !== 206) return new Response("Download is not available right now. Please try again later.", { status: 502, headers: { "content-type": "text/plain; charset=utf-8" } });
      const out = new Headers();
      for (const k of ["content-length", "content-range", "accept-ranges", "last-modified", "etag"]) { const v = up.headers.get(k); if (v) out.set(k, v); }
      out.set("content-type", "application/vnd.microsoft.portable-executable");
      out.set("content-disposition", 'attachment; filename="RasVibe Windows Setup.exe"');
      out.set("cache-control", "no-store");
      return new Response(request.method === "HEAD" ? null : up.body, { status: up.status, headers: out });
    }
    const apkList = APK_MAP[apkKey];
    if (apkList && (request.method === "GET" || request.method === "HEAD")) {
      for (const p of apkList) {
        const r = await env.ASSETS.fetch(new Request(new URL(p, url), request));
        if (r.status === 200) return r;
      }
    }
    try {
      if (url.pathname === "/sitemap-movies.xml") {
        return new Response(sitemap(await data(env, url)), { headers: { "content-type": "application/xml; charset=utf-8", "cache-control": "public, max-age=3600" } });
      }
      const cm = url.pathname.match(/^\/movies\/([a-z0-9-]+)(?:\/page\/(\d{1,4}))?\/?$/);
      if (cm) {
        const d = await data(env, url), ci = d.cats.findIndex(c => slug(c) === cm[1]), n = cm[2] ? +cm[2] : 1;
        const page = ci >= 0 ? catPage(d, ci, n) : null;
        if (page) {
          const want = catPath(d.cats[ci], n);
          if (url.pathname !== want) return Response.redirect("https://" + HOST + want, 301);
          return new Response(page, { headers: { "content-type": "text/html; charset=utf-8", "cache-control": "public, max-age=3600", "x-content-type-options": "nosniff" } });
        }
        return new Response('<!DOCTYPE html><meta charset="utf-8"><meta name="robots" content="noindex"><title>Not found – RasVibe</title><body style="background:#07080c;color:#eee;font-family:system-ui;text-align:center;padding:60px">Category not found. <a style="color:#ff3b4f" href="/movies">See all movies</a></body>', { status: 404, headers: { "content-type": "text/html; charset=utf-8" } });
      }
      const m = url.pathname.match(/^\/movie\/([A-Za-z0-9_]{1,32})(?:-[^/]*)?\/?$/);
      if (m) {
        const d = await data(env, url), i = BYID.get(m[1]);
        if (i === undefined) return new Response('<!DOCTYPE html><meta charset="utf-8"><meta name="robots" content="noindex"><title>Not found – RasVibe</title><body style="background:#07080c;color:#eee;font-family:system-ui;text-align:center;padding:60px">Movie not found. <a style="color:#ff3b4f" href="/movies">See all movies</a></body>', { status: 404, headers: { "content-type": "text/html; charset=utf-8" } });
        const want = pathFor(d.items[i]);
        if (decodeURIComponent(url.pathname) !== decodeURIComponent(want)) return Response.redirect("https://" + HOST + want, 301);
        return new Response(moviePage(d, i), { headers: { "content-type": "text/html; charset=utf-8", "cache-control": "public, max-age=3600", "x-content-type-options": "nosniff" } });
      }
    } catch (e) { /* ডাটা না পেলে সাধারণ ফাইল সার্ভ */ }
    return env.ASSETS.fetch(request);
  }
};
