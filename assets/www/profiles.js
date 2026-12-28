/* Netfix profiles: Person 1 + Kids on first run, add your own, each with its
   own name, picture and its own saved data. */
(function () {
  var KEY = 'nl_profiles';
  var ACTIVE = 'nl_active';
  var AVATARS = ['images/Profile1.png', 'images/Profile2.png', 'images/Profile3.png', 'images/Profile4.png'];
  var DEFAULT = [
    { id: 'kids', name: 'Kids', avatar: 'images/Profile4.png', kids: true }
  ];
  /* these localStorage keys are kept separate for every profile */
  var SCOPED = ['myList', 'continueWatching', 'videoProgress', 'nl_ratings', 'ratings'];

  /* one-time: the old default set (Person 1/2/3) is removed - Kids stays */
  (function migrateDefaults() {
    try {
      if (localStorage.getItem('nl_reset_defaults') === '1') return;
      var list = load().filter(function (p) { return p.kids || !/^p[123]$/.test(p.id); });
      if (!list.length) list = DEFAULT.slice();
      save(list);
      localStorage.setItem('nl_reset_defaults', '1');
    } catch (e) {}
  })();

  function load() {
    try {
      var v = JSON.parse(localStorage.getItem(KEY) || 'null');
      if (v && v.length) return v;
    } catch (e) {}
    return DEFAULT.slice();
  }
  function save(list) { try { localStorage.setItem(KEY, JSON.stringify(list)); } catch (e) {} }
  function activeId() { try { return localStorage.getItem(ACTIVE) || ''; } catch (e) { return ''; } }

  /* ---- separate space per profile ---- */
  var rawGet = Storage.prototype.getItem;
  var rawSet = Storage.prototype.setItem;
  var rawDel = Storage.prototype.removeItem;
  function scope(k) {
    var id = activeId();
    if (!id) return k;
    for (var i = 0; i < SCOPED.length; i++) {
      if (k === SCOPED[i]) return 'nl:' + id + ':' + k;
    }
    return k;
  }
  Storage.prototype.getItem = function (k) { return rawGet.call(this, scope(k)); };
  Storage.prototype.setItem = function (k, v) { return rawSet.call(this, scope(k), v); };
  Storage.prototype.removeItem = function (k) { return rawDel.call(this, scope(k)); };

  /* ---- styles ---- */
  function css() {
    if (document.getElementById('nl-prof-css')) return;
    var st = document.createElement('style');
    st.id = 'nl-prof-css';
    st.textContent =
      '.nl-pencil{position:absolute;right:8px;top:8px;width:28px;height:28px;border-radius:50%;' +
      'background:rgba(0,0,0,.8);color:#fff;font-size:14px;display:flex;align-items:center;' +
      'justify-content:center;border:1px solid rgba(255,255,255,.55);z-index:20;pointer-events:auto}' +
      '.select-prof-btn{position:relative}' +
      '.content-manageProfile{display:none!important}' +
      '#nl-modal{position:fixed;inset:0;background:rgba(0,0,0,.82);z-index:9999;display:flex;' +
      'align-items:center;justify-content:center;font-family:inherit}' +
      '#nl-modal .nl-box{background:#141414;border:1px solid #333;border-radius:14px;padding:22px;' +
      'width:min(88vw,360px);color:#fff}' +
      '#nl-modal h3{margin:0 0 14px;font-size:17px;font-weight:700}' +
      '#nl-modal input{width:100%;box-sizing:border-box;padding:11px 12px;border-radius:8px;' +
      'border:1px solid #444;background:#1f1f1f;color:#fff;font-size:15px;margin-bottom:14px}' +
      '#nl-modal .nl-avs{display:flex;gap:10px;margin-bottom:18px}' +
      '#nl-modal .nl-av{width:52px;height:52px;border-radius:8px;overflow:hidden;cursor:pointer;' +
      'border:2px solid transparent}' +
      '#nl-modal .nl-av.sel{border-color:#E0242B}' +
      '#nl-modal .nl-av img{width:100%;height:100%;object-fit:cover}' +
      '#nl-modal .nl-row{display:flex;gap:10px;justify-content:flex-end}' +
      '#nl-modal button{padding:9px 16px;border-radius:8px;border:0;font-size:14px;font-weight:600}' +
      '#nl-modal .nl-save{background:#E0242B;color:#fff}' +
      '#nl-modal .nl-cancel{background:#333;color:#ddd}' +
      '#nl-modal .nl-del{background:#2a2a2a;color:#f88;margin-right:auto}' +
      '@keyframes nlspin{to{transform:rotate(360deg)}}' +
      '.nl-spin{display:inline-block;width:12px;height:12px;border:2px solid rgba(255,255,255,.35);' +
      'border-top-color:#fff;border-radius:50%;animation:nlspin .7s linear infinite}';
    document.head.appendChild(st);
  }


  /* The site pushState()s to /profile, so a relative "images/x.png" resolves
     against /profile/ and 404s. Build an absolute URL instead. */
  function avatarUrl(src) {
    if (!src) return '';
    var v = String(src);
    if (v.indexOf('data:') === 0 || v.indexOf('http') === 0 ||
        v.indexOf('file:') === 0 || v.indexOf('content:') === 0) return v;
    v = v.replace(/^\.?\//, '');
    if (location.protocol === 'file:') return 'file:///android_asset/www/' + v;
    return location.origin + '/' + v;
  }


  function fallbackAvatar(name) {
    var ch = (name || '?').trim().charAt(0).toUpperCase() || '?';
    var svg = '<svg xmlns="http://www.w3.org/2000/svg" width="96" height="96">' +
              '<rect width="96" height="96" rx="16" fill="#E0242B"/>' +
              '<text x="48" y="63" font-size="46" font-family="sans-serif" font-weight="700" ' +
              'fill="#ffffff" text-anchor="middle">' + ch + '</text></svg>';
    return 'data:image/svg+xml;charset=utf-8,' + encodeURIComponent(svg);
  }

  function el(tag, cls) { var d = document.createElement(tag); if (cls) d.className = cls; return d; }

  /* ---- modal ---- */
  function openEditor(existing) {
    css();
    var old = document.getElementById('nl-modal');
    if (old) old.remove();

    var box = el('div', 'nl-box');
    var title = el('h3');
    title.textContent = existing ? 'Edit profile' : 'Add profile';
    box.appendChild(title);

    var input = el('input');
    input.type = 'text';
    input.maxLength = 18;
    input.placeholder = 'Profile name';
    input.value = existing ? existing.name : '';
    box.appendChild(input);

    var row = el('div', 'nl-avs');
    var picked = existing ? existing.avatar : AVATARS[0];

    function pickTile(a, src) {
      picked = src;
      var all = row.querySelectorAll('.nl-av');
      for (var i = 0; i < all.length; i++) all[i].classList.remove('sel');
      a.classList.add('sel');
    }

    function addTile(src) {
      var a = el('div', 'nl-av' + (src === picked ? ' sel' : ''));
      var img = el('img'); img.src = src; a.appendChild(img);
      a.onclick = function () { pickTile(a, src); };
      row.appendChild(a);
      return a;
    }

    AVATARS.forEach(addTile);

    /* pick a picture from the phone's gallery */
    var fileInput = el('input');
    fileInput.type = 'file';
    fileInput.accept = 'image/*';
    fileInput.style.display = 'none';
    box.appendChild(fileInput);

    var galTile = el('div', 'nl-av');
    galTile.style.cssText = 'display:flex;align-items:center;justify-content:center;' +
                            'background:#2a2a2a;color:#fff;font-size:22px;font-weight:700';
    galTile.textContent = '+';
    galTile.title = 'Choose from gallery';
    row.appendChild(galTile);

    fileInput.onchange = function () {
      var f = fileInput.files && fileInput.files[0];
      if (!f) return;
      var reader = new FileReader();
      reader.onload = function () {
        var im = new Image();
        im.onload = function () {
          try {
            var c = document.createElement('canvas');
            c.width = 256; c.height = 256;
            var ctx = c.getContext('2d');
            var side = Math.min(im.width, im.height);
            ctx.drawImage(im, (im.width - side) / 2, (im.height - side) / 2, side, side, 0, 0, 256, 256);
            picked = c.toDataURL('image/jpeg', 0.85);
            galTile.innerHTML = '';
            var gi = document.createElement('img');
            gi.src = picked;
            gi.style.cssText = 'width:100%;height:100%;object-fit:cover';
            galTile.appendChild(gi);
            pickTile(galTile, picked);
          } catch (e) {}
        };
        im.src = reader.result;
      };
      reader.readAsDataURL(f);
    };
    galTile.onclick = function () { fileInput.click(); };

    /* an existing custom picture shows on the gallery tile */
    if (picked && picked.indexOf('data:') === 0) {
      var ci = document.createElement('img');
      ci.src = picked;
      ci.style.cssText = 'width:100%;height:100%;object-fit:cover';
      galTile.innerHTML = '';
      galTile.appendChild(ci);
      pickTile(galTile, picked);
    }
    box.appendChild(row);

    var btns = el('div', 'nl-row');
    if (existing && !existing.kids) {
      var del = el('button', 'nl-del');
      del.textContent = 'Delete';
      del.onclick = function () {
        var list = load().filter(function (p) { return p.id !== existing.id; });
        save(list);
        close(); render();
      };
      btns.appendChild(del);
    }
    var cancel = el('button', 'nl-cancel');
    cancel.textContent = 'Cancel';
    cancel.onclick = close;
    var ok = el('button', 'nl-save');
    ok.textContent = 'Save';
    ok.onclick = function () {
      var name = (input.value || '').trim();
      if (!name) { input.focus(); return; }
      var list = load();
      if (existing) {
        for (var i = 0; i < list.length; i++) {
          if (list[i].id === existing.id) { list[i].name = name; list[i].avatar = picked; }
        }
      } else {
        list.push({ id: 'p' + Date.now(), name: name, avatar: picked });
      }
      save(list);
      close();
      render();
    };
    btns.appendChild(cancel);
    btns.appendChild(ok);
    box.appendChild(btns);

    var modal = el('div');
    modal.id = 'nl-modal';
    modal.appendChild(box);
    modal.onclick = function (e) { if (e.target === modal) close(); };
    document.body.appendChild(modal);
    input.focus();

    function close() { var m = document.getElementById('nl-modal'); if (m) m.remove(); }
  }

  /* ---- rendering ---- */
  function render() {
    var wrap = document.querySelector('.select_users_wrapper');
    if (!wrap) return;
    css();
    var rows = wrap.querySelectorAll('.select_users');
    if (rows.length < 2) return;

    var list = load();
    var row1 = rows[0], row2 = rows[1];
    row1.innerHTML = '';
    row2.innerHTML = '';

    list.forEach(function (p) { if (!p.kids) row1.appendChild(profileBtn(p)); });
    list.forEach(function (p) { if (p.kids) row2.appendChild(profileBtn(p)); });
    row2.appendChild(addBtn());
    wrap.dataset.nlRendered = '1';
  }

  function profileBtn(p) {
    var b = el('button', 'select-prof-btn users-text userIt-hv');
    var img = el('img'); img.alt = 'profile';
    img.onerror = function () { this.onerror = null; this.src = fallbackAvatar(p.name); };
    img.src = avatarUrl(p.avatar);
    b.appendChild(img);
    var span = el('span'); span.textContent = p.name;
    b.appendChild(span);
    if (!p.kids) {
      var pen = el('span', 'nl-pencil');
      pen.innerHTML = '&#9998;';
      pen.onclick = function (e) { e.stopPropagation(); e.preventDefault(); openEditor(p); };
      b.appendChild(pen);
    }
    b.onclick = function (e) { e.preventDefault(); choose(p); };
    return b;
  }

  function addBtn() {
    var b = el('button', 'select-prof-btn add-profile users-text');
    var sub = el('div', 'add-profile-sub');
    sub.style.cssText = 'aspect-ratio:1;display:flex;height:100%;border-radius:8px;' +
                        'background:rgba(255,255,255,.1);justify-content:center;align-items:center';
    sub.innerHTML = '<svg viewBox="0 0 512 512" style="color:#fff"><path d="M440 240H272V72h-32v168H72v32h168v168h32V272h168v-32z" fill="#fff"></path></svg>';
    b.appendChild(sub);
    var span = el('span'); span.textContent = 'Add Profile';
    b.appendChild(span);
    b.onclick = function (e) { e.preventDefault(); openEditor(null); };
    return b;
  }

  function choose(p) {
    try { localStorage.setItem(ACTIVE, p.id); } catch (e) {}
    var scr = document.querySelector('.profile-screen-wrapper');
    if (scr) scr.style.display = 'none';
    var nav = document.getElementById('header-nav-links'); if (nav) nav.style.display = '';
    var right = document.querySelector('.header-right'); if (right) right.style.display = '';
    var heads = document.querySelector('.headers'); if (heads) heads.style.zIndex = '50';
    applyHeader(p);
  }

  function applyNav(p) {
    var item = document.getElementById('my-netout-nav');
    if (!item) return;
    var t = item.querySelector('.nav-text');
    if (t) t.textContent = 'Netfix';
    var icon = item.querySelector('.nav-icon');
    if (!icon) return;
    var img = icon.querySelector('img.nl-prof-avatar');
    if (!img) {
      icon.innerHTML = '';
      img = document.createElement('img');
      img.className = 'nl-prof-avatar';
      img.style.cssText = 'width:28px;height:28px;border-radius:8px;object-fit:cover;display:block;background:#000';
      icon.appendChild(img);
    }
    img.src = avatarUrl(p.avatar);
  }

  /* no avatar in the header - only the profile name replaces "My Netfix" */
  function screenLabel(p) { return p.name + ' screen'; }

  function replaceBrandHeadings(p) {
    var all = document.querySelectorAll('h1,h2,h3,span,div,p');
    for (var i = 0; i < all.length; i++) {
      var el = all[i];
      if (el.closest && el.closest('.netout-nav')) continue;   // never touch the nav
      if (el.querySelector && el.querySelector('img,svg,input')) continue;
      var t = (el.textContent || '').trim();
      if (t === 'My Netfix' || t === 'My NetOut' || t === 'My Netout') {
        el.textContent = screenLabel(p);
      }
    }
  }

  function applyHeader(p) {
    var old = document.getElementById('nl-header-avatar');
    if (old && old.parentNode) old.parentNode.removeChild(old);
    applyNav(p);
    var title = document.getElementById('header-title');
    if (title) title.textContent = screenLabel(p);
    replaceBrandHeadings(p);
  }

  function currentActive() {
    var id = activeId();
    if (!id) return null;
    var list = load();
    for (var i = 0; i < list.length; i++) if (list[i].id === id) return list[i];
    return null;
  }


  /* ---- profile switcher in the header, on the profile page only ---- */
  function isProfilePage() {
    var sec = document.getElementById('my-netout-section');
    if (!sec) return false;
    if (sec.classList.contains('section-hidden')) return false;
    try {
      var st = getComputedStyle(sec);
      if (st.display === 'none' || st.visibility === 'hidden') return false;
    } catch (e) {}
    return true;
  }

  /* open the full-screen "Who's watching?" screen (tiles + pencil + Add Profile) */
  function openSwitcher() {
    var scr = document.querySelector('.profile-screen-wrapper');
    if (scr) {
      showProfileScreen();
      return;
    }
    css();
    var old = document.getElementById('nl-switch');
    if (old) old.remove();

    var wrap = document.createElement('div');
    wrap.id = 'nl-switch';
    wrap.style.cssText = 'position:fixed;top:0;left:0;right:0;bottom:0;' +
      'background:rgba(0,0,0,.72);z-index:9998;display:flex;align-items:flex-start;' +
      'justify-content:flex-end;padding:54px 16px';

    var card = document.createElement('div');
    card.style.cssText = 'background:#141414;border:1px solid #333;border-radius:12px;' +
      'padding:10px;min-width:210px;box-shadow:0 10px 30px rgba(0,0,0,.6)';

    load().forEach(function (p) {
      var row = document.createElement('div');
      row.style.cssText = 'display:flex;align-items:center;gap:12px;padding:9px 10px;' +
        'border-radius:9px;cursor:pointer;color:#fff';
      row.onmouseenter = function () { row.style.background = '#222'; };
      row.onmouseleave = function () { row.style.background = 'transparent'; };

      var img = document.createElement('img');
      img.onerror = function () { this.onerror = null; this.src = fallbackAvatar(p.name); };
      img.src = avatarUrl(p.avatar);
      img.style.cssText = 'width:42px;height:42px;border-radius:9px;object-fit:cover;background:#000';

      var nm = document.createElement('span');
      nm.textContent = p.name;
      nm.style.cssText = 'font-size:14px;font-weight:600';

      row.appendChild(img);
      row.appendChild(nm);
      row.onclick = function (e) {
        if (e) { e.preventDefault(); e.stopPropagation(); }
        switchTo(p);
        return false;
      };
      card.appendChild(row);
    });

    wrap.appendChild(card);
    wrap.onclick = function (e) {
      if (e) e.stopPropagation();
      if (e && e.target === wrap) wrap.remove();
    };
    document.body.appendChild(wrap);
  }

  function refreshContent() {
    try { if (typeof window.displayContinueWatching === 'function') window.displayContinueWatching(); } catch (e) {}
    try { if (typeof window.renderMyList === 'function') window.renderMyList(); } catch (e) {}
    try { if (typeof window.displayMyList === 'function') window.displayMyList(); } catch (e) {}
    try { document.dispatchEvent(new CustomEvent('nl-profile-changed')); } catch (e) {}
  }

  function switchTo(p) {
    try { localStorage.setItem(ACTIVE, p.id); } catch (e) {}
    var m = document.getElementById('nl-switch');
    if (m) m.remove();
    applyHeader(p);
    takeOverSiteProfiles();
    refreshContent();
  }

  function installSwitchButton() {
    var search = document.getElementById('tmdb-toggle-btn');
    var btn = document.getElementById('nl-switch-btn');
    var onProfile = isProfilePage();

    if (!onProfile) {
      if (btn) btn.style.display = 'none';
      if (search) search.style.display = '';
      return;
    }
    if (search) search.style.display = 'none';

    if (!btn) {
      btn = document.createElement('img');
      btn.id = 'nl-switch-btn';
      btn.src = avatarUrl('images/nl-switch-profile.png');
      btn.alt = 'Switch profile';
      btn.style.cssText = 'width:28px;height:28px;object-fit:contain;cursor:pointer;' +
                          'margin-left:10px;vertical-align:middle';
      btn.onclick = function (e) { e.preventDefault(); e.stopPropagation(); openSwitcher(); };
      var host = (search && search.parentNode) || document.querySelector('.header-right');
      if (host) {
        if (search) host.insertBefore(btn, search.nextSibling);
        else host.appendChild(btn);
      }
    }
    btn.style.display = '';
  }


  /* ---- "Check for update" button, above the Telegram banner ---- */
  function installUpdateBox() {
    var sec = document.getElementById('my-netout-section');
    if (!sec || document.getElementById('nl-update-box')) return;
    var banner = sec.querySelector('.telegram-banner');
    if (!banner) return;
    css();

    var box = document.createElement('div');
    box.id = 'nl-update-box';
    box.style.cssText = 'margin:14px 0 0;padding:14px;border-radius:12px;background:#141414;' +
      'border:1px solid #2a2a2a;display:flex;align-items:center;justify-content:space-between;gap:12px';

    var left = document.createElement('div');
    var title = document.createElement('div');
    title.style.cssText = 'color:#fff;font-size:14px;font-weight:600';
    title.textContent = 'App update';
    var note = document.createElement('div');
    note.id = 'nl-update-note';
    note.style.cssText = 'color:#9aa0a6;font-size:12px;margin-top:3px';
    note.textContent = 'You are on Netfix ' + (window.__nlAppVersion || '');
    left.appendChild(title);
    left.appendChild(note);

    var btn = document.createElement('button');
    btn.id = 'nl-update-btn';
    btn.type = 'button';
    btn.style.cssText = 'background:#E0242B;color:#fff;border:0;border-radius:9px;padding:9px 14px;' +
      'font-size:13px;font-weight:700;cursor:pointer;display:flex;align-items:center;gap:8px;flex-shrink:0';
    btn.innerHTML = '<span class="nl-spin" id="nl-update-spin" style="display:none"></span>' +
                    '<span id="nl-update-label">Check for update</span>';
    btn.onclick = function (e) {
      if (e) { e.preventDefault(); e.stopPropagation(); }
      if (btn.dataset.busy === '1') return;
      btn.dataset.busy = '1';
      var sp = document.getElementById('nl-update-spin');
      var lb = document.getElementById('nl-update-label');
      if (sp) sp.style.display = 'inline-block';
      if (lb) lb.textContent = 'Checking…';
      note.textContent = 'Checking GitHub for the latest release…';
      try {
        if (window.NLNative && window.NLNative.checkForUpdate) window.NLNative.checkForUpdate();
        else throw new Error('no bridge');
      } catch (err) {
        window.nlUpdateChecked('error', '', '');
      }
      return false;
    };

    box.appendChild(left);
    box.appendChild(btn);
    banner.parentNode.insertBefore(box, banner);
  }

  window.__nlSetVersion = function (v) {
    window.__nlAppVersion = v;
    var note = document.getElementById('nl-update-note');
    if (note && /^You are on Netfix/.test(note.textContent)) {
      note.textContent = 'You are on Netfix ' + v;
    }
  };

  window.nlUpdateChecked = function (status, version, time) {
    var btn = document.getElementById('nl-update-btn');
    var sp = document.getElementById('nl-update-spin');
    var lb = document.getElementById('nl-update-label');
    var note = document.getElementById('nl-update-note');
    if (!btn) return;
    btn.dataset.busy = '';
    if (sp) sp.style.display = 'none';
    if (status === 'latest') {
      if (lb) lb.textContent = 'Check for update';
      if (note) note.textContent = 'No updates — checked at ' + time;
    } else if (status === 'update') {
      if (lb) lb.textContent = 'Update available';
      if (note) note.textContent = 'Netfix ' + version + ' is available — checked at ' + time;
    } else {
      if (lb) lb.textContent = 'Check for update';
      if (note) note.textContent = 'Could not check for updates — try again';
    }
  };


  /* ---- the site's Profile sheet (App Settings / Account / Help / Sign Out)
         is back, but its list is OUR profile list (nl_profiles) ---- */
  function showProfileScreen() {
    var scr = document.querySelector('.profile-screen-wrapper');
    if (scr) { render(); scr.style.display = ''; }
  }

  function closeSheet() {
    var sheet = document.getElementById('mn-sheet');
    if (sheet) sheet.classList.remove('is-open');
    document.body.classList.remove('mn-sheet-open');
  }

  function sheetSync() {
    var sheet = document.getElementById('mn-sheet');
    if (!sheet) return;
    var list = load();
    var act = currentActive() || list[0];
    var curImg = sheet.querySelector('.mn-current img');
    if (curImg && act) {
      curImg.onerror = function () { this.onerror = null; this.src = fallbackAvatar(act.name); };
      curImg.src = avatarUrl(act.avatar);
    }
    var nameInput = sheet.querySelector('.mn-name');
    if (nameInput && act) nameInput.value = act.name;
    var others = sheet.querySelector('.mn-others');
    if (!others) return;
    others.innerHTML = '';
    list.forEach(function (p) {
      if (act && p.id === act.id) return;
      var item = document.createElement('button');
      item.type = 'button';
      item.className = 'mn-other';
      var img = document.createElement('img');
      img.alt = '';
      img.onerror = function () { this.onerror = null; this.src = fallbackAvatar(p.name); };
      img.src = avatarUrl(p.avatar);
      var text = document.createElement('span');
      text.textContent = p.name;
      item.appendChild(img);
      item.appendChild(text);
      item.onclick = function () { switchTo(p); closeSheet(); };
      others.appendChild(item);
    });
    var add = document.createElement('button');
    add.type = 'button';
    add.className = 'mn-other';
    add.innerHTML = '<i><svg viewBox="0 0 24 24" width="30" height="30" aria-hidden="true"><path stroke="currentColor" stroke-width="2" d="M12 3v18M3 12h18"/></svg></i><span>Add</span>';
    add.onclick = function () { closeSheet(); showProfileScreen(); };
    others.appendChild(add);
  }

  function takeOverSiteProfiles() {
    var sheet = document.getElementById('mn-sheet');
    if (sheet && sheet.style.display === 'none') sheet.style.display = '';
    var btn = document.getElementById('mn-profile');
    if (!btn) return;
    if (btn.getAttribute('data-nl-own') !== '1') {
      btn.setAttribute('data-nl-own', '1');
      btn.addEventListener('click', function () { setTimeout(sheetSync, 0); });
      if (sheet) {
        var edit = sheet.querySelector('.mn-edit');
        if (edit) edit.addEventListener('click', function (e) {
          e.preventDefault(); e.stopImmediatePropagation();
          var act = currentActive();
          if (act) openEditor(act);
        }, true);
        var manage = sheet.querySelector('.mn-manage');
        if (manage) manage.addEventListener('click', function (e) {
          e.preventDefault(); e.stopImmediatePropagation();
          closeSheet();
          showProfileScreen();
        }, true);
      }
    }
    var act = currentActive();
    if (act) {
      var img = btn.querySelector('img');
      if (img) {
        var want = avatarUrl(act.avatar);
        if (img.getAttribute('src') !== want) {
          img.onerror = function () { this.onerror = null; this.src = fallbackAvatar(act.name); };
          img.src = want;
        }
      }
      var sp = btn.querySelector('span');
      if (sp && sp.textContent !== act.name) sp.textContent = act.name;
    }
  }

  function boot() {
    if (!document.querySelector('.select_users_wrapper')) return;
    render();
    installSwitchButton();
    installUpdateBox();
    takeOverSiteProfiles();

    var skip = false;
    try { skip = sessionStorage.getItem('nl_skip_picker') === '1'; } catch (e) {}
    if (skip) {
      try { sessionStorage.removeItem('nl_skip_picker'); } catch (e) {}
      var act = currentActive();
      if (act) {
        var scr = document.querySelector('.profile-screen-wrapper');
        if (scr) scr.style.display = 'none';
        var nav = document.getElementById('header-nav-links'); if (nav) nav.style.display = '';
        var right = document.querySelector('.header-right'); if (right) right.style.display = '';
        var heads = document.querySelector('.headers'); if (heads) heads.style.zIndex = '50';
        applyHeader(act);
        return;
      }
    }
    var id = activeId();
    if (id) {
      var list = load();
      for (var i = 0; i < list.length; i++) {
        if (list[i].id === id) applyHeader(list[i]);
      }
    }
  }

  if (document.readyState === 'loading') document.addEventListener('DOMContentLoaded', boot);
  else boot();

  try {
    new MutationObserver(function () {
      var wrap = document.querySelector('.select_users_wrapper');
      if (wrap && wrap.dataset.nlRendered !== '1') render();
      var act = currentActive();
      if (act) {
        var navItem = document.getElementById('my-netout-nav');
        var navText = navItem && navItem.querySelector('.nav-text');
        if (navText && (navText.textContent || '').trim() !== 'Netfix') applyNav(act);
        if (document.body && document.body.textContent.indexOf('My Netfix') !== -1) {
          replaceBrandHeadings(act);
        }
        installSwitchButton();
        installUpdateBox();
      }
      takeOverSiteProfiles();
    }).observe(document.documentElement, { childList: true, subtree: true });
  } catch (e) {}
})();
