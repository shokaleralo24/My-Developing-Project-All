# RasVibe-Website (private)

**rasvibe.xyz** ওয়েবসাইট আর **api.rasvibe.xyz** API — দুটোরই সব ফাইল এখানে।
GitHub-এ ফাইল edit/upload করে **Commit changes** চাপলেই কয়েক মিনিটের মধ্যে Cloudflare-এ live হয়ে যায়।
Cloudflare-এ গিয়ে ফাইল মুছে আবার আপলোড করতে হয় না, domain বা link-ও বদলায় না।

## ফোল্ডার
| ফোল্ডার | কী আছে | কোথায় যায় |
| --- | --- | --- |
| `site/` | `index.html`, `RasVibe.apk`, লোগো ও ছবি | Cloudflare Worker `rasvibe` → rasvibe.xyz, www, app, apk, movie, live, sports, tv |
| `worker/` | `api-worker.js` | Cloudflare Worker `api-worker` → api.rasvibe.xyz |
| `app-data/` | আগের `RasVibe-App-All-Data` repo-র সব ফাইল (SNTT পেজ, জাহাজের ডাটা ইত্যাদি) | Cloudflare Worker `rasvibe-sntt` → sntt.rasvibe.xyz |
| `sntt/` | `sntt-worker.js` (SNTT ওয়েবসাইটের shell) | Cloudflare Worker `rasvibe-sntt` |
| `stats/` | অ্যাপের ব্যবহারকারী গণনা ও admin পেজ | stats.rasvibe.xyz, admin.rasvibe.xyz |

## রোজকার কাজ
- **HTML বদলানো:** `site/index.html` খুলুন → ✏️ (Edit) → বদলান → **Commit changes**।
- **নতুন APK:** `site/` ফোল্ডারে **Add file → Upload files** → ফাইলের নাম অবশ্যই `RasVibe.apk` → **Commit changes**। পুরনোটা বদলে যাবে, link একই থাকবে (https://rasvibe.xyz/RasVibe.apk)। একটা ফাইল সর্বোচ্চ 25 MB।
- **SNTT-এর ডাটা/পেজ বদলানো:** `app-data/` ফোল্ডারের ফাইল edit বা upload করে **Commit changes**। sntt.rasvibe.xyz নিজে থেকেই আপডেট হবে। (`app-data/RasVibe.apk` ওয়েবে যায় না; ডাউনলোডের APK `site/RasVibe.apk`।)
- Deploy হলো কি না: repo-র **Actions** ট্যাব (সবুজ ✓ = live)। হাতে চালাতে: Actions → workflow → **Run workflow**।

## একবারের সেটআপ
Settings → Secrets and variables → Actions → **Secrets** ট্যাবে `CLOUDFLARE_API_TOKEN` রাখুন।
Token বানাতে: Cloudflare → My Profile → API Tokens → Create Token → "Edit Cloudflare Workers" টেমপ্লেট।

Account ID (`CLOUDFLARE_ACCOUNT_ID`) Variables-এ রাখা আছে। Worker-এর নাম ডিফল্ট `rasvibe` ও `api-worker`; বদলাতে চাইলে Variables-এ `CF_SITE_WORKER` / `CF_WORKER_NAME` দিন।
