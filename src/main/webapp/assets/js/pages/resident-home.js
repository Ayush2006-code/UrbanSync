/* Resident home: public city information, public alerts and a summary of the resident's own complaints. */
(function () {
  'use strict';
  var US = window.US, h = US.html;

  US.page(async function (ctx) {
    var content = US.$('#content');
    var first = (ctx.user.fullName || '').split(' ')[0];
    US.set(content, h`
      <div class="page-head"><h1>Hello, ${first}<span class="sub" data-sub>City conditions right now</span></h1>
        <div class="page-actions"><a class="btn btn-primary" href="${US.url('/app/resident/complaints.html#new')}">${US.raw(US.icon('plus'))}Report a problem</a></div></div>
      <div data-body></div>`);
    var body = US.$('[data-body]', content);

    await US.load(body, function () {
      return Promise.all([US.get('/dashboard/public'), US.get('/complaints/counts')]);
    }, function (res) {
      var d = res[0], counts = res[1];
      US.setTitle(d.cityName);
      US.$('[data-sub]', content).textContent = d.cityName + ', updated ' + US.fmt.dateTime(d.generatedAt);
      var open = (counts.SUBMITTED || 0) + (counts.UNDER_REVIEW || 0) + (counts.IN_PROGRESS || 0);
      US.set(body, h`
        <div class="kpis" style="margin-bottom:16px">
          <div class="kpi is-violet"><div class="kpi-label">Your open complaints</div><div class="kpi-value">${open}</div><div class="kpi-note"><a href="${US.url('/app/resident/complaints.html')}">View my complaints</a></div></div>
          <div class="kpi is-go"><div class="kpi-label">Your resolved complaints</div><div class="kpi-value">${counts.RESOLVED || 0}</div><div class="kpi-note">${counts.REJECTED || 0} closed without action</div></div>
          <div class="kpi ${d.roadDisruptions.length ? 'is-amber' : 'is-go'}"><div class="kpi-label">Road disruptions</div><div class="kpi-value">${d.roadDisruptions.length}</div><div class="kpi-note">closed or restricted roads</div></div>
          <div class="kpi"><div class="kpi-label">Response units on duty</div><div class="kpi-value">${d.resourcesOnDuty}</div><div class="kpi-note">${d.activeIncidentTotal} incidents being handled</div></div>
        </div>
        <div class="grid grid-3">
          <section class="panel span-2"><div class="panel-head"><h2>Traffic by zone</h2><span class="hint">Worst current level on roads in each zone</span></div>
            <div class="panel-body"><div class="zone-tiles">${d.zones.map(function (z) {
              return h`<div class="zone-tile"><div class="top"><span class="zname">${z.name}</span></div>
                <div>${US.badge('traffic', z.traffic, 'Traffic ' + US.label(z.traffic).toLowerCase())}</div>
                <div class="facts"><span>${z.activeIncidents} incident${z.activeIncidents === 1 ? '' : 's'} being handled</span></div></div>`;
            })}</div></div></section>
          <section class="panel"><div class="panel-head"><h2>Public alerts</h2><a class="hint" href="${US.url('/app/alerts.html')}">All alerts</a></div>
            <div class="panel-body flush">${d.alerts.length ? US.raw('<ul class="list">' + d.alerts.map(function (a) {
              return US.str(h`<li class="alert-row sev-${a.severity}"><div class="grow"><strong>${a.title}</strong><div class="small">${a.message}</div>
                <div class="meta">${a.zoneName || 'Citywide'}, ${US.fmt.ago(a.createdAt)}</div></div></li>`);
            }).join('') + '</ul>') : US.empty('No public alerts', 'Alerts for residents will appear here.', 'alert')}</div></section>
        </div>
        <section class="panel" style="margin-top:16px"><div class="panel-head"><h2>Road disruptions</h2></div>
          <div class="panel-body flush">${d.roadDisruptions.length ? US.raw('<ul class="list">' + d.roadDisruptions.map(function (r) {
            return US.str(h`<li><div class="grow"><strong>${r.name}</strong><div class="meta">${r.zones}${r.reason ? ': ' + r.reason : ''}</div></div>${US.badge('roadStatus', r.status)}</li>`);
          }).join('') + '</ul>') : US.empty('All roads are open', '')}</div></section>`);
    });
  });
})();
