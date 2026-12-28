/* Netlifox shell fix.
   Loaded by the bundled page and injected into every live netout-app.pages.dev page.
   Add or remove hosts in ALLOW below if a link stops working. */
(function () {
  if (window.__nlShellFix) return;
  window.__nlShellFix = 1;

  var ALLOW = [
    'netout-app.pages.dev', 'pages.dev',
    't.me', 'telegram.me', 'telegram.org',
    'whatsapp.com', 'wa.me', 'instagram.com', 'facebook.com', 'x.com', 'twitter.com',
    'youtube.com', 'youtu.be', 'img.youtube.com', 'googlevideo.com',
    'play.google.com', 'googletagmanager.com',
    'rpmplay.me', 'rpmvid.com', 'vidrift.net', 'vidy.st', 'vidout.pages.dev',
    'workers.dev', 'github.com', 'githubusercontent.com',
    'tmdb.org', 'themoviedb.org', 'image.tmdb.org',
    'placehold.co', 'via.placeholder.com', 'nflxext.com', 'ipapi.co',
    'jiotvapi.cdn.jio.com'
  ];
  function allowed(host) {
    host = String(host || '').toLowerCase();
    for (var i = 0; i < ALLOW.length; i++) {
      var d = ALLOW[i];
      if (host === d || host.slice(-(d.length + 1)) === '.' + d) return true;
    }
    return false;
  }

  var OLD_LINK = /t\.me\/Netout_Global/gi;
  var NEW_LINK = 't.me/premiumlinkers';

  function injectCss() {
    if (document.getElementById('nl-shell-css')) return;
    var st = document.createElement('style');
    st.id = 'nl-shell-css';
    st.textContent =
      '#phModal,.ph-overlay{display:none!important;visibility:hidden!important;opacity:0!important;pointer-events:none!important}' +
      '[data-uia="notification-bell"],#osn-bell-wrapper,#osn-panel,.osn-panel{display:none!important}' +
      '.movie-entry-wrapper{align-items:flex-end!important}' +
      '.movie-number{width:auto!important;height:auto!important;flex:0 0 auto!important;' +
        'aspect-ratio:auto!important;margin:0 -12px 0 0!important;padding:0!important;' +
        'background:none!important;display:flex!important;align-items:flex-end!important;' +
        'justify-content:flex-end!important}' +
      '.movie-number svg{display:none!important}' +
      '@keyframes nlratepop{0%{transform:scale(1)}35%{transform:scale(1.35) rotate(-8deg)}70%{transform:scale(.92)}100%{transform:scale(1)}}' +
      '.nl-rate-pop svg{animation:nlratepop .45s cubic-bezier(.2,.8,.3,1.2)}' +
      '.nl-rank{display:block;font-family:"Arial Black",Impact,sans-serif;font-size:118px;' +
        'line-height:0.72;font-weight:900;color:transparent;' +
        '-webkit-text-stroke:1.5px rgba(255,255,255,0.40);letter-spacing:-3px;' +
        'padding:0;margin:0}';
    (document.head || document.documentElement).appendChild(st);
  }

  function fixTelegram() {
    var i, h, oc;
    var a = document.querySelectorAll('a[href]');
    for (i = 0; i < a.length; i++) {
      h = a[i].getAttribute('href') || '';
      if (OLD_LINK.test(h)) a[i].setAttribute('href', h.replace(OLD_LINK, NEW_LINK));
      OLD_LINK.lastIndex = 0;
    }
    var el = document.querySelectorAll('[onclick]');
    for (i = 0; i < el.length; i++) {
      oc = el[i].getAttribute('onclick') || '';
      if (OLD_LINK.test(oc)) el[i].setAttribute('onclick', oc.replace(OLD_LINK, NEW_LINK));
      OLD_LINK.lastIndex = 0;
    }
  }

  function hide(el) { if (el) el.style.setProperty('display', 'none', 'important'); }

  function killModal() {
    var i, els;
    els = document.querySelectorAll('#phModal, .ph-overlay, [class*="ph-overlay"], [id^="phModal"]');
    for (i = 0; i < els.length; i++) hide(els[i]);
    /* the live site renders its own variant - catch it by its wording */
    var cands = document.querySelectorAll('div[role="dialog"], div[class*="modal"], div[class*="overlay"]');
    for (i = 0; i < cands.length; i++) {
      var t = cands[i].textContent || '';
      if (t.length < 700 && (t.indexOf('Get the Netout app') !== -1 ||
                             t.indexOf('Install the Netout app') !== -1)) {
        hide(cands[i]);
      }
    }
  }

  function killBell() {
    var i;
    var els = document.querySelectorAll(
      '#osn-bell-wrapper, [data-uia="notification-bell"], [data-uia="notification-badge"], ' +
      'button[aria-label="Notifications"], .osn-panel, #osn-panel');
    for (i = 0; i < els.length; i++) {
      hide(els[i]);
      var par = els[i].parentElement;
      if (par && (par.id === 'osn-bell-wrapper' || (par.className || '').indexOf('osn-bell') !== -1)) {
        hide(par);
      }
    }
  }

  window.showPhModal = function () {};
  window.hidePhModal = function () {};

  var origOpen = window.open;
  window.open = function (u, n, f) {
    try {
      if (u && /^https?:/i.test(String(u))) {
        var host = new URL(String(u), location.href).hostname;
        if (!allowed(host)) return null;
      }
    } catch (e) { return null; }
    return origOpen ? origOpen.call(window, u, n, f) : null;
  };


  /* ---- share: the site calls navigator.share, which a WebView lacks ---- */
  function currentTitle() {
    var el = document.querySelector('.model-title, #modal-title');
    var t = el ? (el.textContent || '').trim() : '';
    if (!t || t === 'Loading...') {
      t = (document.title || '').replace(/\s*[-|].*$/, '').trim();
    }
    return t || 'this';
  }

  navigator.share = function (data) {
    var name = (data && data.title) ? String(data.title).replace(/^Watch\s+/i, '').trim() : '';
    if (!name) name = currentTitle();
    var payload = "Hey, I'm watching " + name + " watch it out,";
    try {
      if (window.NLNative && window.NLNative.share) {
        window.NLNative.share(payload);
        return Promise.resolve();
      }
    } catch (e) {}
    if (navigator.clipboard) return navigator.clipboard.writeText(payload);
    return Promise.resolve();
  };

  /* ---- tell the app when a player is on screen, so swipe gestures
          (left = brightness, right = volume) only act during playback ---- */
  function syncPlayer() {
    var on = !!document.querySelector(
      '#movie-player-iframe, #playerWrap iframe, #player-wrap iframe, ' +
      'iframe[id*="player"], iframe[src*="vidrift"], iframe[src*="rpm"], ' +
      'iframe[allow*="fullscreen"], iframe[allow*="autoplay"], ' +
      'video');
    if (on !== window.__nlPlayerOn) {
      window.__nlPlayerOn = on;
      try {
        if (window.NLNative && window.NLNative.setPlayerActive) {
          window.NLNative.setPlayerActive(on);
        }
      } catch (e) {}
    }
  }


  /* ---- the site's own name shows in the UI: show yours instead ---- */
  var BRAND_RE = /NetOut|Netout|NETOUT/g;
  var BRAND_TO = 'Netfix';

  function fixTextNode(n) {
    if (!n || n.nodeType !== 3) return;
    var p = n.parentNode;
    if (!p) return;
    var tag = (p.nodeName || '').toUpperCase();
    if (tag === 'SCRIPT' || tag === 'STYLE' || tag === 'NOSCRIPT') return;
    var v = n.nodeValue;
    if (v && BRAND_RE.test(v)) {
      BRAND_RE.lastIndex = 0;
      n.nodeValue = v.replace(BRAND_RE, BRAND_TO);
    }
    BRAND_RE.lastIndex = 0;
  }

  function fixBrandIn(root) {
    if (!root) return;
    if (root.nodeType === 3) { fixTextNode(root); return; }
    if (root.nodeType !== 1) return;
    var tag = (root.nodeName || '').toUpperCase();
    if (tag === 'SCRIPT' || tag === 'STYLE' || tag === 'NOSCRIPT') return;
    fixTextNode(root.firstChild);
    var w = document.createTreeWalker(root, NodeFilter.SHOW_TEXT, null, false);
    var n;
    while ((n = w.nextNode())) fixTextNode(n);
  }


  /* ---- Top-10 rank numerals: outlined, bottom-aligned, on both trending rows ---- */
  function numberRows() {
    var ids = ['trending-movies', 'trending-tv-shows'];
    for (var k = 0; k < ids.length; k++) {
      var c = document.getElementById(ids[k]);
      if (!c) continue;
      var kids = c.children, n = 0;
      for (var i = 0; i < kids.length; i++) {
        var card = kids[i];
        if (!card || card.nodeType !== 1) continue;
        if (card.tagName === 'P') continue;          /* "failed to load" text */
        n++;
        var rank = card.querySelector ? card.querySelector('.movie-number') : null;
        if (!rank) {
          rank = document.createElement('div');
          rank.className = 'movie-number';
          card.insertBefore(rank, card.firstChild);
        }
        if (rank.getAttribute('data-nl-rank') !== String(n)) {
          rank.setAttribute('data-nl-rank', String(n));
          rank.innerHTML = '<span class="nl-rank">' + n + '</span>';
        }
      }
    }
  }



  /* The bundled page is a file:// URL, so the site's router never matches
     "/home" and the home spotlight (the big hero) never refreshes - it stays
     on the snapshot's Wednesday. Run the site's own spotlight code ourselves. */
  function refreshSpotlight() {
    if (location.protocol !== 'file:') return;
    if (window.__nlSpotlight) return;
    if (typeof window.renderHomeSections !== 'function') return;
    window.__nlSpotlight = 1;
    var ps = history.pushState;
    history.pushState = function () {};
    try { window.renderHomeSections(); } catch (e) {}
    setTimeout(function () { history.pushState = ps; }, 0);
  }


  /* ---- Rate button: local only, saved per profile, with a pop animation ---- */
  function ratingKey() {
    var m = document.getElementById('tmdb-modal');
    if (!m || !m.dataset) return '';
    var id = m.dataset.currentMovieId || m.dataset.seriesId || '';
    return id ? 'r' + id : '';
  }

  function getRatings() {
    try { return JSON.parse(localStorage.getItem('nl_ratings') || '{}'); }
    catch (e) { return {}; }
  }

  function paintRate(host, on) {
    var label = host.querySelector('.btn');
    if (label) label.textContent = on ? 'Rated' : 'Rate';
    var svg = host.querySelector('svg');
    if (svg) svg.style.color = on ? '#E0242B' : '';
    host.setAttribute('data-nl-rated', on ? '1' : '0');
  }

  function wireRate() {
    var svgs = document.querySelectorAll('svg[data-icon="ThumbsUpStandard"]');
    for (var i = 0; i < svgs.length; i++) {
      var host = svgs[i].closest ? svgs[i].closest('.btn-vertical') : null;
      if (!host) continue;
      if (host.getAttribute('data-nl-rate') !== '1') {
        host.setAttribute('data-nl-rate', '1');
        host.style.cursor = 'pointer';
        host.addEventListener('click', function (e) {
          e.preventDefault();
          e.stopPropagation();
          var key = ratingKey();
          if (!key) return;
          var r = getRatings();
          var on = !r[key];
          if (on) r[key] = Date.now(); else delete r[key];
          try { localStorage.setItem('nl_ratings', JSON.stringify(r)); } catch (err) {}
          paintRate(host, on);
          host.classList.remove('nl-rate-pop');
          void host.offsetWidth;
          host.classList.add('nl-rate-pop');
          setTimeout(function () { host.classList.remove('nl-rate-pop'); }, 600);
        });
      }
      var k = ratingKey();
      if (k) paintRate(host, !!getRatings()[k]);
    }
  }

  function run() {
    injectCss(); killBell(); fixTelegram(); killModal();
    fixBrandIn(document.body);
    try {
      if (document.title && /NetOut|Netout|NETOUT/.test(document.title)) {
        document.title = document.title.replace(/NetOut|Netout|NETOUT/g, BRAND_TO);
      }
    } catch (e) {}
    syncPlayer();
    numberRows();
    refreshSpotlight();
    wireRate();
  }

  if (document.readyState === 'loading') document.addEventListener('DOMContentLoaded', run);
  else run();

  try {
    var t = null;
    new MutationObserver(function (muts) {
      for (var i = 0; i < muts.length; i++) {
        var added = muts[i].addedNodes;
        for (var j = 0; j < added.length; j++) fixBrandIn(added[j]);
      }
      if (t) return;
      t = setTimeout(function () { t = null; run(); }, 400);
    }).observe(document.documentElement, { childList: true, subtree: true });
  } catch (e) {}
})();
