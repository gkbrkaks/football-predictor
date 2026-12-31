'use strict';
(function () {
  var API = 'https://api.ninetyduel.com/api';
  if (location.hostname === 'localhost' || location.hostname === '127.0.0.1') {
    API = (new URLSearchParams(location.search).get('api')) || 'http://127.0.0.1:8080/api';
  }
  var KEY = 'nd_admin_session';   // the one-hour admin token, never the 30-day app token
  var appToken = null;            // app login token: kept in memory only, dropped after the code step
  var $ = function (id) { return document.getElementById(id); };

  function getToken() { try { return sessionStorage.getItem(KEY); } catch (e) { return null; } }
  function setToken(t) { try { t ? sessionStorage.setItem(KEY, t) : sessionStorage.removeItem(KEY); } catch (e) {} }
  function pref(k, v) {
    try { if (v === undefined) return localStorage.getItem('nd_admin_' + k); localStorage.setItem('nd_admin_' + k, v); } catch (e) { return null; }
  }

  // ------------------------------------------------------------------ DOM helpers
  function el(tag, attrs, text) {
    var e = document.createElement(tag);
    if (attrs) for (var k in attrs) if (attrs[k] != null) e.setAttribute(k, attrs[k]);
    if (text !== undefined && text !== null) e.textContent = String(text);
    return e;
  }
  function add(parent) { for (var i = 1; i < arguments.length; i++) if (arguments[i]) parent.appendChild(arguments[i]); return parent; }
  var nf = new Intl.NumberFormat('tr-TR');
  function num(v) { return v == null ? '–' : nf.format(Number(v)); }
  function pct(n, base) {
    n = Number(n || 0); base = Number(base || 0);
    return base > 0 ? '%' + (Math.round(1000 * n / base) / 10).toString().replace('.', ',') : '–';
  }
  function money(v) { return new Intl.NumberFormat('tr-TR', { style: 'currency', currency: 'TRY', maximumFractionDigits: 0 }).format(v); }
  function shortDay(d) { var p = String(d).split('-'); return p[2] + '.' + p[1]; }

  function h2(view, text, csvRows, csvName) {
    var h = el('h2', null, text);
    if (csvRows) {
      var b = el('button', { type: 'button', 'class': 'adm-btn' }, 'CSV indir');
      b.addEventListener('click', function () { downloadCsv(csvRows(), csvName || text); });
      h.appendChild(b);
    }
    view.appendChild(h);
    return h;
  }
  function note(view, text) { view.appendChild(el('p', { 'class': 'adm-note' }, text)); }

  // items: [label, value, sub?, delta?]
  function tiles(view, items) {
    var box = el('div', { 'class': 'adm-tiles' });
    items.forEach(function (it) {
      var long = typeof it[1] === 'string' && it[1].length > 9;
      var t = el('div', { 'class': 'adm-tile' + (long ? ' small' : '') });
      t.appendChild(el('b', null, typeof it[1] === 'string' ? it[1] : num(it[1])));
      t.appendChild(el('span', null, it[0]));
      if (it[2]) t.appendChild(el('small', null, it[2]));
      if (it[3]) t.appendChild(it[3]);
      box.appendChild(t);
    });
    view.appendChild(box);
  }
  function delta(cur, prev) {
    cur = Number(cur || 0); prev = Number(prev || 0);
    var s;
    if (prev === 0) s = cur === 0 ? ['flat', 'önceki dönemle aynı'] : ['up', 'önceki dönem: 0'];
    else {
      var p = Math.round(100 * (cur - prev) / prev);
      s = p > 0 ? ['up', '▲ %' + p + ' (önceki: ' + num(prev) + ')'] : p < 0 ? ['down', '▼ %' + (-p) + ' (önceki: ' + num(prev) + ')'] : ['flat', 'önceki dönemle aynı'];
    }
    return el('span', { 'class': 'd ' + s[0] }, s[1]);
  }

  // cols: [label, key, numeric?, render?]
  function table(view, cols, rows, emptyText, onRow) {
    var wrap = el('div', { 'class': 'adm-scroll' }), t = el('table');
    var thead = el('thead'), tr = el('tr');
    cols.forEach(function (c) { tr.appendChild(el('th', c[2] ? { 'class': 'n' } : null, c[0])); });
    add(t, add(thead, tr));
    var tb = el('tbody');
    if (!rows.length) {
      var r = el('tr'); r.appendChild(el('td', { 'class': 'empty', colspan: cols.length }, emptyText || 'Kayıt yok.')); tb.appendChild(r);
    }
    rows.forEach(function (row) {
      var r = el('tr');
      cols.forEach(function (c) {
        var td = el('td', c[2] ? { 'class': 'n' } : null);
        if (c[3]) c[3](td, row); else td.textContent = c[2] ? num(row[c[1]]) : (row[c[1]] == null || row[c[1]] === '' ? '–' : row[c[1]]);
        r.appendChild(td);
      });
      tb.appendChild(r);
    });
    t.appendChild(tb); wrap.appendChild(t); view.appendChild(wrap);
    return wrap;
  }
  function downloadCsv(rows, name) {
    if (!rows.length) return;
    var keys = Object.keys(rows[0]);
    var esc = function (v) { v = v == null ? '' : String(v); return /[",;\n]/.test(v) ? '"' + v.replace(/"/g, '""') + '"' : v; };
    var csv = '\ufeff' + keys.join(';') + '\n' + rows.map(function (r) { return keys.map(function (k) { return esc(r[k]); }).join(';'); }).join('\n');
    var a = el('a', { href: URL.createObjectURL(new Blob([csv], { type: 'text/csv;charset=utf-8' })), download: name.replace(/[^\wçğıöşüÇĞİÖŞÜ -]/g, '') + '.csv' });
    document.body.appendChild(a); a.click(); a.remove();
  }

  // One daily count per small chart (one series each, so no shared scale or legend is needed).
  var tip;
  function showTip(e, text) {
    if (!tip) { tip = el('div', { 'class': 'adm-tip', role: 'status' }); document.body.appendChild(tip); }
    tip.textContent = text; tip.hidden = false;
    var r = e.target.getBoundingClientRect();
    tip.style.left = Math.min(window.innerWidth - tip.offsetWidth - 8, Math.max(8, r.left + r.width / 2 - tip.offsetWidth / 2)) + 'px';
    tip.style.top = (r.top - tip.offsetHeight - 6) + 'px';
  }
  function hideTip() { if (tip) tip.hidden = true; }
  function barChart(title, series, key, totalLabel) {
    var NS = 'http://www.w3.org/2000/svg';
    var box = el('div', { 'class': 'adm-chart' });
    var total = series.reduce(function (s, r) { return s + Number(r[key] || 0); }, 0);
    var hd = el('h3', null, title); hd.appendChild(el('b', null, totalLabel != null ? totalLabel : num(total)));
    box.appendChild(hd);
    var W = 300, H = 100, top = 2, bottom = 1, left = 0, n = series.length;
    var max = Math.max(1, Math.max.apply(null, series.map(function (r) { return Number(r[key] || 0); })));
    var svg = document.createElementNS(NS, 'svg');
    svg.setAttribute('viewBox', '0 0 ' + W + ' ' + H); svg.setAttribute('preserveAspectRatio', 'none');
    svg.setAttribute('role', 'img'); svg.setAttribute('aria-label', title + ', günlük');
    var slot = (W - left) / n, bw = Math.max(1, slot - 2);
    series.forEach(function (r, i) {
      var v = Number(r[key] || 0), bh = v === 0 ? 0 : Math.max(2, (H - top - bottom) * v / max);
      var x = left + i * slot, y = H - bottom - bh;
      // a full-height hit area, bigger than the bar itself
      var hit = document.createElementNS(NS, 'rect');
      hit.setAttribute('x', x); hit.setAttribute('y', top); hit.setAttribute('width', slot); hit.setAttribute('height', H - top - bottom);
      hit.setAttribute('fill', 'transparent');
      var bar = document.createElementNS(NS, 'rect');
      bar.setAttribute('x', x + 1); bar.setAttribute('y', y); bar.setAttribute('width', bw); bar.setAttribute('height', bh);
      bar.setAttribute('rx', Math.min(2, bw / 2)); bar.setAttribute('class', 'bar');
      var text = shortDay(r.day) + ': ' + num(v);
      [hit, bar].forEach(function (node) {
        node.addEventListener('mouseenter', function (e) { showTip({ target: bar }, text); });
        node.addEventListener('mouseleave', hideTip);
      });
      svg.appendChild(bar); svg.appendChild(hit);
    });
    box.appendChild(svg);
    var ax = el('div', { 'class': 'adm-axis' });
    add(ax, el('span', null, shortDay(series[0].day)), el('span', null, 'en yüksek ' + num(max) + '/gün'), el('span', null, shortDay(series[n - 1].day)));
    box.appendChild(ax);
    return box;
  }
  function avg(rows, key) {
    var t = rows.reduce(function (s, r) { return s + Number(r[key] || 0); }, 0);
    return 'ort. ' + String(Math.round(10 * t / Math.max(1, rows.length)) / 10).replace('.', ',') + '/gün';
  }
  function dailyCharts(view, series, days) {
    var shown = series.slice(-Math.max(days, 14));
    var wrap = el('div', { 'class': 'adm-charts' });
    add(wrap,
      barChart('Yeni kayıt', shown, 'signups'),
      barChart('Uygulamayı açan', shown, 'active', avg(shown, 'active')),
      barChart('Kupon yapan', shown, 'players', avg(shown, 'players')),
      barChart('Kupon', shown, 'coupons'));
    view.appendChild(wrap);
    var det = el('details'); det.appendChild(el('summary', null, 'Günlük tabloyu göster'));
    table(det, [['Gün', 'day', false, function (td, r) { td.textContent = shortDay(r.day); }],
      ['Kayıt', 'signups', true], ['Açan', 'active', true], ['Kupon yapan', 'players', true], ['Kupon', 'coupons', true]],
      shown.slice().reverse());
    view.appendChild(det);
  }

  // ------------------------------------------------------------------ labels
  var TYPES = { PRIVATE: 'Özel', PUBLIC: 'Açık', GLOBAL: 'Genel' };
  var STORES = { APPLE: 'App Store', GOOGLE: 'Google Play' };
  var STATUS = { ACTIVE: 'Aktif', GRACE_PERIOD: 'Ödeme sorunu (ek süre)', BILLING_RETRY: 'Ödeme bekleniyor',
    EXPIRED: 'Sona erdi', REVOKED: 'İade / iptal', PAUSED: 'Duraklatıldı', PENDING: 'Bekliyor' };
  var PLATFORMS = { ios: 'iPhone', android: 'Android', web: 'Web', '?': 'Bilinmiyor' };
  var PROVIDERS = { EMAIL: 'E-posta', GOOGLE: 'Google' };
  var LANGS = { tr: 'Türkçe', en: 'English', de: 'Deutsch', es: 'Español', pt: 'Português', fr: 'Français',
    it: 'Italiano', nl: 'Nederlands', ru: 'Русский', az: 'Azərbaycan', '?': 'Bilinmiyor (eski sürüm)' };
  var OUTCOME = { WON: ['Kazandı', 'won'], LOST: ['Kaybetti', 'lost'], OPEN: ['Bekliyor', 'open'], REFUND: ['İade', ''] };
  var TX = { INITIAL_CREDIT: 'Başlangıç kredisi', WEEKLY_CREDIT: 'Haftalık kredi', HOURLY_BONUS: 'Bonus (eski)',
    QUARTER_HOUR_BONUS: 'Bonus (eski)', COUPON_STAKE: 'Kupon', COUPON_WIN: 'Kupon kazancı', COUPON_LOSS: 'Kupon kaybı',
    COUPON_REFUND: 'Kupon iadesi', ADMIN_ADJUSTMENT: 'Yönetici düzeltmesi' };
  var EVENTS = { LOGIN: 'Giriş', BAD_CODE: 'Hatalı kod', LOCKED: 'Kilitli (çok fazla hatalı kod)', SETUP: 'Kurulum başlatıldı' };
  var SUPPORT_CATS = { BUG: 'Hata', PREMIUM: 'Premium / ödeme', IDEA: 'Öneri', ACCOUNT: 'Hesap', OTHER: 'Diğer' };
  var SUPPORT_STATUS = [['NEW', 'Yeni'], ['READ', 'Okundu'], ['ANSWERED', 'Yanıtlandı']];
  function plan(id) {
    if (!id) return '–';
    var s = id.toLowerCase();
    if (s.indexOf('year') >= 0 || s.indexOf('annual') >= 0) return 'Yıllık';
    if (s.indexOf('month') >= 0) return 'Aylık';
    return id;
  }
  function subText(r) {
    var t = STATUS[r.status] || r.status;
    if (r.in_trial) t += ' · deneme';
    if (r.environment === 'SANDBOX') t += ' · test';
    return t;
  }
  function device(ua) {
    if (!ua) return '–';
    var os = /iPhone|iPad/.test(ua) ? 'iPhone/iPad' : /Android/.test(ua) ? 'Android' : /Mac OS X/.test(ua) ? 'Mac'
      : /Windows/.test(ua) ? 'Windows' : /Linux/.test(ua) ? 'Linux' : '';
    var br = /Edg\//.test(ua) ? 'Edge' : /Chrome\//.test(ua) ? 'Chrome' : /Firefox\//.test(ua) ? 'Firefox' : /Safari\//.test(ua) ? 'Safari' : '';
    return [br, os].filter(Boolean).join(' · ') || ua.slice(0, 40);
  }
  // A username that opens the user's detail panel.
  function userCell(td, r) {
    var b = el('button', { type: 'button', 'class': 'adm-link-btn' }, r.username);
    b.addEventListener('click', function () { openUser(r.user_id || r.id); });
    td.appendChild(b);
    if (r.premium) td.appendChild(el('span', { 'class': 'adm-badge' }, 'Premium'));
  }

  // ------------------------------------------------------------------ network
  function adminGet(path) {
    return fetch(API + '/admin/' + path, { headers: { 'X-Admin-Token': getToken(), 'X-App-Language': 'tr' } })
      .then(function (r) {
        if (r.status === 401 || r.status === 403) {
          setToken(null); show('login'); throw new Error('Yönetici oturumunun süresi doldu. Tekrar giriş yap.');
        }
        return r.json().catch(function () { return {}; }).then(function (j) {
          if (r.status === 404 && !j.error) throw new Error('Sunucu bu bölümü tanımıyor. Sunucuyu güncellemen gerekebilir.');
          if (!r.ok) throw new Error(j.error || ('Sunucu hatası (' + r.status + ').'));
          return j;
        });
      });
  }
  // Calls made with the app login token during the two-step sign-in.
  function api(method, path, body) {
    var h = { Authorization: 'Bearer ' + appToken, 'X-App-Language': 'tr' };
    if (body) h['Content-Type'] = 'application/json';
    return fetch(API + path, { method: method, headers: h, body: body ? JSON.stringify(body) : undefined })
      .then(function (r) {
        return r.json().catch(function () { return {}; }).then(function (j) {
          if (r.status === 404 || r.status === 403) throw new Error('Bu hesap yönetici değil.');
          if (!r.ok) throw new Error(j.error || ('Sunucu hatası (' + r.status + ').'));
          return j;
        });
      });
  }

  function show(which) {
    $('login').hidden = which !== 'login';
    $('setup').hidden = which !== 'setup';
    $('code').hidden = which !== 'code';
    $('dash').hidden = which !== 'dash';
    $('logout').hidden = which !== 'dash';
    document.querySelector('main.adm').classList.toggle('adm-wide', which === 'dash');
    document.querySelector('.adm-top').classList.toggle('adm-wide', which === 'dash');
  }

  // ------------------------------------------------------------------ tabs
  var TABS = {
    overview: { title: 'Genel bakış', range: true, path: function (d) { return 'overview?days=' + d; }, render: renderOverview },
    users: { title: 'Kullanıcılar', range: false, render: renderUsers },
    growth: { title: 'Büyüme', range: true, path: function (d) { return 'growth?days=' + d; }, render: renderGrowth },
    game: { title: 'Oyun', range: true, path: function (d) { return 'game?days=' + d; }, render: renderGame },
    premium: { title: 'Premium', range: true, path: function (d) { return 'premium?days=' + d; }, render: renderPremium },
    support: { title: 'Destek', range: false, path: function () { return 'support'; }, render: renderSupport },
    system: { title: 'Sistem', range: false, path: function () { return 'system'; }, render: renderSystem }
  };
  var current = 'overview', loadSeq = 0;
  function rangeDays() { return Number($('range').value); }
  function rangeText() { var o = $('range').selectedOptions[0]; return o ? o.textContent.toLowerCase() : ''; }

  function go(tab) {
    if (!TABS[tab]) tab = 'overview';
    current = tab;
    if (location.hash !== '#' + tab) history.replaceState(null, '', '#' + tab);
    document.querySelectorAll('.adm-nav button').forEach(function (b) {
      if (b.dataset.tab === tab) b.setAttribute('aria-current', 'page'); else b.removeAttribute('aria-current');
    });
    $('tab-title').textContent = TABS[tab].title;
    $('range-wrap').hidden = !TABS[tab].range;
    load();
  }

  function load() {
    if (!getToken()) { show('login'); return; }
    show('dash');
    var tab = TABS[current], seq = ++loadSeq, view = $('view');
    $('dash-error').textContent = '';
    $('refresh').disabled = true;
    view.setAttribute('aria-busy', 'true');
    var p = tab.path ? adminGet(tab.path(rangeDays())) : Promise.resolve(null);
    p.then(function (d) {
      if (seq !== loadSeq) return;
      view.textContent = '';
      tab.render(view, d);
      $('updated').textContent = 'Güncellendi: ' + new Date().toLocaleTimeString('tr-TR', { hour: '2-digit', minute: '2-digit' }) + ' · Günler Türkiye saatine göre.';
    }).catch(function (e) {
      if (seq !== loadSeq) return;
      ($('login').hidden ? $('dash-error') : $('login-error')).textContent = e.message || 'Sunucuya bağlanılamadı.';
    }).then(function () { if (seq === loadSeq) { $('refresh').disabled = false; view.removeAttribute('aria-busy'); } });
    if (current !== 'overview') loadAlerts();
  }

  function renderAlerts(list) {
    var box = $('alerts'); box.textContent = '';
    (list || []).forEach(function (a) {
      var row = el('div', { 'class': 'adm-alert ' + a.level, role: a.level === 'warn' ? 'alert' : null });
      row.appendChild(el('b', null, a.level === 'warn' ? 'Dikkat' : 'Bilgi'));
      row.appendChild(el('span', null, a.text));
      if (a.tab && a.tab !== current) {
        var b = el('button', { type: 'button', 'class': 'adm-btn' }, 'Git');
        b.addEventListener('click', function () { go(a.tab); });
        row.appendChild(b);
      }
      box.appendChild(row);
    });
  }
  function setSupportCount(n) {
    var c = $('support-count'); n = Number(n || 0);
    c.hidden = n === 0; c.textContent = n;
  }
  // Alerts and the support badge come with the overview; other tabs fetch them in the background.
  function loadAlerts() {
    adminGet('overview?days=1').then(function (d) { renderAlerts(d.alerts); setSupportCount(d.now.support_new); }).catch(function () {});
  }

  // ---- Genel bakış
  function renderOverview(view, d) {
    renderAlerts(d.alerts);
    setSupportCount(d.now.support_new);
    var c = d.current, p = d.previous;
    h2(view, rangeText().charAt(0).toUpperCase() + rangeText().slice(1));
    tiles(view, [
      ['yeni kayıt', c.signups, null, delta(c.signups, p.signups)],
      ['uygulamayı açan', c.active, null, delta(c.active, p.active)],
      ['kupon yapan', c.players, null, delta(c.players, p.players)],
      ['kupon', c.coupons, null, delta(c.coupons, p.coupons)],
      ['yeni Premium', c.new_premium, null, delta(c.new_premium, p.new_premium)]
    ]);
    h2(view, 'Şu an');
    var n = d.now;
    tiles(view, [
      ['toplam kullanıcı', n.users],
      ['bugün açan', n.dau],
      ['son 7 günde açan', n.wau, pct(n.wau, n.users) + ' kullanıcıların'],
      ['son 30 günde açan', n.mau, pct(n.mau, n.users) + ' kullanıcıların'],
      ['ücretli Premium', n.premium_paid, 'test satın almaları hariç'],
      ['Premium denemede', n.premium_trial],
      ['yeni destek mesajı', n.support_new]
    ]);
    h2(view, 'Günlük');
    dailyCharts(view, d.series, d.days);
  }

  // ---- Kullanıcılar
  var userQuery = { q: '', premium: '', platform: '', language: '', activity: '', sort: 'seen', page: 0 };
  function renderUsers(view) {
    var f = el('form', { 'class': 'adm-filters', role: 'search' });
    var q = el('input', { type: 'search', 'class': 'adm-input', name: 'q', placeholder: 'Kullanıcı adı, kod ya da e-posta', 'aria-label': 'Ara' });
    q.value = userQuery.q;
    function sel(name, label, opts) {
      var s = el('select', { name: name, 'aria-label': label });
      opts.forEach(function (o) { var op = el('option', { value: o[0] }, o[1]); if (userQuery[name] === o[0]) op.selected = true; s.appendChild(op); });
      s.addEventListener('change', function () { userQuery[name] = s.value; userQuery.page = 0; fetchUsers(); });
      return s;
    }
    var langSel = sel('language', 'Dil', [['', 'Tüm diller']].concat(Object.keys(LANGS).filter(function (k) { return k !== '?'; }).map(function (k) { return [k, LANGS[k]]; })));
    add(f, q,
      sel('premium', 'Premium', [['', 'Herkes'], ['yes', 'Premium'], ['no', 'Premium değil']]),
      sel('platform', 'Platform', [['', 'Tüm platformlar'], ['android', 'Android'], ['ios', 'iPhone'], ['web', 'Web'], ['none', 'Hiç açmamış']]),
      langSel,
      sel('activity', 'Durum', [['', 'Tüm durumlar'], ['new7', 'Son 7 günde kayıt'], ['active7', 'Son 7 günde açan'], ['inactive7', '7+ gündür açmayan'], ['nocoupon', 'Hiç kupon yapmamış']]),
      sel('sort', 'Sıralama', [['seen', 'Son girişe göre'], ['created', 'Kayıt tarihine göre'], ['coupons', 'Kupon sayısına göre'], ['points', 'Puana göre'], ['active', 'Aktif güne göre'], ['level', 'Seviyeye göre']]),
      el('button', { type: 'submit', 'class': 'adm-btn primary' }, 'Ara'));
    f.addEventListener('submit', function (e) { e.preventDefault(); userQuery.q = q.value.trim(); userQuery.page = 0; fetchUsers(); });
    view.appendChild(f);
    view.appendChild(el('div', { id: 'users-out' }));
    fetchUsers();
  }
  function fetchUsers() {
    var out = $('users-out'); if (!out) return;
    var qs = Object.keys(userQuery).filter(function (k) { return userQuery[k] !== '' && userQuery[k] != null; })
      .map(function (k) { return k + '=' + encodeURIComponent(userQuery[k]); }).join('&');
    out.setAttribute('aria-busy', 'true');
    adminGet('users?' + qs).then(function (d) {
      out.textContent = '';
      var from = d.total ? d.page * d.size + 1 : 0, to = Math.min(d.total, (d.page + 1) * d.size);
      out.appendChild(el('p', { 'class': 'adm-note' }, num(d.total) + ' kullanıcı' + (d.total ? ' · ' + from + '–' + to + ' gösteriliyor' : '') + ' · Detay için kullanıcı adına tıkla.'));
      table(out, [
        ['Kullanıcı', 'username', false, userCell],
        ['Kayıt', 'created'], ['Son giriş', 'seen'],
        ['Nereden', 'platform', false, function (td, r) { td.textContent = PLATFORMS[r.platform] || '–'; }],
        ['Dil', 'language', false, function (td, r) { td.textContent = r.language || '–'; }],
        ['Aktif gün (30)', 'active_days_30d', true], ['Kupon', 'coupons', true], ['Kazanan', 'won', true],
        ['Puan', 'points', true], ['Seviye', 'level', true]
      ], d.rows, 'Bu filtrelere uyan kullanıcı yok.');
      var pager = el('div', { 'class': 'adm-pager' });
      var prev = el('button', { type: 'button', 'class': 'adm-btn' }, '← Önceki'), next = el('button', { type: 'button', 'class': 'adm-btn' }, 'Sonraki →');
      prev.disabled = d.page === 0; next.disabled = to >= d.total;
      prev.addEventListener('click', function () { userQuery.page--; fetchUsers(); });
      next.addEventListener('click', function () { userQuery.page++; fetchUsers(); });
      var csv = el('button', { type: 'button', 'class': 'adm-btn' }, 'Bu sayfayı CSV indir');
      csv.addEventListener('click', function () { downloadCsv(d.rows, 'kullanicilar'); });
      add(pager, csv, prev, el('span', null, 'Sayfa ' + (d.page + 1) + ' / ' + Math.max(1, Math.ceil(d.total / d.size))), next);
      out.appendChild(pager);
    }).catch(function (e) { out.textContent = ''; out.appendChild(el('p', { 'class': 'adm-error' }, e.message)); })
      .then(function () { out.removeAttribute('aria-busy'); });
  }

  // ---- Kullanıcı detayı
  function openUser(id) {
    var body = $('drawer-body');
    body.textContent = '';
    body.appendChild(el('p', { 'class': 'adm-note' }, 'Yükleniyor…'));
    $('drawer-title').textContent = 'Kullanıcı';
    $('drawer').hidden = false; $('drawer-bg').hidden = false;
    $('drawer-close').focus();
    adminGet('users/' + id).then(function (u) { renderUser(body, u); })
      .catch(function (e) { body.textContent = ''; body.appendChild(el('p', { 'class': 'adm-error' }, e.message)); });
  }
  function closeUser() { $('drawer').hidden = true; $('drawer-bg').hidden = true; hideTip(); }
  function dl(parent, rows) {
    var card = el('div', { 'class': 'adm-user' }), d = el('dl');
    rows.forEach(function (r) { d.appendChild(el('dt', null, r[0])); d.appendChild(el('dd', null, r[1] == null || r[1] === '' ? '–' : r[1])); });
    card.appendChild(d); parent.appendChild(card);
  }
  function renderUser(body, u) {
    body.textContent = '';
    $('drawer-title').textContent = u.username + (u.premium ? ' · Premium' : '') + (u.deleted ? ' · silinmiş hesap' : '');
    var s = u.stats;
    tiles(body, [
      ['kupon', s.coupons], ['kazanan', s.won, pct(s.won, Number(s.won) + Number(s.lost)) + ' sonuçlananların'],
      ['kaybeden', s.lost], ['bekleyen', s.open], ['puan', s.points], ['toplam aktif gün', s.active_days]
    ]);
    body.appendChild(el('h3', null, 'Profil'));
    var push = [['push_coupons', 'kupon'], ['push_credits', 'kredi'], ['push_friends', 'arkadaş'], ['push_leagues', 'lig'], ['push_following', 'takip']]
      .filter(function (p) { return u[p[0]]; }).map(function (p) { return p[1]; }).join(', ');
    dl(body, [
      ['Görünen ad', u.display_name], ['Oyuncu kodu', u.code],
      ['Kayıt', u.created],
      ['Son giriş', u.seen ? u.seen + (u.platform ? ' · ' + (PLATFORMS[u.platform] || u.platform) : '') : 'Kayıt yok'],
      ['Kayıt yöntemi', PROVIDERS[u.provider] || u.provider || '–'],
      ['Dil', LANGS[u.language] || u.language], ['Seviye', u.level + ' (' + num(u.xp) + ' XP)'],
      ['Bildirim', Number(u.devices) > 0 ? num(u.devices) + ' cihaz (' + (u.device_platforms || '') + ') · açık: ' + (push || 'hiçbiri') : 'Bildirim izni vermemiş ya da cihaz kaydı yok'],
      ['Arkadaş', num(u.friends)], ['Takipçi / takip ettiği', num(u.followers) + ' / ' + num(u.following)],
      ['Lig daveti', num(u.invites_sent) + ' gönderdi, ' + num(u.invites_accepted) + ' kabul edildi']
    ]);
    body.appendChild(el('h3', null, 'Son 35 gün (açtığı günler mavi)'));
    var cal = el('div', { 'class': 'adm-cal', role: 'img', 'aria-label': 'Son 35 günde ' + u.activity.length + ' gün uygulamayı açtı' });
    var on = {}; u.activity.forEach(function (d) { on[d] = true; });
    var today = new Date();
    for (var i = 34; i >= 0; i--) {
      var dd = new Date(today.getTime() - i * 86400000);
      var key = dd.toLocaleDateString('sv-SE', { timeZone: 'Europe/Istanbul' });
      cal.appendChild(el('i', { 'class': on[key] ? 'on' : null, title: shortDay(key) + (on[key] ? ': açtı' : '') }));
    }
    body.appendChild(cal);
    body.appendChild(el('h3', null, 'Ligler'));
    table(body, [['Lig', 'name'], ['Tür', 'type', false, function (td, r) { td.textContent = TYPES[r.type] || r.type; }],
      ['Rol', 'role', false, function (td, r) { td.textContent = r.role === 'OWNER' ? 'Kurucu' : 'Üye'; }],
      ['Katılım', 'joined'], ['Üye', 'members', true], ['Kredi', 'credits', true]], u.leagues, 'Lig yok.');
    body.appendChild(el('h3', null, 'Son kuponlar'));
    table(body, [['Tarih', 'created'], ['Lig', 'league', false, function (td, r) { td.textContent = r.league === 'GLOBAL' ? 'Genel lig' : r.league; }],
      ['Kredi', 'stake', true], ['Seçim', 'selections', true],
      ['Sonuç', 'outcome', false, function (td, r) { var o = OUTCOME[r.outcome] || [r.outcome, '']; td.appendChild(el('span', { 'class': 'adm-pill ' + o[1] }, o[0])); }],
      ['Puan', 'points', true],
      ['Seçimler', 'picks', false, function (td, r) { td.textContent = r.picks || '–'; td.className = 'adm-msg'; }]], u.coupons, 'Kupon yok.');
    body.appendChild(el('h3', null, 'Kredi hareketleri'));
    table(body, [['Zaman', 'at'], ['İşlem', 'type', false, function (td, r) { td.textContent = TX[r.type] || r.type; }],
      ['Lig', 'league', false, function (td, r) { td.textContent = r.league === 'GLOBAL' ? 'Genel lig' : r.league; }],
      ['Miktar', 'amount', true, function (td, r) { td.textContent = (r.amount > 0 ? '+' : '') + num(r.amount); }], ['Bakiye', 'balance', true]], u.credits, 'Kredi hareketi yok.');
    body.appendChild(el('h3', null, 'Abonelikler'));
    table(body, [['Plan', 'product', false, function (td, r) { td.textContent = plan(r.product) + ' · ' + (STORES[r.platform] || r.platform); }],
      ['Durum', 'status', false, function (td, r) { td.textContent = subText(r) + (r.replaced ? ' · yenisiyle değişti' : ''); }],
      ['Yenileme', 'auto_renew', false, function (td, r) { td.textContent = r.auto_renew ? 'Açık' : 'Kapalı'; }],
      ['Başlangıç', 'started'], ['Bitiş', 'expires']], u.subscriptions, 'Hiç Premium almadı.');
    body.appendChild(el('h3', null, 'Destek mesajları'));
    table(body, [['Tarih', 'created'], ['Konu', 'category', false, function (td, r) { td.textContent = SUPPORT_CATS[r.category] || r.category; }],
      ['Mesaj', 'message', false, function (td, r) { td.textContent = r.message; td.className = 'adm-msg'; }],
      ['Durum', 'status', false, function (td, r) { td.textContent = (SUPPORT_STATUS.filter(function (x) { return x[0] === r.status; })[0] || [0, r.status])[1]; }]],
      u.support, 'Mesaj yok.');
  }

  // ---- Büyüme
  function funnel(view, steps) {
    var box = el('div', { 'class': 'adm-funnel' }), base = Number(steps[0][1] || 0);
    steps.forEach(function (s) {
      var row = el('div', { 'class': 'row' });
      var v = Number(s[1] || 0), b = s[2] != null ? Number(s[2]) : base;
      var track = el('div', { 'class': 'track', role: 'img', 'aria-label': s[0] + ': ' + v + ' / ' + b });
      var fill = el('div', { 'class': 'fill' }); fill.style.width = (b > 0 ? Math.round(100 * v / b) : 0) + '%';
      track.appendChild(fill);
      add(row, el('span', null, s[0]), track, el('span', { 'class': 'v' }, num(v) + ' · ' + pct(v, b)));
      box.appendChild(row);
    });
    view.appendChild(box);
  }
  function renderGrowth(view, d) {
    var f = d.funnel;
    h2(view, 'Yeni kullanıcı hunisi (' + rangeText() + ' kayıt olanlar)');
    funnel(view, [
      ['Kayıt oldu', f.signups],
      ['İlk kuponu yaptı', f.first_coupon],
      ['Özel ya da açık lige katıldı', f.joined_league],
      ['Ertesi gün geri geldi', f.d1, f.d1_base],
      ['7. gün haftasında geri geldi', f.d7, f.d7_base],
      ['Premium başlattı (deneme dahil)', f.premium_started],
      ['Ücretli Premium oldu', f.premium_paid]
    ]);
    note(view, 'Geri gelme oranları sadece o günü geçmiş kayıtlar üzerinden hesaplanır (örneğin bugün kayıt olanlar ertesi gün oranına girmez). Test satın almaları hariç.');
    var so = d.social;
    h2(view, 'Sosyal (' + rangeText() + ')');
    tiles(view, [
      ['yeni özel lig', so.private_created], ['yeni açık lig', so.public_created],
      ['lig daveti', so.invites_sent, num(so.invites_accepted) + ' kabul (' + pct(so.invites_accepted, so.invites_sent) + ')'],
      ['arkadaşlık isteği', so.friend_requests, num(so.friends_accepted) + ' kabul'],
      ['yeni takip', so.follows],
      ['özel lig başına üye', so.avg_private_members == null ? '–' : String(so.avg_private_members).replace('.', ','), 'tüm özel ligler, ortalama']
    ]);
    h2(view, 'Kayıtlar dile göre', function () { return d.byLanguage; }, 'kayitlar-dil');
    table(view, [['Dil', 'language', false, function (td, r) { td.textContent = LANGS[r.language] || r.language; }], ['Kayıt', 'users', true],
      ['Pay', 'users', true, function (td, r) { td.textContent = pct(r.users, f.signups); }]], d.byLanguage, 'Bu dönemde kayıt yok.');
    h2(view, 'Kayıtlar platforma göre');
    table(view, [['Platform', 'platform', false, function (td, r) { td.textContent = PLATFORMS[r.platform] || r.platform; }], ['Kayıt', 'users', true],
      ['Pay', 'users', true, function (td, r) { td.textContent = pct(r.users, f.signups); }]], d.byPlatform, 'Bu dönemde kayıt yok.');
    note(view, 'Platform, kullanıcının uygulamayı en son açtığı yerdir.');
    h2(view, 'Kayıtlar yönteme göre');
    table(view, [['Yöntem', 'provider', false, function (td, r) { td.textContent = PROVIDERS[r.provider] || r.provider; }], ['Kayıt', 'users', true],
      ['Pay', 'users', true, function (td, r) { td.textContent = pct(r.users, f.signups); }],
      ['Kupon yapan', 'with_coupon', true, function (td, r) { td.textContent = num(r.with_coupon) + ' (' + pct(r.with_coupon, r.users) + ')'; }]],
      d.byProvider || [], 'Bu dönemde kayıt yok.');
    h2(view, 'Kalıcılık (kayıt haftasına göre)', function () { return d.retention; }, 'kalicilik');
    function ret(k) { return function (td, r) { td.textContent = r[k + '_base'] > 0 ? pct(r[k], r[k + '_base']) + ' (' + r[k] + '/' + r[k + '_base'] + ')' : ''; }; }
    table(view, [['Kayıt haftası', 'week', false, function (td, r) { td.textContent = shortDay(r.week) + ' haftası'; }],
      ['Kayıt', 'users', true], ['1. gün', 'd1', true, ret('d1')], ['7. gün', 'd7', true, ret('d7')], ['30. gün', 'd30', true, ret('d30')]],
      d.retention, 'Son 9 haftada kayıt yok.');
    note(view, '1. gün: ertesi gün açtı. 7. gün: 7–13. günler arasında açtı. 30. gün: 30–59. günler arasında açtı.');
    h2(view, 'Günlük');
    dailyCharts(view, d.series, d.days);
  }

  // ---- Oyun
  function renderGame(view, d) {
    var c = d.coupons, refund = Math.max(0, Number(c.settled) - Number(c.won) - Number(c.lost));
    h2(view, 'Kuponlar (' + rangeText() + ')');
    tiles(view, [
      ['kupon', c.total], ['kupon yapan', c.players], ['sonuç bekleyen', c.open],
      ['kazanan', c.won, pct(c.won, c.settled) + ' sonuçlananların'],
      ['kaybeden', c.lost, pct(c.lost, c.settled) + ' sonuçlananların'],
      ['iade', refund],
      ['ortalama kredi', c.avg_stake], ['kupon başına seçim', c.avg_selections == null ? '–' : String(c.avg_selections).replace('.', ',')]
    ]);
    h2(view, 'Günlük');
    dailyCharts(view, d.series, d.days);
    h2(view, 'En çok oynanan tahmin türleri', function () { return d.markets; }, 'tahmin-turleri');
    table(view, [['Tahmin türü', 'market'], ['Seçim', 'picks', true],
      ['Tutma oranı', 'won', true, function (td, r) { td.textContent = r.decided > 0 ? pct(r.won, r.decided) : '–'; }],
      ['Ortalama oran', 'avg_odds', true, function (td, r) { td.textContent = r.avg_odds == null ? '–' : String(r.avg_odds).replace('.', ','); }]],
      d.markets, 'Bu dönemde seçim yok.');
    h2(view, 'En çok oynanan ligler / turnuvalar', function () { return d.competitions; }, 'turnuvalar');
    table(view, [['Turnuva', 'competition'], ['Ülke', 'country'], ['Seçim', 'picks', true], ['Maç', 'matches', true]], d.competitions, 'Bu dönemde seçim yok.');
    h2(view, 'En çok oynanan maçlar');
    table(view, [['Maç', 'match'], ['Turnuva', 'competition'], ['Başlama', 'kickoff'], ['Seçim', 'picks', true]], d.matches, 'Bu dönemde seçim yok.');
    h2(view, 'En çok puan toplayanlar', function () { return d.players; }, 'oyuncular');
    table(view, [['Kullanıcı', 'username', false, userCell], ['Kupon', 'coupons', true], ['Kazanan', 'won', true], ['Puan', 'points', true]], d.players, 'Bu dönemde kupon yok.');
    h2(view, 'En aktif özel ve açık ligler');
    table(view, [['Lig', 'name'], ['Tür', 'type', false, function (td, r) { td.textContent = TYPES[r.type] || r.type; }],
      ['Üye', 'members', true], ['Kupon (dönem)', 'coupons', true], ['Kupon yapan', 'players', true]], d.leagues, 'Henüz özel ya da açık lig yok.');
    h2(view, 'Bugün kupon yapanlar', function () { return d.today; }, 'bugun-kupon');
    table(view, [['Kullanıcı', 'username', false, userCell], ['Kupon', 'coupons', true], ['Kredi', 'stake', true], ['İlk', 'first'], ['Son', 'last']],
      d.today, 'Bugün henüz kupon yapılmadı.');
  }

  // ---- Premium
  function renderPremium(view, d) {
    var s = d.summary;
    h2(view, 'Abonelik durumu');
    tiles(view, [
      ['aktif abonelik', s.active, 'test satın almaları hariç'],
      ['ücretsiz denemede', s.in_trial],
      ['iptal etmiş, süresi bitmemiş', s.cancelling, 'yenileme kapalı'],
      ['ödeme sorunu', s.billing],
      ['yeni abone (' + rangeText() + ')', s.new_period],
      ['sona eren (' + rangeText() + ')', s.ended_period],
      ['denemeden ücretliye geçen', pct(s.trial_converted, s.trial_base), num(s.trial_converted) + ' / ' + num(s.trial_base) + ' (8 günden eski abonelikler)'],
      ['test (sandbox) aboneliği', s.sandbox_active]
    ]);

    h2(view, 'Tahmini aylık gelir');
    var paid = { m: 0, y: 0, other: 0 };
    d.byProduct.forEach(function (r) {
      var k = plan(r.product) === 'Aylık' ? 'm' : plan(r.product) === 'Yıllık' ? 'y' : 'other';
      paid[k] += Number(r.paid || 0);
    });
    var form = el('div', { 'class': 'adm-prices' });
    var pm = el('input', { type: 'number', min: '0', step: '0.01', 'class': 'adm-input', value: pref('price_m') || '' });
    var py = el('input', { type: 'number', min: '0', step: '0.01', 'class': 'adm-input', value: pref('price_y') || '' });
    var lm = el('label', null, 'Aylık fiyat (₺)'); lm.appendChild(pm);
    var ly = el('label', null, 'Yıllık fiyat (₺)'); ly.appendChild(py);
    var res = el('div');
    add(form, lm, ly);
    function calc() {
      pref('price_m', pm.value); pref('price_y', py.value);
      res.textContent = '';
      var m = Number(pm.value || 0), y = Number(py.value || 0);
      if (!m && !y) { res.appendChild(el('p', { 'class': 'adm-note' }, 'Hesaplamak için Play Console\'daki aylık ve yıllık fiyatları gir. Bu tarayıcıda saklanır.')); return; }
      var gross = paid.m * m + paid.y * y / 12, net = gross * 0.85;
      tiles(res, [
        ['ücretli aylık abone', paid.m], ['ücretli yıllık abone', paid.y],
        ['aylık brüt gelir', money(gross)], ['aylık net gelir', money(net), 'mağaza komisyonu (%15) düşülmüş']
      ]);
      if (paid.other) res.appendChild(el('p', { 'class': 'adm-note' }, num(paid.other) + ' abonelik aylık/yıllık olarak tanınmadı ve hesaba katılmadı.'));
    }
    pm.addEventListener('input', calc); py.addEventListener('input', calc);
    view.appendChild(form); view.appendChild(res); calc();
    note(view, 'Denemedeki aboneler gelire katılmaz. Yıllık abonelik 12\'ye bölünür. Vergi ve kur farkı hesaba katılmaz.');

    h2(view, 'Plan ve mağazaya göre');
    table(view, [['Plan', 'product', false, function (td, r) { td.textContent = plan(r.product) + ' (' + r.product + ')'; }],
      ['Mağaza', 'platform', false, function (td, r) { td.textContent = STORES[r.platform] || r.platform; }],
      ['Ücretli', 'paid', true], ['Denemede', 'trial', true]], d.byProduct, 'Henüz gerçek abonelik yok.');
    h2(view, 'Premium üyeler', function () { return d.active; }, 'premium-uyeler');
    table(view, [['Kullanıcı', 'username', false, userCell],
      ['Mağaza', 'platform', false, function (td, r) { td.textContent = STORES[r.platform] || r.platform; }],
      ['Plan', 'product', false, function (td, r) { td.textContent = plan(r.product); }],
      ['Durum', 'status', false, function (td, r) { td.textContent = subText(r); }],
      ['Yenileme', 'auto_renew', false, function (td, r) { td.textContent = r.auto_renew ? 'Açık' : 'Kapalı'; }],
      ['Başlangıç', 'started'], ['Bitiş', 'expires']], d.active, 'Henüz Premium üye yok.');
    h2(view, 'Son abonelik olayları');
    table(view, [['Kullanıcı', 'username', false, userCell],
      ['Durum', 'status', false, function (td, r) { td.textContent = subText(r) + (r.auto_renew ? '' : ' · yenileme kapalı'); }],
      ['Plan', 'product', false, function (td, r) { td.textContent = plan(r.product) + ' · ' + (STORES[r.platform] || r.platform); }],
      ['Zaman', 'updated']], d.events, 'Henüz Premium olayı yok.');
  }

  // ---- Destek
  function renderSupport(view, rows) {
    var filter = pref('support_filter') || 'open';
    var f = el('div', { 'class': 'adm-filters' });
    var s = el('select', { 'aria-label': 'Mesaj durumu' });
    [['open', 'Yanıtlanmamış'], ['NEW', 'Yeni'], ['READ', 'Okundu'], ['ANSWERED', 'Yanıtlandı'], ['all', 'Hepsi']].forEach(function (o) {
      var op = el('option', { value: o[0] }, o[1]); if (o[0] === filter) op.selected = true; s.appendChild(op);
    });
    f.appendChild(s);
    view.appendChild(f);
    var out = el('div'); view.appendChild(out);
    function draw() {
      out.textContent = '';
      var shown = rows.filter(function (r) { return filter === 'all' || (filter === 'open' ? r.status !== 'ANSWERED' : r.status === filter); });
      setSupportCount(rows.filter(function (r) { return r.status === 'NEW'; }).length);
      table(out, [
        ['Tarih', 'created'], ['Kullanıcı', 'username', false, userCell],
        ['Konu', 'category', false, function (td, r) { td.textContent = SUPPORT_CATS[r.category] || r.category; }],
        ['Mesaj', 'message', false, function (td, r) { td.textContent = r.message; td.className = 'adm-msg'; }],
        ['Uygulama', 'app_version', false, function (td, r) {
          td.textContent = [r.app_version, PLATFORMS[r.platform] || r.platform, r.language].filter(Boolean).join(' · ') || '–';
        }],
        ['E-posta', 'emailed', false, function (td, r) { td.textContent = r.emailed ? 'Gitti' : 'Gitmedi'; }],
        ['Durum', 'status', false, function (td, r) {
          var sel = el('select', { 'aria-label': 'Mesaj durumu' });
          SUPPORT_STATUS.forEach(function (o) { var opt = el('option', { value: o[0] }, o[1]); if (o[0] === r.status) opt.selected = true; sel.appendChild(opt); });
          sel.addEventListener('change', function () {
            sel.disabled = true;
            fetch(API + '/admin/support/' + r.id + '/status', {
              method: 'POST', headers: { 'X-Admin-Token': getToken(), 'Content-Type': 'application/json' },
              body: JSON.stringify({ status: sel.value })
            }).then(function (x) { if (!x.ok) throw new Error(); r.status = sel.value; setSupportCount(rows.filter(function (m) { return m.status === 'NEW'; }).length); })
              .catch(function () { sel.value = r.status; $('dash-error').textContent = 'Durum kaydedilemedi.'; })
              .then(function () { sel.disabled = false; });
          });
          if (r.status === 'NEW') td.className = 'adm-new';
          td.appendChild(sel);
        }]
      ], shown, 'Bu durumda mesaj yok.');
    }
    s.addEventListener('change', function () { filter = s.value; pref('support_filter', filter); draw(); });
    draw();
  }

  // ---- Sistem
  var JOBS = { live: 'canlı skor', results: 'maç sonucu', fixtures: 'fikstür', odds: 'oranlar', leagues: 'lig listesi', other: 'diğer' };
  function renderSystem(view, d) {
    var m = d.data;
    h2(view, 'Maç verisi');
    tiles(view, [
      ['şu an canlı maç', m.live],
      ['24 saat içinde başlayacak', m.next24, num(m.next24_odds) + ' tanesinin oranı var (' + pct(m.next24_odds, m.next24) + ')'],
      ['ileri tarihli maç', m.upcoming],
      ['son oran güncellemesi', m.last_odds || '–'],
      ['son biten maç güncellemesi', m.last_result || '–']
    ]);
    h2(view, 'Sonuçlanmayı bekleyen maçlar');
    table(view, [['Maç', 'match'], ['Turnuva', 'competition'], ['Başlama', 'kickoff'], ['Durum', 'status'], ['Açık seçim', 'open_picks', true]],
      d.stuck, 'Sorun yok: başlama saatinden 4 saat sonra bitmemiş ya da bittiği hâlde sonuçlanmamış maç yok.');
    var af = d.apiFootball || {};
    h2(view, 'Veri sağlayıcı (API-Football)');
    if (!af.configured) {
      note(view, 'API-Football anahtarı tanımlı değil ya da başka bir sağlayıcı kullanılıyor (' + (af.provider || '–') + ').');
    } else if (af.error) {
      note(view, af.error + '. Birkaç dakika sonra tekrar dene.');
    } else {
      var used = Math.max(af.current || 0, af.usedNow || 0);
      var items = [['bugün kullanılan istek', used, pct(used, af.limit) + ' plan limitinin'], ['plan limiti', af.limit]];
      if (af.budget) {
        items.push(['bizim günlük sınırımız', af.budget, 'oranlar ' + num(af.oddsStopAt) + ', canlı skor ' + num(af.liveStopAt) + ' istekte durur']);
        items.push(['sınıra kalan', Math.max(0, af.budget - used)]);
      }
      tiles(view, items);
      var rows = Object.keys(af.byJob || {}).map(function (k) { return { job: JOBS[k] || k, count: af.byJob[k] }; })
        .sort(function (a, b) { return b.count - a.count; });
      table(view, [['İş', 'job'], ['İstek', 'count', true]], rows, 'Sunucu yeniden başladığından beri istek yok.');
      note(view, (af.plan ? 'Plan: ' + af.plan : '') + (af.end ? ' · bitiş: ' + af.end.slice(0, 10) : '') +
        ' · Sayaç UTC gece yarısı sıfırlanır (Türkiye saatiyle 03:00). İş dağılımı sunucu yeniden başlayınca sıfırdan sayılır.');
    }
    h2(view, 'Bildirim cihazları');
    table(view, [['Platform', 'platform', false, function (td, r) { td.textContent = PLATFORMS[r.platform] || r.platform; }],
      ['Cihaz', 'devices', true], ['Kullanıcı', 'users', true]], d.push, 'Kayıtlı cihaz yok.');
    var db = d.db;
    h2(view, 'Veritabanı');
    tiles(view, [['boyut', db.size], ['kullanıcı', db.users], ['kupon', db.coupons], ['kupon seçimi', db.selections], ['maç', db.matches], ['kredi hareketi', db.credit_transactions]]);
    h2(view, 'Son yönetici girişleri');
    table(view, [['Zaman', 'at'], ['Olay', 'event', false, function (td, r) { td.textContent = EVENTS[r.event] || r.event; }],
      ['IP', 'ip'], ['Cihaz', 'user_agent', false, function (td, r) { td.textContent = device(r.user_agent); }]], d.adminAccess || [], 'Henüz kayıt yok.');
  }

  // ------------------------------------------------------------------ sign-in
  function submitCode(form, errorId) {
    var btn = form.querySelector('button[type=submit]');
    $(errorId).textContent = '';
    btn.disabled = true;
    api('POST', '/admin/session', { code: form.code.value.replace(/\s/g, '') })
      .then(function (d) {
        setToken(d.adminToken);
        appToken = null;
        form.code.value = '';
        go(current);
      })
      .catch(function (e) {
        $(errorId).textContent = e.message || 'Sunucuya bağlanılamadı.';
        if (/yönetici değil|Oturum geçersiz/.test(e.message)) { appToken = null; show('login'); }
      })
      .then(function () { btn.disabled = false; });
  }

  document.addEventListener('DOMContentLoaded', function () {
    $('login-form').addEventListener('submit', function (ev) {
      ev.preventDefault();
      var f = ev.target, btn = f.querySelector('button');
      $('login-error').textContent = '';
      btn.disabled = true;
      fetch(API + '/auth/login', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json', 'X-App-Language': 'tr' },
        body: JSON.stringify({ email: f.email.value.trim(), password: f.password.value })
      }).then(function (r) {
        if (r.status === 401 || r.status === 400) throw new Error('E-posta veya şifre hatalı.');
        if (r.status === 429) throw new Error('Çok fazla deneme. Bir dakika sonra tekrar dene.');
        if (!r.ok) throw new Error('Sunucu hatası (' + r.status + ').');
        return r.json();
      }).then(function (d) {
        appToken = d.token;
        f.password.value = '';
        $('who').textContent = d.user && d.user.username ? d.user.username : '';
        return api('GET', '/admin/session/status');
      }).then(function (st) {
        if (st.enrolled) { show('code'); $('code-form').code.focus(); return; }
        return api('POST', '/admin/session/setup').then(function (s) {
          var qr = qrcode(0, 'M'); qr.addData(s.uri); qr.make();
          $('qr').src = qr.createDataURL(6, 2);
          $('secret').textContent = s.secret.replace(/(.{4})/g, '$1 ').trim();
          show('setup'); $('setup-form').code.focus();
        });
      }).catch(function (e) {
        appToken = null;
        $('login-error').textContent = e.message || 'Sunucuya bağlanılamadı.';
      }).then(function () { btn.disabled = false; });
    });
    $('setup-form').addEventListener('submit', function (ev) { ev.preventDefault(); submitCode(ev.target, 'setup-error'); });
    $('code-form').addEventListener('submit', function (ev) { ev.preventDefault(); submitCode(ev.target, 'code-error'); });
    $('code-cancel').addEventListener('click', function () { appToken = null; $('who').textContent = ''; show('login'); });
    $('logout').addEventListener('click', function () { setToken(null); appToken = null; $('who').textContent = ''; closeUser(); show('login'); });

    document.querySelectorAll('.adm-nav button').forEach(function (b) {
      b.addEventListener('click', function () { go(b.dataset.tab); });
    });
    var saved = pref('range');
    if (saved && $('range').querySelector('option[value="' + saved + '"]')) $('range').value = saved; else $('range').value = '7';
    $('range').addEventListener('change', function () { pref('range', $('range').value); load(); });
    $('refresh').addEventListener('click', load);
    $('drawer-close').addEventListener('click', closeUser);
    $('drawer-bg').addEventListener('click', closeUser);
    document.addEventListener('keydown', function (e) { if (e.key === 'Escape' && !$('drawer').hidden) closeUser(); });
    window.addEventListener('hashchange', function () { var t = location.hash.slice(1); if (t !== current && TABS[t]) go(t); });

    var start = location.hash.slice(1);
    if (getToken()) go(TABS[start] ? start : 'overview');
    else { current = TABS[start] ? start : 'overview'; show('login'); }
  });
})();
