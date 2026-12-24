// RasVibe stats worker (stats.rasvibe.xyz)
// App থেকে নামহীন device ID দিয়ে "open" ও "hb" (heartbeat) ping নেয় এবং D1 (rasvibe-stats)-এ রাখে।
// admin.rasvibe.xyz: পাসওয়ার্ড (Basic Auth) দেওয়া গোপন ড্যাশবোর্ড। ADMIN_USER ও ADMIN_PASSWORD
// Cloudflare-এ Worker secret হিসেবে না থাকলে ড্যাশবোর্ড বন্ধ থাকে।

const ID_RE = /^[A-Za-z0-9-]{16,64}$/;
const BD_OFFSET_MS = 6 * 60 * 60 * 1000; // বাংলাদেশ সময় (UTC+6) অনুযায়ী দিন গণনা

function clip(v, n) {
  if (v === undefined || v === null) return null;
  const s = String(v).trim();
  return s ? s.slice(0, n) : null;
}

function bdDay(ms) {
  return new Date(ms + BD_OFFSET_MS).toISOString().slice(0, 10);
}

function json(status, obj) {
  return new Response(JSON.stringify(obj), {
    status,
    headers: { "content-type": "application/json", "cache-control": "no-store" },
  });
}

async function handlePing(request, env) {
  let body;
  try {
    const text = await request.text();
    if (text.length > 2000) return json(413, { ok: false });
    body = JSON.parse(text);
  } catch (e) {
    return json(400, { ok: false, error: "bad_json" });
  }
  const id = clip(body.id, 64);
  if (!id || !ID_RE.test(id)) return json(400, { ok: false, error: "bad_id" });

  const ev = body.ev === "hb" ? "hb" : "open";
  const now = Date.now();
  const day = bdDay(now);
  const platform = body.tv === true || body.tv === "true" || body.tv === 1 ? "tv" : "mobile";
  const version = clip(body.v, 24);
  const model = clip(body.model, 64);
  const sdk = Number.isFinite(Number(body.sdk)) ? Math.trunc(Number(body.sdk)) : null;
  const country = clip(request.cf && request.cf.country, 4);

  const stmts = [];
  if (ev === "open") {
    stmts.push(
      env.DB.prepare(
        `INSERT INTO devices (id, first_seen, last_seen, platform, version, model, sdk, country, opens)
         VALUES (?1, ?2, ?2, ?3, ?4, ?5, ?6, ?7, 1)
         ON CONFLICT(id) DO UPDATE SET last_seen = ?2, platform = ?3,
           version = COALESCE(?4, version), model = COALESCE(?5, model),
           sdk = COALESCE(?6, sdk), country = COALESCE(?7, country), opens = opens + 1`
      ).bind(id, now, platform, version, model, sdk, country)
    );
  } else {
    // heartbeat: শুধু last_seen; device না থাকলে নতুন করে যোগ
    stmts.push(
      env.DB.prepare(
        `INSERT INTO devices (id, first_seen, last_seen, platform, version, model, sdk, country, opens)
         VALUES (?1, ?2, ?2, ?3, ?4, ?5, ?6, ?7, 0)
         ON CONFLICT(id) DO UPDATE SET last_seen = ?2`
      ).bind(id, now, platform, version, model, sdk, country)
    );
  }
  stmts.push(
    env.DB.prepare(`INSERT OR IGNORE INTO daily (day, id, platform) VALUES (?1, ?2, ?3)`).bind(day, id, platform)
  );

  try {
    await env.DB.batch(stmts);
  } catch (e) {
    return json(500, { ok: false });
  }
  return json(200, { ok: true });
}

// ---------------- Admin dashboard (admin.rasvibe.xyz) ----------------
const ADMIN_HOST = "admin.rasvibe.xyz";
const STATS_HOST = "stats.rasvibe.xyz";
const ONLINE_WINDOW_MS = 11 * 60 * 1000; // heartbeat প্রতি ৫ মিনিট, তাই ১১ মিনিটের মধ্যে দেখা গেলে "অনলাইন"
const FAIL_LIMIT = 10; // ১৫ মিনিটে একই IP থেকে ১০ বার ভুল পাসওয়ার্ড দিলে সাময়িক ব্লক
const FAIL_WINDOW_MS = 15 * 60 * 1000;

const SEC_HEADERS = {
  "cache-control": "no-store",
  "x-robots-tag": "noindex, nofollow",
  "x-frame-options": "DENY",
  "x-content-type-options": "nosniff",
  "referrer-policy": "no-referrer",
  "content-security-policy": "default-src 'none'; style-src 'unsafe-inline'; img-src data:; base-uri 'none'; form-action 'none'; frame-ancestors 'none'",
};

function adminText(status, text, extra) {
  return new Response(text, { status, headers: { ...SEC_HEADERS, "content-type": "text/plain; charset=utf-8", ...(extra || {}) } });
}

async function sha256(s) {
  return new Uint8Array(await crypto.subtle.digest("SHA-256", new TextEncoder().encode(s)));
}

async function safeEqual(a, b) {
  const [x, y] = await Promise.all([sha256(a), sha256(b)]);
  let d = 0;
  for (let i = 0; i < x.length; i++) d |= x[i] ^ y[i];
  return d === 0;
}

function esc(v) {
  return String(v === null || v === undefined ? "" : v)
    .replace(/&/g, "&amp;").replace(/</g, "&lt;").replace(/>/g, "&gt;").replace(/"/g, "&quot;");
}

function bdTime(ms) {
  if (!ms) return "";
  return new Date(ms + BD_OFFSET_MS).toISOString().slice(0, 16).replace("T", " ");
}

function ago(ms, now) {
  const s = Math.max(0, Math.round((now - ms) / 1000));
  if (s < 60) return s + " সেকেন্ড আগে";
  if (s < 3600) return Math.round(s / 60) + " মিনিট আগে";
  if (s < 86400) return Math.round(s / 3600) + " ঘণ্টা আগে";
  return Math.round(s / 86400) + " দিন আগে";
}

async function checkAuth(request, env) {
  const user = env.ADMIN_USER, pass = env.ADMIN_PASSWORD;
  if (!user || !pass || String(pass).length < 10) {
    return adminText(503, "Admin dashboard এখনো চালু হয়নি: Cloudflare-এ ADMIN_USER ও ADMIN_PASSWORD (কমপক্ষে ১০ অক্ষর) secret যোগ করুন।");
  }
  const ip = request.headers.get("cf-connecting-ip") || "unknown";
  const now = Date.now();
  const row = await env.DB.prepare("SELECT count, window_start FROM admin_fail WHERE ip = ?1").bind(ip).first();
  const inWindow = row && now - row.window_start < FAIL_WINDOW_MS;
  if (inWindow && row.count >= FAIL_LIMIT) {
    return adminText(429, "অনেকবার ভুল পাসওয়ার্ড দেওয়া হয়েছে। ১৫ মিনিট পরে আবার চেষ্টা করুন।", { "retry-after": "900" });
  }
  let ok = false;
  const h = request.headers.get("authorization") || "";
  if (h.startsWith("Basic ")) {
    try {
      const raw = new TextDecoder().decode(Uint8Array.from(atob(h.slice(6)), (c) => c.charCodeAt(0)));
      const i = raw.indexOf(":");
      if (i >= 0) {
        const [u, p] = await Promise.all([safeEqual(raw.slice(0, i), user), safeEqual(raw.slice(i + 1), pass)]);
        ok = u && p;
      }
    } catch (e) { ok = false; }
    if (!ok) {
      await env.DB.prepare(
        `INSERT INTO admin_fail (ip, count, window_start) VALUES (?1, 1, ?2)
         ON CONFLICT(ip) DO UPDATE SET
           count = CASE WHEN ?2 - window_start < ?3 THEN count + 1 ELSE 1 END,
           window_start = CASE WHEN ?2 - window_start < ?3 THEN window_start ELSE ?2 END`
      ).bind(ip, now, FAIL_WINDOW_MS).run();
      await new Promise((r) => setTimeout(r, 800));
    }
  }
  if (ok) {
    if (row) await env.DB.prepare("DELETE FROM admin_fail WHERE ip = ?1").bind(ip).run();
    return null;
  }
  return adminText(401, "লগইন প্রয়োজন", { "www-authenticate": 'Basic realm="RasVibe Admin", charset="UTF-8"' });
}

async function adminData(env, pub) {
  const now = Date.now();
  const today = bdDay(now);
  const yesterday = bdDay(now - 86400000);
  const since30 = bdDay(now - 29 * 86400000);
  const todayStartUtc = Date.parse(today + "T00:00:00Z") - BD_OFFSET_MS;
  const q = (sql, ...b) => env.DB.prepare(sql).bind(...b);
  const res = await env.DB.batch([
    q("SELECT COUNT(*) n, SUM(platform='tv') tv FROM devices WHERE last_seen >= ?1", now - ONLINE_WINDOW_MS),
    q("SELECT COUNT(*) n, SUM(platform='tv') tv FROM daily WHERE day = ?1", today),
    q("SELECT COUNT(*) n FROM daily WHERE day = ?1", yesterday),
    q("SELECT COUNT(*) n, SUM(platform='tv') tv FROM devices"),
    q("SELECT COUNT(*) n FROM devices WHERE first_seen >= ?1", todayStartUtc),
    q("SELECT COUNT(DISTINCT id) n FROM daily WHERE day >= ?1", bdDay(now - 6 * 86400000)),
    q("SELECT COUNT(DISTINCT id) n FROM daily WHERE day >= ?1", since30),
    q("SELECT day, COUNT(*) n FROM daily WHERE day >= ?1 GROUP BY day ORDER BY day", since30),
    q("SELECT COALESCE(version,'?') k, COUNT(*) n FROM devices WHERE last_seen >= ?1 GROUP BY k ORDER BY n DESC LIMIT 8", now - 30 * 86400000),
    q("SELECT COALESCE(country,'?') k, COUNT(*) n FROM devices WHERE last_seen >= ?1 GROUP BY k ORDER BY n DESC LIMIT 8", now - 30 * 86400000),
    ...(pub ? [] : [q("SELECT id, platform, version, model, sdk, country, first_seen, last_seen, opens FROM devices ORDER BY last_seen DESC LIMIT 200")]),
  ]);
  const one = (i) => (res[i].results && res[i].results[0]) || {};
  return {
    now, today,
    online: one(0), todayU: one(1), yesterdayN: one(2).n || 0, total: one(3), newToday: one(4).n || 0,
    wau: one(5).n || 0, mau: one(6).n || 0,
    daily: res[7].results || [], versions: res[8].results || [], countries: res[9].results || [], devices: pub ? [] : (res[10].results || []),
  };
}

function renderDashboard(d, pub) {
  const map = Object.fromEntries(d.daily.map((r) => [r.day, r.n]));
  const days = [];
  for (let i = 29; i >= 0; i--) { const k = bdDay(d.now - i * 86400000); days.push([k, map[k] || 0]); }
  const max = Math.max(1, ...days.map((x) => x[1]));
  const bars = days.map(([k, n]) =>
    `<div class="bar" title="${esc(k)}: ${n} জন"><span style="height:${Math.round((n / max) * 100)}%"></span><em>${esc(k.slice(8))}</em></div>`).join("");
  const card = (label, value, sub) => `<div class="card"><div class="lbl">${label}</div><div class="val">${esc(value)}</div>${sub ? `<div class="sub">${sub}</div>` : ""}</div>`;
  const list = (rows) => rows.length ? rows.map((r) => `<li><span>${esc(r.k)}</span><b>${r.n}</b></li>`).join("") : "<li><span>এখনো ডাটা নেই</span></li>";
  const n = (v) => v || 0;
  const rows = d.devices.map((r) => {
    const on = d.now - r.last_seen < ONLINE_WINDOW_MS;
    return `<tr><td><i class="dot ${on ? "on" : ""}"></i><code>${esc(String(r.id).slice(0, 8))}</code></td><td>${r.platform === "tv" ? "📺 টিভি" : "📱 মোবাইল"}</td><td>${esc(r.model)}</td><td>${esc(r.version)}</td><td>${esc(r.sdk)}</td><td>${esc(r.country)}</td><td>${esc(bdTime(r.first_seen))}</td><td title="${esc(bdTime(r.last_seen))}">${esc(ago(r.last_seen, d.now))}</td><td>${n(r.opens)}</td></tr>`;
  }).join("");
  return `<!doctype html><html lang="bn"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1">
${pub ? `<meta name="description" content="RasVibe অ্যাপের লাইভ স্ট্যাটাস: এখন অনলাইন, আজ, গত ৭ ও ৩০ দিনের ব্যবহারকারী, অ্যাপ ভার্সন ও দেশভিত্তিক হিসাব।"><link rel="canonical" href="https://${STATS_HOST}/">` : `<meta name="robots" content="noindex,nofollow">`}<meta http-equiv="refresh" content="60"><title>${pub ? "RasVibe Status" : "RasVibe Admin"}</title>
<style>
*{box-sizing:border-box}body{margin:0;font-family:system-ui,-apple-system,"Noto Sans Bengali",sans-serif;background:#0b0f17;color:#e5e7eb}
.wrap{max-width:1200px;margin:0 auto;padding:20px}h1{font-size:22px;margin:0}h2{font-size:16px;margin:28px 0 10px;color:#cbd5e1}
.top{display:flex;justify-content:space-between;align-items:baseline;flex-wrap:wrap;gap:8px}.muted{color:#9ca3af;font-size:13px}
.grid{display:grid;grid-template-columns:repeat(auto-fit,minmax(160px,1fr));gap:12px;margin-top:16px}
.card{background:#121826;border:1px solid #1f2937;border-radius:12px;padding:14px}.lbl{color:#9ca3af;font-size:13px}.val{font-size:30px;font-weight:700;margin-top:4px}.sub{color:#9ca3af;font-size:12px;margin-top:2px}
.card.hi{border-color:#16a34a}.card.hi .val{color:#4ade80}
.chart{display:flex;align-items:flex-end;gap:3px;height:160px;background:#121826;border:1px solid #1f2937;border-radius:12px;padding:12px 10px 22px}
.bar{flex:1;height:100%;display:flex;flex-direction:column;justify-content:flex-end;position:relative}.bar span{display:block;background:#e50914;border-radius:3px 3px 0 0;min-height:2px}
.bar em{position:absolute;bottom:-18px;left:0;right:0;text-align:center;font-style:normal;font-size:10px;color:#6b7280}
.two{display:grid;grid-template-columns:repeat(auto-fit,minmax(260px,1fr));gap:12px}ul{list-style:none;margin:0;padding:6px 14px;background:#121826;border:1px solid #1f2937;border-radius:12px}
li{display:flex;justify-content:space-between;padding:7px 0;border-bottom:1px solid #1f2937;font-size:14px}li:last-child{border:0}
.tbl{overflow-x:auto;background:#121826;border:1px solid #1f2937;border-radius:12px}table{width:100%;border-collapse:collapse;font-size:13px;white-space:nowrap}
th,td{padding:8px 10px;text-align:left;border-bottom:1px solid #1f2937}th{color:#9ca3af;font-weight:600;background:#0f1520}
.dot{display:inline-block;width:8px;height:8px;border-radius:50%;background:#374151;margin-right:6px}.dot.on{background:#22c55e}code{color:#cbd5e1}
</style></head><body><div class="wrap">
<div class="top"><h1>${pub ? "RasVibe Status" : "RasVibe Admin"}</h1><div class="muted">বাংলাদেশ সময় ${esc(bdTime(d.now))} · প্রতি ১ মিনিটে নিজে থেকে রিফ্রেশ</div></div>
<div class="grid">
${card("এখন অনলাইন", n(d.online.n), `📺 টিভি ${n(d.online.tv)} · 📱 মোবাইল ${n(d.online.n) - n(d.online.tv)}`).replace('class="card"', 'class="card hi"')}
${card("আজ ঢুকেছে", n(d.todayU.n), `📺 ${n(d.todayU.tv)} · 📱 ${n(d.todayU.n) - n(d.todayU.tv)}`)}
${card("গতকাল", d.yesterdayN)}
${card("আজ নতুন ডিভাইস", d.newToday)}
${card("গত ৭ দিন", d.wau, "আলাদা ডিভাইস")}
${card("গত ৩০ দিন", d.mau, "আলাদা ডিভাইস")}
${card("মোট ডিভাইস", n(d.total.n), `📺 ${n(d.total.tv)} · 📱 ${n(d.total.n) - n(d.total.tv)}`)}
</div>
<h2>গত ৩০ দিনে প্রতিদিন কতজন ঢুকেছে</h2><div class="chart">${bars}</div>
<div class="two"><div><h2>অ্যাপ ভার্সন (গত ৩০ দিন)</h2><ul>${list(d.versions)}</ul></div><div><h2>দেশ (গত ৩০ দিন)</h2><ul>${list(d.countries)}</ul></div></div>
${pub ? "" : `<h2>ডিভাইসের তালিকা (সর্বশেষ ২০০টি)</h2>
<div class="tbl"><table><thead><tr><th>ডিভাইস</th><th>ধরন</th><th>মডেল</th><th>ভার্সন</th><th>Android SDK</th><th>দেশ</th><th>প্রথম দেখা</th><th>শেষ দেখা</th><th>কতবার খুলেছে</th></tr></thead>
<tbody>${rows || '<tr><td colspan="9" class="muted">এখনো কোনো ডিভাইস আসেনি। নতুন APK ইনস্টল করে অ্যাপ খুললে এখানে দেখা যাবে।</td></tr>'}</tbody></table></div>`}
<p class="muted">ডিভাইস ID নামহীন (অ্যাপ নিজে তৈরি করে)। কারো নাম বা ফোন নম্বর রাখা হয় না।</p>
</div></body></html>`;
}

async function handleAdmin(request, env) {
  if (request.method !== "GET" && request.method !== "HEAD") return adminText(405, "Method not allowed");
  const url = new URL(request.url);
  if (url.pathname === "/robots.txt") return adminText(200, "User-agent: *\nDisallow: /\n");
  const denied = await checkAuth(request, env);
  if (denied) return denied;
  if (url.pathname !== "/") return adminText(404, "Not found");
  const html = renderDashboard(await adminData(env));
  return new Response(html, { status: 200, headers: { ...SEC_HEADERS, "content-type": "text/html; charset=utf-8" } });
}

// ---------------- Public status page (stats.rasvibe.xyz/) ----------------
// Admin ড্যাশবোর্ডের সবকিছু, শুধু ডিভাইসের তালিকা ছাড়া। পাসওয়ার্ড লাগে না, Google-এ index হতে পারে।
const PUB_HEADERS = {
  "x-content-type-options": "nosniff",
  "referrer-policy": "strict-origin-when-cross-origin",
  "x-frame-options": "DENY",
  "content-security-policy": "default-src 'none'; style-src 'unsafe-inline'; img-src data:; base-uri 'none'; form-action 'none'; frame-ancestors 'none'",
};
async function handleStatus(request, env, url) {
  if (request.method !== "GET" && request.method !== "HEAD") return new Response("Method not allowed", { status: 405 });
  const p = url.pathname;
  if (p === "/robots.txt") return new Response(`User-agent: *\nAllow: /\n\nSitemap: https://${STATS_HOST}/sitemap.xml\n`, { headers: { ...PUB_HEADERS, "content-type": "text/plain; charset=utf-8", "cache-control": "public, max-age=3600" } });
  if (p === "/sitemap.xml") return new Response(`<?xml version="1.0" encoding="UTF-8"?>\n<urlset xmlns="http://www.sitemaps.org/schemas/sitemap/0.9">\n  <url><loc>https://${STATS_HOST}/</loc><lastmod>${bdDay(Date.now())}</lastmod><changefreq>hourly</changefreq><priority>0.5</priority></url>\n</urlset>\n`, { headers: { ...PUB_HEADERS, "content-type": "application/xml; charset=utf-8", "cache-control": "public, max-age=3600" } });
  if (p !== "/" && p !== "/index.html") return new Response("Not found", { status: 404, headers: PUB_HEADERS });
  const html = renderDashboard(await adminData(env, true), true);
  return new Response(html, { status: 200, headers: { ...PUB_HEADERS, "content-type": "text/html; charset=utf-8", "cache-control": "public, max-age=30" } });
}

export default {
  async fetch(request, env) {
    const url = new URL(request.url);
    if (url.hostname === ADMIN_HOST) return handleAdmin(request, env);
    if (url.pathname === "/ping") {
      if (request.method === "POST") return handlePing(request, env);
      return json(405, { ok: false });
    }
    if (url.pathname === "/health") return json(200, { ok: true });
    if (url.hostname === STATS_HOST) return handleStatus(request, env, url);
    return new Response("Not found", { status: 404 });
  },
};
