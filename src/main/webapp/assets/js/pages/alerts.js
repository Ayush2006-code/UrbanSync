/* Alerts: role-filtered list (residents see public alerts only), read state, manual alerts (admin). */
(function () {
  'use strict';
  var US = window.US, h = US.html;

  US.page(async function () {
    var content = US.$('#content');
    var manage = US.can('ALERT_MANAGE');
    var state = { severity: '', history: false };

    US.set(content, h`
      <div class="page-head">
        <h1>Alerts<span class="sub">${US.can('ALERT_VIEW_STAFF') ? 'Public and staff alerts for the city' : 'Public alerts for residents'}</span></h1>
        <div class="page-actions">
          <button type="button" class="btn" data-read-all>${US.raw(US.icon('check'))}Mark all as read</button>
          ${manage ? h`<button type="button" class="btn btn-primary" data-new>${US.raw(US.icon('plus'))}New alert</button>` : ''}
        </div>
      </div>
      <form class="toolbar" data-filters>
        ${US.field({ name: 'severity', label: 'Severity', type: 'select', options: ['CRITICAL', 'WARNING', 'INFO'], placeholder: 'All severities', required: true })}
        ${manage ? US.raw('<label class="check" style="margin-bottom:10px"><input type="checkbox" name="history"> Include inactive and expired</label>') : ''}
      </form>
      <section class="panel"><div data-list></div></section>`);
    US.$$('select', content).forEach(function (s) { s.required = false; });
    var listEl = US.$('[data-list]', content);

    async function load() {
      await US.load(listEl, function () { return US.get('/alerts', { severity: state.severity, history: state.history ? 'true' : '' }); }, function (alerts) {
        if (!alerts.length) { US.set(listEl, US.empty('No alerts', 'New alerts appear here as soon as they are raised.', 'alert')); return; }
        US.set(listEl, h`<ul class="list">${alerts.map(function (a) {
          return h`<li class="alert-row sev-${a.severity} ${a.read ? '' : 'unread'}">
            <div class="grow"><strong>${a.title}</strong><div>${a.message}</div>
              <div class="meta">${a.zoneName || 'Citywide'}, ${US.fmt.dateTime(a.createdAt)}${a.audience === 'STAFF' ? ', staff only' : ''}${a.active ? '' : ', inactive'}${a.expiresAt ? ', expires ' + US.fmt.dateTime(a.expiresAt) : ''}</div></div>
            <div class="row" style="align-items:flex-start">${US.badge('alert', a.severity)}
              ${a.read ? '' : h`<button type="button" class="btn btn-sm" data-read="${a.id}">Mark read</button>`}
              ${manage && a.active ? h`<button type="button" class="btn btn-sm btn-ghost" data-off="${a.id}">Deactivate</button>` : ''}</div></li>`;
        })}</ul>`);
        US.$$('[data-read]', listEl).forEach(function (b) {
          b.addEventListener('click', async function () {
            try { await US.post('/alerts/' + b.dataset.read + '/read'); load(); US.refreshUnread(); } catch (err) { US.fail(err); }
          });
        });
        US.$$('[data-off]', listEl).forEach(function (b) {
          b.addEventListener('click', async function () {
            if (!await US.confirm('Deactivate alert', 'The alert will no longer be shown to users.', 'Deactivate')) return;
            try { await US.post('/alerts/' + b.dataset.off + '/deactivate'); US.toast('Alert deactivated', 'ok'); load(); US.refreshUnread(); } catch (err) { US.fail(err); }
          });
        });
      });
    }

    US.$('[data-read-all]', content).addEventListener('click', async function () {
      try { await US.post('/alerts/read-all'); US.toast('All alerts marked as read', 'ok'); load(); US.refreshUnread(); } catch (err) { US.fail(err); }
    });
    US.$('[name="severity"]', content).addEventListener('change', function (e) { state.severity = e.target.value; load(); });
    var hist = US.$('[name="history"]', content);
    if (hist) hist.addEventListener('change', function () { state.history = hist.checked; load(); });
    var nb = US.$('[data-new]', content);
    if (nb) nb.addEventListener('click', async function () {
      var ref = await US.reference();
      US.modal({
        title: 'New alert',
        body: h`<form novalidate data-form><div class="form-error" role="alert" hidden></div><div class="form-grid">
          ${US.field({ name: 'title', label: 'Title', required: true, maxlength: 160, full: true })}
          ${US.field({ name: 'severity', label: 'Severity', type: 'select', options: ['INFO', 'WARNING', 'CRITICAL'], required: true, value: 'INFO' })}
          ${US.field({ name: 'audience', label: 'Audience', type: 'select', options: [{ value: 'PUBLIC', label: 'Public (residents and staff)' }, { value: 'STAFF', label: 'Staff only' }], required: true })}
          ${US.field({ name: 'zoneId', label: 'Zone', type: 'select', options: US.zoneOptions(ref), placeholder: 'Citywide', number: true })}
          ${US.field({ name: 'expiresInHours', label: 'Expires after (hours)', type: 'number', min: 1, max: 720 })}
          ${US.field({ name: 'message', label: 'Message', type: 'textarea', required: true, maxlength: 600, full: true })}</div></form>`,
        actions: [{ label: 'Cancel', close: true }, { label: 'Publish alert', kind: 'primary', onClick: async function (m, btn) {
          var r = await US.submit(US.$('[data-form]', m.body), btn, function (d) { return US.post('/alerts', d); }, 'Alert published');
          if (r) { m.close(); load(); US.refreshUnread(); }
        } }]
      });
    });
    await load();
  });
})();
