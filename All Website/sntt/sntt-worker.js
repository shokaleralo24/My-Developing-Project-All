import { ABOUT_HTML, PRIVACY_HTML } from "./info-pages.js";
// RasVibe SNTT web (sntt.rasvibe.xyz) — অ্যাপের SNTT অংশের PC/মোবাইল ওয়েব সংস্করণ।
// সব পেজ ও ডাটা এই private repo-র "app-data/" ফোল্ডার থেকে আসে (Worker-এর সাথে deploy হয়)।
// app-data/-এ কোনো ফাইল বদলে commit দিলে GitHub Actions নিজে থেকেই সাইট আপডেট করে।
// ডেস্কটপে বাম পাশে মেনুসহ shell, মোবাইলে উপরে ছোট বার + ☰ মেনু; ভেতরের পেজ অ্যাপের মতোই।

// পুরনো ফাইলের ভেতরে থাকা GitHub লিংক (অ্যাপের জন্য) — ওয়েবে এগুলো নিজের /data/ থেকে দেওয়া হয়
const OLD_RAW = "https://raw.githubusercontent.com/shokaleralo24/RasVibe-App-All-Data/main/";
const LIST_FILE = "SNTT JSON DOWNLOAD.json";
const HOME_FILE = "SNTT HOME UI.html";
const SHIP_TEMPLATE = "Ship Calibration.html";
const ALL_TANK_PAGE = "All Tank Calibration.html";
const ALL_TANK_DATA = "SNTT All Tank";

const BASE_HEADERS = {
  "x-content-type-options": "nosniff",
  "x-robots-tag": "noindex, nofollow",
  "x-frame-options": "SAMEORIGIN",
  "referrer-policy": "strict-origin-when-cross-origin",
};

let ENV = null;

async function raw(file) {
  if (!ENV || !ENV.ASSETS) throw new Error("ASSETS binding নেই");
  const r = await ENV.ASSETS.fetch(new Request("https://assets.local/" + encodeURIComponent(file)));
  if (!r.ok) throw new Error("ফাইল পাওয়া যায়নি (" + file + ")");
  return r.text();
}

// লিংক যেখানেরই হোক, শুধু ফাইলের নামটা নিই (app-data/ থেকে পড়া হবে)
function fileOf(link) {
  if (typeof link !== "string") return null;
  const m = link.match(/\/main\/([^/?#]+)$/);
  if (!m) return null;
  try { return decodeURIComponent(m[1]); } catch (e) { return null; }
}

function localizeLinks(html) {
  return html.split(OLD_RAW).join("/data/");
}

// download list → [{name, file}], শুধু এই repo-র ফাইল
async function getList() {
  const arr = JSON.parse(await raw(LIST_FILE));
  return arr.map((x) => ({ name: String(x["TinyDB Name"] || "").trim(), file: fileOf(x["File Link"]) })).filter((x) => x.name && x.file);
}

// home পেজ থেকে টুল ও জাহাজের তালিকা (মেনুর জন্য)
function parseNav(home) {
  const tools = [];
  const reT = /name:\s*"([^"]+)",\s*label:\s*"([^"]*)",\s*tag:\s*"([^"]+)"/g;
  let m;
  while ((m = reT.exec(home))) tools.push({ name: m[1], label: m[2], tag: m[3] });
  const ships = [];
  const reS = /\["([^"]+)",\s*([\d.]+),\s*"https:\/\/raw\.githubusercontent\.com[^"]*"\]/g;
  while ((m = reS.exec(home))) ships.push({ name: m[1], c: Number(m[2]) });
  return { tools, ships };
}

function scriptJson(v) {
  return JSON.stringify(v).replace(/</g, "\\u003c").replace(/\u2028/g, "\\u2028").replace(/\u2029/g, "\\u2029");
}

function inject(html, pageType, data) {
  html = localizeLinks(html);
  const tag =
    `<script>window.__SNTT_PAGE=${scriptJson(pageType)};window.__SNTT_DATA=${scriptJson(data || {})};</script>` +
    `<script src="/sntt-web.js"></script><link rel="stylesheet" href="/sntt-web.css">` +
    `<link rel="icon" href="https://rasvibe.xyz/favicon.ico">`;
  if (/<head[^>]*>/i.test(html)) return html.replace(/<head[^>]*>/i, (h) => h + tag);
  return tag + html;
}

function htmlResp(body, status) {
  return new Response(body, {
    status: status || 200,
    headers: { ...BASE_HEADERS, "content-type": "text/html; charset=utf-8", "cache-control": "private, max-age=60" },
  });
}

function errPage(msg, status) {
  return htmlResp(`<!doctype html><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1"><title>SNTT</title>
<body style="font-family:system-ui;background:#0b1220;color:#e5e7eb;display:grid;place-items:center;min-height:90vh;margin:0">
<div style="text-align:center;padding:20px"><h2>পেজটি খোলা যায়নি</h2><p style="color:#9ca3af">${msg.replace(/</g, "&lt;")}</p>
<a href="/home" target="_self" style="color:#38bdf8">SNTT Home</a></div></body>`, status || 502);
}

async function pageNeedsAllTank(html) {
  return html.includes("'" + ALL_TANK_DATA + "'") || html.includes("TINYDB_TANK_TAG");
}

async function serveTool(file) {
  const list = await getList();
  const entry = list.find((x) => x.file === file) || list.find((x) => x.name === file);
  if (!entry) return errPage("এই টুলটি তালিকায় নেই: " + file, 404);
  const text = await raw(entry.file);
  if (!/\.html?$/i.test(entry.file)) {
    const type = /\.json$/i.test(entry.file) ? "application/json" : "text/plain";
    return new Response(text, { headers: { ...BASE_HEADERS, "content-type": type + "; charset=utf-8", "cache-control": "private, max-age=60" } });
  }
  const data = {};
  if (await pageNeedsAllTank(text)) {
    const at = list.find((x) => x.name === ALL_TANK_DATA);
    if (at) data[ALL_TANK_DATA] = await raw(at.file);
  }
  return htmlResp(inject(text, "tool", data));
}

// /data/<ফাইল> — শুধু SNTT তালিকার ডাটা ফাইল (json/txt), অন্য কিছু নয়
async function serveData(file) {
  const list = await getList();
  const entry = list.find((x) => x.file === file && /\.(json|txt)$/i.test(x.file));
  if (!entry) return new Response("Not found", { status: 404, headers: BASE_HEADERS });
  const type = /\.json$/i.test(entry.file) ? "application/json" : "text/plain";
  return new Response(await raw(entry.file), { headers: { ...BASE_HEADERS, "content-type": type + "; charset=utf-8", "cache-control": "private, max-age=60" } });
}

async function serveShip(url) {
  const name = (url.searchParams.get("name") || "").trim();
  if (name.toLowerCase() === ALL_TANK_DATA.toLowerCase()) {
    return Response.redirect(url.origin + "/tool/" + encodeURIComponent(ALL_TANK_PAGE), 302);
  }
  const list = await getList();
  const entry = list.find((x) => x.name === name && !/\.html?$/i.test(x.file));
  if (!entry) return errPage("এই জাহাজের ডাটা পাওয়া যায়নি: " + name, 404);
  let c = parseInt(url.searchParams.get("c") || "", 10);
  if (!Number.isFinite(c) || c < 1 || c > 40) {
    const nav = parseNav(await raw(HOME_FILE));
    const s = nav.ships.find((x) => x.name === name);
    c = s ? Math.trunc(s.c) : 8;
  }
  const [tpl, shipData] = await Promise.all([raw(SHIP_TEMPLATE), raw(entry.file)]);
  try { JSON.parse(shipData); } catch (e) { return errPage("জাহাজের ডাটা ফাইলটি ঠিক নেই: " + name, 502); }
  const html = tpl
    .split("?Ship Name?").join(name)
    .split("...Total Tank...").join(String(c))
    .replace("const TANK_COUNT = 8;", "const TANK_COUNT = " + c + ";")
    .replace("/*PUT_JSON_STRING_HERE*/", shipData.replace(/<\/script/gi, "<\\/script"));
  const data = {};
  data[name] = shipData;
  return htmlResp(inject(html, "ship", data));
}

// অফলাইনে রাখার জন্য সব পেজ ও ডাটার তালিকা (service worker এটা দেখে সব নামিয়ে রাখে)
async function precacheList() {
  const [list, home] = await Promise.all([getList(), raw(HOME_FILE)]);
  const nav = parseNav(home);
  const urls = ["/", "/home", "/nav.json", "/sntt-web.js", "/sntt-web.css"];
  nav.tools.forEach((t) => urls.push("/tool/" + encodeURIComponent(t.tag)));
  urls.push("/tool/" + encodeURIComponent(ALL_TANK_PAGE));
  nav.ships.forEach((x) => {
    if (/^sntt all tank$/i.test(x.name) || /version code/i.test(x.name)) return;
    urls.push("/ship?name=" + encodeURIComponent(x.name) + "&c=" + Math.trunc(x.c));
  });
  list.forEach((x) => { if (/\.(json|txt)$/i.test(x.file) && x.file !== LIST_FILE) urls.push("/data/" + encodeURIComponent(x.file)); });
  return [...new Set(urls)];
}

// একই কনটেন্ট হলে 304 — অফলাইন কপি আপডেটের সময় পুরো ফাইল আবার নামাতে হয় না
async function withEtag(request, res) {
  const type = res.headers.get("content-type") || "";
  if (res.status !== 200 || !/text|json|javascript/.test(type)) return res;
  const body = await res.text();
  const d = await crypto.subtle.digest("SHA-1", new TextEncoder().encode(body));
  const etag = '"' + [...new Uint8Array(d)].map((b) => b.toString(16).padStart(2, "0")).join("") + '"';
  const h = new Headers(res.headers);
  h.set("etag", etag);
  const inm = request.headers.get("if-none-match");
  if (inm && inm.split(/\s*,\s*/).some((x) => x.replace(/^W\//, "") === etag)) return new Response(null, { status: 304, headers: h });
  return new Response(request.method === "HEAD" ? null : body, { status: 200, headers: h });
}


// ---------- লগইন ও Admin Panel ----------
// সাইটের সব পেজ ও ডাটা দেখতে লগইন লাগে। মূল Admin-এর নাম ও পাসওয়ার্ড Cloudflare-এ এই Worker-এর
// variable/secret হিসেবে থাকে — প্রতি ইউজারের জন্য একটা, মান "ইউজারনেম:পাসওয়ার্ড":
//   SNTT_USER_<যেকোনো নাম>  = rahim:pass1234   → সাধারণ ইউজার
//   SNTT_ADMIN_<যেকোনো নাম> = shakil:pass1234  → Admin (Admin Panel দেখতে পায়)
// (পুরনো SNTT_ADMIN_USER + SNTT_ADMIN_PASSWORD জোড়াও Admin হিসেবে কাজ করে)
// Admin Panel থেকে অন্য ইউজার বানানো/বন্ধ/মুছা যায়; ইউজার ও সেশন D1 ডাটাবেসে (binding: DB) থাকে।
const SESSION_COOKIE = "__Host-sntt_session";
const SESSION_DAYS = 30;
const PBKDF2_ITER = 10000;
const FAIL_LIMIT = 10, FAIL_WINDOW = 15 * 60 * 1000;
const USERNAME_RE = /^[a-z0-9._-]{3,32}$/;
const NO_STORE = { "cache-control": "no-store", "x-robots-tag": "noindex, nofollow" };
let SCHEMA_READY = false;

const enc = (s) => new TextEncoder().encode(s);
const hex = (buf) => [...new Uint8Array(buf)].map((b) => b.toString(16).padStart(2, "0")).join("");
async function sha256(s) { return hex(await crypto.subtle.digest("SHA-256", enc(s))); }
function randHex(n) { const a = new Uint8Array(n); crypto.getRandomValues(a); return hex(a); }
function sameHex(a, b) {
  a = String(a || ""); b = String(b || "");
  let d = a.length ^ b.length;
  for (let i = 0; i < Math.max(a.length, b.length); i++) d |= (a.charCodeAt(i) || 0) ^ (b.charCodeAt(i) || 0);
  return d === 0;
}
async function pbkdf2(pass, salt, iter) {
  const key = await crypto.subtle.importKey("raw", enc(pass), "PBKDF2", false, ["deriveBits"]);
  return hex(await crypto.subtle.deriveBits({ name: "PBKDF2", hash: "SHA-256", salt: enc(salt), iterations: iter }, key, 256));
}
async function makeHash(pass) { const salt = randHex(16); return "pbkdf2$" + PBKDF2_ITER + "$" + salt + "$" + (await pbkdf2(pass, salt, PBKDF2_ITER)); }
async function checkHash(pass, stored) {
  const p = String(stored || "").split("$");
  if (p.length !== 4 || p[0] !== "pbkdf2") return false;
  return sameHex(await pbkdf2(pass, p[2], parseInt(p[1], 10)), p[3]);
}

function db() {
  if (!ENV || !ENV.DB) throw new Error("ডাটাবেস (DB binding) নেই");
  return ENV.DB;
}
async function ensureSchema() {
  if (SCHEMA_READY) return;
  await db().batch([
    db().prepare("CREATE TABLE IF NOT EXISTS sntt_users (username TEXT PRIMARY KEY, name TEXT, hash TEXT NOT NULL, role TEXT NOT NULL DEFAULT 'user', active INTEGER NOT NULL DEFAULT 1, created INTEGER NOT NULL, last_login INTEGER)"),
    db().prepare("CREATE TABLE IF NOT EXISTS sntt_sessions (token_hash TEXT PRIMARY KEY, username TEXT NOT NULL, owner INTEGER NOT NULL DEFAULT 0, ver TEXT NOT NULL, created INTEGER NOT NULL, expires INTEGER NOT NULL, ip TEXT, ua TEXT)"),
    db().prepare("CREATE INDEX IF NOT EXISTS idx_sntt_sessions_user ON sntt_sessions(username)"),
    db().prepare("CREATE TABLE IF NOT EXISTS sntt_login_fail (ip TEXT PRIMARY KEY, count INTEGER NOT NULL, window_start INTEGER NOT NULL)"),
    db().prepare("CREATE TABLE IF NOT EXISTS sntt_userdata (username TEXT NOT NULL, k TEXT NOT NULL, v TEXT NOT NULL, t INTEGER NOT NULL, PRIMARY KEY (username, k))"),
    db().prepare("CREATE TABLE IF NOT EXISTS sntt_shared (id TEXT PRIMARY KEY, v TEXT NOT NULL, t INTEGER NOT NULL, who TEXT, created INTEGER NOT NULL)"),
  ]);
  SCHEMA_READY = true;
}

// Cloudflare variable থেকে ইউজার তালিকা: { users: {username: {password, role, key}}, bad: [ভুল variable-এর নাম] }
function envUsers() {
  const users = {}, bad = [];
  const add = (key, username, password, role) => {
    username = String(username || "").trim().toLowerCase(); password = String(password || "");
    if (!USERNAME_RE.test(username) || password.length < 8 || password.length > 200 || users[username]) { bad.push(key); return; }
    users[username] = { password, role, key };
  };
  for (const key of Object.keys(ENV || {}).sort()) {
    if (key === "SNTT_ADMIN_USER" || key === "SNTT_ADMIN_PASSWORD") continue;
    const m = key.match(/^SNTT_(USER|ADMIN)_/);
    if (!m) continue;
    const v = String(ENV[key] || "").trim(), i = v.indexOf(":");
    if (i < 1) { bad.push(key); continue; }
    add(key, v.slice(0, i), v.slice(i + 1), m[1] === "ADMIN" ? "admin" : "user");
  }
  if (ENV && ENV.SNTT_ADMIN_USER && ENV.SNTT_ADMIN_PASSWORD) add("SNTT_ADMIN_USER", ENV.SNTT_ADMIN_USER, ENV.SNTT_ADMIN_PASSWORD, "admin");
  return { users, bad };
}
function envUser(username) { return envUsers().users[username] || null; }
function ownerConfigured() { return Object.keys(envUsers().users).length > 0; }
async function envVer(username, u) { return (await sha256("env:" + username + ":" + u.role + ":" + u.password)).slice(0, 24); }
async function userVer(hash) { return (await sha256("user:" + hash)).slice(0, 24); }

function getCookie(request, name) {
  const c = request.headers.get("cookie") || "";
  for (const part of c.split(/;\s*/)) { const i = part.indexOf("="); if (i > 0 && part.slice(0, i) === name) return part.slice(i + 1); }
  return "";
}
function sessionCookie(token, maxAge) {
  return SESSION_COOKIE + "=" + token + "; Path=/; Max-Age=" + maxAge + "; HttpOnly; Secure; SameSite=Lax";
}

// বর্তমান লগইন করা ইউজার, না থাকলে null
async function getSession(request) {
  const token = getCookie(request, SESSION_COOKIE);
  if (!/^[0-9a-f]{64}$/.test(token)) return null;
  await ensureSchema();
  const th = await sha256(token);
  const s = await db().prepare(
    "SELECT s.username, s.owner, s.ver, s.expires, u.name, u.role, u.active, u.hash FROM sntt_sessions s LEFT JOIN sntt_users u ON u.username = s.username AND s.owner = 0 WHERE s.token_hash = ?1"
  ).bind(th).first();
  if (!s || s.expires < Date.now()) return null;
  if (s.owner) {
    const eu = envUser(s.username);
    if (!eu || s.ver !== (await envVer(s.username, eu))) return null;
    return { username: s.username, name: s.username, role: eu.role, owner: true, th };
  }
  if (!s.hash || !s.active || s.ver !== (await userVer(s.hash))) return null;
  return { username: s.username, name: s.name || s.username, role: s.role === "admin" ? "admin" : "user", owner: false, th };
}

function json(obj, status, extra) {
  return new Response(JSON.stringify(obj), { status: status || 200, headers: { ...BASE_HEADERS, ...NO_STORE, "content-type": "application/json; charset=utf-8", ...(extra || {}) } });
}
async function readJson(request) {
  try { const b = await request.json(); return b && typeof b === "object" ? b : {}; } catch (e) { return {}; }
}
// অন্য সাইট থেকে ফর্ম পাঠিয়ে কিছু বদলানো ঠেকাতে: POST শুধু এই সাইট থেকেই
function sameOrigin(request, url) {
  const o = request.headers.get("origin");
  return !o || o === url.origin;
}
function clientIp(request) { return request.headers.get("cf-connecting-ip") || "0.0.0.0"; }

async function tooManyFails(ip) {
  const row = await db().prepare("SELECT count, window_start FROM sntt_login_fail WHERE ip = ?1").bind(ip).first();
  return !!(row && Date.now() - row.window_start < FAIL_WINDOW && row.count >= FAIL_LIMIT);
}
async function addFail(ip) {
  const now = Date.now();
  await db().prepare(
    "INSERT INTO sntt_login_fail (ip, count, window_start) VALUES (?1, 1, ?2) ON CONFLICT(ip) DO UPDATE SET count = CASE WHEN ?2 - window_start > ?3 THEN 1 ELSE count + 1 END, window_start = CASE WHEN ?2 - window_start > ?3 THEN ?2 ELSE window_start END"
  ).bind(ip, now, FAIL_WINDOW).run();
}

async function apiLogin(request) {
  await ensureSchema();
  const ip = clientIp(request);
  if (await tooManyFails(ip)) return json({ error: "অনেকবার ভুল পাসওয়ার্ড দেওয়া হয়েছে। ১৫ মিনিট পরে আবার চেষ্টা করুন।" }, 429, { "retry-after": "900" });
  const b = await readJson(request);
  const username = String(b.username || "").trim().toLowerCase();
  const password = String(b.password || "");
  if (!username || !password || password.length > 200) return json({ error: "ইউজারনেম ও পাসওয়ার্ড দিন।" }, 400);
  let who = null;
  const eu = envUser(username);
  if (eu) {
    const ok = sameHex(await sha256("p:" + password), await sha256("p:" + eu.password));
    if (ok) who = { username, owner: 1, ver: await envVer(username, eu) };
  } else {
    const u = await db().prepare("SELECT username, hash, active FROM sntt_users WHERE username = ?1").bind(username).first();
    if (u && (await checkHash(password, u.hash))) {
      if (!u.active) return json({ error: "এই অ্যাকাউন্টটি বন্ধ করা আছে। Admin-এর সাথে যোগাযোগ করুন।" }, 403);
      who = { username, owner: 0, ver: await userVer(u.hash) };
    } else if (!u) {
      await pbkdf2(password, "dummy-salt", PBKDF2_ITER); // ইউজার না থাকলেও একই সময় লাগে
    }
  }
  if (!who && !ownerConfigured()) {
    const any = await db().prepare("SELECT 1 FROM sntt_users LIMIT 1").first();
    if (!any) return json({ error: "লগইন এখনো চালু হয়নি: Cloudflare-এ SNTT_ADMIN_1 নামে variable যোগ করুন, মান: ইউজারনেম:পাসওয়ার্ড" }, 503);
  }
  if (!who) { await addFail(ip); return json({ error: "ইউজারনেম বা পাসওয়ার্ড ভুল।" }, 401); }
  const token = randHex(32), now = Date.now();
  const stmts = [
    db().prepare("INSERT INTO sntt_sessions (token_hash, username, owner, ver, created, expires, ip, ua) VALUES (?1, ?2, ?3, ?4, ?5, ?6, ?7, ?8)")
      .bind(await sha256(token), who.username, who.owner, who.ver, now, now + SESSION_DAYS * 86400000, ip, (request.headers.get("user-agent") || "").slice(0, 200)),
    db().prepare("DELETE FROM sntt_login_fail WHERE ip = ?1").bind(ip),
    db().prepare("DELETE FROM sntt_sessions WHERE expires < ?1").bind(now),
  ];
  if (!who.owner) stmts.push(db().prepare("UPDATE sntt_users SET last_login = ?1 WHERE username = ?2").bind(now, who.username));
  await db().batch(stmts);
  return json({ ok: true }, 200, { "set-cookie": sessionCookie(token, SESSION_DAYS * 86400) });
}

async function apiLogout(request, sess) {
  if (sess) await db().prepare("DELETE FROM sntt_sessions WHERE token_hash = ?1").bind(sess.th).run();
  return json({ ok: true }, 200, { "set-cookie": sessionCookie("", 0), "clear-site-data": '"cache", "storage"' });
}

async function apiAdmin(request, url, sess) {
  const p = url.pathname;
  if (p === "/api/admin/users" && request.method === "GET") {
    const r = await db().prepare(
      "SELECT u.username, u.name, u.role, u.active, u.created, u.last_login, (SELECT COUNT(*) FROM sntt_sessions s WHERE s.username = u.username AND s.owner = 0 AND s.expires > ?1) AS sessions FROM sntt_users u ORDER BY u.created DESC"
    ).bind(Date.now()).all();
    const e = envUsers(), now = Date.now();
    const cnt = await db().prepare("SELECT username, COUNT(*) AS n FROM sntt_sessions WHERE owner = 1 AND expires > ?1 GROUP BY username").bind(now).all();
    const live = {}; (cnt.results || []).forEach((x) => { live[x.username] = x.n; });
    const envList = Object.keys(e.users).map((u) => ({ username: u, role: e.users[u].role, key: e.users[u].key, sessions: live[u] || 0 }));
    return json({ env: envList, bad: e.bad, users: r.results || [] });
  }
  if (request.method !== "POST") return json({ error: "Method not allowed" }, 405);
  const b = await readJson(request);
  const username = String(b.username || "").trim().toLowerCase();
  if (!USERNAME_RE.test(username)) return json({ error: "ইউজারনেম ৩–৩২ অক্ষরের হবে: ছোট হাতের a-z, 0-9, . _ -" }, 400);
  if (envUser(username)) return json({ error: "এই ইউজারনেম Cloudflare variable-এ আছে; সেটা Cloudflare থেকেই বদলান।" }, 400);
  const name = String(b.name || "").trim().slice(0, 60);
  const role = b.role === "admin" ? "admin" : "user";
  const password = b.password == null ? "" : String(b.password);
  if (password && (password.length < 8 || password.length > 200)) return json({ error: "পাসওয়ার্ড কমপক্ষে ৮ অক্ষরের দিন।" }, 400);

  if (p === "/api/admin/users/create") {
    if (!password) return json({ error: "পাসওয়ার্ড দিন (কমপক্ষে ৮ অক্ষর)।" }, 400);
    const exists = await db().prepare("SELECT 1 FROM sntt_users WHERE username = ?1").bind(username).first();
    if (exists) return json({ error: "এই ইউজারনেম আগেই আছে।" }, 409);
    await db().prepare("INSERT INTO sntt_users (username, name, hash, role, active, created) VALUES (?1, ?2, ?3, ?4, 1, ?5)")
      .bind(username, name || username, await makeHash(password), role, Date.now()).run();
    return json({ ok: true });
  }
  const u = await db().prepare("SELECT username FROM sntt_users WHERE username = ?1").bind(username).first();
  if (!u) return json({ error: "ইউজার পাওয়া যায়নি।" }, 404);
  if (p === "/api/admin/users/update") {
    const sets = [], vals = [];
    if (b.name != null) { sets.push("name = ?"); vals.push(name || username); }
    if (b.role != null) { if (username === sess.username && role !== "admin") return json({ error: "নিজের Admin অধিকার নিজে সরানো যাবে না।" }, 400); sets.push("role = ?"); vals.push(role); }
    if (b.active != null) { if (username === sess.username && !b.active) return json({ error: "নিজের অ্যাকাউন্ট নিজে বন্ধ করা যাবে না।" }, 400); sets.push("active = ?"); vals.push(b.active ? 1 : 0); }
    if (password) { sets.push("hash = ?"); vals.push(await makeHash(password)); }
    if (!sets.length) return json({ error: "কিছু বদলানো হয়নি।" }, 400);
    vals.push(username);
    const stmts = [db().prepare("UPDATE sntt_users SET " + sets.join(", ") + " WHERE username = ?").bind(...vals)];
    if (password || b.active === false || b.active === 0) stmts.push(db().prepare("DELETE FROM sntt_sessions WHERE username = ?1 AND owner = 0").bind(username));
    await db().batch(stmts);
    return json({ ok: true });
  }
  if (p === "/api/admin/users/logout") {
    await db().prepare("DELETE FROM sntt_sessions WHERE username = ?1 AND owner = 0").bind(username).run();
    return json({ ok: true });
  }
  if (p === "/api/admin/users/delete") {
    if (username === sess.username) return json({ error: "নিজের অ্যাকাউন্ট নিজে মুছা যাবে না।" }, 400);
    await db().batch([
      db().prepare("DELETE FROM sntt_sessions WHERE username = ?1 AND owner = 0").bind(username),
      db().prepare("DELETE FROM sntt_users WHERE username = ?1").bind(username),
      db().prepare("DELETE FROM sntt_userdata WHERE username = ?1").bind(username),
    ]);
    return json({ ok: true });
  }
  return json({ error: "Not found" }, 404);
}

// প্রতিটি ইউজারের নিজের সেভ করা ডাটা (যেমন Vessel Form T + Delivery Challan) — ইউজারনেম অনুযায়ী আলাদা
const UD_KEY_RE = /^[A-Za-z0-9._:-]{1,64}$/;
const UD_MAX = 1800000;
async function apiUserData(request, url, sess) {
  if (request.method === "GET") {
    const k = url.searchParams.get("k") || "";
    if (!UD_KEY_RE.test(k)) return json({ error: "bad key" }, 400);
    const r = await db().prepare("SELECT v, t FROM sntt_userdata WHERE username = ?1 AND k = ?2").bind(sess.username, k).first();
    return json(r ? { k, v: r.v, t: r.t } : { k, v: null, t: 0 });
  }
  if (request.method !== "POST") return json({ error: "Method not allowed" }, 405);
  const b = await readJson(request);
  const k = String(b.k || "");
  if (!UD_KEY_RE.test(k)) return json({ error: "bad key" }, 400);
  if (typeof b.v !== "string" || b.v.length > UD_MAX) return json({ error: "ডাটা খুব বড়" }, 413);
  const now = Date.now();
  let t = Math.floor(Number(b.t));
  if (!Number.isFinite(t) || t <= 0 || t > now + 60000) t = now;
  await db().prepare("INSERT INTO sntt_userdata (username, k, v, t) VALUES (?1, ?2, ?3, ?4) ON CONFLICT(username, k) DO UPDATE SET v = excluded.v, t = excluded.t WHERE excluded.t >= sntt_userdata.t")
    .bind(sess.username, k, b.v, t).run();
  return json({ ok: true, t });
}

// অফিস: Admin-এর যোগ করা "সবার জন্য" sheet — সবাই পড়তে পারে, শুধু Admin লিখতে/মুছতে পারে
const SH_ID_RE = /^[A-Za-z0-9_-]{1,40}$/;
const SH_MAX = 1800000;
async function apiShared(request, url, sess) {
  if (request.method === "GET") {
    const r = await db().prepare("SELECT id, v, t, who FROM sntt_shared ORDER BY created").all();
    return json({ items: (r && r.results) || [] });
  }
  if (request.method !== "POST") return json({ error: "Method not allowed" }, 405);
  if (sess.role !== "admin") return json({ error: "শুধু Admin সবার জন্য sheet রাখতে পারেন" }, 403);
  const b = await readJson(request);
  const id = String(b.id || "");
  if (!SH_ID_RE.test(id)) return json({ error: "bad id" }, 400);
  if (b.del) { await db().prepare("DELETE FROM sntt_shared WHERE id = ?1").bind(id).run(); return json({ ok: true }); }
  if (typeof b.v !== "string" || b.v.length > SH_MAX) return json({ error: "Sheet খুব বড় — ছবি ছোট করুন" }, 413);
  const now = Date.now();
  await db().prepare("INSERT INTO sntt_shared (id, v, t, who, created) VALUES (?1, ?2, ?3, ?4, ?3) ON CONFLICT(id) DO UPDATE SET v = excluded.v, t = excluded.t, who = excluded.who")
    .bind(id, b.v, now, sess.username).run();
  return json({ ok: true, t: now });
}

// লগইন ছাড়া কেউ ঢুকলে: মূল পেজে লগইন কার্ড, ভেতরের পেজ থেকে মূল পেজে ফেরত, ডাটা 401
function needLogin(request, url) {
  const p = url.pathname;
  if (p === "/" || p === "/index.html") return new Response(LOGIN_HTML, { headers: { ...BASE_HEADERS, ...NO_STORE, "content-type": "text/html; charset=utf-8" } });
  const accept = request.headers.get("accept") || "";
  if (request.headers.get("sec-fetch-dest") === "iframe" || request.headers.get("sec-fetch-mode") === "navigate" || accept.includes("text/html")) {
    return new Response('<!doctype html><meta charset="utf-8"><title>SNTT</title><script>try{top.location.replace("/")}catch(e){location.replace("/")}</script><a href="/" target="_top">লগইন করুন</a>',
      { status: 401, headers: { ...BASE_HEADERS, ...NO_STORE, "content-type": "text/html; charset=utf-8" } });
  }
  return json({ error: "login required" }, 401);
}

const LOGIN_HTML = String.raw`<!doctype html><html lang="bn"><head><meta charset="utf-8">
<meta name="viewport" content="width=device-width,initial-scale=1,viewport-fit=cover">
<meta name="robots" content="noindex,nofollow">
<title>লগইন — SNTT</title><meta name="theme-color" content="#0f2744">
<link rel="icon" href="https://rasvibe.xyz/favicon.ico">
<style>
*{box-sizing:border-box}html,body{margin:0;min-height:100%}
body{font-family:system-ui,-apple-system,"Segoe UI","Noto Sans Bengali",sans-serif;color:#e5e7eb;min-height:100vh;display:flex;align-items:center;justify-content:center;padding:20px;
background:radial-gradient(1000px 600px at 15% 0%,#1d3b66 0%,transparent 60%),radial-gradient(900px 600px at 100% 100%,#13294b 0%,transparent 55%),#0b1220}
.card{width:100%;max-width:400px;background:rgba(15,23,42,.88);border:1px solid rgba(148,163,184,.18);border-radius:18px;padding:28px 26px 22px;box-shadow:0 24px 60px rgba(0,0,0,.45)}
.logo{display:block;width:132px;height:auto;margin:0 auto 16px;padding:0;border-radius:14px;background:#fff;box-shadow:0 8px 22px rgba(0,0,0,.35)}
h1{font-size:22px;margin:0;text-align:center;letter-spacing:2px;color:#fff}
.sub{font-size:12.5px;color:#94a3b8;text-align:center;margin:6px 0 22px;line-height:1.5}
label{display:block;font-size:13px;font-weight:700;color:#cbd5e1;margin:0 0 6px}
.f{margin-bottom:14px;position:relative}
input{width:100%;height:46px;border-radius:11px;border:1px solid rgba(148,163,184,.3);background:#0b1220;color:#f8fafc;font-size:15px;padding:0 14px;outline:none}
input:focus{border-color:#3b82f6;box-shadow:0 0 0 3px rgba(59,130,246,.3)}
.pw input{padding-right:64px}
.eye{position:absolute;right:6px;bottom:6px;height:34px;padding:0 10px;border:0;border-radius:8px;background:rgba(148,163,184,.14);color:#cbd5e1;font-size:12px;font-weight:700;cursor:pointer}
button.go{width:100%;height:48px;border:0;border-radius:11px;background:linear-gradient(135deg,#2563eb,#1d4ed8);color:#fff;font-size:16px;font-weight:800;cursor:pointer;margin-top:6px}
button.go:disabled{opacity:.6;cursor:wait}
button:focus-visible,input:focus-visible{outline:3px solid #facc15;outline-offset:1px}
.err{display:none;margin:0 0 12px;padding:10px 12px;border-radius:10px;background:rgba(220,38,38,.14);border:1px solid rgba(248,113,113,.4);color:#fecaca;font-size:13.5px}
.err.on{display:block}
.foot{text-align:center;font-size:11.5px;color:#64748b;margin-top:18px}
.foot a{color:#38bdf8;text-decoration:none}
</style></head><body>
<form class="card" id="f" autocomplete="on" novalidate>
  <img class="logo" src="data:image/jpeg;base64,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" alt="Summit">
  <h1>SNTT</h1>
  <div class="sub">Summit Oil &amp; Shipping Company Limited<br>Madanganj Tank Terminal · শুধু অনুমোদিত ব্যবহারকারীদের জন্য</div>
  <div class="err" id="err" role="alert"></div>
  <div class="f"><label for="u">ইউজারনেম</label><input id="u" name="username" autocomplete="username" autocapitalize="none" spellcheck="false" required></div>
  <div class="f pw"><label for="p">পাসওয়ার্ড</label><input id="p" name="password" type="password" autocomplete="current-password" required><button type="button" class="eye" id="eye" aria-label="পাসওয়ার্ড দেখুন">দেখুন</button></div>
  <button class="go" id="go" type="submit">লগইন</button>
  <div class="foot">অ্যাকাউন্ট দরকার হলে Admin-এর সাথে যোগাযোগ করুন · Powered by <a href="https://rasvibe.xyz" target="_blank" rel="noopener">RasVibe</a></div>
</form>
<script>
(function(){
  var f = document.getElementById("f"), u = document.getElementById("u"), p = document.getElementById("p"), err = document.getElementById("err"), go = document.getElementById("go"), eye = document.getElementById("eye");
  function show(m){ err.textContent = m; err.className = "err on"; }
  eye.onclick = function(){ var t = p.type === "password"; p.type = t ? "text" : "password"; eye.textContent = t ? "লুকান" : "দেখুন"; p.focus(); };
  setTimeout(function(){ u.focus(); }, 50);
  f.addEventListener("submit", function(e){
    e.preventDefault(); err.className = "err";
    if (!u.value.trim() || !p.value) { show("ইউজারনেম ও পাসওয়ার্ড দিন।"); return; }
    go.disabled = true; go.textContent = "অপেক্ষা করুন...";
    var x = new XMLHttpRequest();
    x.open("POST", "/api/login"); x.setRequestHeader("Content-Type", "application/json");
    x.onload = function(){
      var d = {}; try { d = JSON.parse(x.responseText); } catch (e) {}
      if (x.status === 200 && d.ok) { go.textContent = "খুলছে..."; if (location.pathname === "/") location.reload(); else location.replace("/" + (location.hash || "")); return; }
      go.disabled = false; go.textContent = "লগইন"; show(d.error || "লগইন করা যায়নি, আবার চেষ্টা করুন।"); p.select();
    };
    x.onerror = function(){ go.disabled = false; go.textContent = "লগইন"; show("ইন্টারনেট সংযোগ নেই। সংযোগ দেখে আবার চেষ্টা করুন।"); };
    x.send(JSON.stringify({ username: u.value.trim(), password: p.value }));
  });
})();
</script></body></html>`;

const ADMIN_HTML = String.raw`<!doctype html><html lang="bn"><head><meta charset="utf-8">
<meta name="viewport" content="width=device-width,initial-scale=1">
<title>Admin Panel</title>
<style>
*{box-sizing:border-box}body{margin:0;font-family:system-ui,-apple-system,"Segoe UI","Noto Sans Bengali",sans-serif;background:#f1f5f9;color:#0f172a}
.wrap{max-width:1000px;margin:0 auto;padding:18px 14px 40px}
h2{font-size:18px;margin:0 0 4px}.muted{color:#64748b;font-size:13px}
.box{background:#fff;border:1px solid #e2e8f0;border-radius:14px;padding:16px;margin-top:14px;box-shadow:0 4px 14px rgba(15,23,42,.05)}
.grid{display:grid;grid-template-columns:repeat(auto-fit,minmax(170px,1fr));gap:10px;align-items:end}
label{display:block;font-size:12px;font-weight:700;color:#334155;margin-bottom:4px}
input,select{width:100%;height:40px;border:1px solid #cbd5e1;border-radius:9px;padding:0 10px;font-size:14px;background:#fff;color:#0f172a}
input:focus,select:focus{outline:none;border-color:#2563eb;box-shadow:0 0 0 3px rgba(37,99,235,.2)}
button{height:40px;border:0;border-radius:9px;padding:0 14px;font-weight:800;font-size:13.5px;cursor:pointer;background:#1d4ed8;color:#fff}
button.g{background:#e2e8f0;color:#0f172a}button.r{background:#dc2626}button.s{height:32px;padding:0 10px;font-size:12.5px}
button:focus-visible{outline:3px solid #facc15}
table{width:100%;border-collapse:collapse;font-size:13.5px}
th{text-align:left;font-size:12px;color:#64748b;font-weight:800;padding:8px;border-bottom:1px solid #e2e8f0}
td{padding:10px 8px;border-bottom:1px solid #f1f5f9;vertical-align:middle}
.tag{display:inline-block;padding:2px 8px;border-radius:99px;font-size:11.5px;font-weight:800}
.t-admin{background:#ede9fe;color:#5b21b6}.t-user{background:#e0f2fe;color:#075985}.t-on{background:#dcfce7;color:#166534}.t-off{background:#fee2e2;color:#991b1b}
.acts{display:flex;flex-wrap:wrap;gap:6px}
.msg{display:none;margin-top:12px;padding:10px 12px;border-radius:10px;font-size:13.5px}
.msg.ok{display:block;background:#dcfce7;color:#166534}.msg.bad{display:block;background:#fee2e2;color:#991b1b}
.empty{text-align:center;color:#64748b;padding:22px}
@media (max-width:700px){thead{display:none}tr{display:block;border-bottom:1px solid #e2e8f0;padding:8px 0}td{display:block;border:0;padding:4px 2px}td[data-l]:before{content:attr(data-l)": ";font-weight:700;color:#64748b;font-size:12px}}
</style></head><body><div class="wrap">
<h2>Admin Panel · ইউজার ব্যবস্থাপনা</h2>
<div class="muted" id="ownerLine">এখান থেকে কারা SNTT সাইটে লগইন করতে পারবে তা ঠিক করুন।</div>
<div class="box">
  <b>নতুন ইউজার যোগ করুন</b>
  <form id="add" class="grid" style="margin-top:10px" autocomplete="off">
    <div><label for="nu">ইউজারনেম</label><input id="nu" autocapitalize="none" spellcheck="false" placeholder="যেমন: rahim" required></div>
    <div><label for="nn">নাম</label><input id="nn" placeholder="পুরো নাম"></div>
    <div><label for="np">পাসওয়ার্ড (৮+ অক্ষর)</label><input id="np" type="text" autocomplete="new-password" required></div>
    <div><label for="nr">ভূমিকা</label><select id="nr"><option value="user">User</option><option value="admin">Admin</option></select></div>
    <div><button type="submit">যোগ করুন</button></div>
  </form>
  <div class="msg" id="msg" role="status"></div>
</div>
<div class="box">
  <b>Cloudflare variable থেকে আসা ইউজার</b> <span class="muted" id="ecount"></span>
  <div class="muted" style="margin-top:4px">প্রতি ইউজারের জন্য একটা variable: নাম <code>SNTT_USER_…</code> (সাধারণ) বা <code>SNTT_ADMIN_…</code> (Admin), মান <code>ইউজারনেম:পাসওয়ার্ড</code>। এগুলো বদলাতে/মুছতে Cloudflare-এ যান।</div>
  <div class="msg bad" id="bad" style="display:none"></div>
  <div style="overflow-x:auto;margin-top:8px"><table><thead><tr><th>ইউজার</th><th>ভূমিকা</th><th>Variable</th><th>লগইন আছে</th></tr></thead><tbody id="erows"></tbody></table></div>
</div>
<div class="box">
  <b>Admin Panel থেকে বানানো ইউজার</b> <span class="muted" id="count"></span>
  <div style="overflow-x:auto;margin-top:8px"><table><thead><tr><th>ইউজার</th><th>ভূমিকা</th><th>অবস্থা</th><th>শেষ লগইন</th><th>কাজ</th></tr></thead><tbody id="rows"><tr><td colspan="5" class="empty">লোড হচ্ছে...</td></tr></tbody></table></div>
</div>
</div>
<script>
(function(){
  var rows = document.getElementById("rows"), msg = document.getElementById("msg");
  function say(t, ok){ msg.textContent = t; msg.className = "msg " + (ok ? "ok" : "bad"); if (ok) setTimeout(function(){ msg.className = "msg"; }, 3500); }
  function req(method, url, body, cb){
    var x = new XMLHttpRequest(); x.open(method, url);
    if (body) x.setRequestHeader("Content-Type", "application/json");
    x.onload = function(){ var d = {}; try { d = JSON.parse(x.responseText); } catch (e) {} if (x.status === 401) { try { top.location.replace("/"); } catch (e) {} return; } cb(x.status, d); };
    x.onerror = function(){ cb(0, { error: "ইন্টারনেট সংযোগ নেই।" }); };
    x.send(body ? JSON.stringify(body) : null);
  }
  function when(t){ if (!t) return "কখনো না"; var d = new Date(t); return d.toLocaleDateString("en-GB") + " " + d.toLocaleTimeString("en-GB", { hour: "2-digit", minute: "2-digit" }); }
  function el(tag, cls, text){ var e = document.createElement(tag); if (cls) e.className = cls; if (text != null) e.textContent = text; return e; }
  function btn(text, cls, fn){ var b = el("button", "s " + (cls || ""), text); b.type = "button"; b.onclick = fn; return b; }
  function act(path, body, done){ req("POST", "/api/admin/users/" + path, body, function(s, d){ if (s === 200) { say(done, true); load(); } else say(d.error || "কাজটি করা যায়নি।"); }); }
  function load(){
    req("GET", "/api/admin/users", null, function(s, d){
      if (s !== 200) { rows.innerHTML = ""; var tr = el("tr"); var td = el("td", "empty", d.error || "তালিকা আনা যায়নি।"); td.colSpan = 5; tr.appendChild(td); rows.appendChild(tr); return; }
      var er = document.getElementById("erows"), ev = d.env || []; er.innerHTML = "";
      document.getElementById("ecount").textContent = "(" + ev.length + " জন)";
      ev.forEach(function(u){
        var tr = el("tr");
        var a1 = el("td"); a1.setAttribute("data-l", "ইউজার"); a1.appendChild(el("b", "", "@" + u.username)); tr.appendChild(a1);
        var a2 = el("td"); a2.setAttribute("data-l", "ভূমিকা"); a2.appendChild(el("span", "tag t-" + u.role, u.role === "admin" ? "Admin" : "User")); tr.appendChild(a2);
        var a3 = el("td", "", u.key); a3.setAttribute("data-l", "Variable"); a3.style.fontFamily = "monospace"; tr.appendChild(a3);
        var a4 = el("td", "", u.sessions ? u.sessions + "টি ডিভাইসে" : "না"); a4.setAttribute("data-l", "লগইন আছে"); tr.appendChild(a4);
        er.appendChild(tr);
      });
      var bad = document.getElementById("bad");
      if (d.bad && d.bad.length) { bad.style.display = "block"; bad.textContent = "এই variable-গুলো ঠিক নেই, তাই কাজ করছে না: " + d.bad.join(", ") + " — মান হবে ইউজারনেম:পাসওয়ার্ড (ইউজারনেম ৩–৩২ অক্ষর a-z 0-9 . _ -, পাসওয়ার্ড ৮+ অক্ষর, একই ইউজারনেম দুবার নয়)।"; } else bad.style.display = "none";
      var list = d.users || []; document.getElementById("count").textContent = "(" + list.length + " জন)";
      rows.innerHTML = "";
      if (!list.length) { var tr0 = el("tr"), td0 = el("td", "empty", "এখনো কোনো ইউজার নেই। উপরে থেকে যোগ করুন।"); td0.colSpan = 5; tr0.appendChild(td0); rows.appendChild(tr0); return; }
      list.forEach(function(u){
        var tr = el("tr");
        var c1 = el("td"); c1.setAttribute("data-l", "ইউজার"); c1.appendChild(el("b", "", u.name || u.username)); c1.appendChild(el("div", "muted", "@" + u.username)); tr.appendChild(c1);
        var c2 = el("td"); c2.setAttribute("data-l", "ভূমিকা"); c2.appendChild(el("span", "tag t-" + u.role, u.role === "admin" ? "Admin" : "User")); tr.appendChild(c2);
        var c3 = el("td"); c3.setAttribute("data-l", "অবস্থা"); c3.appendChild(el("span", "tag " + (u.active ? "t-on" : "t-off"), u.active ? "চালু" : "বন্ধ")); tr.appendChild(c3);
        var c4 = el("td", "", when(u.last_login)); c4.setAttribute("data-l", "শেষ লগইন"); tr.appendChild(c4);
        var c5 = el("td"); var a = el("div", "acts");
        a.appendChild(btn(u.active ? "বন্ধ করুন" : "চালু করুন", "g", function(){ act("update", { username: u.username, active: !u.active }, u.active ? "অ্যাকাউন্ট বন্ধ করা হয়েছে।" : "অ্যাকাউন্ট চালু করা হয়েছে।"); }));
        a.appendChild(btn("পাসওয়ার্ড বদল", "g", function(){ var p = prompt(u.username + "-এর নতুন পাসওয়ার্ড (৮+ অক্ষর):"); if (p) act("update", { username: u.username, password: p }, "পাসওয়ার্ড বদলানো হয়েছে; পুরনো লগইনগুলো বাতিল।"); }));
        a.appendChild(btn(u.role === "admin" ? "User বানান" : "Admin বানান", "g", function(){ act("update", { username: u.username, role: u.role === "admin" ? "user" : "admin" }, "ভূমিকা বদলানো হয়েছে।"); }));
        if (u.sessions) a.appendChild(btn("সব ডিভাইস থেকে লগআউট", "g", function(){ act("logout", { username: u.username }, "সব ডিভাইস থেকে লগআউট করা হয়েছে।"); }));
        a.appendChild(btn("মুছুন", "r", function(){ if (confirm(u.username + " ইউজারকে মুছে ফেলবেন?")) act("delete", { username: u.username }, "ইউজার মুছে ফেলা হয়েছে।"); }));
        c5.appendChild(a); tr.appendChild(c5); rows.appendChild(tr);
      });
    });
  }
  document.getElementById("add").addEventListener("submit", function(e){
    e.preventDefault();
    var b = { username: document.getElementById("nu").value.trim().toLowerCase(), name: document.getElementById("nn").value.trim(), password: document.getElementById("np").value, role: document.getElementById("nr").value };
    req("POST", "/api/admin/users/create", b, function(s, d){
      if (s === 200) { say("ইউজার যোগ হয়েছে: " + b.username, true); e.target.reset(); load(); } else say(d.error || "যোগ করা যায়নি।");
    });
  });
  load();
  try { if (window.parent !== window && window.parent.snttPageLoaded) window.parent.snttPageLoaded("/admin", "Admin Panel"); } catch (e) {}
})();
</script></body></html>`;

export default {
  async fetch(request, env) {
    ENV = env;
    const res = await route(request);
    return withEtag(request, res);
  },
};

async function route(request) {
  {
    const url = new URL(request.url);
    const p = url.pathname;
    const isApi = p.startsWith("/api/");
    if (request.method !== "GET" && request.method !== "HEAD" && !(isApi && request.method === "POST")) return new Response("Method not allowed", { status: 405 });
    // লগইন ছাড়াই খোলা যায় শুধু এগুলো
    if (p === "/favicon.ico") return Response.redirect("https://rasvibe.xyz/favicon.ico", 301);
    if (p === "/robots.txt") return new Response("User-agent: *\nAllow: /about\nAllow: /privacy\nDisallow: /\n", { headers: { "content-type": "text/plain" } });
    // About ও Privacy Policy: লগইন ছাড়াই খোলা, যাতে লিংকটি কোনো AI বা নতুন ব্যবহারকারী পড়তে পারে
    if (p === "/about" || p === "/privacy") return new Response(p === "/about" ? ABOUT_HTML : PRIVACY_HTML, { headers: { ...BASE_HEADERS, "content-type": "text/html; charset=utf-8", "cache-control": "public, max-age=300" } });
    if (p === "/health") return new Response('{"ok":true}', { headers: { "content-type": "application/json" } });
    if (p === "/sw.js") return new Response(SW_JS, { headers: { ...BASE_HEADERS, "content-type": "text/javascript; charset=utf-8", "cache-control": "no-cache" } });
    if (request.method === "POST" && !sameOrigin(request, url)) return json({ error: "Forbidden" }, 403);
    let sess = null;
    try {
      if (!ENV.DB) return errPage("লগইন ব্যবস্থার ডাটাবেস যুক্ত নেই (DB binding)। Admin-কে জানান।", 503);
      if (p === "/api/login" && request.method === "POST") return await apiLogin(request);
      sess = await getSession(request);
    } catch (e) {
      return errPage("লগইন যাচাই করা যায়নি। একটু পরে আবার চেষ্টা করুন। (" + (e && e.message) + ")", 503);
    }
    if (p === "/api/logout") return apiLogout(request, sess);
    if (!sess) return needLogin(request, url);
    try {
      if (p === "/api/me") return json({ username: sess.username, name: sess.name, role: sess.role, owner: sess.owner });
      if (p === "/api/userdata") return await apiUserData(request, url, sess);
      if (p === "/api/sharedsheets") return await apiShared(request, url, sess);
      if (p.startsWith("/api/admin/")) return sess.role === "admin" ? await apiAdmin(request, url, sess) : json({ error: "শুধু Admin-এর জন্য" }, 403);
      if (isApi) return json({ error: "Not found" }, 404);
      if (p === "/admin") return sess.role === "admin" ? new Response(ADMIN_HTML, { headers: { ...BASE_HEADERS, ...NO_STORE, "content-type": "text/html; charset=utf-8" } }) : errPage("এই পেজটি শুধু Admin-এর জন্য।", 403);
      if (p === "/" || p === "/index.html") return new Response(SHELL_HTML, { headers: { ...BASE_HEADERS, "x-robots-tag": "noindex, nofollow", "content-type": "text/html; charset=utf-8", "cache-control": "private, no-cache" } });
      if (p === "/sntt-web.js") return new Response(WEB_JS, { headers: { ...BASE_HEADERS, "content-type": "text/javascript; charset=utf-8", "cache-control": "private, max-age=300" } });
      if (p === "/sntt-web.css") return new Response(WEB_CSS, { headers: { ...BASE_HEADERS, "content-type": "text/css; charset=utf-8", "cache-control": "private, max-age=300" } });
      if (p === "/precache.json") return new Response(JSON.stringify(await precacheList()), { headers: { ...BASE_HEADERS, "content-type": "application/json", "cache-control": "no-store" } });
      if (p === "/nav.json") {
        const nav = parseNav(await raw(HOME_FILE));
        return new Response(JSON.stringify(nav), { headers: { ...BASE_HEADERS, "content-type": "application/json", "cache-control": "private, max-age=60" } });
      }
      if (p === "/home") {
        // প্রতি সেকেন্ডের কার্ড আপডেট আগে Overview Date স্পিনার দেখে নেয় (তারিখ বাছাই থাকলে সেই দিনের কার্ড)
        const homeHtml = (await raw(HOME_FILE)).replace("setInterval(updateCards,1000);", "setInterval(function(){if(window.__snttOv&&window.__snttOv())return;updateCards()},1000);");
        return htmlResp(inject(homeHtml, "home", {}));
      }
      if (p === "/ship") return serveShip(url);
      if (p.startsWith("/data/")) return serveData(decodeURIComponent(p.slice(6)));
      if (p.startsWith("/tool/") && /^vessel from t\.html$/i.test(decodeURIComponent(p.slice(6)))) return Response.redirect(url.origin + "/tool/" + encodeURIComponent("Excel office.html") + url.search, 302);   // পুরনো নাম → Excel office
      if (p.startsWith("/tool/")) return serveTool(decodeURIComponent(p.slice(6)));
      return errPage("পেজটি নেই", 404);
    } catch (e) {
      return errPage("ফাইল আনা যায়নি। একটু পরে আবার চেষ্টা করুন। (" + (e && e.message) + ")", 502);
    }
  }
}

// ---------- ভেতরের প্রতিটি পেজে যোগ হওয়া script: অ্যাপের Android/TinyDB সংযোগের ওয়েব সংস্করণ ----------
const WEB_JS = String.raw`(function(){
  var DATA = window.__SNTT_DATA || {};
  var PAGE = window.__SNTT_PAGE || "";
  var KEY = "sntt:";
  var inShell = false;
  try { inShell = window.parent !== window && window.parent.__SNTT_SHELL === true; } catch (e) {}
  function go(url){
    if (inShell) { try { window.parent.snttNavigate(url); return; } catch (e) {} }
    location.href = url;
  }
  function toast(msg){
    try {
      var t = document.createElement("div");
      t.className = "sntt-toast"; t.textContent = String(msg);
      (document.body || document.documentElement).appendChild(t);
      setTimeout(function(){ t.classList.add("out"); }, 2200);
      setTimeout(function(){ t.remove(); }, 2700);
    } catch (e) {}
  }
  function b64ToBlob(b64, type){
    b64 = String(b64 || "").replace(/^data:[^,]*,/, "");
    var bin = atob(b64), n = bin.length, arr = new Uint8Array(n);
    for (var i = 0; i < n; i++) arr[i] = bin.charCodeAt(i);
    return new Blob([arr], { type: type || "image/png" });
  }
  function safeName(n, d){ n = String(n || "").replace(/[\\/:*?"<>|]+/g, "_").trim(); return n || d; }
  function download(blob, name){
    var a = document.createElement("a");
    a.href = URL.createObjectURL(blob); a.download = name;
    document.body.appendChild(a); a.click();
    setTimeout(function(){ URL.revokeObjectURL(a.href); a.remove(); }, 1500);
  }
  var lastWebViewString = "";
  var bridge = {
    getValue: function(tag, def){
      tag = String(tag);
      if (Object.prototype.hasOwnProperty.call(DATA, tag)) return DATA[tag];
      try { var v = localStorage.getItem(KEY + tag); if (v !== null) return v; } catch (e) {}
      return def === undefined ? "" : def;
    },
    storeValue: function(tag, value){ try { localStorage.setItem(KEY + tag, String(value)); } catch (e) {} },
    hasTag: function(tag){ return Object.prototype.hasOwnProperty.call(DATA, tag) || (function(){ try { return localStorage.getItem(KEY + tag) !== null; } catch (e) { return false; } })(); },
    getAllTags: function(){ return JSON.stringify(Object.keys(DATA)); },
    getStatus: function(){ return JSON.stringify({ web: true }); },
    openTool: function(tag){ if (tag) go("/tool/" + encodeURIComponent(tag)); },
    onShipSelected: function(json){
      try {
        var o = typeof json === "string" ? JSON.parse(json) : json;
        var name = String(o["Ship Name"] || "").trim();
        if (!name) return;
        go("/ship?name=" + encodeURIComponent(name) + "&c=" + encodeURIComponent(parseInt(o["Tank C"], 10) || ""));
      } catch (e) { toast("Ship selection error"); }
    },
    setWebViewString: function(v){ lastWebViewString = v == null ? "" : String(v); },
    getWebViewString: function(){ return lastWebViewString; },
    goHome: function(){ go("/home"); },
    startDownload: function(){ toast("সব ডাটা এই ব্রাউজারে অফলাইনে রাখা আছে, নিজে থেকেই আপডেট হয়"); },
    showToast: function(m){ toast(m); },
    saveImage: function(b64, name){
      try { download(b64ToBlob(b64), safeName(name, "SNTT_Screenshot.png")); toast("ছবি ডাউনলোড হয়েছে"); }
      catch (e) { toast("ছবি সেভ হয়নি"); }
    },
    shareImage: function(b64, name){
      try {
        var nm = safeName(name, "SNTT_Screenshot.png");
        var blob = b64ToBlob(b64);
        var file = null;
        try { file = new File([blob], nm, { type: "image/png" }); } catch (e) {}
        if (file && navigator.canShare && navigator.canShare({ files: [file] })) {
          navigator.share({ files: [file], title: nm }).catch(function(){});
        } else { download(blob, nm); toast("এই ব্রাউজারে শেয়ার নেই, ছবি ডাউনলোড হয়েছে"); }
      } catch (e) { toast("শেয়ার করা যায়নি"); }
    }
  };
  window.Android = bridge;
  window.TinyDB = bridge;
  window.__SNTT_WEB = true;
  // হিসাবের পেজ (ট্যাংক/জাহাজ/ASTM): সংখ্যার ঘরে সবসময় ইংরেজি অঙ্ক (ব্রাউজার বাংলা হলেও ১২৩ নয়, 123)
  var BN_DIGITS = "০১২৩৪৫৬৭৮৯";
  function enDigits(v){ return String(v).replace(/[০-৯]/g, function(d){ return BN_DIGITS.indexOf(d); }); }
  function englishInputs(){
    if (PAGE === "home") return;
    var els = document.querySelectorAll("input, textarea, output");
    for (var i = 0; i < els.length; i++) {
      var e = els[i];
      if (e.getAttribute("lang") !== "en") e.setAttribute("lang", "en");
      if (e.type === "number" && !e.getAttribute("inputmode")) e.setAttribute("inputmode", "decimal");
      if (e.value && /[০-৯]/.test(e.value)) e.value = enDigits(e.value);
    }
  }
  if (PAGE !== "home") {
    document.addEventListener("DOMContentLoaded", englishInputs);
    window.addEventListener("load", englishInputs);
    // বাংলা কীবোর্ডে ১২৩ চাপলেও ঘরে 123 বসবে
    document.addEventListener("beforeinput", function(ev){
      var e = ev.target, d = ev.data;
      if (!e || !d || !/[০-৯]/.test(d) || !/^(INPUT|TEXTAREA)$/.test(e.tagName) || e.readOnly) return;
      ev.preventDefault();
      var t = enDigits(d);
      try { if (typeof e.selectionStart === "number" && e.type !== "number") e.setRangeText(t, e.selectionStart, e.selectionEnd, "end"); else e.value = (e.value || "") + t; }
      catch (x) { e.value = (e.value || "") + t; }
      try { e.dispatchEvent(new Event("input", { bubbles: true })); } catch (x) {}
    }, true);
    document.addEventListener("input", function(ev){
      var e = ev.target;
      if (e && /^(INPUT|TEXTAREA)$/.test(e.tagName) && e.value && /[০-৯]/.test(e.value)) e.value = enDigits(e.value);
    }, true);
  }
  // শিডিউল টেবিল: প্রতিটি তারিখের সারি আলাদা কার্ডের মতো, বার (Sun/Mon) দেখায়, আজকের সারি হাইলাইট
  // কলামের ক্রম: Date → Night → Evening → Morning → Day Off (Morning ও Night অদলবদল)
  function swapShiftCols(tr){
    var c = tr.cells; if (!c || c.length !== 5) return;
    var a = c[1], b = c[3];
    var mark = document.createTextNode("");
    tr.replaceChild(mark, a); tr.replaceChild(a, b); tr.replaceChild(b, mark);
  }
  function decorateSchedule(){
    var body = document.getElementById("scheduleBody"); if (!body) return;
    var tbl = body.parentNode, hr = tbl && tbl.tHead && tbl.tHead.rows[0];
    if (hr && !hr.getAttribute("data-sntt-swap")) { hr.setAttribute("data-sntt-swap", "1"); swapShiftCols(hr); }
    var ms = document.getElementById("monthSelect"), ys = document.getElementById("yearSelect");
    var month = ms ? +ms.value : NaN, year = ys ? +ys.value : NaN;
    var now = new Date(), WD = ["Sun","Mon","Tue","Wed","Thu","Fri","Sat"];
    var rows = body.rows;
    for (var i = 0; i < rows.length; i++) {
      var tr = rows[i];
      if (tr.getAttribute("data-sntt-row")) continue;
      tr.setAttribute("data-sntt-row", "1");
      swapShiftCols(tr);
      var dc = tr.querySelector(".date-cell"); if (!dc) continue;
      var m = /(\d{1,2})/.exec(dc.textContent || ""); if (!m) continue;
      var day = +m[1], dt = new Date(year, month, day);
      if (isNaN(dt.getTime())) continue;
      tr.classList.add("sntt-row");
      if (dt.getDay() === 5) tr.classList.add("sntt-fri");
      var isToday = dt.getFullYear() === now.getFullYear() && dt.getMonth() === now.getMonth() && dt.getDate() === now.getDate();
      if (isToday) tr.classList.add("sntt-today");
      var w = document.createElement("span");
      w.className = "sntt-wd"; w.textContent = isToday ? "Today" : WD[dt.getDay()];
      dc.parentNode.insertBefore(w, dc.nextSibling);
    }
  }
  if (PAGE === "home") {
    var schedTimer = 0;
    document.addEventListener("DOMContentLoaded", function(){
      decorateSchedule();
      var body = document.getElementById("scheduleBody");
      if (body) try { new MutationObserver(function(){ clearTimeout(schedTimer); schedTimer = setTimeout(decorateSchedule, 30); }).observe(body, { childList: true }); } catch (e) {}
    });
    window.addEventListener("load", decorateSchedule);
  }
  // Shift Overview: তারিখ বাছাইয়ের স্পিনার। ডিফল্টে লাইভ (আগের মতো); অন্য তারিখ বাছলে সেই দিনের Morning/Evening/Night/Day Off দেখায়
  if (PAGE === "home") {
    var ovSel = null, ovBar = null, ovTitles = [], ovToday = "";
    var OV_M = ["Jan","Feb","Mar","Apr","May","Jun","Jul","Aug","Sep","Oct","Nov","Dec"];
    function ovKey(dt){ return dt.getFullYear() + "-" + dt.getMonth() + "-" + dt.getDate(); }
    function ovTitleEl(i){ return document.querySelector("#shiftCard" + i + " .card-title"); }
    function ovSetText(id, v, html){ var e = document.getElementById(id); if (e) { if (html) e.innerHTML = v; else e.textContent = v; } }
    function ovFill(sel, from, to, labels, val){
      var cur = sel.options.length ? sel.options[0].value + ":" + sel.options.length : "";
      if (cur !== from + ":" + (to - from + 1)) {
        sel.innerHTML = "";
        for (var v = from; v <= to; v++) sel.add(new Option(labels ? labels[v] : (v < 10 && to < 100 ? "0" + v : String(v)), v));
      }
      sel.value = String(val);
    }
    function ovSync(dt){
      if (!ovBar) return;
      var s = ovBar.querySelectorAll("select");
      var y = dt.getFullYear(), m = dt.getMonth(), days = new Date(y, m + 1, 0).getDate();
      ovFill(s[2], 2024, Math.max(2035, y), null, y);
      ovFill(s[1], 0, 11, OV_M, m);
      ovFill(s[0], 1, days, null, Math.min(dt.getDate(), days));
      ovBar.classList.toggle("live", !ovSel);
      var b = ovBar.querySelector("button");
      b.textContent = ovSel ? "↺ Today" : "● Live";
      b.disabled = !ovSel;
    }
    function ovRestore(){
      for (var i = 0; i < 4; i++) { var t = ovTitleEl(i); if (t && ovTitles[i] != null) t.innerHTML = ovTitles[i]; }
    }
    function ovRender(){
      if (!ovSel) return false;
      try {
        var now = new Date(), y = ovSel.y, m = ovSel.m, d = ovSel.d;
        var r = getRosterForDate(y, m, d), base = new Date(y, m, d), rr = r, note = "";
        var titles = ["☀ Morning Shift", "◐ Evening Shift", "◓ Night Shift", "✨ Day Off"];
        var dateTxt = formatDate(base);
        var heading = document.getElementById("overviewHeading");
        if (r.isPaused) {
          var fest = r.festivalName || r.note || "ছুটি";
          var rd = findNextResumeDate(base);
          if (!rd) { if (heading) heading.textContent = "Shift Overview · " + dateTxt + " (🎉 " + fest + ")"; return true; }
          base = new Date(rd.getFullYear(), rd.getMonth(), rd.getDate());
          rr = getRosterForDate(base.getFullYear(), base.getMonth(), base.getDate());
          note = " (🎉 " + fest + " – পরবর্তী ডিউটি)";
          titles = ["🚀 ছুটি পরবর্তী ১ম ডিউটি", "◐ ছুটি পরবর্তী ২য় ডিউটি", "◓ ছুটি পরবর্তী ৩য় ডিউটি", "✨ ছুটি পরবর্তী Day Off"];
        }
        if (heading) heading.textContent = "Shift Overview · " + dateTxt + note;
        var by = base.getFullYear(), bm = base.getMonth(), bd = base.getDate();
        for (var i = 0; i < 3; i++) {
          var start = new Date(by, bm, bd, [7, 15, 23][i], 0, 0, 0), end = new Date(start.getTime() + 8 * 3600000);
          var ti = rr.shiftTeams[i], team = teams[ti], running = start <= now && now < end;
          applyTeamColor(i, ti);
          var t = ovTitleEl(i); if (t) t.innerHTML = (running ? '<span class="running-dot"></span> ' : "") + titles[i];
          ovSetText("cardTeam" + i, memberCardsHTML(team), true);
          ovSetText("shiftLabel" + i, "Shift: " + team.shift);
          ovSetText("cardTime" + i, shiftNames[i] + " • " + shiftTimes[i] + " • " + formatDate(start));
          ovSetText("cardCountdown" + i, now < start ? "Starts in " + formatDuration(start - now) : running ? "Ends in " + formatDuration(end - now) : "✓ Completed");
        }
        var oi = rr.offIndex, off = teams[oi];
        applyTeamColor(3, oi);
        var t3 = ovTitleEl(3); if (t3) t3.innerHTML = titles[3];
        ovSetText("cardTeam3", memberCardsHTML(off), true);
        ovSetText("shiftLabel3", "Shift: " + off.shift);
        ovSetText("cardTime3", "Scheduled day off • " + formatDate(base));
        var nd = findNextDuty(oi, new Date(by, bm, bd, 0, 0, 0, 0));
        var ndTxt = "Next Duty time unavailable";
        if (nd) {
          var si = nd.getHours() === 7 ? 0 : nd.getHours() === 15 ? 1 : 2;
          ndTxt = nd > now ? "Next Duty in " + formatDuration(nd - now) : "Next Duty: " + formatDate(nd) + " • " + shiftNames[si];
        }
        ovSetText("cardCountdown3", ndTxt);
        if (typeof updateCardDots === "function") updateCardDots();
      } catch (e) { return false; }
      return true;
    }
    // পেজের প্রতি সেকেন্ডের আপডেট এখানে আসে: তারিখ বাছাই থাকলে সেই দিনের কার্ড, না থাকলে আগের লাইভ কার্ড
    window.__snttOv = function(){
      if (ovSel) return ovRender();
      var k = ovKey(new Date());
      if (ovBar && k !== ovToday) { ovToday = k; ovSync(new Date()); }
      return false;
    };
    function ovChange(){
      var s = ovBar.querySelectorAll("select");
      var y = +s[2].value, m = +s[1].value, days = new Date(y, m + 1, 0).getDate(), d = Math.min(+s[0].value || 1, days);
      var pick = new Date(y, m, d);
      if (ovKey(pick) === ovKey(new Date())) { ovSel = null; ovRestore(); }
      else ovSel = { y: y, m: m, d: d };
      ovSync(pick);
      if (!ovRender() && typeof updateCards === "function") updateCards();
    }
    document.addEventListener("DOMContentLoaded", function(){
      var head = document.querySelector(".cards-heading");
      if (!head || ovBar) return;
      for (var i = 0; i < 4; i++) { var t = ovTitleEl(i); ovTitles[i] = t ? t.innerHTML : null; }
      ovBar = document.createElement("div");
      ovBar.className = "sntt-ovbar live";
      ovBar.innerHTML = '<span class="sntt-ovlbl">📅 Overview Date</span>' +
        '<select aria-label="Day"></select><select aria-label="Month"></select><select aria-label="Year"></select>' +
        '<button type="button">● Live</button>';
      head.parentNode.insertBefore(ovBar, head.nextSibling);
      var s = ovBar.querySelectorAll("select");
      for (var j = 0; j < s.length; j++) s[j].addEventListener("change", ovChange);
      ovBar.querySelector("button").addEventListener("click", function(){ ovSel = null; ovRestore(); ovSync(new Date()); if (typeof updateCards === "function") updateCards(); });
      ovToday = ovKey(new Date());
      ovSync(new Date());
    });
  }
  // শুধু ডেস্কটপে: হিসাবের ফলাফল / ASTM টেবিল ডান পাশে আলাদা কলামে (মোবাইলে আগের মতো নিচে)
  var split = null;
  function isHead(k){ return k.matches(".app-header, .main-title"); }
  function isFoot(k){ return k.matches(".screenshot-row, .app-signature"); }
  function doSplit(){
    if (PAGE === "home" || split) return;
    var c = document.querySelector(".container"); if (!c) return;
    var kids = Array.prototype.slice.call(c.children).filter(function(k){ return k.tagName !== "SCRIPT" && k.tagName !== "STYLE"; });
    var right = [], rb = document.getElementById("resultBox"), at = null;
    if (rb && rb.parentNode === c) right = [rb];
    else {
      for (var i = 0; i < kids.length; i++) if (kids[i].classList.contains("astm-title")) { at = i; break; }
      if (at === null) return;
      right = kids.slice(at).filter(function(k){ return !isFoot(k); });
    }
    var order = Array.prototype.slice.call(c.childNodes);
    var L = document.createElement("div"); L.className = "sntt-col-l";
    var R = document.createElement("div"); R.className = "sntt-col-r";
    var heads = kids.filter(isHead), foots = kids.filter(isFoot);
    var first = kids.filter(function(k){ return !isHead(k); })[0];
    c.insertBefore(L, first || null); c.insertBefore(R, first ? L.nextSibling : null);
    kids.forEach(function(k){
      if (isHead(k)) { k.classList.add("sntt-span"); return; }
      if (isFoot(k)) { k.classList.add("sntt-span"); c.appendChild(k); return; }
      (right.indexOf(k) >= 0 ? R : L).appendChild(k);
    });
    if (rb && right[0] === rb) {
      var ph = document.createElement("div"); ph.className = "sntt-ph";
      ph.textContent = "হিসাব করুন (Calculate) চাপলে ফলাফল এখানে দেখাবে";
      R.appendChild(ph);
    }
    c.classList.add("sntt-split");
    split = { c: c, order: order, L: L, R: R };
  }
  function undoSplit(){
    if (!split) return;
    var c = split.c;
    split.order.forEach(function(n){ c.appendChild(n); });
    [split.L, split.R].forEach(function(x){ if (x.parentNode) x.parentNode.removeChild(x); });
    var ph = c.querySelector(".sntt-ph"); if (ph) ph.remove();
    Array.prototype.forEach.call(c.querySelectorAll(".sntt-span"), function(k){ k.classList.remove("sntt-span"); });
    c.classList.remove("sntt-split");
    split = null;
  }
  function layout(){ if (window.innerWidth >= 900) doSplit(); else undoSplit(); }
  // ডেস্কটপে ফর্ম-পেজ (calibration/calculator) বড় করে দেখানো: টেক্সটবক্স ও লেখা দুটোই বড় হয়
  function fit(){
    if (PAGE === "home") return;
    layout();
    var c = document.querySelector(".container"); if (!c) return;
    c.style.zoom = "";
    var w = window.innerWidth;
    if (w < 900) return;
    var cw = c.getBoundingClientRect().width;
    if (split) {
      if (!cw) return;
      var zs = Math.min(1.25, Math.max(1, (w * 0.94) / cw));
      c.style.zoom = String(Math.round(zs * 100) / 100);
      return;
    }
    if (!cw || cw > w * 0.8) return;
    var z = Math.min(1.35, Math.max(1, (w * 0.5) / cw));
    c.style.zoom = String(Math.round(z * 100) / 100);
  }
  window.addEventListener("resize", fit);
  window.addEventListener("load", fit);
  // শুধু কম্পিউটারে (চওড়া স্ক্রিন): খুব ছোট লেখা বড় ও বোল্ড করে পরিষ্কার দেখানো; মোবাইলে কিছুই বদলায় না
  var deskTimer = 0;
  function desk(){
    if (window.innerWidth < 900) return;
    document.documentElement.classList.add("sntt-desk");
    var els = document.body ? document.body.getElementsByTagName("*") : [];
    for (var i = 0; i < els.length; i++) {
      var e = els[i];
      if (e.getAttribute("data-sntt-desk")) continue;
      var hasText = false, cn = e.childNodes;
      for (var j = 0; j < cn.length; j++) if (cn[j].nodeType === 3 && /\S/.test(cn[j].nodeValue)) { hasText = true; break; }
      if (!hasText && !/^(INPUT|SELECT|TEXTAREA|BUTTON|OPTION)$/.test(e.tagName)) continue;
      e.setAttribute("data-sntt-desk", "1");
      var cs = getComputedStyle(e), fs = parseFloat(cs.fontSize) || 16, fw = parseInt(cs.fontWeight, 10) || 400;
      if (PAGE === "home" && fs < 12) e.style.fontSize = Math.min(20, Math.max(10, fs * 1.8)).toFixed(1) + "px";
      if (fw < 600) e.style.fontWeight = "600";
    }
  }
  function queueDesk(){ clearTimeout(deskTimer); deskTimer = setTimeout(desk, 120); }
  window.addEventListener("load", desk);
  document.addEventListener("DOMContentLoaded", function(){
    desk();
    try { new MutationObserver(queueDesk).observe(document.body, { childList: true, subtree: true }); } catch (e) {}
  });
  // টেক্সটবক্স/সিলেক্টের লেখা এই ব্রাউজারে সেভ থাকে (প্রতিটি পেজ ও জাহাজের জন্য আলাদা), রিলোড বা পরে খুললেও ফিরে আসে
  var FORM_KEY = KEY + "form:" + location.pathname + location.search;
  var restoring = PAGE !== "home", saveTimer = 0;
  function fields(){
    var out = [], els = document.querySelectorAll("input, select, textarea");
    for (var i = 0; i < els.length; i++) {
      var e = els[i], t = (e.type || "").toLowerCase();
      if (!e.id || /^(password|file|hidden|button|submit|reset|image)$/.test(t)) continue;
      out.push(e);
    }
    return out;
  }
  function snapshot(){
    if (restoring || PAGE === "home") return;
    var o = {}, f = fields();
    for (var i = 0; i < f.length; i++) { var e = f[i]; o[e.id] = (e.type === "checkbox" || e.type === "radio") ? (e.checked ? "1" : "0") : e.value; }
    try { localStorage.setItem(FORM_KEY, JSON.stringify(o)); } catch (e) {}
  }
  function queueSave(){ clearTimeout(saveTimer); saveTimer = setTimeout(snapshot, 250); }
  function fire(e){
    try { e.dispatchEvent(new Event("input", { bubbles: true })); e.dispatchEvent(new Event("change", { bubbles: true })); }
    catch (x) { try { var ev = document.createEvent("HTMLEvents"); ev.initEvent("input", true, true); e.dispatchEvent(ev); ev = document.createEvent("HTMLEvents"); ev.initEvent("change", true, true); e.dispatchEvent(ev); } catch (y) {} }
  }
  function setField(e, v){
    if (e.type === "checkbox" || e.type === "radio") { var c = v === "1"; if (e.checked === c) return true; e.checked = c; }
    else if (e.tagName === "SELECT") {
      var ok = false; for (var i = 0; i < e.options.length; i++) if (e.options[i].value === v) { ok = true; break; }
      if (!ok) return false; if (e.value === v) return true; e.value = v;
    } else { if (e.value === v) return true; e.value = v; }
    if (!e.readOnly && !e.disabled) fire(e);
    return true;
  }
  function restore(){
    var saved = null;
    try { saved = JSON.parse(localStorage.getItem(FORM_KEY) || "null"); } catch (e) {}
    if (!saved || typeof saved !== "object") { restoring = false; return; }
    var tries = 0;
    (function step(){
      var pending = 0, f = fields(), byId = {};
      for (var i = 0; i < f.length; i++) byId[f[i].id] = f[i];
      // আগে select (যেমন ট্যাংক/জাহাজ), তারপর লেখা, শেষে ফলাফলের ঘর
      var order = [function(e){ return e.tagName === "SELECT"; }, function(e){ return e.tagName !== "SELECT" && !e.readOnly; }, function(e){ return e.tagName !== "SELECT" && e.readOnly; }];
      for (var k = 0; k < order.length; k++) for (var id in saved) {
        var e = byId[id]; if (!e) { if (k === 0) pending++; continue; }
        if (!order[k](e)) continue;
        if (!setField(e, String(saved[id]))) pending++;
      }
      if (pending && ++tries < 15) { setTimeout(step, 200); return; }
      restoring = false;
    })();
  }
  if (PAGE !== "home") {
    ["input", "change", "keyup", "click"].forEach(function(t){ document.addEventListener(t, queueSave, true); });
    window.addEventListener("pagehide", snapshot);
    document.addEventListener("visibilitychange", function(){ if (document.visibilityState === "hidden") snapshot(); });
    window.addEventListener("load", function(){ setTimeout(restore, 150); });
  }
  // shell ছাড়া সরাসরি খুললেও অফলাইন কপি চালু ও আপডেট
  if (!inShell && "serviceWorker" in navigator) {
    try {
      navigator.serviceWorker.register("/sw.js").then(function(){ return navigator.serviceWorker.ready; }).then(function(r){
        try { if (!sessionStorage.getItem("sntt-refreshed")) { sessionStorage.setItem("sntt-refreshed", "1"); r.active && r.active.postMessage("refresh"); } } catch (e) {}
      }).catch(function(){});
    } catch (e) {}
  }
  // shell ছাড়া (মোবাইলে সরাসরি খোলা) টুল পেজে Home বোতাম
  document.addEventListener("DOMContentLoaded", function(){
    fit();
    document.documentElement.classList.add("sntt-web", "sntt-" + PAGE);
    if (inShell) document.documentElement.classList.add("sntt-in-shell");
    if (!inShell && PAGE !== "home") {
      var a = document.createElement("a");
      a.href = "/"; a.className = "sntt-home-btn"; a.textContent = "⌂ SNTT"; a.setAttribute("aria-label", "SNTT Home");
      document.body.appendChild(a);
    }
    try { if (inShell) window.parent.snttPageLoaded(location.pathname + location.search, document.title); } catch (e) {}
  });
})();`;

const WEB_CSS = `
/* শিডিউল: সারিগুলো আলাদা কার্ডের মতো, বার ও আজকের দিন পরিষ্কার (মোবাইল ও কম্পিউটার দুটোতেই; লেখার সাইজ আগের মতো) */
html.sntt-home table{border-collapse:separate!important;border-spacing:0 3px!important}
html.sntt-home table thead th{border:0!important;border-right:1px solid rgba(255,255,255,.14)!important}
html.sntt-home table thead th:first-child{border-radius:8px 0 0 8px}
html.sntt-home table thead th:last-child{border-radius:0 8px 8px 0;border-right:0!important}
html.sntt-home tr.sntt-row td{background:#fff!important;border:0!important;border-top:1px solid #e7dcc0!important;border-bottom:1px solid #e7dcc0!important;transition:background .15s}
html.sntt-home tr.sntt-row td:first-child{border-left:4px solid #c9a24a!important;border-radius:8px 0 0 8px;background:#fdf6e3!important}
html.sntt-home tr.sntt-row td:last-child{border-right:1px solid #e7dcc0!important;border-radius:0 8px 8px 0}
html.sntt-home tr.sntt-row:nth-child(even) td{background:#fbf8f1!important}
html.sntt-home tr.sntt-row:nth-child(even) td:first-child{background:#f8efd6!important}
html.sntt-home tr.sntt-row td.off-cell{background:repeating-linear-gradient(135deg,#fffaf0 0 6px,#fdf1d8 6px 12px)!important}
html.sntt-home tr.sntt-fri td{background:#f0fdf4!important;border-color:#bbf7d0!important}
html.sntt-home tr.sntt-fri td:first-child{border-left-color:#16a34a!important;background:#dcfce7!important}
html.sntt-home tr.sntt-today td{background:#eff6ff!important;border-top:2px solid #2563eb!important;border-bottom:2px solid #2563eb!important}
html.sntt-home tr.sntt-today td:first-child{border-left:5px solid #2563eb!important;background:#dbeafe!important}
html.sntt-home tr.sntt-today td:last-child{border-right:2px solid #2563eb!important}
html.sntt-home tr.sntt-today .date-cell{color:#1d4ed8!important}
html.sntt-home .sntt-wd{display:block;margin-top:1px;font-size:.82em;font-weight:700;color:#8a7440;letter-spacing:.3px;line-height:1.1}
html.sntt-home tr.sntt-fri .sntt-wd{color:#15803d}
html.sntt-home tr.sntt-today .sntt-wd{display:block;width:-moz-fit-content;width:fit-content;margin:2px auto 0;padding:1px 6px;border-radius:99px;background:#2563eb;color:#fff;font-weight:800}
html.sntt-home tr.sntt-row .team{box-shadow:inset 0 0 0 1px rgba(0,0,0,.05)}
@media (max-width:899px){
  html.sntt-home table{border-spacing:0 2px!important}
  html.sntt-home tr.sntt-row td:first-child{border-left-width:3px!important;border-radius:6px 0 0 6px}
  html.sntt-home tr.sntt-row td:last-child{border-radius:0 6px 6px 0}
  html.sntt-home .sntt-wd{font-size:.9em}
}
@media (min-width:900px){
  html.sntt-home table{border-spacing:0 5px!important}
  html.sntt-home table thead th{position:sticky;top:0;z-index:2}
  html.sntt-home tr.sntt-row td{padding-top:7px!important;padding-bottom:7px!important}
  html.sntt-home tr.sntt-row:hover td{background:#fff7d6!important}
  html.sntt-home tr.sntt-row:hover td:first-child{background:#fde9a8!important}
  html.sntt-home tr.sntt-row:hover{box-shadow:0 4px 14px rgba(15,39,68,.12)}
  html.sntt-home .sntt-wd{font-size:11.5px}
}
/* শিডিউল টেবিল: প্রিমিয়াম রং (নেভি + স্লেট, কোনো সোনালি নেই; প্রতিটি দলের জন্য নরম জুয়েল-টোন) */
html.sntt-home .schedule-wrap{background:linear-gradient(180deg,#ffffff,#f6f8fb)!important;border:1px solid #cfd8e6!important;box-shadow:0 10px 28px rgba(15,23,42,.10),inset 0 1px 0 #fff!important}
html.sntt-home .schedule-controls{background:linear-gradient(135deg,#0b1a33 0%,#13294b 55%,#1d3b66 100%)!important;border-bottom:2px solid #5b7bb0!important}
html.sntt-home .schedule-controls-title{color:#e2e8f0!important;letter-spacing:1.2px}
html.sntt-home .schedule-controls select{color:#13294b!important;border-color:rgba(203,213,225,.8)!important}
html.sntt-home table thead th{background:linear-gradient(180deg,#1b3358,#13294b)!important;color:#f8fafc!important;border-bottom:2px solid #5b7bb0!important}
html.sntt-home tr.sntt-row td{background:#ffffff!important;border-top:1px solid #e6e9f0!important;border-bottom:1px solid #e6e9f0!important}
html.sntt-home tr.sntt-row td:first-child{background:linear-gradient(90deg,#eef2f8,#f6f8fc)!important;border-left:4px solid #1d3b66!important}
html.sntt-home tr.sntt-row td:last-child{border-right:1px solid #e6e9f0!important}
html.sntt-home tr.sntt-row:nth-child(even) td{background:#f8f9fc!important}
html.sntt-home tr.sntt-row:nth-child(even) td:first-child{background:linear-gradient(90deg,#e6ebf4,#f1f4fa)!important}
html.sntt-home tr.sntt-row td.off-cell{background:repeating-linear-gradient(135deg,#f8f9fc 0 6px,#eef1f6 6px 12px)!important}
html.sntt-home .date-cell{color:#13294b!important}
html.sntt-home .sntt-wd{color:#64748b!important}
html.sntt-home tr.sntt-fri td{background:#f2fbf7!important;border-color:#cdeedd!important}
html.sntt-home tr.sntt-fri td:first-child{background:linear-gradient(90deg,#dcf3e8,#eefaf4)!important;border-left-color:#0f9d6b!important}
html.sntt-home tr.sntt-fri .date-cell,html.sntt-home tr.sntt-fri .sntt-wd{color:#047857!important}
html.sntt-home tr.sntt-today td{background:#f3f4ff!important;border-top:2px solid #4f46e5!important;border-bottom:2px solid #4f46e5!important}
html.sntt-home tr.sntt-today td:first-child{background:linear-gradient(90deg,#e0e3ff,#eef0ff)!important;border-left:5px solid #4f46e5!important}
html.sntt-home tr.sntt-today td:last-child{border-right:2px solid #4f46e5!important}
html.sntt-home tr.sntt-today .date-cell{color:#3730a3!important}
html.sntt-home tr.sntt-today .sntt-wd{background:linear-gradient(135deg,#4f46e5,#6366f1)!important;color:#fff!important}
html.sntt-home table .team{border:1px solid transparent;box-shadow:0 1px 2px rgba(15,23,42,.06),inset 0 1px 0 rgba(255,255,255,.7)!important}
html.sntt-home table .team-a{background:linear-gradient(180deg,#eef3ff,#dde7ff)!important;color:#1e3a8a!important;border-color:#c3d3fb!important}
html.sntt-home table .team-b{background:linear-gradient(180deg,#fff1f4,#fde2e8)!important;color:#9f1239!important;border-color:#f9c4d0!important}
html.sntt-home table .team-c{background:linear-gradient(180deg,#ecfbf4,#d3f3e3)!important;color:#065f46!important;border-color:#a9e4c9!important}
html.sntt-home table .team-d{background:linear-gradient(180deg,#f6f2ff,#e9e0ff)!important;color:#5b21b6!important;border-color:#d4c5fb!important}
html.sntt-home table .holiday{color:#b4232f!important}
@media (min-width:900px){
  html.sntt-home tr.sntt-row:hover td{background:#f1f5fb!important}
  html.sntt-home tr.sntt-row:hover td:first-child{background:linear-gradient(90deg,#dbe4f2,#e9eef7)!important}
  html.sntt-home tr.sntt-row:hover{box-shadow:0 6px 18px rgba(19,41,75,.14)}
}
/* Shift Overview তারিখ স্পিনার */
.sntt-ovbar{display:flex;align-items:center;gap:6px;flex-wrap:wrap;margin:0 2px 8px;padding:6px 8px;border-radius:10px;background:linear-gradient(135deg,#173f68,#1f5a8f);box-shadow:0 3px 8px rgba(0,0,0,.13)}
.sntt-ovbar .sntt-ovlbl{color:#fff;font-weight:800;font-size:7.8px;letter-spacing:.4px;margin-right:auto;white-space:nowrap}
.sntt-ovbar select{width:auto;min-width:0;padding:7px 5px;border:1px solid rgba(255,255,255,.55);border-radius:8px;background:rgba(255,255,255,.96);color:#173f68;font-size:7.8px;font-weight:800;cursor:pointer}
.sntt-ovbar button{padding:7px 9px;border:0;border-radius:8px;background:#f59e0b;color:#fff;font-size:7.8px;font-weight:800;cursor:pointer;white-space:nowrap}
.sntt-ovbar.live button{background:rgba(34,197,94,.9);cursor:default}
@media (max-width:650px){.sntt-ovbar{gap:4px;padding:5px 6px}.sntt-ovbar select,.sntt-ovbar button{padding:6px 4px;font-size:7px}.sntt-ovbar .sntt-ovlbl{font-size:7px}}
@media (min-width:900px){.sntt-ovbar{padding:8px 12px;gap:8px}}
.sntt-toast{position:fixed;left:50%;bottom:24px;transform:translateX(-50%);background:rgba(15,23,42,.95);color:#fff;padding:10px 16px;border-radius:10px;font:600 14px system-ui,sans-serif;z-index:2147483647;box-shadow:0 8px 24px rgba(0,0,0,.35);transition:opacity .4s}
.sntt-toast.out{opacity:0}
.sntt-home-btn{position:fixed;left:10px;bottom:12px;z-index:2147483646;background:rgba(15,23,42,.9);color:#fff!important;text-decoration:none;font:700 13px system-ui,sans-serif;padding:9px 13px;border-radius:999px;box-shadow:0 6px 18px rgba(0,0,0,.35);border:1px solid rgba(255,255,255,.18)}
.sntt-home-btn:focus-visible{outline:3px solid #facc15;outline-offset:2px}
/* শুধু কম্পিউটারে: শিফট শিডিউলের নাম বড় ও বোল্ড (মোবাইল আগের মতো) */
@media (min-width:900px){
  html.sntt-desk, html.sntt-desk body{-webkit-font-smoothing:auto!important;-moz-osx-font-smoothing:auto!important;text-rendering:optimizeLegibility}
  html.sntt-desk *{-webkit-backdrop-filter:none!important;backdrop-filter:none!important}
  html.sntt-home table .team{font-size:15px!important;font-weight:800!important;padding:6px 8px!important;line-height:1.35!important}
  html.sntt-home .card-team{flex-wrap:wrap!important;overflow:visible!important}
  /* শিফট কার্ডের নামগুলো প্রতি সেকেন্ডে নতুন করে বসে; সাইজ এখানেই স্থির রাখা, যাতে কাউন্টডাউনের সাথে কার্ড লাফিয়ে না ওঠে */
  html.sntt-desk.sntt-home .card-team .member-chip{font-size:10.8px!important;font-weight:800!important}
  html.sntt-home .shift-card{height:auto!important;min-height:125px}
  html.sntt-home table .date-cell{font-size:13px!important;font-weight:800!important}
  /* শিডিউল টেবিল: তারিখ বাদে বাকি চার কলাম (Morning/Evening/Night/Day Off) সমান চওড়া */
  html.sntt-home table th:first-child, html.sntt-home table td:first-child{width:14%!important}
  html.sntt-home table th:not(:first-child), html.sntt-home table td:not(:first-child){width:21.5%!important}
  html.sntt-home table .off-cell .team{white-space:normal!important}
  /* ক্যালকুলেটর/ক্যালিব্রেশন পেজ: বাম পাশে ইনপুট, ডান পাশে ফলাফল / ASTM টেবিল */
  .container.sntt-split{max-width:1040px!important;width:100%!important;display:grid!important;grid-template-columns:minmax(0,1fr) minmax(0,1fr);column-gap:16px;align-items:start}
  .container.sntt-split > .sntt-span{grid-column:1 / -1}
  .container.sntt-split > .sntt-col-l, .container.sntt-split > .sntt-col-r{min-width:0}
  .container.sntt-split > .sntt-col-r > .astm-title:first-child{margin-top:0!important}
  .container.sntt-split .sntt-col-r #resultBox{margin-top:0!important}
  .sntt-ph{display:none}
  .sntt-col-r #resultBox[style*="none"] + .sntt-ph{display:flex;align-items:center;justify-content:center;text-align:center;min-height:160px;padding:18px;border:1.5px dashed rgba(148,163,184,.45);border-radius:12px;color:#94a3b8;font:600 14px system-ui,"Noto Sans Bengali",sans-serif}
}
`;

// ---------- Shell: ডেস্কটপে বাম মেনু + বড় কনটেন্ট, মোবাইলে উপরের বার + ☰ ----------
const SHELL_HTML = `<!doctype html><html lang="bn"><head><meta charset="utf-8">
<meta name="viewport" content="width=device-width,initial-scale=1,viewport-fit=cover">
<title>SNTT — Summit Oil &amp; Shipping · Madanganj Tank Terminal</title>
<meta name="description" content="SNTT web: Madanganj Tank Terminal-এর শিফট শিডিউল, জাহাজ ও ট্যাংক ক্যালিব্রেশন, Advance Oil Calculator ও ASTM 53B/54B — PC ও মোবাইল ব্রাউজারে।">
<meta name="theme-color" content="#0f2744">
<link rel="icon" href="https://rasvibe.xyz/favicon.ico">
<style>
*{box-sizing:border-box}html,body{margin:0;height:100%}
body{font-family:system-ui,-apple-system,"Segoe UI","Noto Sans Bengali",sans-serif;background:#0b1220;color:#e5e7eb;display:flex;overflow:hidden}
.side{width:280px;flex:0 0 280px;height:100%;background:linear-gradient(180deg,#0f2744,#0b1a30);border-right:1px solid rgba(255,255,255,.08);display:flex;flex-direction:column}
.brand{padding:20px 18px 14px;border-bottom:1px solid rgba(255,255,255,.08)}
.brand b{display:block;font-size:22px;letter-spacing:2px;color:#fff}.brand span{display:block;font-size:11.5px;color:#94a3b8;margin-top:4px;line-height:1.4}
nav{flex:1;overflow-y:auto;padding:10px 10px 20px}
.sec{font-size:11px;font-weight:800;letter-spacing:1.2px;color:#64748b;margin:16px 8px 6px;text-transform:uppercase}
nav a{display:flex;align-items:center;gap:10px;padding:9px 10px;border-radius:9px;color:#cbd5e1;text-decoration:none;font-size:14px;font-weight:600;margin:2px 0;cursor:pointer}
nav a:hover{background:rgba(255,255,255,.06);color:#fff}
nav a.active{background:#1d4ed8;color:#fff}
nav a:focus-visible{outline:3px solid #facc15;outline-offset:1px}
nav a i{font-style:normal;width:22px;text-align:center;opacity:.9}
nav a small{margin-left:auto;font-size:11px;color:#94a3b8}nav a.active small{color:#dbeafe}
.foot{padding:12px 18px;font-size:11px;color:#64748b;border-top:1px solid rgba(255,255,255,.08)}
.foot a{color:#38bdf8;text-decoration:none}
.main{flex:1;min-width:0;height:100%;display:flex;flex-direction:column}
.bar{height:52px;flex:0 0 52px;display:flex;align-items:center;gap:12px;padding:0 18px;background:#0f172a;border-bottom:1px solid rgba(255,255,255,.08)}
.bar h1{font-size:16px;margin:0;font-weight:700;white-space:nowrap;overflow:hidden;text-overflow:ellipsis;flex:1}
.bar button{background:transparent;border:1px solid rgba(255,255,255,.15);color:#e5e7eb;border-radius:9px;height:36px;min-width:36px;padding:0 10px;font-size:15px;cursor:pointer}
.bar button:hover{background:rgba(255,255,255,.08)}
.bar button:focus-visible{outline:3px solid #facc15}
#menuBtn{display:none}
#logoutBtn{order:4}
.who{padding:10px 18px;font-size:12px;color:#cbd5e1;border-top:1px solid rgba(255,255,255,.08);display:none}
.who.on{display:block}.who b{color:#fff}.who small{display:block;color:#94a3b8;margin-top:2px}
.frame-wrap{flex:1;position:relative;background:#f1f5f9}
iframe{position:absolute;inset:0;width:100%;height:100%;border:0;background:#f1f5f9}
.loading{position:absolute;top:0;left:0;height:3px;width:0;background:#38bdf8;transition:width .4s;z-index:2}
.loading.on{width:70%}
.scrim{display:none}
@media (max-width:899px){
  .side{position:fixed;z-index:20;left:0;top:0;bottom:0;transform:translateX(-100%);transition:transform .22s;width:84vw;max-width:320px;box-shadow:0 0 40px rgba(0,0,0,.5)}
  body.menu-open .side{transform:none}
  body.menu-open .scrim{display:block;position:fixed;inset:0;background:rgba(0,0,0,.45);z-index:15}
  #menuBtn{display:inline-block}
  .bar{height:48px;flex-basis:48px;padding:0 10px;gap:8px}
  .bar h1{font-size:15px}
  .bar .wide{display:none}
  .lbl-d{display:none}
}
/* শুধু ডেস্কটপ: Home ও Reload বোতাম বাম পাশে, পেজের নাম ডান পাশে */
@media (min-width:900px){
  #homeBtn{order:1}
  #reloadBtn{order:2}
  .bar h1{order:3;text-align:right}
  .lbl-m{display:none}
}
</style></head><body>
<aside class="side" id="side">
  <div class="brand"><b>SNTT</b><span>Summit Oil &amp; Shipping Company Limited<br>Madanganj Tank Terminal, Narayanganj</span></div>
  <nav id="nav"><a data-url="/home" href="#/home"><i>⌂</i><span class="lbl-d">Home · SNTT</span><span class="lbl-m">Home · Shift Schedule</span></a></nav>
  <div class="who" id="who"></div>
  <div class="foot">Powered by <a href="https://rasvibe.xyz" target="_blank" rel="noopener">RasVibe</a></div>
</aside>
<div class="scrim" id="scrim"></div>
<section class="main">
  <div class="bar">
    <button id="menuBtn" aria-label="Menu">☰</button>
    <h1 id="title">SNTT</h1>
    <button id="homeBtn" class="wide" title="Home">⌂ Home</button>
    <button id="reloadBtn" aria-label="Reload" title="Reload">⟳</button>
    <button id="logoutBtn" title="লগআউট" aria-label="লগআউট">⎋<span class="wide"> লগআউট</span></button>
  </div>
  <div class="frame-wrap" id="frameWrap"><div class="loading" id="loading"></div></div>
</section>
<script>
window.__SNTT_SHELL = true;
var frameWrap = document.getElementById("frameWrap"), frame = null, nav = document.getElementById("nav"), titleEl = document.getElementById("title"), loading = document.getElementById("loading");
var current = "";
function routeFromHash(){ var h = decodeURIComponent((location.hash || "").replace(/^#/, "")); return /^\\/(home|admin$|about$|privacy$|ship\\?|tool\\/)/.test(h) ? h : "/home"; }
function setActive(url){
  var links = nav.querySelectorAll("a"); for (var i = 0; i < links.length; i++) links[i].classList.toggle("active", links[i].getAttribute("data-url") === url);
}
// প্রতিবার নতুন iframe: ব্রাউজার রিলোডে পুরনো iframe-এর পেজ ফিরিয়ে আনতে পারে না, তাই URL-এ থাকা পেজটাই খোলে
function load(url){
  current = url; loading.classList.add("on"); setActive(url); document.body.classList.remove("menu-open");
  var f = document.createElement("iframe"); f.id = "frame"; f.title = "SNTT";
  f.addEventListener("load", function(){ loading.classList.remove("on"); });
  f.src = url;
  if (frame && frame.parentNode) frame.parentNode.replaceChild(f, frame); else frameWrap.appendChild(f);
  frame = f;
}
window.snttNavigate = function(url){ if (url === current) return; history.pushState(null, "", "#" + url); load(url); };
window.snttPageLoaded = function(url, t){
  loading.classList.remove("on"); current = url; setActive(url);
  var a = nav.querySelector('a[data-url="' + url.replace(/"/g, '\\\\"') + '"]');
  var name = (a && a.getAttribute("data-name")) || t || "SNTT";
  if (url === "/home") name = homeTitle();
  titleEl.textContent = name; document.title = name + " — SNTT";
  if (("#" + url) !== decodeURIComponent(location.hash)) history.replaceState(null, "", "#" + url);
};
function homeTitle(){ return window.matchMedia("(min-width:900px)").matches ? "Home · SNTT" : "Home · Shift Schedule"; }
window.addEventListener("resize", function(){ if (current === "/home") { var n = homeTitle(); if (titleEl.textContent !== n) { titleEl.textContent = n; document.title = n + " — SNTT"; } } });
window.addEventListener("popstate", function(){ var r = routeFromHash(); if (r !== current) load(r); });
nav.addEventListener("click", function(e){ var a = e.target.closest("a[data-url]"); if (!a) return; e.preventDefault(); window.snttNavigate(a.getAttribute("data-url")); });
document.getElementById("menuBtn").onclick = function(){ document.body.classList.toggle("menu-open"); };
document.getElementById("scrim").onclick = function(){ document.body.classList.remove("menu-open"); };
document.getElementById("homeBtn").onclick = function(){ window.snttNavigate("/home"); };
document.getElementById("reloadBtn").onclick = function(){ load(current); };
// লগআউট: সেশন বাতিল, এই ব্রাউজারের অফলাইন কপি ও সেভ করা লেখা মুছে লগইন কার্ডে ফেরত
function wipeLocal(){
  var jobs = [];
  try { for (var i = localStorage.length - 1; i >= 0; i--) { var k = localStorage.key(i); if (k && k.indexOf("sntt") === 0) localStorage.removeItem(k); } } catch (e) {}
  try { if (window.caches) jobs.push(caches.keys().then(function(ks){ return Promise.all(ks.map(function(k){ return caches.delete(k); })); })); } catch (e) {}
  try { if (navigator.serviceWorker && navigator.serviceWorker.getRegistrations) jobs.push(navigator.serviceWorker.getRegistrations().then(function(rs){ return Promise.all(rs.map(function(r){ return r.unregister(); })); })); } catch (e) {}
  return Promise.all(jobs).catch(function(){});
}
function toLogin(){
  var done = false;
  function go(){ if (done) return; done = true; location.replace("/?out=" + Date.now()); }
  setTimeout(go, 2000); // কিছু অ্যাপের ভেতরে ক্যাশ মোছা শেষ হয় না, তখনও ২ সেকেন্ডে লগইন পেজে যাবে
  wipeLocal().then(go, go);
}
// কিছু অ্যাপের ভেতরে confirm() কাজ করে না, তাই নিজস্ব ছোট বক্স
function askLogout(yes){
  var old = document.getElementById("outAsk"); if (old) old.parentNode.removeChild(old);
  var w = document.createElement("div"); w.id = "outAsk";
  w.setAttribute("style", "position:fixed;inset:0;z-index:99999;background:rgba(0,0,0,.55);display:flex;align-items:center;justify-content:center;padding:16px");
  w.innerHTML = '<div style="background:#111827;color:#e5e7eb;border:1px solid #374151;border-radius:14px;padding:20px;max-width:320px;width:100%;text-align:center;font-family:system-ui,sans-serif">' +
    '<div style="font-size:17px;margin-bottom:16px">লগআউট করবেন?</div>' +
    '<div style="display:flex;gap:10px;justify-content:center">' +
    '<button id="outNo" style="flex:1;padding:10px;border-radius:10px;border:1px solid #4b5563;background:#1f2937;color:#e5e7eb;font-size:15px">না</button>' +
    '<button id="outYes" style="flex:1;padding:10px;border-radius:10px;border:0;background:#dc2626;color:#fff;font-size:15px">হ্যাঁ, লগআউট</button></div></div>';
  document.body.appendChild(w);
  function close(){ if (w.parentNode) w.parentNode.removeChild(w); }
  w.onclick = function(e){ if (e.target === w) close(); };
  document.getElementById("outNo").onclick = close;
  document.getElementById("outYes").onclick = function(){ this.disabled = true; this.textContent = "বের হচ্ছে..."; yes(); };
}
document.getElementById("logoutBtn").onclick = function(){
  askLogout(function(){
    var left = false; function leave(){ if (left) return; left = true; toLogin(); }
    setTimeout(leave, 5000);
    fetch("/api/logout", { method: "POST", credentials: "same-origin" }).then(leave, leave);
  });
};
fetch("/api/me", { cache: "no-store", credentials: "same-origin" }).then(function(r){
  if (r.status === 401) { toLogin(); return null; }
  return r.ok ? r.json() : null;
}).then(function(me){
  if (!me) return;
  var w = document.getElementById("who"); w.innerHTML = "";
  var b = document.createElement("b"); b.textContent = me.name || me.username; w.appendChild(b);
  var sm = document.createElement("small"); sm.textContent = "@" + me.username + (me.role === "admin" ? " · Admin" : ""); w.appendChild(sm);
  w.className = "who on";
  if (me.role === "admin") {
    var a = el("a", { "data-url": "/admin", "data-name": "Admin Panel", href: "#/admin" }); a.appendChild(el("i", {}, "⚙")); a.appendChild(document.createTextNode("Admin Panel"));
    var home = nav.querySelector('a[data-url="/home"]'); if (home && home.nextSibling) nav.insertBefore(a, home.nextSibling); else nav.appendChild(a);
    setActive(current);
  }
}).catch(function(){});
function el(tag, attrs, text){ var x = document.createElement(tag); for (var k in attrs) x.setAttribute(k, attrs[k]); if (text != null) x.textContent = text; return x; }
fetch("/nav.json").then(function(r){ return r.json(); }).then(function(d){
  if (d.tools && d.tools.length){
    nav.appendChild(el("div", { "class": "sec" }, "Tools"));
    d.tools.forEach(function(t){ var url = "/tool/" + encodeURIComponent(t.tag); var a = el("a", { "data-url": url, "data-name": t.name, href: "#" + url }); a.appendChild(el("i", {}, "🛠")); a.appendChild(document.createTextNode(t.name)); nav.appendChild(a); });
  }
  var ships = (d.ships || []).filter(function(s){ return !/version code/i.test(s.name); });
  if (ships.length){
    nav.appendChild(el("div", { "class": "sec" }, "Ship & Tank Calibration"));
    ships.forEach(function(s){
      var all = /^sntt all tank$/i.test(s.name);
      var url = all ? "/tool/" + encodeURIComponent("All Tank Calibration.html") : "/ship?name=" + encodeURIComponent(s.name) + "&c=" + Math.trunc(s.c);
      var a = el("a", { "data-url": url, "data-name": s.name, href: "#" + url }); a.appendChild(el("i", {}, all ? "🛢" : "🚢")); a.appendChild(document.createTextNode(s.name));
      if (!all) a.appendChild(el("small", {}, Math.trunc(s.c) + " tank")); nav.appendChild(a);
    });
  }
  addInfo();
  setActive(current);
}).catch(function(){ addInfo(); });
// মেনুর শেষে About ও Privacy Policy
function addInfo(){
  if (nav.querySelector('a[data-url="/about"]')) return;
  nav.appendChild(el("div", { "class": "sec" }, "Info"));
  [["/about", "About", "ℹ"], ["/privacy", "Privacy Policy", "🔒"]].forEach(function(x){ var a = el("a", { "data-url": x[0], "data-name": x[1], href: "#" + x[0] }); a.appendChild(el("i", {}, x[2])); a.appendChild(document.createTextNode(x[1])); nav.appendChild(a); });
}
history.replaceState(null, "", "#" + routeFromHash());
load(routeFromHash());
// অফলাইন কপি: প্রথমে পুরনো কপি দিয়ে খোলে, প্রতিবার সাইটে ঢুকলে পেছনে সব ডাটা আপডেট হয়
if ("serviceWorker" in navigator) {
  navigator.serviceWorker.register("/sw.js").then(function(){ return navigator.serviceWorker.ready; }).then(function(r){
    if (r.active) r.active.postMessage("refresh");
  }).catch(function(){});
}
</script></body></html>`;

// ---------- Service worker: সব পেজ/ডাটা ব্রাউজারে অফলাইনে রাখা ----------
// নিয়ম: আগে অফলাইন কপি দিয়ে সাথে সাথে খোলে, পেছনে নতুন কপি এনে রেখে দেয় (পরের বার নতুনটা দেখায়)।
const SW_JS = String.raw`const CACHE = "sntt-offline-v2";
const ORIGIN = self.location.origin;
let refreshing = null, lastRefresh = 0;

function isOwn(u){ return u.origin === ORIGIN; }
function skip(u){ return isOwn(u) && (u.pathname === "/sw.js" || u.pathname === "/precache.json" || u.pathname === "/health" || u.pathname === "/admin" || u.pathname.indexOf("/api/") === 0); }
function storable(res){ return !/no-store/i.test(res.headers.get("cache-control") || ""); }
async function wipe(){ try { await caches.delete(CACHE); } catch (e) {} }

// একটা URL নতুন করে আনা; কনটেন্ট না বদলালে (304) কিছু নামায় না
async function update(cache, url){
  const old = await cache.match(url);
  const headers = {};
  const et = old && old.headers.get("etag");
  if (et) headers["If-None-Match"] = et;
  const res = await fetch(url, { cache: "no-store", headers: headers, credentials: "same-origin" });
  if (res.status === 401) { await wipe(); return res; }
  if (res.status === 200 && !storable(res)) return res;
  if (res.status === 200) {
    const clean = res.redirected ? new Response(await res.blob(), { status: 200, headers: res.headers }) : res;
    await cache.put(url, clean.clone()); return clean;
  }
  if (res.status === 304 && old) return old;
  return res;
}

async function refreshAll(){
  const cache = await caches.open(CACHE);
  const r = await fetch("/precache.json", { cache: "no-store", credentials: "same-origin" });
  if (r.status === 401) { await wipe(); return; }
  if (!r.ok) return;
  const q = (await r.json()).slice();
  async function worker(){ while (q.length) { const u = q.shift(); try { await update(cache, new URL(u, ORIGIN).href); } catch (e) {} } }
  await Promise.all([worker(), worker(), worker(), worker()]);
  lastRefresh = Date.now();
}
function startRefresh(){
  if (refreshing) return refreshing;
  if (Date.now() - lastRefresh < 60000) return Promise.resolve();
  refreshing = refreshAll().catch(function(){}).then(function(){ refreshing = null; });
  return refreshing;
}

self.addEventListener("install", (e) => { self.skipWaiting(); e.waitUntil(startRefresh()); });
self.addEventListener("activate", (e) => {
  e.waitUntil((async () => {
    for (const k of await caches.keys()) if (k !== CACHE) await caches.delete(k);
    await self.clients.claim();
  })());
});
self.addEventListener("message", (e) => { if (e.data === "refresh") e.waitUntil(startRefresh()); });

const OFFLINE = '<!doctype html><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1"><title>SNTT</title><body style="font-family:system-ui;background:#0b1220;color:#e5e7eb;display:grid;place-items:center;min-height:90vh;margin:0"><div style="text-align:center;padding:20px"><h2>ইন্টারনেট নেই</h2><p style="color:#9ca3af">এই পেজটি এখনো অফলাইনে রাখা হয়নি। ইন্টারনেট চালু করে একবার সাইটটি খুলুন।</p><a href="/" target="_top" style="color:#38bdf8">SNTT Home</a></div></body>';

self.addEventListener("fetch", (e) => {
  const req = e.request;
  if (req.method !== "GET") return;
  const u = new URL(req.url);
  if (u.protocol !== "https:" && u.protocol !== "http:") return;
  if (skip(u)) return;
  if (!isOwn(u) && !["script", "style", "font"].includes(req.destination)) return;
  e.respondWith((async () => {
    const cache = await caches.open(CACHE);
    const key = isOwn(u) ? u.origin + u.pathname + u.search : req;
    // পেজ (navigation) সবসময় আগে সার্ভার থেকে: লগইন বাতিল হলে পুরনো কপি দেখাবে না; শুধু নেট না থাকলে অফলাইন কপি
    if (req.mode === "navigate" && isOwn(u)) {
      try { return await update(cache, key); }
      catch (err) {
        const off = await cache.match(key, { ignoreVary: true });
        return off || new Response(OFFLINE, { status: 503, headers: { "content-type": "text/html; charset=utf-8" } });
      }
    }
    const hit = await cache.match(key, { ignoreVary: true });
    const fresh = (isOwn(u)
      ? update(cache, key)
      : fetch(req).then((res) => { if (res && (res.ok || res.type === "opaque")) cache.put(req, res.clone()); return res; })
    ).catch(() => null);
    if (hit) { e.waitUntil(fresh); return hit; }
    const res = await fresh;
    if (res) return res;
    if (req.mode === "navigate") return new Response(OFFLINE, { status: 503, headers: { "content-type": "text/html; charset=utf-8" } });
    return Response.error();
  })());
});
`;
