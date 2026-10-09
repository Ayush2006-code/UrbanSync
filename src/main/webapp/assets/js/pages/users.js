/* User administration (ADMIN): accounts, roles, activation and one-time password reset links. */
(function () {
  'use strict';
  var US = window.US, h = US.html;

  US.page(async function (ctx) {
    var content = US.$('#content');
    var ref = await US.reference();
    US.set(content, h`
      <div class="page-head"><h1>Users<span class="sub">Accounts that can sign in to UrbanSync</span></h1>
        <div class="page-actions"><button type="button" class="btn btn-primary" data-new>${US.raw(US.icon('plus'))}Add user</button></div></div>
      <section class="panel"><div data-table></div></section>`);
    var tableEl = US.$('[data-table]', content);

    async function load() {
      await US.load(tableEl, function () { return US.get('/admin/users'); }, function (users) {
        US.table(tableEl, { rows: users, emptyTitle: 'No users', onRow: openUser, columns: [
          { label: 'Name', render: function (u) { return h`<span class="title-cell">${u.fullName}<small>${u.email}</small></span>`; } },
          { label: 'Role', render: function (u) { return US.badge('role', u.role, u.roleLabel); } },
          { label: 'Home zone', className: 'hide-sm', render: function (u) { return u.homeZoneName || '—'; } },
          { label: 'Status', render: function (u) { return u.active ? US.badge('resourceStatus', 'AVAILABLE', 'Active') : US.badge('resourceStatus', 'OFFLINE', 'Inactive'); } },
          { label: 'Account', className: 'hide-sm', render: function (u) { return u.demoAccount ? US.badge('priority', 'MEDIUM', 'Demo') : 'Standard'; } },
          { label: 'Last sign-in', className: 'hide-sm', render: function (u) { return US.fmt.ago(u.lastLoginAt); } }] });
      });
    }

    function openUser(u) {
      US.modal({
        title: u.fullName,
        body: h`<dl class="dl" style="margin-bottom:16px"><dt>Email</dt><dd>${u.email}</dd><dt>Phone</dt><dd>${u.phone || '—'}</dd>
            <dt>Created</dt><dd>${US.fmt.date(u.createdAt)}</dd><dt>Demo account</dt><dd>${u.demoAccount ? 'Yes (blocked in production mode)' : 'No'}</dd></dl>
          <form novalidate data-access class="stack"><div class="form-error" role="alert" hidden></div><div class="form-grid">
            ${US.field({ name: 'role', label: 'Role', type: 'select', options: ['ADMIN', 'PLANNER', 'RESIDENT'], value: u.role, required: true })}
            ${US.field({ name: 'active', label: 'Status', type: 'select', options: [{ value: 'true', label: 'Active' }, { value: 'false', label: 'Inactive (cannot sign in)' }], value: String(u.active), required: true })}
          </div></form>
          <div class="panel panel-body" style="margin-top:16px"><h3>Password reset link</h3>
            <p class="small muted">Creates a single-use link valid for 30 minutes. Give it to the user through a trusted channel.</p>
            <button type="button" class="btn btn-sm" data-link>${US.raw(US.icon('link'))}Create reset link</button><div data-link-out style="margin-top:10px"></div></div>`,
        actions: [{ label: 'Close', close: true }, { label: 'Save access', kind: 'primary', onClick: async function (m, btn) {
          var r = await US.submit(US.$('[data-access]', m.body), btn, function (d) {
            return US.post('/admin/users/' + u.id + '/access', { role: d.role, active: d.active === 'true' });
          }, 'Access updated');
          if (r) { m.close(); load(); }
        } }],
        onOpen: function (m) {
          US.$('[data-link]', m.body).addEventListener('click', async function (e) {
            var b = e.currentTarget; b.disabled = true;
            try {
              var r = await US.post('/admin/users/' + u.id + '/reset-link');
              US.set(US.$('[data-link-out]', m.body), h`<label class="label" for="rl">Link (shown once)</label>
                <div class="row"><input class="input" id="rl" readonly value="${r.link}" style="flex:1"><button type="button" class="btn btn-sm" data-copy>Copy</button></div>`);
              US.$('[data-copy]', m.body).addEventListener('click', function () {
                var input = US.$('#rl', m.body); input.select();
                (navigator.clipboard ? navigator.clipboard.writeText(input.value) : Promise.reject()).then(function () { US.toast('Link copied', 'ok'); }, function () { document.execCommand('copy'); });
              });
            } catch (err) { US.fail(err); b.disabled = false; }
          });
        }
      });
    }

    US.$('[data-new]', content).addEventListener('click', function () {
      US.modal({
        title: 'Add user',
        body: h`<form novalidate data-form><div class="form-error" role="alert" hidden></div><div class="form-grid">
          ${US.field({ name: 'fullName', label: 'Full name', required: true, maxlength: 120 })}
          ${US.field({ name: 'email', label: 'Email', type: 'email', required: true, maxlength: 190, autocomplete: 'off' })}
          ${US.field({ name: 'role', label: 'Role', type: 'select', options: ['RESIDENT', 'PLANNER', 'ADMIN'], required: true })}
          ${US.field({ name: 'homeZoneId', label: 'Home zone', type: 'select', options: US.zoneOptions(ref), placeholder: 'None', number: true })}
          ${US.field({ name: 'phone', label: 'Phone', maxlength: 20 })}
          ${US.field({ name: 'password', label: 'Temporary password', type: 'password', required: true, maxlength: 72, autocomplete: 'new-password',
            help: 'At least 10 characters with upper-case, lower-case and a digit. Ask the user to change it after signing in.' })}
        </div></form>`,
        actions: [{ label: 'Cancel', close: true }, { label: 'Create user', kind: 'primary', onClick: async function (m, btn) {
          var r = await US.submit(US.$('[data-form]', m.body), btn, function (d) { return US.post('/admin/users', d); }, 'User created');
          if (r) { m.close(); load(); }
        } }]
      });
    });
    await load();
  });
})();
