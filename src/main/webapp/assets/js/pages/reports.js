/* Reports: CSV exports of each dataset. The server checks permissions and applies the same filters as list screens. */
(function () {
  'use strict';
  var US = window.US, h = US.html;

  var REPORTS = [
    { type: 'incidents', title: 'Incidents', text: 'Reference, category, severity, status, zone, assigned units and resolution time.', perm: 'INCIDENT_VIEW',
      filters: [{ name: 'scope', label: 'Incidents', options: [{ value: 'all', label: 'All incidents' }, { value: 'active', label: 'Active only' }, { value: 'closed', label: 'Closed only' }] }, 'days'] },
    { type: 'complaints', title: 'Complaints', text: 'Every complaint with category, priority, status, resident and resolution.', perm: 'COMPLAINT_VIEW_ALL',
      filters: [{ name: 'openOnly', label: 'Complaints', options: [{ value: '', label: 'All complaints' }, { value: 'true', label: 'Open only' }] }, 'days'] },
    { type: 'resources', title: 'Resources', text: 'Units with type, status, home zone, current incident and last maintenance.', perm: 'RESOURCE_VIEW', filters: [] },
    { type: 'roads', title: 'Traffic', text: 'Roads with capacity, current volume, congestion percentage, level and status.', perm: 'TRAFFIC_VIEW', filters: [] },
    { type: 'activity', title: 'Activity log', text: 'Audit trail entries you are allowed to see.', perm: 'ACTIVITY_VIEW_OPERATIONAL', filters: ['days'] },
    { type: 'simulations', title: 'Simulation history', text: 'Every stored scenario run with impact score, risk level and summary.', perm: 'SIMULATION_VIEW', filters: [] }
  ];
  var DAYS = { name: 'days', label: 'Period', options: [{ value: '', label: 'All time' }, { value: 7, label: 'Last 7 days' }, { value: 30, label: 'Last 30 days' }, { value: 90, label: 'Last 90 days' }] };

  US.page(async function () {
    var content = US.$('#content');
    var visible = REPORTS.filter(function (r) { return US.can(r.perm); });
    US.set(content, h`
      <div class="page-head"><h1>Reports<span class="sub">Download current records as CSV files for Excel or Google Sheets</span></h1></div>
      <div class="grid grid-3">${visible.map(function (r) {
        return h`<form class="panel" data-report="${r.type}" novalidate>
          <div class="panel-head"><h2>${r.title}</h2></div>
          <div class="panel-body stack"><p class="small muted" style="margin:0">${r.text}</p>
            ${r.filters.map(function (f) {
              var spec = f === 'days' ? DAYS : f;
              return US.field({ name: spec.name, label: spec.label, type: 'select', options: spec.options, required: true });
            })}
            <div><button class="btn btn-primary" type="submit">${US.raw(US.icon('download'))}Download CSV</button></div></div></form>`;
      })}</div>
      <p class="small muted" style="margin-top:16px">Exports are limited to 5,000 rows and are recorded in the activity log. Values that a spreadsheet could treat as formulas are neutralised.</p>`);
    US.$$('[data-report]', content).forEach(function (form) {
      US.$$('select', form).forEach(function (s) { s.required = false; });
      form.addEventListener('submit', async function (e) {
        e.preventDefault();
        var btn = form.querySelector('button');
        btn.disabled = true; btn.setAttribute('aria-busy', 'true');
        try { await US.download('/reports/' + form.dataset.report + '.csv', US.formData(form)); } catch (err) { US.fail(err); }
        finally { btn.disabled = false; btn.setAttribute('aria-busy', 'false'); }
      });
    });
  });
})();
