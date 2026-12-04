/* Profile: personal details, display preferences and password change (every role). */
(function () {
  'use strict';
  var US = window.US, h = US.html;

  US.page(async function () {
    var content = US.$('#content');
    var ref = await US.reference();
    var p = await US.get('/profile');
    var compact = false;
    try { compact = localStorage.getItem('us.compact') === 'true'; } catch (e) { /* ignore */ }

    US.set(content, h`
      <div class="page-head"><h1>Profile<span class="sub">${p.email}, ${p.roleLabel}</span></h1></div>
      <div class="grid grid-2">
        <form class="panel" data-details novalidate><div class="panel-head"><h2>Your details</h2></div><div class="panel-body stack">
          <div class="form-error" role="alert" hidden></div>
          ${US.field({ name: 'fullName', label: 'Full name', required: true, maxlength: 120, value: p.fullName })}
          ${US.field({ name: 'phone', label: 'Phone', maxlength: 20, value: p.phone })}
          ${US.field({ name: 'homeZoneId', label: 'Home zone', type: 'select', options: US.zoneOptions(ref), value: p.homeZoneId, placeholder: 'Not set', number: true })}
          <p class="small muted" style="margin:0">Your email and role can only be changed by an administrator.</p>
          <div><button class="btn btn-primary" type="submit">Save details</button></div></div></form>
        <div class="stack">
          <form class="panel" data-prefs novalidate><div class="panel-head"><h2>Display</h2></div><div class="panel-body stack">
            <div class="form-error" role="alert" hidden></div>
            <fieldset style="border:0;padding:0;margin:0"><legend class="label" style="margin-bottom:6px">Theme</legend>
              <div class="row">${['system', 'light', 'dark'].map(function (t) {
                return h`<label class="check"><input type="radio" name="theme" value="${t}" ${p.theme === t ? US.raw('checked') : ''}> ${t === 'system' ? 'Match my device' : US.label(t)}</label>`;
              })}</div></fieldset>
            <label class="check"><input type="checkbox" name="compactTables" ${compact ? US.raw('checked') : ''}> Compact tables</label>
            <div><button class="btn" type="submit">Save display settings</button></div></div></form>
          <form class="panel" data-password novalidate><div class="panel-head"><h2>Change password</h2></div><div class="panel-body stack">
            <div class="form-error" role="alert" hidden></div>
            ${US.field({ name: 'currentPassword', label: 'Current password', type: 'password', required: true, autocomplete: 'current-password', maxlength: 200 })}
            ${US.field({ name: 'newPassword', label: 'New password', type: 'password', required: true, autocomplete: 'new-password', maxlength: 72,
              help: 'At least 10 characters with upper-case, lower-case letters and a digit.' })}
            <div><button class="btn" type="submit">Change password</button></div></div></form>
        </div>
      </div>`);

    var details = US.$('[data-details]', content);
    details.addEventListener('submit', async function (e) {
      e.preventDefault();
      var data = US.formData(details);
      if (!('phone' in data)) data.phone = null;
      if (!('homeZoneId' in data)) data.homeZoneId = null;
      var r = await US.submit(details, details.querySelector('button'), function () { return US.put('/profile', data); }, 'Details saved');
      if (r) { var n = US.$('.sidebar-user-text strong'); if (n) n.textContent = r.fullName; }
    });
    var prefs = US.$('[data-prefs]', content);
    prefs.addEventListener('submit', async function (e) {
      e.preventDefault();
      var r = await US.submit(prefs, prefs.querySelector('button'), function (d) { return US.put('/profile/preferences', d); }, 'Display settings saved');
      if (r) {
        try { localStorage.setItem('us.theme', r.theme); localStorage.setItem('us.compact', String(r.compactTables)); } catch (err) { /* ignore */ }
        location.reload();
      }
    });
    var pw = US.$('[data-password]', content);
    pw.addEventListener('submit', async function (e) {
      e.preventDefault();
      var r = await US.submit(pw, pw.querySelector('button'), function (d) { return US.post('/profile/password', d); }, 'Password changed');
      if (r) pw.reset();
    });
  });
})();
