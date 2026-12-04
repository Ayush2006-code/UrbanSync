/* Application shell: loads the signed-in user, renders the role-based sidebar
   (drawn as a transit line), the top bar, theme switching and the mobile drawer,
   then starts the page module registered with US.page(). */
(function () {
  'use strict';
  var US = window.US;

  var NAV = {
    staff: [
      { title: 'Operations', items: [
        ['dashboard', 'City overview', '/app/dashboard.html', 'dashboard'],
        ['incidents', 'Incidents', '/app/incidents.html', 'incident'],
        ['traffic', 'Traffic', '/app/traffic.html', 'traffic'],
        ['resources', 'Resources', '/app/resources.html', 'resource'],
        ['complaints', 'Complaints', '/app/complaints.html', 'complaint']] },
      { title: 'Planning', items: [
        ['twin', 'Digital twin', '/app/twin.html', 'twin'],
        ['simulations', 'Simulations', '/app/simulations.html', 'simulation']] },
      { title: 'Records', items: [
        ['alerts', 'Alerts', '/app/alerts.html', 'alert'],
        ['activity', 'Activity', '/app/activity.html', 'activity'],
        ['reports', 'Reports', '/app/reports.html', 'report']] },
      { title: 'Administration', admin: true, items: [
        ['users', 'Users', '/app/users.html', 'users'],
        ['settings', 'Settings', '/app/settings.html', 'settings']] },
      { title: 'Account', items: [['profile', 'Profile', '/app/profile.html', 'profile']] }
    ],
    resident: [
      { title: 'My city', items: [
        ['resident-home', 'Home', '/app/resident/home.html', 'home'],
        ['resident-complaints', 'My complaints', '/app/resident/complaints.html', 'complaint'],
        ['alerts', 'Alerts', '/app/alerts.html', 'alert']] },
      { title: 'Account', items: [['profile', 'Profile', '/app/profile.html', 'profile']] }
    ]
  };

  var pageInit = null;
  US.page = function (init) { pageInit = init; };

  function themeIcon(t) { return t === 'dark' ? 'moon' : t === 'light' ? 'sun' : 'auto'; }
  function applyTheme(t) {
    if (t === 'light' || t === 'dark') document.documentElement.setAttribute('data-theme', t);
    else document.documentElement.removeAttribute('data-theme');
    try { localStorage.setItem('us.theme', t); } catch (e) { /* ignore */ }
  }

  /** Small accessible dropdown: toggles on the trigger, closes on Esc, outside click or when another opens. */
  var openDropdown = null;
  function dropdown(trigger, panel, onOpen) {
    function close(focus) {
      panel.hidden = true;
      trigger.setAttribute('aria-expanded', 'false');
      if (openDropdown === api) openDropdown = null;
      if (focus) trigger.focus();
    }
    function open() {
      if (openDropdown && openDropdown !== api) openDropdown.close(false);
      panel.hidden = false;
      trigger.setAttribute('aria-expanded', 'true');
      openDropdown = api;
      if (onOpen) onOpen();
    }
    var api = { close: close, open: open };
    trigger.addEventListener('click', function (e) {
      e.stopPropagation();
      if (panel.hidden) open(); else close(false);
    });
    return api;
  }
  document.addEventListener('click', function (e) {
    if (openDropdown && !e.target.closest('.dropdown')) openDropdown.close(false);
  });
  document.addEventListener('keydown', function (e) {
    if (e.key === 'Escape' && openDropdown) openDropdown.close(true);
  });

  function renderShell(user) {
    var page = document.body.dataset.page;
    var content = document.getElementById('content');
    var groups = user.role === 'RESIDENT' ? NAV.resident : NAV.staff;
    var crumb = 'UrbanSync', here = document.title.replace(/\s+[–-]\s+UrbanSync$/, '');
    var navHtml = groups.filter(function (g) { return !g.admin || user.role === 'ADMIN'; }).map(function (g) {
      return '<div class="nav-group"><div class="nav-group-title">' + US.esc(g.title) + '</div>' + g.items.map(function (it) {
        var current = '';
        if (it[0] === page) { current = ' aria-current="page"'; crumb = g.title; here = it[1]; }
        var badge = it[0] === 'alerts' ? '<span class="nav-badge" data-unread hidden></span>' : '';
        return '<a class="nav-item" href="' + US.url(it[2]) + '"' + current + ' data-tip="' + US.esc(it[1]) + '">' +
          US.icon(it[3]) + '<span class="nav-label">' + US.esc(it[1]) + '</span>' + badge + '</a>';
      }).join('') + '</div>';
    }).join('');

    var theme = user.theme || 'system';
    try { theme = localStorage.getItem('us.theme') || theme; } catch (e) { /* ignore */ }
    applyTheme(theme);

    var ambient = document.createElement('div');
    ambient.className = 'ambient';
    ambient.setAttribute('aria-hidden', 'true');
    ambient.innerHTML = '<div class="grid-lines"></div>';
    document.body.insertBefore(ambient, content);

    var home = US.url(user.homePage.charAt(0) === '/' ? user.homePage : '/' + user.homePage);
    var initials = US.initials(user.fullName);
    var app = document.createElement('div');
    app.className = 'app';
    US.set(app, US.html`
      <aside class="sidebar" aria-label="Main navigation">
        <a class="brand" href="${home}">
          ${US.raw(US.brandMark())}<span class="brand-name">Urban<span>Sync</span></span></a>
        <nav class="nav">${US.raw(navHtml)}</nav>
        <div class="sidebar-footer">
          <a class="sidebar-user" href="${US.url('/app/profile.html')}" title="Your profile"><span class="avatar" aria-hidden="true">${initials}</span>
            <span class="sidebar-user-text"><strong>${user.fullName}</strong><span>${user.roleLabel}</span></span></a>
          <div class="sidebar-actions">
            <button type="button" class="sidebar-btn collapse-btn" data-collapse aria-label="Collapse navigation" title="Collapse navigation">${US.raw(US.icon('collapse'))}<span>Collapse</span></button>
            <button type="button" class="sidebar-btn" data-logout title="Sign out">${US.raw(US.icon('logout'))}<span>Sign out</span></button>
          </div>
        </div>
      </aside>
      <div class="main">
        <header class="topbar">
          <button type="button" class="icon-btn menu-toggle" data-menu aria-label="Open navigation" aria-expanded="false">${US.raw(US.icon('menu'))}</button>
          <div class="topbar-title"><span class="crumb">${crumb}</span><span class="here">${here}</span></div>
          <div class="quick-search" role="search">
            ${US.raw(US.icon('search', 'qs-icon'))}
            <input class="qs-input" type="search" data-quick-search placeholder="Search pages and records…" aria-label="Search pages and records"
              role="combobox" aria-autocomplete="list" aria-expanded="false" aria-controls="qs-list" autocomplete="off" maxlength="100">
            <kbd aria-hidden="true">Ctrl K</kbd>
            <ul class="qs-results" id="qs-list" role="listbox" aria-label="Search results" hidden></ul>
          </div>
          <div class="topbar-spacer"></div>
          <span class="topbar-city" data-city hidden></span>
          <div class="dropdown">
            <button type="button" class="icon-btn" data-bell aria-label="Alerts" aria-haspopup="true" aria-expanded="false" aria-controls="notif-panel">${US.raw(US.icon('alert'))}<span class="dot" hidden></span></button>
            <div class="menu-panel" id="notif-panel" role="region" aria-label="Notifications" hidden>
              <div class="menu-head"><strong>Notifications</strong><button type="button" class="btn btn-sm btn-ghost" data-read-all>Mark all read</button></div>
              <div data-notif-list></div>
              <div class="menu-foot"><a href="${US.url('/app/alerts.html')}">View all alerts</a></div>
            </div>
          </div>
          <button type="button" class="icon-btn" data-theme-toggle aria-label="Theme: ${theme}" title="Theme: ${theme}">${US.raw(US.icon(themeIcon(theme)))}</button>
          <div class="dropdown">
            <button type="button" class="user-chip" data-user-menu aria-haspopup="true" aria-expanded="false" aria-controls="user-panel" aria-label="Account menu">
              <span class="avatar" aria-hidden="true">${initials}</span>
              <span class="user-chip-text"><strong>${user.fullName}</strong><span>${user.roleLabel}</span></span>
              ${US.raw(US.icon('chevronDown', 'chev'))}</button>
            <div class="menu-panel narrow" id="user-panel" hidden>
              <div class="menu-head user-head"><span class="avatar" aria-hidden="true">${initials}</span>
                <span><strong>${user.fullName}</strong><span class="muted">${user.email}</span></span></div>
              <ul class="menu-list">
                <li><a href="${US.url('/app/profile.html')}">${US.raw(US.icon('profile'))}Profile</a></li>
                <li><a href="${home}">${US.raw(US.icon(user.role === 'RESIDENT' ? 'home' : 'dashboard'))}Home</a></li>
                <li><button type="button" data-logout>${US.raw(US.icon('logout'))}Sign out</button></li>
              </ul>
            </div>
          </div>
        </header>
      </div>`);
    document.body.insertBefore(app, content);
    app.querySelector('.main').appendChild(content);

    try {
      if (localStorage.getItem('us.nav') === 'collapsed') document.body.classList.add('nav-collapsed');
      if (localStorage.getItem('us.compact') === 'true') document.body.classList.add('compact');
    } catch (e) { /* ignore */ }

    var collapseBtn = app.querySelector('[data-collapse]');
    function syncCollapse() {
      var c = document.body.classList.contains('nav-collapsed');
      collapseBtn.setAttribute('aria-label', c ? 'Expand navigation' : 'Collapse navigation');
      collapseBtn.title = c ? 'Expand navigation' : 'Collapse navigation';
    }
    syncCollapse();
    collapseBtn.addEventListener('click', function () {
      var c = document.body.classList.toggle('nav-collapsed');
      try { localStorage.setItem('us.nav', c ? 'collapsed' : 'expanded'); } catch (e) { /* ignore */ }
      syncCollapse();
    });
    var menuBtn = app.querySelector('[data-menu]');
    function closeDrawer(focus) {
      document.body.classList.remove('nav-open');
      menuBtn.setAttribute('aria-expanded', 'false');
      if (focus) menuBtn.focus();
    }
    menuBtn.addEventListener('click', function () {
      var open = document.body.classList.toggle('nav-open');
      menuBtn.setAttribute('aria-expanded', open ? 'true' : 'false');
      if (open) app.querySelector('.nav-item').focus();
    });
    document.addEventListener('click', function (e) {
      if (document.body.classList.contains('nav-open') && !e.target.closest('.sidebar') && !e.target.closest('[data-menu]')) closeDrawer(false);
    });
    document.addEventListener('keydown', function (e) {
      if (e.key === 'Escape' && document.body.classList.contains('nav-open')) closeDrawer(true);
    });

    async function logout() {
      try { await US.post('/auth/logout'); } catch (e) { /* session may already be gone */ }
      location.href = US.url('/login.html?signedOut=1');
    }
    US.$$('[data-logout]', app).forEach(function (b) { b.addEventListener('click', logout); });

    // Notifications dropdown: the latest alerts from GET /api/alerts.
    var notifList = app.querySelector('[data-notif-list]');
    async function loadNotifications() {
      US.loading(notifList, 3);
      try {
        var alerts = await US.get('/alerts');
        if (!alerts.length) {
          US.set(notifList, US.empty('You are all caught up', 'New alerts appear here as soon as they are raised.', 'alert'));
          return;
        }
        US.set(notifList, US.html`<ul class="menu-list notif-list">${alerts.slice(0, 6).map(function (a) {
          return US.html`<li class="${a.read ? '' : 'unread'}"><a href="${US.url('/app/alerts.html')}">
            <span class="sev-dot ${a.severity}" aria-hidden="true"></span>
            <span class="notif-body"><strong>${a.title}</strong><span class="notif-msg">${a.message}</span>
              <span class="notif-meta">${a.zoneName || 'Citywide'} · ${US.fmt.ago(a.createdAt)}${a.read ? '' : ' · unread'}</span></span></a></li>`;
        })}</ul>`);
      } catch (err) {
        US.errorBox(notifList, err, loadNotifications);
      }
    }
    dropdown(app.querySelector('[data-bell]'), app.querySelector('#notif-panel'), loadNotifications);
    var readAll = app.querySelector('[data-read-all]');
    readAll.addEventListener('click', async function (e) {
      e.stopPropagation();
      readAll.disabled = true;
      try {
        await US.post('/alerts/read-all');
        await US.refreshUnread();
        await loadNotifications();
      } catch (err) { US.fail(err); } finally { readAll.disabled = false; }
    });
    dropdown(app.querySelector('[data-user-menu]'), app.querySelector('#user-panel'));

    var themeBtn = app.querySelector('[data-theme-toggle]');
    themeBtn.addEventListener('click', async function () {
      var order = ['system', 'light', 'dark'];
      theme = order[(order.indexOf(theme) + 1) % 3];
      applyTheme(theme);
      US.set(themeBtn, US.raw(US.icon(themeIcon(theme))));
      themeBtn.setAttribute('aria-label', 'Theme: ' + theme);
      themeBtn.title = 'Theme: ' + theme;
      var compact = document.body.classList.contains('compact');
      try { await US.put('/profile/preferences', { theme: theme, compactTables: compact }); } catch (e) { /* preference stays local */ }
      document.dispatchEvent(new CustomEvent('us:theme'));
    });

    quickSearch(app.querySelector('.quick-search'), groups.filter(function (g) { return !g.admin || user.role === 'ADMIN'; }));
  }

  /**
   * Top-bar quick search: jumps to any page the user's role can open and hands a typed
   * query to the existing search field of the incidents, complaints, roads, resources
   * or activity pages (they read ?q=). Nothing here is decorative or simulated.
   */
  var SEARCHABLE = { incidents: 'Search incidents for', complaints: 'Search complaints for', traffic: 'Search roads for',
    resources: 'Search resources for', activity: 'Search the activity log for' };
  function quickSearch(box, groups) {
    var input = box.querySelector('[data-quick-search]'), list = box.querySelector('.qs-results');
    var pages = [], active = -1, items = [];
    groups.forEach(function (g) { g.items.forEach(function (it) { pages.push({ key: it[0], label: it[1], path: it[2], icon: it[3], group: g.title }); }); });

    function build() {
      var q = input.value.trim(), lq = q.toLowerCase();
      items = [];
      if (q) {
        pages.forEach(function (p) {
          if (SEARCHABLE[p.key]) items.push({ label: SEARCHABLE[p.key] + ' “' + q + '”', icon: 'search', hint: p.label, href: US.url(p.path) + '?q=' + encodeURIComponent(q) });
        });
      }
      pages.filter(function (p) { return !lq || p.label.toLowerCase().indexOf(lq) >= 0 || p.group.toLowerCase().indexOf(lq) >= 0; })
        .forEach(function (p) { items.push({ label: p.label, icon: p.icon, hint: p.group, href: US.url(p.path) }); });
      active = items.length ? 0 : -1;
      render();
    }
    function render() {
      if (!items.length) {
        list.innerHTML = '<li class="qs-empty" role="option" aria-disabled="true">No matching pages</li>';
      } else {
        list.innerHTML = items.map(function (it, i) {
          return '<li role="option" id="qs-' + i + '" data-i="' + i + '" aria-selected="' + (i === active) + '">' + US.icon(it.icon) +
            '<span>' + US.esc(it.label) + '</span><small>' + US.esc(it.hint) + '</small></li>';
        }).join('');
      }
      list.hidden = false;
      input.setAttribute('aria-expanded', 'true');
      if (active >= 0) input.setAttribute('aria-activedescendant', 'qs-' + active); else input.removeAttribute('aria-activedescendant');
    }
    function close() { list.hidden = true; input.setAttribute('aria-expanded', 'false'); input.removeAttribute('aria-activedescendant'); }
    function go(i) { if (items[i]) location.href = items[i].href; }
    input.addEventListener('focus', build);
    input.addEventListener('input', build);
    input.addEventListener('keydown', function (e) {
      if (e.key === 'ArrowDown' || e.key === 'ArrowUp') {
        e.preventDefault();
        if (list.hidden) { build(); return; }
        if (!items.length) return;
        active = (active + (e.key === 'ArrowDown' ? 1 : -1) + items.length) % items.length;
        render();
        var el = list.querySelector('[aria-selected="true"]');
        if (el) el.scrollIntoView({ block: 'nearest' });
      } else if (e.key === 'Enter') {
        e.preventDefault(); go(active);
      } else if (e.key === 'Escape') {
        e.stopPropagation(); close(); input.blur();
      }
    });
    list.addEventListener('mousedown', function (e) {
      var li = e.target.closest('li[data-i]');
      if (li) { e.preventDefault(); go(Number(li.dataset.i)); }
    });
    input.addEventListener('blur', function () { setTimeout(close, 120); });
    document.addEventListener('keydown', function (e) {
      var typing = /^(INPUT|TEXTAREA|SELECT)$/.test(document.activeElement.tagName) || document.activeElement.isContentEditable;
      if ((e.key === 'k' || e.key === 'K') && (e.ctrlKey || e.metaKey)) { e.preventDefault(); input.focus(); input.select(); }
      else if (e.key === '/' && !typing && !document.querySelector('dialog[open]')) { e.preventDefault(); input.focus(); }
    });
  }

  /**
   * Visual enhancement of rendered pages (no data changes): KPI cards get an icon tile and
   * their numbers count up to the value already rendered from the API.
   */
  var KPI_ICONS = [[/critical/, 'incident'], [/incident/, 'incident'], [/complaint|submitted|under review|in progress|resolved|rejected/, 'complaint'],
    [/congestion|traffic|road|free|moderate|heavy|severe|closed/, 'traffic'], [/resident|population/, 'users'], [/alert/, 'alert'],
    [/health/, 'shield'], [/readiness/, 'check'], [/maintenance/, 'settings'], [/resource|unit|available|assigned|duty/, 'resource']];
  var reduceMotion = window.matchMedia && window.matchMedia('(prefers-reduced-motion: reduce)').matches;
  function countUp(el) {
    if (el.dataset.counted) return;
    el.dataset.counted = '1';
    var text = el.textContent, m = /^(\d[\d,]*)(\.\d+)?(.*)$/.exec(text.trim());
    if (!m || reduceMotion) return;
    var target = parseFloat((m[1] + (m[2] || '')).replace(/,/g, '')), dec = m[2] ? m[2].length - 1 : 0, comma = m[1].indexOf(',') >= 0, rest = m[3];
    if (!isFinite(target) || target === 0) return;
    var t0 = performance.now(), dur = 900;
    function fmt(v) { var s = v.toFixed(dec); return comma ? Number(s).toLocaleString('en-US', { minimumFractionDigits: dec, maximumFractionDigits: dec }) : s; }
    (function step(now) {
      var p = Math.min(1, (now - t0) / dur), e = 1 - Math.pow(1 - p, 3);
      if (!el.isConnected) return;
      el.textContent = p < 1 ? fmt(target * e) + rest : text;
      if (p < 1) requestAnimationFrame(step);
    })(t0);
  }
  US.enhance = function (root) {
    US.$$('.kpi', root).forEach(function (k) {
      if (!k.querySelector('.kpi-icon')) {
        var label = (k.querySelector('.kpi-label') || k).textContent.toLowerCase(), icon = 'activity';
        for (var i = 0; i < KPI_ICONS.length; i++) if (KPI_ICONS[i][0].test(label)) { icon = KPI_ICONS[i][1]; break; }
        var tile = document.createElement('span');
        tile.className = 'kpi-icon';
        tile.setAttribute('aria-hidden', 'true');
        tile.innerHTML = US.icon(icon);
        k.insertBefore(tile, k.firstChild);
      }
    });
    US.$$('.kpi-value, .health-score .value', root).forEach(countUp);
  };

  US.refreshUnread = async function () {
    try {
      var r = await US.get('/alerts/unread-count');
      var n = r.unread;
      US.$$('[data-unread]').forEach(function (b) { b.textContent = n; b.hidden = n === 0; });
      var dot = US.$('[data-bell] .dot');
      if (dot) { dot.textContent = n > 99 ? '99+' : n; dot.hidden = n === 0; }
      var bell = US.$('[data-bell]');
      if (bell) bell.setAttribute('aria-label', n ? 'Alerts, ' + n + ' unread' : 'Alerts');
    } catch (e) { /* non-critical */ }
  };
  /** Shows the city name (from the API) in the top bar. */
  US.setTitle = function (text) {
    var t = US.$('[data-city]');
    if (!t) return;
    t.textContent = text || '';
    t.hidden = !text;
  };

  document.addEventListener('DOMContentLoaded', async function () {
    var content = document.getElementById('content');
    var me;
    try {
      me = await US.get('/auth/me');
    } catch (err) {
      if (err.status === 401) return; // US.api already redirects to the login page
      document.body.classList.add('standalone');
      US.set(content, US.html`<div class="standalone-card"><h1>UrbanSync is unavailable</h1><p class="lead">${err.message}</p></div>`);
      return;
    }
    US.state.user = me.user;
    US.state.csrf = me.csrfToken;
    renderShell(me.user);
    US.refreshUnread();
    if (pageInit) {
      try {
        await pageInit({ user: me.user });
      } catch (err) {
        US.errorBox(content, err, function () { location.reload(); });
      }
    }
    content.classList.add('is-ready');
    US.enhance(content);
    var queued = false;
    new MutationObserver(function (records) {
      var added = records.some(function (r) { return Array.prototype.some.call(r.addedNodes, function (n) { return n.nodeType === 1; }); });
      if (!added || queued) return;
      queued = true;
      requestAnimationFrame(function () { queued = false; US.enhance(content); });
    }).observe(content, { childList: true, subtree: true });
  });
})();
