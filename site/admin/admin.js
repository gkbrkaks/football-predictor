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

  function el(tag, attrs, text) {
    var e = document.createElement(tag);
    if (attrs) for (var k in attrs) e.setAttribute(k, attrs[k]);
    if (text !== undefined && text !== null) e.textContent = String(text);
    return e;
  }
  var nf = new Intl.NumberFormat('tr-TR');
  function num(v) { return nf.format(Number(v || 0)); }

  function show(which) {
    $('login').hidden = which !== 'login';
    $('setup').hidden = which !== 'setup';
    $('code').hidden = which !== 'code';
    $('dash').hidden = which !== 'dash';
    $('logout').hidden = which !== 'dash';
  }

  function tiles(id, items) {
    var box = $(id); box.textContent = '';
    items.forEach(function (it) {
      var t = el('div', { 'class': 'adm-tile' });
      t.appendChild(el('b', null, typeof it[1] === 'string' ? it[1] : num(it[1])));
      t.appendChild(el('span', null, it[0]));
      if (it[2]) t.appendChild(el('small', null, it[2]));
      box.appendChild(t);
    });
  }

  // cols: [label, key, numeric?, render?]
  function table(id, cols, rows, emptyText) {
    var t = $(id); t.textContent = '';
    var thead = el('thead'), tr = el('tr');
    cols.forEach(function (c) { tr.appendChild(el('th', c[2] ? { 'class': 'n' } : null, c[0])); });
    thead.appendChild(tr); t.appendChild(thead);
    var tb = el('tbody');
    if (!rows.length) {
      var r = el('tr'); r.appendChild(el('td', { 'class': 'empty', colspan: cols.length }, emptyText)); tb.appendChild(r);
    }
    rows.forEach(function (row) {
      var r = el('tr');
      cols.forEach(function (c) {
        var td = el('td', c[2] ? { 'class': 'n' } : null);
        if (c[3]) c[3](td, row); else td.textContent = c[2] ? num(row[c[1]]) : (row[c[1]] == null ? '–' : row[c[1]]);
        r.appendChild(td);
      });
      tb.appendChild(r);
    });
    t.appendChild(tb);
  }

  var TYPES = { PRIVATE: 'Özel', PUBLIC: 'Açık' };
  var STORES = { APPLE: 'App Store', GOOGLE: 'Google Play' };
  var STATUS = { ACTIVE: 'Aktif', GRACE_PERIOD: 'Ödeme sorunu (ek süre)', BILLING_RETRY: 'Ödeme bekleniyor' };
  var PLATFORMS = { ios: 'iPhone', android: 'Android', web: 'Web' };
  var LANGS = { tr: 'Türkçe', en: 'English', de: 'Deutsch', es: 'Español', pt: 'Português', fr: 'Français',
    it: 'Italiano', nl: 'Nederlands', ru: 'Русский', az: 'Azərbaycan', '?': 'Bilinmiyor (eski sürüm)' };
  function plan(id) {
    if (!id) return '–';
    var s = id.toLowerCase();
    if (s.indexOf('year') >= 0 || s.indexOf('annual') >= 0) return 'Yıllık';
    if (s.indexOf('month') >= 0) return 'Aylık';
    return id;
  }

  function pct(n, base) {
    n = Number(n || 0); base = Number(base || 0);
    return base > 0 ? Math.round(100 * n / base) + '%' : '–';
  }
  function statusText(r) {
    var t = STATUS[r.status] || ENDED[r.status] || r.status;
    if (r.in_trial) t += ' · deneme';
    if (r.environment === 'SANDBOX') t += ' · test';
    return t;
  }
  var ENDED = { EXPIRED: 'Sona erdi', REVOKED: 'İade / iptal', PAUSED: 'Duraklatıldı', PENDING: 'Bekliyor' };
  function premiumText(t) {
    var p = t.split(' · ');
    p[0] = STATUS[p[0]] || ENDED[p[0]] || p[0];
    if (p[1]) p[1] = plan(p[1]);
    return p.join(' · ');
  }
  var EVENTS = { LOGIN: 'Giriş', BAD_CODE: 'Hatalı kod', LOCKED: 'Kilitli (çok fazla hatalı kod)', SETUP: 'Kurulum başlatıldı' };
  function device(ua) {
    if (!ua) return '–';
    var os = /iPhone|iPad/.test(ua) ? 'iPhone/iPad' : /Android/.test(ua) ? 'Android' : /Mac OS X/.test(ua) ? 'Mac'
      : /Windows/.test(ua) ? 'Windows' : /Linux/.test(ua) ? 'Linux' : '';
    var br = /Edg\//.test(ua) ? 'Edge' : /Chrome\//.test(ua) ? 'Chrome' : /Firefox\//.test(ua) ? 'Firefox' : /Safari\//.test(ua) ? 'Safari' : '';
    return [br, os].filter(Boolean).join(' · ') || ua.slice(0, 40);
  }
  function nameCell(td, r) {
    td.textContent = r.username;
    if (r.premium) td.appendChild(el('span', { 'class': 'adm-badge' }, 'Premium'));
  }

  function render(d) {
    tiles('tiles-today', [
      ['yeni kayıt', d.today.signups],
      ['kupon', d.today.coupons],
      ['kupon yapan kişi', d.today.players]
    ]);
    tiles('tiles-active', [
      ['bugün giren', d.active.today],
      ['son 7 günde giren', d.active.week],
      ['son 30 günde giren', d.active.month],
      ['iPhone (7 gün)', d.active.ios_7d],
      ['Android (7 gün)', d.active.android_7d],
      ['Web (7 gün)', d.active.web_7d]
    ]);
    tiles('tiles-total', [
      ['kullanıcı', d.totals.users],
      ['aktif Premium', d.totals.premium],
      ['son 7 günde oynayan', d.totals.players_7d],
      ['özel lig', d.totals.private_leagues],
      ['açık lig', d.totals.public_leagues]
    ]);
    table('t-retention', [
      ['Kayıt haftası', 'week', false, function (td, r) { var p = r.week.split('-'); td.textContent = p[2] + '.' + p[1] + ' haftası'; }],
      ['Kayıt', 'users', true],
      ['1. gün', 'd1', true, function (td, r) { td.textContent = r.d1_base > 0 ? pct(r.d1, r.d1_base) + ' (' + r.d1 + '/' + r.d1_base + ')' : ''; }],
      ['7. gün', 'd7', true, function (td, r) { td.textContent = r.d7_base > 0 ? pct(r.d7, r.d7_base) + ' (' + r.d7 + '/' + r.d7_base + ')' : ''; }],
      ['30. gün', 'd30', true, function (td, r) { td.textContent = r.d30_base > 0 ? pct(r.d30, r.d30_base) + ' (' + r.d30 + '/' + r.d30_base + ')' : ''; }]
    ], d.retention, 'Son 9 haftada kayıt yok.');

    var g = d.growth;
    tiles('tiles-growth', [
      ['yeni kayıt', g.new_users],
      ['ilk gün bir lige katılan', g.joined_league_first_day, pct(g.joined_league_first_day, g.new_users) + ' yeni kayıtların'],
      ['yeni özel lig', g.private_created],
      ['yeni açık lig', g.public_created],
      ['özel lig başına üye', g.avg_private_members == null ? '–' : String(g.avg_private_members).replace('.', ','), 'ortalama']
    ]);

    var pm = d.premiumMoves;
    tiles('tiles-premium', [
      ['yeni abonelik (30 gün)', pm.new_30d],
      ['ücretsiz denemede', pm.in_trial],
      ['iptal etmiş, süresi bitmemiş', pm.cancelling, 'yenileme kapalı'],
      ['sona eren (30 gün)', pm.ended_30d]
    ]);

    table('t-premium-events', [
      ['Kullanıcı', 'username'],
      ['Durum', 'status', false, function (td, r) { td.textContent = statusText(r) + (r.auto_renew ? '' : ' · yenileme kapalı'); }],
      ['Plan', 'product', false, function (td, r) { td.textContent = plan(r.product) + ' · ' + (STORES[r.platform] || r.platform); }],
      ['Zaman', 'updated']
    ], d.premiumEvents, 'Henüz Premium olayı yok.');

    var c = d.couponResults, refund = Math.max(0, Number(c.settled) - Number(c.won) - Number(c.lost));
    tiles('tiles-coupons', [
      ['kupon', c.total],
      ['sonuç bekleyen', c.open],
      ['kazanan', c.won, pct(c.won, c.settled) + ' sonuçlananların'],
      ['kaybeden', c.lost, pct(c.lost, c.settled) + ' sonuçlananların'],
      ['iade', refund, pct(refund, c.settled) + ' sonuçlananların']
    ]);

    table('t-markets', [
      ['Tahmin türü', 'market'], ['Seçim', 'picks', true],
      ['Tutma oranı', 'won', true, function (td, r) { td.textContent = r.decided > 0 ? pct(r.won, r.decided) : '–'; }]
    ], d.markets, 'Son 30 günde seçim yok.');

    table('t-access', [
      ['Zaman', 'at'],
      ['Olay', 'event', false, function (td, r) { td.textContent = EVENTS[r.event] || r.event; }],
      ['IP', 'ip'],
      ['Cihaz', 'user_agent', false, function (td, r) { td.textContent = device(r.user_agent); }]
    ], d.adminAccess || [], 'Henüz kayıt yok.');

    var af = d.apiFootball || {};
    if (!af.configured) {
      tiles('tiles-api', [['sağlayıcı', String(af.provider || '–')]]);
      $('api-note').textContent = 'API-Football anahtarı tanımlı değil ya da başka bir sağlayıcı kullanılıyor.';
    } else if (af.error) {
      tiles('tiles-api', []);
      $('api-note').textContent = af.error + '. Birkaç dakika sonra tekrar dene.';
    } else {
      var used = Math.max(af.current || 0, af.usedNow || 0);
      var items = [
        ['bugün kullanılan istek', used, pct(used, af.limit) + ' plan limitinin'],
        ['plan limiti', af.limit]
      ];
      if (af.budget) {
        items.push(['bizim günlük sınırımız', af.budget, 'oranlar ' + num(af.oddsStopAt) + ', canlı skor ' + num(af.liveStopAt) + ' istekte durur']);
        items.push(['sınıra kalan', Math.max(0, af.budget - used)]);
      }
      tiles('tiles-api', items);
      var JOBS = { live: 'canlı skor', results: 'maç sonucu', fixtures: 'fikstür', odds: 'oranlar', leagues: 'lig listesi', other: 'diğer' };
      var rows = Object.keys(af.byJob || {}).map(function (k) { return { job: JOBS[k] || k, count: af.byJob[k] }; })
        .sort(function (a, b) { return b.count - a.count; });
      table('t-api-jobs', [['İş', 'job'], ['İstek', 'count', true]], rows,
        'Sunucu yeniden başladığından beri istek yok.');
      $('api-note').textContent = (af.plan ? 'Plan: ' + af.plan : '') + (af.end ? ' · bitiş: ' + af.end.slice(0, 10) : '') +
        ' · Sayaç UTC gece yarısı sıfırlanır (Türkiye saatiyle 03:00). İş dağılımı sunucunun bellekte tuttuğu sayıdır; sunucu yeniden başlarsa sıfırdan sayar.';
    }

    table('t-premium', [
      ['Kullanıcı', 'username'],
      ['Mağaza', 'platform', false, function (td, r) { td.textContent = STORES[r.platform] || r.platform; }],
      ['Plan', 'product', false, function (td, r) { td.textContent = plan(r.product); }],
      ['Durum', 'status', false, function (td, r) { td.textContent = statusText(r); }],
      ['Yenileme', 'auto_renew', false, function (td, r) { td.textContent = r.auto_renew ? 'Açık' : 'Kapalı'; }],
      ['Başlangıç', 'started'], ['Bitiş', 'expires']
    ], d.premiumUsers, 'Henüz Premium üye yok.');

    table('t-seen', [
      ['Kullanıcı', 'username', false, nameCell],
      ['Son giriş', 'seen'],
      ['Nereden', 'platform', false, function (td, r) { td.textContent = PLATFORMS[r.platform] || '–'; }],
      ['Dil', 'language']
    ], d.lastSeen, 'Henüz giriş kaydı yok. Kullanıcılar uygulamayı açtıkça burası dolar.');

    table('t-players', [
      ['Kullanıcı', 'username', false, nameCell],
      ['Kupon', 'coupons', true], ['Kredi', 'stake', true], ['İlk', 'first'], ['Son', 'last']
    ], d.todayPlayers, 'Bugün henüz kupon yapılmadı.');

    var max = 1;
    d.days.forEach(function (r) { max = Math.max(max, Number(r.coupons)); });
    table('t-days', [
      ['Gün', 'day', false, function (td, r) {
        var p = r.day.split('-'); td.textContent = p[2] + '.' + p[1];
      }],
      ['Kayıt', 'signups', true], ['Oynayan', 'players', true],
      ['Kupon', 'coupons', true, function (td, r) {
        var w = Math.round(80 * Number(r.coupons) / max);
        if (w > 0) { var b = el('span', { 'class': 'adm-bar' }); b.style.width = w + 'px'; td.appendChild(b); }
        td.appendChild(document.createTextNode(num(r.coupons)));
      }]
    ], d.days, '');

    table('t-signups', [
      ['Kullanıcı', 'username'], ['Kayıt', 'created'], ['Dil', 'language'], ['Kupon', 'coupons', true]
    ], d.recentSignups, 'Henüz kullanıcı yok.');

    table('t-langs', [
      ['Dil', 'language', false, function (td, r) { td.textContent = LANGS[r.language] || r.language; }],
      ['Kullanıcı', 'users', true]
    ], d.languages, '');

    table('t-leagues', [
      ['Lig', 'name'],
      ['Tür', 'type', false, function (td, r) { td.textContent = TYPES[r.type] || r.type; }],
      ['Üye', 'members', true]
    ], d.topLeagues, 'Henüz özel ya da açık lig yok.');

    $('updated').textContent = 'Güncellendi: ' + new Date().toLocaleTimeString('tr-TR', { hour: '2-digit', minute: '2-digit' }) + ' · Günler Türkiye saatine göre.';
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

  function submitCode(form, errorId) {
    var btn = form.querySelector('button[type=submit]');
    $(errorId).textContent = '';
    btn.disabled = true;
    api('POST', '/admin/session', { code: form.code.value.replace(/\s/g, '') })
      .then(function (d) {
        setToken(d.adminToken);
        appToken = null;
        form.code.value = '';
        load();
      })
      .catch(function (e) {
        $(errorId).textContent = e.message || 'Sunucuya bağlanılamadı.';
        if (/yönetici değil|Oturum geçersiz/.test(e.message)) { appToken = null; show('login'); }
      })
      .then(function () { btn.disabled = false; });
  }

  var SUPPORT_CATS = { BUG: 'Hata', PREMIUM: 'Premium / ödeme', IDEA: 'Öneri', ACCOUNT: 'Hesap', OTHER: 'Diğer' };
  var SUPPORT_STATUS = [['NEW', 'Yeni'], ['READ', 'Okundu'], ['ANSWERED', 'Yanıtlandı']];

  function loadSupport() {
    fetch(API + '/admin/support', { headers: { 'X-Admin-Token': getToken() } })
      .then(function (r) { if (!r.ok) throw new Error('Mesajlar alınamadı (' + r.status + ').'); return r.json(); })
      .then(function (rows) {
        table('t-support', [
          ['Tarih', 'created', false],
          ['Kullanıcı', 'username', false],
          ['Konu', 'category', false, function (td, r) { td.textContent = SUPPORT_CATS[r.category] || r.category; }],
          ['Mesaj', 'message', false, function (td, r) { td.textContent = r.message; td.className = 'adm-msg'; }],
          ['Uygulama', 'app_version', false, function (td, r) {
            td.textContent = [r.app_version, PLATFORMS[r.platform] || r.platform, r.language].filter(Boolean).join(' · ') || '–';
          }],
          ['E-posta', 'emailed', false, function (td, r) { td.textContent = r.emailed ? 'Gitti' : 'Gitmedi'; }],
          ['Durum', 'status', false, function (td, r) {
            var sel = el('select', { 'aria-label': 'Mesaj durumu' });
            SUPPORT_STATUS.forEach(function (o) {
              var opt = el('option', { value: o[0] }, o[1]);
              if (o[0] === r.status) opt.selected = true;
              sel.appendChild(opt);
            });
            sel.addEventListener('change', function () {
              sel.disabled = true;
              fetch(API + '/admin/support/' + r.id + '/status', {
                method: 'POST',
                headers: { 'X-Admin-Token': getToken(), 'Content-Type': 'application/json' },
                body: JSON.stringify({ status: sel.value })
              }).then(function (x) { if (!x.ok) throw new Error(); })
                .catch(function () { sel.value = r.status; $('dash-error').textContent = 'Durum kaydedilemedi.'; })
                .then(function () { sel.disabled = false; });
            });
            if (r.status === 'NEW') td.className = 'adm-new';
            td.appendChild(sel);
          }]
        ], rows, 'Henüz mesaj yok.');
      })
      .catch(function (e) { $('dash-error').textContent = e.message; });
  }

  function load() {
    var token = getToken();
    if (!token) { show('login'); return; }
    $('dash-error').textContent = '';
    $('refresh').disabled = true;
    fetch(API + '/admin/stats', { headers: { 'X-Admin-Token': token, 'X-App-Language': 'tr' } })
      .then(function (r) {
        if (r.status === 401 || r.status === 403 || r.status === 404) {
          setToken(null); show('login'); throw new Error('Yönetici oturumunun süresi doldu. Tekrar giriş yap.');
        }
        if (!r.ok) throw new Error('Sunucu hatası (' + r.status + ').');
        return r.json();
      })
      .then(function (d) { show('dash'); render(d); loadSupport(); })
      .catch(function (e) {
        var target = $('login').hidden ? $('dash-error') : $('login-error');
        if (!$('login').hidden) $('dash-error').textContent = '';
        target.textContent = e.message || 'Sunucuya bağlanılamadı.';
      })
      .then(function () { $('refresh').disabled = false; });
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
    $('refresh').addEventListener('click', load);
    $('setup-form').addEventListener('submit', function (ev) { ev.preventDefault(); submitCode(ev.target, 'setup-error'); });
    $('code-form').addEventListener('submit', function (ev) { ev.preventDefault(); submitCode(ev.target, 'code-error'); });
    $('code-cancel').addEventListener('click', function () { appToken = null; $('who').textContent = ''; show('login'); });
    $('search-form').addEventListener('submit', function (ev) {
      ev.preventDefault();
      var q = ev.target.q.value.trim(), box = $('search-results');
      box.textContent = '';
      if (q.length < 2) { box.appendChild(el('p', null, 'En az 2 karakter yaz.')); return; }
      fetch(API + '/admin/users?q=' + encodeURIComponent(q), { headers: { 'X-Admin-Token': getToken() } })
        .then(function (r) { if (!r.ok) throw new Error('Arama yapılamadı (' + r.status + ').'); return r.json(); })
        .then(function (users) {
          if (!users.length) { box.appendChild(el('p', null, 'Eşleşen kullanıcı yok.')); return; }
          users.forEach(function (u) {
            var card = el('div', { 'class': 'adm-user' });
            card.appendChild(el('h3', null, u.username));
            var dl = el('dl');
            [
              ['Kayıt', u.created],
              ['Son giriş', u.seen ? u.seen + (u.platform ? ' · ' + (PLATFORMS[u.platform] || u.platform) : '') : 'Kayıt yok'],
              ['Son 30 günde aktif', num(u.active_days_30d) + ' gün'],
              ['Dil', LANGS[u.language] || u.language || '–'],
              ['Kupon', num(u.coupons) + ' (kazanan ' + num(u.won) + ')'],
              ['Puan (kayıtlı kuponlardan)', num(u.points)],
              ['Genel lig kredisi', u.global_credits == null ? '–' : num(u.global_credits)],
              ['Ligler', u.leagues || '–'],
              ['Premium', u.premium ? premiumText(u.premium) : 'Hiç almadı']
            ].forEach(function (row) { dl.appendChild(el('dt', null, row[0])); dl.appendChild(el('dd', null, row[1])); });
            card.appendChild(dl);
            box.appendChild(card);
          });
        })
        .catch(function (e) { box.appendChild(el('p', null, e.message)); });
    });
    $('logout').addEventListener('click', function () { setToken(null); appToken = null; $('who').textContent = ''; show('login'); });
    load();
  });
})();
