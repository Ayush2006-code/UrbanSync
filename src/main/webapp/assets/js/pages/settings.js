/* Administrative settings (ADMIN): each value is validated on the server and audited. */
(function () {
  'use strict';
  var US = window.US, h = US.html;

  US.page(async function () {
    var content = US.$('#content');
    US.set(content, h`<div class="page-head"><h1>Settings<span class="sub">Thresholds and values used by the dashboards, alerts and simulations</span></h1></div>
      <div class="stack" data-list></div>`);
    var listEl = US.$('[data-list]', content);
    async function load() {
      await US.load(listEl, function () { return US.get('/admin/settings'); }, function (settings) {
        US.set(listEl, settings.map(function (s) {
          return h`<form class="panel" data-key="${s.key}" novalidate><div class="panel-body grid grid-3" style="align-items:end">
            <div class="span-2"><h2 style="font-size:1rem">${s.label}</h2><p class="small muted" style="margin:4px 0 0">${s.description}</p>
              <p class="small muted" style="margin:4px 0 0">Last changed ${US.fmt.dateTime(s.updatedAt)}</p></div>
            <div class="stack" style="gap:8px"><div class="form-error" role="alert" hidden></div>
              ${US.field({ name: 'value', label: 'Value', value: s.value, required: true, maxlength: 80, type: s.valueType === 'STRING' ? 'text' : 'text' })}
              <div><button class="btn btn-sm btn-primary" type="submit">Save</button></div></div></div></form>`;
        }));
        US.$$('[data-key]', listEl).forEach(function (f) {
          f.addEventListener('submit', async function (e) {
            e.preventDefault();
            var r = await US.submit(f, f.querySelector('button'), function (d) { return US.put('/admin/settings/' + f.dataset.key, { value: d.value }); }, 'Setting saved');
            if (r) load();
          });
        });
      });
    }
    await load();
  });
})();
