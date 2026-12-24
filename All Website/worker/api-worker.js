/*
 * RasVibe API — api.rasvibe.xyz (Cloudflare Worker, এক ফাইল)
 *
 *  /movie?id=<ID>   → { id, title, year, poster }  — শুধু নাম, সাল আর পোস্টারের ঠিকানা
 *  /poster/<ID>     → মুভির পোস্টার ছবি (আমাদের ডোমেইন দিয়ে; আসল ছবির ঠিকানা লুকানো)
 *  /app             → অ্যাপ ভার্সন ও সোশ্যাল লিংক (Firebase থেকে)
 *
 * মুভি খোঁজা হয় শুধু লিস্টের প্রতিটা আইটেমের নিজস্ব "id" দিয়ে (যেমন 212402)।
 * ভিডিওর লিংক কখনো ব্রাউজারে পাঠানো হয় না।
 */

const MOVIES_JSON = "https://raw.githubusercontent.com/app501733661143-netizen/Movie-Playlist-To-json/refs/heads/main/movies.json";   // same list the app uses
const MOVIES_BACKUP_JSON = "https://raw.githubusercontent.com/shokaleralo24/RasVibe-App-All-Data/main/data/movies_backup.json";
const APP_FIREBASE = "https://rasvibe-76ab2-default-rtdb.firebaseio.com/";
const IMAGE_RELAY = "https://wsrv.nl/?url=";

/* Cloudflare Worker সরাসরি IP-ঠিকানায় (http://103.203.93.4/...) যেতে পারে না।
 * সমাধান: IP-কে স্বয়ংক্রিয়ভাবে sslip.io নামে বদলানো হয় (103.203.93.3 → 103-203-93-3.sslip.io),
 * যেটা নিজে থেকেই ওই IP-তে যায়। তাই নতুন IP এলেও DNS রেকর্ড বা কোড বদলাতে হবে না।
 * চাইলে নিজের হোস্টনেম এখানে দিতে পারেন (ঐচ্ছিক) — এটা আগে চেষ্টা করা হবে। */
const IMAGE_HOSTS = {
  "103.203.93.3": "img3.rasvibe.xyz",
  "103.203.93.4": "img.rasvibe.xyz",
  "103.203.93.6": "img6.rasvibe.xyz",
  "103.203.93.18": "img18.rasvibe.xyz",
  "103.203.93.19": "img19.rasvibe.xyz",
  "103.203.93.20": "img20.rasvibe.xyz"
};

/* যে ওয়েবসাইটগুলো এই API ব্যবহার করতে পারবে */
/* http:// দিয়ে খোলা সাইটও যেন কাজ করে (CORS মেলাতে হবে, নইলে ব্রাউজার উত্তর ফেলে দেয়) */
const ALLOWED_ORIGINS = ["https://rasvibe.xyz", "http://rasvibe.xyz", "https://www.rasvibe.xyz", "http://www.rasvibe.xyz"];

const LIST_TTL = 600;          // মুভি লিস্ট ১০ মিনিট ক্যাশ
const MOVIE_TTL = 3600;        // একটি মুভির তথ্য ১ ঘণ্টা ক্যাশ
const POSTER_TTL = 7 * 86400;  // পোস্টার ৭ দিন ক্যাশ
const VIDEO_EXT = /\.(mp4|m3u8|mkv|avi|mov|webm|ts|flv|mpd)(\?|\||#|$)/i;
const ID_RE = /^[A-Za-z0-9_-]{1,32}$/;

export default {
  async fetch(request, env, ctx) {
    const url = new URL(request.url);
    const path = url.pathname.replace(/\/+$/, "") || "/";
    const origin = request.headers.get("Origin") || "";

    if (request.method === "OPTIONS") return withCors(new Response(null, { status: 204 }), origin);
    if (request.method !== "GET" && request.method !== "HEAD") return withCors(json({ error: "method" }, 405, 0), origin);

    try {
      if (path === "/movie") return withCors(await apiMovie(url, ctx), origin);
      if (path.startsWith("/poster/")) return withCors(await poster(request, path.slice(8), ctx), origin);
      if (path === "/app") return withCors(await apiApp(), origin);
      if (path === "/") return withCors(json({ name: "RasVibe API", ok: true }, 200, 300), origin);
    } catch (e) {
      return withCors(json({ error: "server" }, 500, 0), origin);
    }
    return withCors(json({ error: "not_found" }, 404, 300), origin);
  }
};

/* ---------------- মুভি খোঁজা ---------------- */

async function findMovie(id, ctx) {
  if (!ID_RE.test(id)) return null;
  const cache = caches.default;
  const key = new Request("https://cache.rasvibe.internal/movie/" + encodeURIComponent(id));
  const hit = await cache.match(key);
  if (hit) { const v = await hit.json(); return v && v.id ? v : null; }

  let movie = null;
  for (const listUrl of [MOVIES_JSON, MOVIES_BACKUP_JSON]) {   // live list first, then the full backup snapshot
    const res = await fetch(listUrl, { cf: { cacheTtl: LIST_TTL, cacheEverything: true } });
    if (!res.ok) continue;
    movie = extract(await res.text(), id);
    if (movie) break;
  }

  ctx.waitUntil(cache.put(key, new Response(JSON.stringify(movie || {}), {
    headers: { "Content-Type": "application/json", "Cache-Control": "max-age=" + (movie ? MOVIE_TTL : 300) }
  })));
  return movie;
}

/* পুরো ৫MB লিস্ট পার্স না করে শুধু ওই আইডির আইটেমটুকু কেটে পড়া হয় (দ্রুত, কম CPU) */
function extract(text, id) {
  const re = new RegExp('"id"\\s*:\\s*"?' + id.replace(/-/g, "\\-") + '"?\\s*[,}]', "g");
  let m;
  while ((m = re.exec(text))) {
    const start = text.lastIndexOf("{", m.index);
    if (start < 0) continue;
    const end = objectEnd(text, start);
    if (end < 0) continue;
    try {
      const o = JSON.parse(text.slice(start, end + 1));
      if (String(o.id) !== id) continue;
      return { id: String(o.id), title: clean(o.title, 220), img: imageUrl(o.img || o.thumbnail || o.poster || "") };
    } catch (e) { /* পরেরটা দেখি */ }
  }
  return null;
}

function objectEnd(s, i) {
  let depth = 0, inStr = false, esc = false;
  for (; i < s.length; i++) {
    const c = s[i];
    if (inStr) { if (esc) esc = false; else if (c === "\\") esc = true; else if (c === '"') inStr = false; continue; }
    if (c === '"') inStr = true;
    else if (c === "{") depth++;
    else if (c === "}") { if (--depth === 0) return i; }
  }
  return -1;
}

function clean(v, max) {
  return String(v == null ? "" : v).replace(/[\u0000-\u001f]/g, " ").replace(/\s+/g, " ").trim().slice(0, max);
}

function imageUrl(u) {
  u = String(u || "").split("|")[0].trim();
  if (!/^https?:\/\//i.test(u) || VIDEO_EXT.test(u)) return "";
  try { return encodeURI(decodeURI(u)); } catch (e) { return ""; }
}

/* ---------------- API ---------------- */

async function apiMovie(url, ctx) {
  const id = (url.searchParams.get("id") || "").trim();
  if (!ID_RE.test(id)) return json({ error: "bad_id" }, 400, 0);
  const m = await findMovie(id, ctx);
  if (!m) return json({ error: "not_found", id }, 404, 300);
  const y = m.title.match(/\((?:19|20)\d{2}\)/);
  return json({
    id: m.id,
    title: m.title,
    year: y ? y[0].slice(1, 5) : "",
    poster: m.img ? url.origin + "/poster/" + encodeURIComponent(m.id) : ""
  }, 200, 600);
}

async function apiApp() {
  const get = (k) => fetch(APP_FIREBASE + k + ".json", { cf: { cacheTtl: 300, cacheEverything: true } })
    .then((r) => (r.ok ? r.json() : null)).catch(() => null);
  const [v, fb, tg, wa] = await Promise.all([get("app_version"), get("Facebook"), get("Telegram"), get("WhatsApp")]);
  return json({ version: clean(v, 20), facebook: httpsOnly(fb), telegram: httpsOnly(tg), whatsapp: httpsOnly(wa) }, 200, 300);
}

function httpsOnly(u) { u = typeof u === "string" ? u.trim() : ""; return /^https:\/\//i.test(u) ? u : ""; }

/* ---------------- পোস্টার ---------------- */

async function poster(request, rawId, ctx) {
  let id;
  try { id = decodeURIComponent(rawId.replace(/\.(jpe?g|webp|png)$/i, "")); } catch (e) { id = ""; }
  if (!ID_RE.test(id)) return new Response("not found", { status: 404 });

  const cache = caches.default;
  const key = new Request(new URL("/poster/" + encodeURIComponent(id), request.url).toString());
  const hit = await cache.match(key);
  if (hit) return hit;

  const m = await findMovie(id, ctx);
  if (!m || !m.img) return new Response("not found", { status: 404, headers: { "Cache-Control": "public, max-age=300" } });

  /* ১) IP-কে হোস্টনেমে বদলে সরাসরি আনা  ২) না পেলে ইমেজ রিলে (wsrv.nl অনেক সময় Worker-এর রিকোয়েস্ট ব্লক করে) */
  const tries = [];
  tries.push(...mapHost(m.img));
  tries.push(IMAGE_RELAY + encodeURIComponent(m.img) + "&w=720&output=jpg&q=80");

  const log = [];
  for (const src of tries) {
    try {
      const r = await fetch(src, {
        headers: { "User-Agent": "Mozilla/5.0 (compatible; RasVibeBot/1.0)", "Accept": "image/*" },
        cf: { cacheTtl: POSTER_TTL, cacheEverything: true }
      });
      const type = r.headers.get("Content-Type") || "";
      log.push(new URL(src).hostname + ":" + r.status + ":" + type.split(";")[0]);
      if (!r.ok || !type.startsWith("image/")) continue;
      const res = new Response(r.body, {
        headers: { "Content-Type": type, "Cache-Control": "public, max-age=" + POSTER_TTL, "X-Content-Type-Options": "nosniff" }
      });
      ctx.waitUntil(cache.put(key, res.clone()));
      return res;
    } catch (e) { log.push(new URL(src).hostname + ":error"); }
  }
  /* কোন ধাপে আটকাল তা দেখতে: curl -I https://api.rasvibe.xyz/poster/<ID> → X-Poster-Debug হেডার (আসল ছবির পথ দেখায় না) */
  return new Response("not found", { status: 404, headers: { "Cache-Control": "no-store", "X-Poster-Debug": log.join(" | ") } });
}

function mapHost(u) {
  try {
    const x = new URL(u);
    const ip = x.hostname;
    if (!/^\d+\.\d+\.\d+\.\d+$/.test(ip)) return [u];   // সাধারণ ডোমেইন → সরাসরি
    const out = [];
    if (IMAGE_HOSTS[ip]) { x.hostname = IMAGE_HOSTS[ip]; out.push(x.toString()); }
    x.hostname = ip.replace(/\./g, "-") + ".sslip.io";
    out.push(x.toString());
    return out;
  } catch (e) { return []; }
}

/* ---------------- হেল্পার ---------------- */

/* rasvibe.xyz আর এর যেকোনো সাবডোমেইন (movie., apk., www. ইত্যাদি) অনুমতি পায় */
function isAllowedOrigin(origin) {
  return ALLOWED_ORIGINS.includes(origin) || /^https?:\/\/([a-z0-9-]+\.)*rasvibe\.xyz$/i.test(origin);
}

function withCors(res, origin) {
  const h = new Headers(res.headers);
  h.set("Access-Control-Allow-Origin", isAllowedOrigin(origin) ? origin : ALLOWED_ORIGINS[0]);
  h.set("Access-Control-Allow-Methods", "GET, HEAD, OPTIONS");
  h.set("Vary", "Origin");
  return new Response(res.body, { status: res.status, headers: h });
}

function json(obj, status, maxAge) {
  return new Response(JSON.stringify(obj), {
    status,
    headers: {
      "Content-Type": "application/json; charset=utf-8",
      "Cache-Control": maxAge ? "public, max-age=" + maxAge : "no-store",
      "X-Content-Type-Options": "nosniff"
    }
  });
}
