'use strict';
(function () {
  var API = 'https://api.ninetyduel.com/api';
  if (location.hostname === 'localhost' || location.hostname === '127.0.0.1') {
    API = (new URLSearchParams(location.search).get('api')) || 'http://127.0.0.1:8080/api';
  }
  var KEY = 'nd_admin_token';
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
    $('dash').hidden = which !== 'dash';
    $('logout').hidden = which !== 'dash';
  }

  function tiles(id, items) {
    var box = $(id); box.textContent = '';
    items.forEach(function (it) {
      var t = el('div', { 'class': 'adm-tile' });
      t.appendChild(el('b', null, num(it[1])));
      t.appendChild(el('span', null, it[0]));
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
    table('t-premium', [
      ['Kullanıcı', 'username'],
      ['Mağaza', 'platform', false, function (td, r) { td.textContent = STORES[r.platform] || r.platform; }],
      ['Plan', 'product', false, function (td, r) { td.textContent = plan(r.product); }],
      ['Durum', 'status', false, function (td, r) {
        var t = STATUS[r.status] || r.status;
        if (r.in_trial) t += ' · deneme';
        if (r.environment === 'SANDBOX') t += ' · test';
        td.textContent = t;
      }],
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

  function load() {
    var token = getToken();
    if (!token) { show('login'); return; }
    $('dash-error').textContent = '';
    $('refresh').disabled = true;
    fetch(API + '/admin/stats', { headers: { Authorization: 'Bearer ' + token, 'X-App-Language': 'tr' } })
      .then(function (r) {
        if (r.status === 401) { setToken(null); show('login'); throw new Error('Oturum süresi doldu, tekrar giriş yap.'); }
        if (r.status === 404 || r.status === 403) { setToken(null); show('login'); throw new Error('Bu hesap yönetici değil.'); }
        if (!r.ok) throw new Error('Sunucu hatası (' + r.status + ').');
        return r.json();
      })
      .then(function (d) { show('dash'); render(d); })
      .catch(function (e) {
        var target = $('login').hidden ? $('dash-error') : $('login-error');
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
        setToken(d.token);
        f.password.value = '';
        $('who').textContent = d.user && d.user.username ? d.user.username : '';
        load();
      }).catch(function (e) {
        $('login-error').textContent = e.message || 'Sunucuya bağlanılamadı.';
      }).then(function () { btn.disabled = false; });
    });
    $('refresh').addEventListener('click', load);
    $('logout').addEventListener('click', function () { setToken(null); $('who').textContent = ''; show('login'); });
    load();
  });
})();
