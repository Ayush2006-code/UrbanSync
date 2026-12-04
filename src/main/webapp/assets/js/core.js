/* UrbanSync shared frontend core: API client (with CSRF), escaping, formatting,
   badges, toasts, modals, form helpers, tables and pagination. */
(function () {
  'use strict';
  var US = window.US = window.US || {};

  // Context-aware base path: works under /, /urbansync or any other context path.
  var scriptSrc = document.currentScript ? document.currentScript.src : '';
  US.base = new URL(scriptSrc, location.href).pathname.replace(/\/assets\/js\/core\.js$/, '');
  US.url = function (path) { return US.base + path; };
  US.state = { user: null, csrf: null, reference: null };

  // ----- escaping & templating -----------------------------------------
  function Raw(v) { this.value = v; }
  US.raw = function (v) { return new Raw(v == null ? '' : String(v)); };
  US.esc = function (s) {
    return String(s == null ? '' : s).replace(/[&<>"']/g, function (c) {
      return { '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[c];
    });
  };
  function part(v) {
    if (v == null || v === false) return '';
    if (v instanceof Raw) return v.value;
    if (Array.isArray(v)) return v.map(part).join('');
    return US.esc(v);
  }
  /** Tagged template: interpolated values are HTML-escaped unless wrapped with US.raw(). */
  US.html = function (strings) {
    var out = '';
    for (var i = 0; i < strings.length; i++) {
      out += strings[i];
      if (i + 1 < arguments.length) out += part(arguments[i + 1]);
    }
    return new Raw(out);
  };
  US.str = function (h) { return h instanceof Raw ? h.value : US.esc(h); };
  US.$ = function (sel, root) { return (root || document).querySelector(sel); };
  US.$$ = function (sel, root) { return Array.prototype.slice.call((root || document).querySelectorAll(sel)); };
  US.set = function (el, h) { el.innerHTML = Array.isArray(h) ? h.map(US.str).join('') : US.str(h); return el; };

  // ----- API -------------------------------------------------------------
  function ApiError(status, body) {
    var e = (body && body.error) || {};
    this.status = status;
    this.code = e.code || 'ERROR';
    this.message = e.message || (status === 0 ? 'Cannot reach the server. Check your connection.' : 'Request failed (' + status + ').');
    this.fields = e.fields || null;
  }
  ApiError.prototype = Object.create(Error.prototype);
  US.ApiError = ApiError;

  US.csrf = async function (force) {
    if (US.state.csrf && !force) return US.state.csrf;
    var res = await fetch(US.url('/api/auth/csrf'), { credentials: 'same-origin', headers: { Accept: 'application/json' } });
    var body = await res.json();
    US.state.csrf = body.csrfToken;
    return US.state.csrf;
  };

  US.api = async function (method, path, body, retried) {
    var headers = { Accept: 'application/json' };
    var options = { method: method, credentials: 'same-origin', headers: headers };
    if (body !== undefined) {
      headers['Content-Type'] = 'application/json';
      options.body = JSON.stringify(body);
    }
    if (method !== 'GET') headers['X-CSRF-Token'] = await US.csrf();
    var res;
    try {
      res = await fetch(US.url('/api' + path), options);
    } catch (e) {
      throw new ApiError(0, null);
    }
    if (res.status === 204) return null;
    var data = null;
    var text = await res.text();
    if (text) { try { data = JSON.parse(text); } catch (e) { data = null; } }
    if (res.ok) return data;
    var err = new ApiError(res.status, data);
    if (res.status === 403 && err.code === 'CSRF_REJECTED' && !retried) {
      await US.csrf(true);
      return US.api(method, path, body, true);
    }
    if (res.status === 401 && path.indexOf('/auth/') !== 0) {
      location.href = US.url('/login.html?next=' + encodeURIComponent(location.pathname.replace(US.base, '') + location.search));
    }
    throw err;
  };
  US.get = function (path, params) {
    var q = '';
    if (params) {
      var sp = new URLSearchParams();
      Object.keys(params).forEach(function (k) {
        var v = params[k];
        if (v !== undefined && v !== null && v !== '' && v !== false) sp.set(k, v);
      });
      q = sp.toString() ? '?' + sp.toString() : '';
    }
    return US.api('GET', path + q);
  };
  US.post = function (path, body) { return US.api('POST', path, body === undefined ? {} : body); };
  US.put = function (path, body) { return US.api('PUT', path, body); };
  US.del = function (path) { return US.api('DELETE', path); };

  /** Reference data (zones, roads, enums), cached per page. */
  US.reference = async function () {
    if (!US.state.reference) US.state.reference = await US.get('/reference');
    return US.state.reference;
  };

  /** Downloads a CSV through fetch so errors can be shown instead of a broken file. */
  US.download = async function (path, params) {
    var sp = new URLSearchParams();
    Object.keys(params || {}).forEach(function (k) { if (params[k] !== '' && params[k] != null) sp.set(k, params[k]); });
    var res = await fetch(US.url('/api' + path + (sp.toString() ? '?' + sp : '')), { credentials: 'same-origin' });
    if (!res.ok) {
      var body = null;
      try { body = await res.json(); } catch (e) { /* not JSON */ }
      throw new ApiError(res.status, body);
    }
    var blob = await res.blob();
    var name = (res.headers.get('Content-Disposition') || '').replace(/.*filename="?([^"]+)"?.*/, '$1') || 'export.csv';
    var a = document.createElement('a');
    a.href = URL.createObjectURL(blob);
    a.download = name;
    document.body.appendChild(a);
    a.click();
    setTimeout(function () { URL.revokeObjectURL(a.href); a.remove(); }, 500);
    US.toast('Downloaded ' + name, 'ok');
  };

  // ----- formatting ------------------------------------------------------
  var dtf = new Intl.DateTimeFormat(undefined, { day: 'numeric', month: 'short', hour: '2-digit', minute: '2-digit' });
  var df = new Intl.DateTimeFormat(undefined, { day: 'numeric', month: 'short', year: 'numeric' });
  var nf = new Intl.NumberFormat();
  US.fmt = {
    dateTime: function (iso) { return iso ? dtf.format(new Date(iso)) : '—'; },
    date: function (iso) { return iso ? df.format(new Date(iso)) : '—'; },
    day: function (isoDate) { var d = new Date(isoDate + 'T00:00:00'); return d.getDate() + ' ' + d.toLocaleString(undefined, { month: 'short' }); },
    num: function (n) { return n == null ? '—' : nf.format(n); },
    pct: function (n) { return n == null ? '—' : Math.round(n) + '%'; },
    ago: function (iso) {
      if (!iso) return '—';
      var s = Math.round((Date.now() - new Date(iso).getTime()) / 1000);
      if (s < 60) return 'just now';
      if (s < 3600) return Math.floor(s / 60) + ' min ago';
      if (s < 86400) return Math.floor(s / 3600) + ' h ago';
      if (s < 86400 * 30) return Math.floor(s / 86400) + ' d ago';
      return US.fmt.date(iso);
    }
  };
  /** "IN_PROGRESS" -> "In progress" */
  US.label = function (v) {
    if (v == null) return '—';
    var s = String(v).replace(/_/g, ' ').toLowerCase();
    return s.charAt(0).toUpperCase() + s.slice(1);
  };
  US.initials = function (name) {
    return String(name || '?').split(/\s+/).filter(Boolean).slice(0, 2).map(function (p) { return p[0].toUpperCase(); }).join('');
  };

  // ----- badges (one colour vocabulary across the app) ---------------------
  var COLORS = {
    severity: { CRITICAL: 'b-red', HIGH: 'b-orange', MEDIUM: 'b-amber', LOW: 'b-grey' },
    incidentStatus: { REPORTED: 'b-violet', ACKNOWLEDGED: 'b-amber', DISPATCHED: 'b-line', IN_PROGRESS: 'b-line', RESOLVED: 'b-go', CLOSED: 'b-grey', CANCELLED: 'b-grey' },
    traffic: { FREE: 'b-go', MODERATE: 'b-line', HEAVY: 'b-amber', SEVERE: 'b-red', CLOSED: 'b-grey' },
    risk: { LOW: 'b-go', MODERATE: 'b-amber', HIGH: 'b-orange', SEVERE: 'b-red' },
    resourceStatus: { AVAILABLE: 'b-go', ASSIGNED: 'b-line', MAINTENANCE: 'b-amber', OFFLINE: 'b-grey' },
    complaintStatus: { SUBMITTED: 'b-violet', UNDER_REVIEW: 'b-amber', IN_PROGRESS: 'b-line', RESOLVED: 'b-go', REJECTED: 'b-grey' },
    priority: { HIGH: 'b-red', MEDIUM: 'b-amber', LOW: 'b-grey' },
    alert: { CRITICAL: 'b-red', WARNING: 'b-amber', INFO: 'b-line' },
    roadStatus: { OPEN: 'b-go', RESTRICTED: 'b-amber', CLOSED: 'b-red' },
    role: { ADMIN: 'b-violet', PLANNER: 'b-line', RESIDENT: 'b-grey' },
    grade: { Healthy: 'b-go', Stable: 'b-line', Strained: 'b-amber', Critical: 'b-red' }
  };
  US.badge = function (kind, value, text) {
    var cls = (COLORS[kind] && COLORS[kind][value]) || 'b-grey';
    return US.html`<span class="badge ${cls}">${text || US.label(value)}</span>`;
  };
  /** CSS colour variable for a traffic level / risk level (used by charts and the twin). */
  US.levelColor = function (level) {
    var map = { FREE: '--go', MODERATE: '--line', HEAVY: '--amber', SEVERE: '--red', CLOSED: '--text-3',
      LOW: '--go', HIGH: '--orange', CRITICAL: '--red', MEDIUM: '--amber', AVAILABLE: '--go', ASSIGNED: '--line',
      MAINTENANCE: '--amber', OFFLINE: '--text-3', WARNING: '--amber', INFO: '--line' };
    return US.cssVar(map[level] || '--text-3');
  };
  US.cssVar = function (name) { return getComputedStyle(document.documentElement).getPropertyValue(name).trim(); };

  // ----- toasts ----------------------------------------------------------
  US.toast = function (message, type) {
    var host = US.$('.toasts');
    if (!host) {
      host = document.createElement('div');
      host.className = 'toasts';
      host.setAttribute('role', 'status');
      host.setAttribute('aria-live', 'polite');
      document.body.appendChild(host);
    }
    var el = document.createElement('div');
    el.className = 'toast ' + (type === 'err' ? 'err' : 'ok');
    US.set(el, US.html`${US.raw(US.icon(type === 'err' ? 'info' : 'check'))}<span>${message}</span>
      <button type="button" aria-label="Dismiss">${US.raw(US.icon('close'))}</button>`);
    el.querySelector('button').addEventListener('click', function () { el.remove(); });
    host.appendChild(el);
    setTimeout(function () { el.remove(); }, type === 'err' ? 7000 : 4000);
  };
  US.fail = function (err) { US.toast(err && err.message ? err.message : 'Something went wrong.', 'err'); };

  // ----- modal (native <dialog>: focus handling and Esc for free) ---------
  US.modal = function (opts) {
    var dlg = document.createElement('dialog');
    dlg.className = 'modal' + (opts.wide ? ' wide' : '');
    var titleId = 'm' + Math.random().toString(36).slice(2);
    dlg.setAttribute('aria-labelledby', titleId);
    US.set(dlg, US.html`<div class="modal-head"><h2 id="${titleId}">${opts.title}</h2>
        <button type="button" class="icon-btn" data-close aria-label="Close">${US.raw(US.icon('close'))}</button></div>
      <div class="modal-body"></div>
      ${opts.footer === false ? '' : US.raw('<div class="modal-foot"></div>')}`);
    var body = dlg.querySelector('.modal-body');
    US.set(body, opts.body || '');
    var foot = dlg.querySelector('.modal-foot');
    var api = {
      el: dlg, body: body,
      close: function () { if (dlg.open) dlg.close(); },
      busy: function (btn, on) { if (btn) { btn.disabled = on; btn.setAttribute('aria-busy', on ? 'true' : 'false'); } }
    };
    (opts.actions || [{ label: 'Close', close: true }]).forEach(function (a) {
      if (!foot) return;
      var b = document.createElement('button');
      b.type = 'button';
      b.className = 'btn ' + (a.kind === 'primary' ? 'btn-primary' : a.kind === 'danger' ? 'btn-danger' : '');
      b.textContent = a.label;
      b.addEventListener('click', async function () {
        if (a.close) { api.close(); return; }
        api.busy(b, true);
        try { await a.onClick(api, b); } finally { if (b.isConnected) api.busy(b, false); }
      });
      foot.appendChild(b);
    });
    dlg.querySelector('[data-close]').addEventListener('click', api.close);
    dlg.addEventListener('close', function () { dlg.remove(); if (opts.onClose) opts.onClose(); });
    dlg.addEventListener('click', function (e) { if (e.target === dlg) api.close(); });
    document.body.appendChild(dlg);
    dlg.showModal();
    if (opts.onOpen) opts.onOpen(api);
    return api;
  };

  US.confirm = function (title, message, confirmLabel, danger) {
    return new Promise(function (resolve) {
      var done = false;
      US.modal({
        title: title,
        body: US.html`<p>${message}</p>`,
        actions: [
          { label: 'Cancel', close: true },
          { label: confirmLabel || 'Confirm', kind: danger ? 'danger' : 'primary',
            onClick: function (m) { done = true; resolve(true); m.close(); } }
        ],
        onClose: function () { if (!done) resolve(false); }
      });
    });
  };

  // ----- forms -----------------------------------------------------------
  /** Reads a form into an object. Inputs with data-type="number" become numbers; empty values are omitted. */
  US.formData = function (form) {
    var out = {};
    US.$$('input, select, textarea', form).forEach(function (el) {
      if (!el.name || el.disabled) return;
      if (el.type === 'checkbox') { out[el.name] = el.checked; return; }
      if (el.type === 'radio') { if (el.checked) out[el.name] = el.value; return; }
      var v = el.type === 'password' ? el.value : el.value.trim();
      if (v === '') return;
      out[el.name] = el.dataset.type === 'number' ? Number(v) : v;
    });
    return out;
  };
  US.clearErrors = function (form) {
    US.$$('.field.is-invalid', form).forEach(function (f) { f.classList.remove('is-invalid'); });
    US.$$('.field-error', form).forEach(function (e) { e.textContent = ''; });
    US.$$('[aria-invalid]', form).forEach(function (e) { e.removeAttribute('aria-invalid'); });
    var box = US.$('.form-error', form);
    if (box) box.hidden = true;
  };
  /** Shows server-side validation errors next to their fields (and a summary). */
  US.showErrors = function (form, err) {
    US.clearErrors(form);
    var focused = false;
    if (err && err.fields) {
      Object.keys(err.fields).forEach(function (name) {
        var input = form.querySelector('[name="' + name + '"]');
        if (!input) return;
        var field = input.closest('.field');
        if (field) field.classList.add('is-invalid');
        input.setAttribute('aria-invalid', 'true');
        var msg = field && field.querySelector('.field-error');
        if (msg) msg.textContent = err.fields[name];
        if (!focused) { input.focus(); focused = true; }
      });
    }
    var box = US.$('.form-error', form);
    if (box) { box.textContent = err && err.message ? err.message : 'Something went wrong.'; box.hidden = false; }
    else if (!err || !err.fields) US.fail(err);
  };
  /** Form field markup. type: text|email|number|textarea|select|password|date */
  US.field = function (o) {
    var id = 'f-' + o.name + '-' + Math.random().toString(36).slice(2, 7);
    var attrs = (o.required ? ' required' : '') + (o.min != null ? ' min="' + o.min + '"' : '') +
      (o.max != null ? ' max="' + o.max + '"' : '') + (o.maxlength ? ' maxlength="' + o.maxlength + '"' : '') +
      (o.placeholder ? ' placeholder="' + US.esc(o.placeholder) + '"' : '') + (o.autocomplete ? ' autocomplete="' + o.autocomplete + '"' : '') +
      (o.type === 'number' ? ' data-type="number" inputmode="numeric" step="' + (o.step || 1) + '"' : '') +
      (o.disabled ? ' disabled' : '') + ' aria-describedby="' + id + '-e"';
    var control;
    if (o.type === 'textarea') {
      control = '<textarea class="input" id="' + id + '" name="' + o.name + '"' + attrs + '>' + US.esc(o.value) + '</textarea>';
    } else if (o.type === 'select') {
      var opts = (o.placeholder !== undefined ? '<option value="">' + US.esc(o.placeholder || 'Select…') + '</option>' : '') +
        (o.options || []).map(function (op) {
          var v = typeof op === 'object' ? op.value : op;
          var l = typeof op === 'object' ? op.label : US.label(op);
          return '<option value="' + US.esc(v) + '"' + (String(v) === String(o.value) ? ' selected' : '') + '>' + US.esc(l) + '</option>';
        }).join('');
      control = '<select class="input" id="' + id + '" name="' + o.name + '"' + attrs.replace(/ placeholder="[^"]*"/, '') +
        (o.number ? ' data-type="number"' : '') + '>' + opts + '</select>';
    } else {
      control = '<input class="input" id="' + id + '" name="' + o.name + '" type="' + (o.type === 'number' ? 'number' : (o.type || 'text')) + '"' +
        attrs + ' value="' + US.esc(o.value == null ? '' : o.value) + '">';
    }
    return US.raw('<div class="field' + (o.full ? ' full' : '') + '"><label for="' + id + '">' + US.esc(o.label) +
      (o.required ? '' : ' <span class="muted">(optional)</span>') + '</label>' + control +
      (o.help ? '<span class="help">' + US.esc(o.help) + '</span>' : '') +
      '<span class="field-error" id="' + id + '-e"></span></div>');
  };
  US.zoneOptions = function (ref) { return ref.zones.map(function (z) { return { value: z.id, label: z.name }; }); };

  /** Submits a form through fn(data); handles busy state, field errors and success toast. */
  US.submit = async function (form, button, fn, successMessage) {
    US.clearErrors(form);
    if (!form.checkValidity()) { form.reportValidity(); return null; }
    if (button) { button.disabled = true; button.setAttribute('aria-busy', 'true'); }
    try {
      var result = await fn(US.formData(form));
      if (successMessage) US.toast(successMessage, 'ok');
      return result;
    } catch (err) {
      US.showErrors(form, err);
      return null;
    } finally {
      if (button) { button.disabled = false; button.setAttribute('aria-busy', 'false'); }
    }
  };

  // ----- states & tables ------------------------------------------------
  US.loading = function (el, lines) {
    var n = lines || 4, h = '';
    for (var i = 0; i < n; i++) h += '<div class="skeleton" style="margin:12px 18px;width:' + (90 - i * 12) + '%"></div>';
    el.innerHTML = '<div aria-busy="true" aria-label="Loading">' + h + '</div>';
  };
  US.empty = function (title, text, icon) {
    return US.html`<div class="empty">${US.raw(US.icon(icon || 'empty'))}<h3>${title}</h3><p>${text || ''}</p></div>`;
  };
  US.errorBox = function (el, err, retry) {
    US.set(el, US.html`<div class="error-state" role="alert"><strong>Could not load this data.</strong>
      <div>${err && err.message ? err.message : ''}</div>${retry ? US.raw('<button type="button" class="btn btn-sm">Try again</button>') : ''}</div>`);
    if (retry) el.querySelector('button').addEventListener('click', retry);
  };
  /** Loads data into a container with loading / error states. */
  US.load = async function (el, fn, render) {
    US.loading(el);
    try {
      var data = await fn();
      render(data);
      return data;
    } catch (err) {
      US.errorBox(el, err, function () { US.load(el, fn, render); });
      return null;
    }
  };

  /**
   * Renders a table. columns: [{key, label, sort, render(row), className}]. Options: rows, onRow(row),
   * sort {key, asc}, onSort(key), emptyTitle, emptyText.
   */
  US.table = function (el, o) {
    if (!o.rows.length) { US.set(el, US.empty(o.emptyTitle || 'Nothing here yet', o.emptyText || '')); return; }
    var head = o.columns.map(function (c) {
      var label = US.esc(c.label);
      if (c.sort && o.onSort) {
        var active = o.sort && o.sort.key === c.sort;
        var aria = active ? (o.sort.asc ? 'ascending' : 'descending') : 'none';
        return '<th scope="col" aria-sort="' + aria + '" class="' + (c.className || '') + '"><button type="button" class="sort" data-sort="' + c.sort + '">' +
          label + (active ? (o.sort.asc ? ' ▲' : ' ▼') : '') + '</button></th>';
      }
      return '<th scope="col" class="' + (c.className || '') + '">' + label + '</th>';
    }).join('');
    var body = o.rows.map(function (r, i) {
      return '<tr data-i="' + i + '"' + (o.onRow ? ' class="clickable" tabindex="0"' : '') + '>' + o.columns.map(function (c) {
        var v = c.render ? c.render(r) : r[c.key];
        return '<td class="' + (c.className || '') + '">' + US.str(v == null ? '—' : v) + '</td>';
      }).join('') + '</tr>';
    }).join('');
    el.innerHTML = '<div class="table-wrap"><table class="table"><thead><tr>' + head + '</tr></thead><tbody>' + body + '</tbody></table></div>';
    if (o.onRow) {
      US.$$('tbody tr', el).forEach(function (tr) {
        var row = o.rows[Number(tr.dataset.i)];
        tr.addEventListener('click', function (e) { if (!e.target.closest('button, a')) o.onRow(row); });
        tr.addEventListener('keydown', function (e) { if (e.key === 'Enter') o.onRow(row); });
      });
    }
    if (o.onSort) US.$$('button.sort', el).forEach(function (b) { b.addEventListener('click', function () { o.onSort(b.dataset.sort); }); });
  };
  US.pager = function (el, page, onChange) {
    if (!page || page.totalPages <= 1) { el.innerHTML = page && page.total ? '<div class="pagination">' + page.total + ' result' + (page.total === 1 ? '' : 's') + '</div>' : ''; return; }
    US.set(el, US.html`<div class="pagination"><span>Page ${page.page} of ${page.totalPages}, ${page.total} results</span>
      <button type="button" class="btn btn-sm" data-p="${page.page - 1}" ${page.page <= 1 ? US.raw('disabled') : ''}>Previous</button>
      <button type="button" class="btn btn-sm" data-p="${page.page + 1}" ${page.page >= page.totalPages ? US.raw('disabled') : ''}>Next</button></div>`);
    US.$$('button[data-p]', el).forEach(function (b) { b.addEventListener('click', function () { onChange(Number(b.dataset.p)); }); });
  };
  US.debounce = function (fn, ms) {
    var t;
    return function () { var a = arguments; clearTimeout(t); t = setTimeout(function () { fn.apply(null, a); }, ms || 300); };
  };
  US.params = function () { return new URLSearchParams(location.search); };
  US.can = function (permission) { return !!(US.state.user && US.state.user.permissions.indexOf(permission) >= 0); };
})();
