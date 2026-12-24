/* RasVibe Android TV remote layer.
 * Injected by the app (TV only) into the same Home UI and Playlist pages the phone uses.
 * Adds D-pad focus: arrow keys move between cards/buttons, OK opens, Back closes popups. */
(function () {
  // Active only when this document really has the TV layer (the page can replace its document,
  // which used to leave a phone layout on TV with the old "already added" flag still set)
  if (window.__rasTvRemote && document.getElementById('rasTvRemoteCss')) return;
  window.__rasTvRemote = true;
  var oldCss = document.getElementById('rasTvRemoteCss');
  if (oldCss && oldCss.parentNode) oldCss.parentNode.removeChild(oldCss);

  var FOCUSABLE = [
    'a[href]', 'button', 'input', 'select', 'textarea', '[onclick]', '[tabindex]',
    '.card', '.cat-card', '.cat-btn', '.ltv-card', '.ltv-fallback', '.movie-card', '.movie-act-btn',
    '.poster-fav-btn', '.view-icon-btn', '.video-option', '.close', '.rv-share-close', '.rtv-btn'
  ].join(',');
  var OVERLAYS = '.modal.show, .rv-share-backdrop.show, [role="dialog"][aria-modal="true"]';
  var current = null;

  var css = document.createElement('style');
  css.id = 'rasTvRemoteCss';
  css.textContent = [
    '.rtv-focus{outline:3px solid #22c55e!important;outline-offset:2px!important;',
    'box-shadow:0 0 0 6px rgba(34,197,94,.28),0 8px 22px rgba(0,0,0,.45)!important;',
    'transform:scale(1.05);transition:transform .12s ease;z-index:5;position:relative}',
    '.rtv-focus.movie-act-btn,.rtv-focus.poster-fav-btn,.rtv-focus.view-icon-btn,.rtv-focus.cat-btn,',
    'button.rtv-focus,input.rtv-focus,select.rtv-focus{transform:none}',
    '*:focus{outline:none}',
    '.movie-grid:not(.list-view){grid-template-columns:repeat(6,minmax(0,1fr))!important}',
    '.rtv-bar{display:flex;gap:10px;align-items:center;justify-content:flex-start;padding:10px 12px 4px}',
    '.rtv-bar .rtv-name{font-weight:800;font-size:17px;color:#10b981;margin-left:auto;letter-spacing:.3px}',
    '.rtv-btn{background:#161b22;color:#e5e7eb;border:1px solid #30363d;border-radius:10px;',
    'padding:8px 14px;font-size:14px;font-weight:700;cursor:pointer}',
    // TV: no small icons on movie cards; hold OK on a card for Favorite / Details / Share
    '.movie-card .movie-actions{display:none!important}',
    '.rtv-pop{position:fixed;inset:0;z-index:99999;background:rgba(0,0,0,.6);display:flex;align-items:center;justify-content:center}',
    '.rtv-pop-box{background:#11151c;border:1px solid #30363d;border-radius:16px;padding:18px;width:min(380px,86vw);',
    'box-shadow:0 20px 60px rgba(0,0,0,.6)}',
    '.rtv-pop-title{font-weight:800;font-size:17px;color:#f3f4f6;margin-bottom:12px;line-height:1.35;',
    'display:-webkit-box;-webkit-line-clamp:2;-webkit-box-orient:vertical;overflow:hidden}',
    '.rtv-pop-btn{display:block;width:100%;text-align:left;margin-top:8px;background:#161b22;color:#e5e7eb;',
    'border:1px solid #30363d;border-radius:10px;padding:11px 14px;font-size:15px;font-weight:700;cursor:pointer}'
  ].join('');
  (document.head || document.documentElement).appendChild(css);

  function send(v) {
    try {
      if (window.AppInventor && window.AppInventor.setWebViewString) window.AppInventor.setWebViewString(v);
      else if (window.CustomWebView && window.CustomWebView.setWebViewString) window.CustomWebView.setWebViewString(v);
    } catch (e) {}
  }

  // Home page only: the phone's top bar (menu / settings) is native and hidden on TV, so add one in the page.
  function addBar() {
    if (!document.getElementById('liveWrapper') || document.getElementById('rtvBar')) return;
    var bar = document.createElement('div');
    bar.id = 'rtvBar';
    bar.className = 'rtv-bar';
    bar.innerHTML = '<button type="button" class="rtv-btn" id="rtvMenu">&#9776; Menu</button>' +
      '<button type="button" class="rtv-btn" id="rtvSearch">&#128269; Search</button>' +
      '<button type="button" class="rtv-btn" id="rtvFavs">&#9733; Favorites</button>' +
      '<button type="button" class="rtv-btn" id="rtvDownloads">&#11015; Downloads</button>' +
      '<button type="button" class="rtv-btn" id="rtvSettings">&#9881; Settings</button>' +
      '<span class="rtv-name">RasVibe</span>';
    document.body.insertBefore(bar, document.body.firstChild);
    document.getElementById('rtvMenu').onclick = function () { send('OPEN_MENU'); };
    // Search: the app shows its own text box at the top (the TV keyboard works reliably with it)
    document.getElementById('rtvSearch').onclick = function () { send('OPEN_SEARCH'); };
    document.getElementById('rtvFavs').onclick = function () { send('OPEN_FAVS'); };
    document.getElementById('rtvDownloads').onclick = function () { send('OPEN_DOWNLOADS'); };
    document.getElementById('rtvSettings').onclick = function () { send('OPEN_SETTINGS'); };
  }

  // Search box in the top bar: typing filters the page (the page's own filterMatches)
  var searchTimer = null, searchOn = false;
  function runSearch(q) {
    q = (q || '').trim();
    searchOn = q !== '';
    try { if (typeof window.filterMatches === 'function') window.filterMatches(q); } catch (e) {}
  }
  // Back while searching: stop the search and show the whole page again
  function clearSearch() {
    clearTimeout(searchTimer);
    var had = searchOn;
    if (had) { runSearch(''); send('TV_SEARCH_CLEARED'); }
    var b = document.getElementById('rtvSearch');
    if (b) setFocus(b);
    return had;
  }
  window.rtvSetSearch = function (q) { runSearch(q); };
  window.rtvSearchDone = function () {
    // Keyboard closed: the remote goes to the first result
    var list = candidates();
    for (var i = 0; i < list.length; i++) if (list[i].matches('.movie-card,.card')) { setFocus(list[i]); return; }
  };
  // Back from the video player: nothing in the page may hold the keyboard
  window.rtvNoKeyboard = function () {
    var a = document.activeElement;
    if (a && a.matches && a.matches('input,textarea')) try { a.blur(); } catch (e) {}
  };

  // Long press on a movie card: popup with Favorite / Details / Share (the card's own hidden buttons do the work)
  var popupEl = null;
  function closeCardPopup() {
    if (popupEl && popupEl.parentNode) popupEl.parentNode.removeChild(popupEl);
    popupEl = null;
  }
  function openCardPopup(card) {
    if (!card) return;
    closeCardPopup();
    var fav = card.querySelector('.poster-fav-btn');
    var det = card.querySelector('.poster-detail-btn, .movie-options-chip');
    var shr = card.querySelector('.movie-share-btn');
    var box = document.createElement('div');
    box.className = 'rtv-pop';
    box.setAttribute('role', 'dialog');
    box.setAttribute('aria-modal', 'true');
    var inner = document.createElement('div');
    inner.className = 'rtv-pop-box';
    var t = document.createElement('div');
    t.className = 'rtv-pop-title';
    t.textContent = card.getAttribute('data-title') || '';
    inner.appendChild(t);
    function add(label, target, cls) {
      var b = document.createElement('button');
      b.type = 'button';
      b.className = 'rtv-pop-btn' + (cls ? ' ' + cls : '');
      b.textContent = label;
      b.onclick = function () {
        closeCardPopup();
        if (target) { try { target.click(); } catch (e) {} }
        refocusSoon();
      };
      inner.appendChild(b);
      return b;
    }
    if (fav) add(fav.classList.contains('active') ? '\u2605  Remove from Favorites' : '\u2606  Add to Favorites', fav);
    if (det) add(det.classList.contains('movie-options-chip') ? '\u2139  Details / Options' : '\u2139  Details', det);
    if (shr) add('\u21AA  Share', shr);
    add('\u2715  Close', null, 'close');
    box.appendChild(inner);
    box.addEventListener('click', function (e) { if (e.target === box) { closeCardPopup(); refocusSoon(); } });
    document.body.appendChild(box);
    popupEl = box;
    pageFocus = card;
    lastScope = box;
    var first = inner.querySelector('.rtv-pop-btn');
    if (first) setFocus(first);
  }
  window.rtvOpenCardPopup = function () {
    if (current && current.matches('.movie-card')) { openCardPopup(current); return true; }
    return false;
  };

  function visible(el) {
    if (!el || !el.getClientRects().length) return false;
    var r = el.getBoundingClientRect();
    if (r.width < 4 || r.height < 4) return false;
    var s = window.getComputedStyle(el);
    if (s.visibility === 'hidden' || s.display === 'none' || parseFloat(s.opacity) === 0) return false;
    if (el.disabled) return false;
    // Hidden by an ancestor with visibility/opacity
    for (var p = el.parentElement; p && p !== document.body; p = p.parentElement) {
      var ps = window.getComputedStyle(p);
      if (ps.display === 'none' || ps.visibility === 'hidden' || parseFloat(ps.opacity) === 0) return false;
    }
    return true;
  }

  function scopeRoot() {
    var list = document.querySelectorAll(OVERLAYS);
    for (var i = list.length - 1; i >= 0; i--) if (visible(list[i])) return list[i];
    return document.body;
  }

  function candidates() {
    var root = scopeRoot();
    var all = root.querySelectorAll(FOCUSABLE);
    var out = [];
    for (var i = 0; i < all.length; i++) {
      var el = all[i];
      if (el.getAttribute('tabindex') === '-1' && !el.matches('.card,.movie-card,.ltv-card,.cat-card')) continue;
      // Skip a card's inner wrapper that is itself inside another candidate card (keep outer card + its buttons)
      if (!el.matches('button,a,input,select,textarea,.movie-act-btn,.poster-fav-btn') && el.parentElement &&
          el.parentElement.closest('.card,.cat-card,.ltv-card,.movie-card') ) continue;
      // Movie card = one stop on TV; OK opens its details (play options are there)
      if (!el.matches('.movie-card') && el.closest('.movie-card')) continue;
      if (visible(el)) out.push(el);
    }
    return out;
  }

  function setFocus(el) {
    if (!el) return;
    if (current && current !== el) current.classList.remove('rtv-focus');
    current = el;
    if (!el.hasAttribute('tabindex') && !el.matches('a[href],button,input,select,textarea')) el.setAttribute('tabindex', '0');
    el.classList.add('rtv-focus');
    // Text boxes only take the keyboard when OK is pressed on them
    if (el.matches('input[type=text],input[type=search],input:not([type]),textarea')) {
      if (document.activeElement && document.activeElement !== el) try { document.activeElement.blur(); } catch (e) {}
      if (document.activeElement === el) try { el.blur(); } catch (e) {}
    } else {
      try { el.focus({ preventScroll: true }); } catch (e) { try { el.focus(); } catch (e2) {} }
    }
    try { el.scrollIntoView({ block: 'center', inline: 'nearest', behavior: 'auto' }); }
    catch (e) { el.scrollIntoView(false); }
  }

  function firstInView(list) {
    var best = null, bestScore = Infinity;
    for (var i = 0; i < list.length; i++) {
      var r = list[i].getBoundingClientRect();
      if (r.bottom < 0 || r.top > window.innerHeight) continue;
      var sc = r.top * 3 + r.left;
      if (sc < bestScore) { bestScore = sc; best = list[i]; }
    }
    return best || list[0] || null;
  }

  function move(dir) {
    var list = candidates();
    if (!list.length) return false;
    if (!current || list.indexOf(current) === -1) { setFocus(firstInView(list)); return true; }
    var a = current.getBoundingClientRect();
    var ax = a.left + a.width / 2, ay = a.top + a.height / 2;
    var best = null, bestScore = Infinity;
    for (var i = 0; i < list.length; i++) {
      var el = list[i];
      if (el === current || current.contains(el) && false) continue;
      var b = el.getBoundingClientRect();
      var bx = b.left + b.width / 2, by = b.top + b.height / 2;
      var main, cross, overlap;
      if (dir === 'right') { if (b.left < a.right - a.width * 0.3 || bx <= ax + 1) continue; main = b.left - a.right; cross = Math.abs(by - ay); overlap = Math.min(a.bottom, b.bottom) - Math.max(a.top, b.top); }
      else if (dir === 'left') { if (b.right > a.left + a.width * 0.3 || bx >= ax - 1) continue; main = a.left - b.right; cross = Math.abs(by - ay); overlap = Math.min(a.bottom, b.bottom) - Math.max(a.top, b.top); }
      else if (dir === 'down') { if (b.top < a.bottom - a.height * 0.3 || by <= ay + 1) continue; main = b.top - a.bottom; cross = Math.abs(bx - ax); overlap = Math.min(a.right, b.right) - Math.max(a.left, b.left); }
      else { if (b.bottom > a.top + a.height * 0.3 || by >= ay - 1) continue; main = a.top - b.bottom; cross = Math.abs(bx - ax); overlap = Math.min(a.right, b.right) - Math.max(a.left, b.left); }
      if (main < 0) main = 0;
      // Prefer items that line up with the current one (overlapping row/column), then the nearest centre
      var gap = overlap > 0 ? 0 : -overlap;
      var horiz = (dir === 'left' || dir === 'right');
      // Left/right never jump to another row
      if (horiz && overlap <= Math.min(a.height, b.height) * 0.25) continue;
      var score = main + gap * (horiz ? 3 : 2) + cross * (horiz ? 0.3 : 0.15);
      if (score < bestScore) { bestScore = score; best = el; }
    }
    if (best) { setFocus(best); return true; }
    // Nothing further down: let the page scroll so more items (lazy lists) can load
    if (dir === 'down') { window.scrollBy(0, Math.round(window.innerHeight * 0.6)); return true; }
    if (dir === 'up') { window.scrollBy(0, -Math.round(window.innerHeight * 0.6)); return true; }
    return true;
  }

  function activate() {
    if (!current || !document.contains(current)) return false;
    if (current.matches('input[type=text],input[type=search],input:not([type]),textarea')) {
      current.focus();
      return true;
    }
    if (current.matches('select')) return false; // native picker opens
    current.click();
    return true;
  }

  window.tvHandleBack = function () {
    if (popupEl) { closeCardPopup(); refocusSoon(); return true; }
    var root = scopeRoot();
    if (root === document.body) {
      if (searchOn) { clearSearch(); return true; }
      return false;
    }
    var btn = root.querySelector('.close, .rv-share-close, [aria-label="Close"], [data-close]');
    if (btn) btn.click();
    else root.classList.remove('show');
    refocusSoon();
    return true;
  };

  if (window.__rtvKeyDown) document.removeEventListener('keydown', window.__rtvKeyDown, true);
  window.__rtvKeyDown = function (e) {
    var k = e.keyCode, dir = null;
    if (k === 37) dir = 'left'; else if (k === 38) dir = 'up'; else if (k === 39) dir = 'right'; else if (k === 40) dir = 'down';
    var typing = current && current.matches('input,textarea') && document.activeElement === current;
    // Typing in a text box: letters, Enter etc. belong to the box (never treated as remote keys)
    if (typing && !dir) return;
    if (dir) {
      // In the search box Left/Right move the cursor; at either end they leave the box
      if (typing && (dir === 'left' || dir === 'right')) {
        var v = current.value || '', pos = current.selectionStart;
        var atEdge = v === '' || pos == null || (dir === 'left' ? pos === 0 : pos >= v.length);
        if (!atEdge) return;
      }
      if (current && current.matches('select') && document.activeElement === current && false) return;
      e.preventDefault(); e.stopPropagation();
      move(dir);
      return;
    }
    var ok = (k === 13 || k === 23);
    // Menu key on a movie card opens the same popup as a long press
    if (k === 93 || e.key === 'ContextMenu' || e.key === 'Menu') {
      if (window.rtvOpenCardPopup()) { e.preventDefault(); e.stopPropagation(); }
      return;
    }
    if (ok) {
      // Held key repeats: never click again (a long press must not also press a popup button)
      if (e.repeat || okHeld) { e.preventDefault(); e.stopPropagation(); return; }
      okHeld = true;
      if (current && document.contains(current) && current.matches('.movie-card')) {
        // Movie card: short press opens it (on key up), long press shows the popup
        e.preventDefault(); e.stopPropagation();
        var card = current;
        longFired = false;
        clearTimeout(longTimer);
        longTimer = setTimeout(function () {
          longTimer = null;
          longFired = true;
          openCardPopup(card);
        }, 550);
        return;
      }
      if (activate()) { e.preventDefault(); e.stopPropagation(); }
    }
  };
  document.addEventListener('keydown', window.__rtvKeyDown, true);

  var okHeld = false, longTimer = null, longFired = false;
  if (window.__rtvKeyUp) document.removeEventListener('keyup', window.__rtvKeyUp, true);
  window.__rtvKeyUp = function (e) {
    var k = e.keyCode;
    if (k !== 13 && k !== 23) return;
    okHeld = false;
    if (longTimer) {
      // Short press on a movie card
      clearTimeout(longTimer);
      longTimer = null;
      if (current && document.contains(current) && current.matches('.movie-card')) current.click();
      e.preventDefault(); e.stopPropagation();
    } else if (longFired) {
      longFired = false;
      e.preventDefault(); e.stopPropagation();
    }
  };
  document.addEventListener('keyup', window.__rtvKeyUp, true);

  // A popup opened or the list re-rendered: keep focus on something real
  var fixTimer = null, lastScope = null, pageFocus = null;
  function refocusSoon() {
    clearTimeout(fixTimer);
    fixTimer = setTimeout(function () {
      // Never move the remote away from a text box that is being typed in (that closed the keyboard)
      var a = document.activeElement;
      if (a && a.matches && a.matches('input,textarea')) return;
      var scope = scopeRoot();
      if (scope !== lastScope) {
        if (scope !== document.body && lastScope === document.body) pageFocus = current;
        if (scope === document.body && pageFocus && document.contains(pageFocus) && visible(pageFocus)) {
          lastScope = scope; setFocus(pageFocus); pageFocus = null; return;
        }
        lastScope = scope;
      }
      var list = candidates();
      if (!list.length) return;
      if (!current || list.indexOf(current) === -1) setFocus(firstInView(list));
    }, 250);
  }
  function watchPage() {
    try {
      if (window.__rtvObs) window.__rtvObs.disconnect();
      if (!document.body) return;
      window.__rtvObs = new MutationObserver(function () { if (!document.getElementById('rtvBar')) addBar(); refocusSoon(); });
      window.__rtvObs.observe(document.body, { childList: true, subtree: true, attributes: true, attributeFilter: ['class', 'style'] });
    } catch (e) {}
  }

  // Called by the app every few seconds: puts back the styles and the top bar if the page lost them.
  // Returns '0' when the layer must be added again from scratch.
  window.__rasTvEnsure = function () {
    if (!document.getElementById('rasTvRemoteCss')) return '0';
    try { if (!document.getElementById('rtvBar')) addBar(); } catch (e) {}
    return '1';
  };

  function start() {
    watchPage();
    try { addBar(); } catch (e) {}
    refocusSoon();
  }
  if (document.body) start();
  else document.addEventListener('DOMContentLoaded', start);
})();
