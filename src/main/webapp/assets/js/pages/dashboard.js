/* City overview: every figure comes from /api/dashboard/summary (computed from database records). */
(function () {
  'use strict';
  var US = window.US, h = US.html;

  US.page(async function (ctx) {
    var content = US.$('#content');
    var days = 14;

    US.set(content, h`
      <div class="page-head">
        <h1>City overview<span class="sub" data-sub>Loading current city state…</span></h1>
        <div class="page-actions">
          <div class="segmented" role="group" aria-label="Trend range">
            <button type="button" data-days="7" aria-pressed="false">7 days</button>
            <button type="button" data-days="14" aria-pressed="true">14 days</button>
            <button type="button" data-days="30" aria-pressed="false">30 days</button>
          </div>
          <button type="button" class="btn" data-refresh>${US.raw(US.icon('refresh'))}Refresh</button>
          <a class="btn btn-primary" href="${US.url('/app/incidents.html#new')}">${US.raw(US.icon('plus'))}Report incident</a>
        </div>
      </div>
      <div data-body></div>`);
    var body = US.$('[data-body]', content);

    async function load() {
      US.loading(body, 8);
      try {
        // The map is secondary: if /twin fails the rest of the overview still renders.
        var res = await Promise.all([US.get('/dashboard/summary', { days: days }),
          US.get('/twin').catch(function (err) { return { error: err }; })]);
        render(res[0], res[1]);
      } catch (err) {
        US.errorBox(body, err, load);
      }
    }

    function render(d, twin) {
      US.setTitle(d.cityName);
      US.$('[data-sub]', content).textContent = d.cityName + ' · real-time urban intelligence, calculated ' + US.fmt.dateTime(d.generatedAt) + ' from live records';
      var k = d.kpis, tr = d.trends;
      var critical = twin && !twin.error ? twin.incidents.filter(function (i) { return i.severity === 'CRITICAL'; }).length : null;
      US.set(body, h`
        <div class="dash-top" style="margin-bottom:16px">
          <section class="kpi health-tile" aria-labelledby="h-health">
            <div class="kpi-label" id="h-health">City Health Score</div>
            <div class="health-mini"><div class="health-gauge mini"><div data-gauge></div>
              <div class="health-score"><span class="value num">${d.health.score}</span><span class="grade">${d.health.grade}</span></div></div></div>
            <div class="kpi-note">Weighted from ${d.health.components.length} measured components</div>
          </section>
          ${kpi('Active incidents', k.activeIncidents, k.awaitingDispatch + ' awaiting dispatch', k.activeIncidents ? 'is-amber' : 'is-go', 'incident',
            US.charts.spark(tr.incidentsCreated.map(v), k.activeIncidents ? '--amber' : '--go'))}
          ${kpi('Critical incidents', k.criticalIncidents, 'Severity CRITICAL, still active', k.criticalIncidents ? 'is-red' : 'is-go', 'alert', '')}
          ${kpi('Open complaints', k.openComplaints, k.overdueComplaints + ' overdue', k.overdueComplaints ? 'is-amber' : 'is-violet', 'complaint',
            US.charts.spark(tr.complaintsCreated.map(v), '--violet'))}
          ${kpi('Resources available', k.resourcesAvailable + ' / ' + k.resourcesTotal, 'Readiness ' + k.readinessPct + '% (target ' + k.readinessTargetPct + '%)', k.readinessPct < k.readinessTargetPct ? 'is-red' : 'is-go', 'resource',
            US.raw('<div class="meter kpi-meter" role="img" aria-label="Readiness ' + k.readinessPct + '%"><span style="width:' + Math.max(0, Math.min(100, k.readinessPct)) + '%;background:' + US.cssVar(k.readinessPct < k.readinessTargetPct ? '--red' : '--go') + '"></span></div>'))}
          ${kpi('Average congestion', k.averageCongestionPct == null ? '—' : k.averageCongestionPct + '%', k.severeRoads + ' severe, ' + k.closedRoads + ' closed', k.severeRoads ? 'is-amber' : 'is-go', 'traffic',
            US.charts.spark(tr.trafficCongestionPct.map(v), k.severeRoads ? '--amber' : '--line'))}
        </div>

        <div class="grid dash-mid" style="margin-bottom:16px">
          <section class="panel accent" aria-labelledby="h-metrics">
            <div class="panel-head"><h2 id="h-metrics">Key metrics</h2><span class="hint">City health components</span></div>
            <div class="panel-body components">${d.health.components.map(function (c) {
              return h`<div class="component-row"><span class="name">${c.label} <span class="muted small">(${Math.round(c.weight * 100)}%)</span></span>
                <span class="score">${c.score}</span>
                <div class="meter" role="img" aria-label="${c.label} ${c.score} of 100"><span style="width:${c.score}%;background:${meterGrad(c.score)}"></span></div>
                <span class="why">${c.explanation}</span></div>`;
            })}</div>
          </section>
          <section class="panel" aria-labelledby="h-map">
            <div class="panel-head"><h2 id="h-map">City map overview</h2><a class="hint" href="${US.url('/app/twin.html')}">Open digital twin</a></div>
            <div class="panel-body">
              <div class="citymap" data-citymap><div data-citymap-svg></div></div>
              <div class="citymap-foot" data-citymap-foot></div>
            </div>
          </section>
          <section class="panel" aria-labelledby="h-alerts">
            <div class="panel-head"><h2 id="h-alerts">Critical alerts</h2><a class="hint" href="${US.url('/app/alerts.html')}">View all</a></div>
            <div class="panel-body flush">${d.criticalAlerts.length ? US.raw('<ul class="list">' + d.criticalAlerts.map(function (a) {
              return US.str(h`<li class="alert-row sev-${a.severity}"><div class="grow"><strong>${a.title}</strong>
                <div class="small">${a.message}</div><div class="meta">${a.zoneName || 'Citywide'}, ${US.fmt.ago(a.createdAt)}</div></div></li>`);
            }).join('') + '</ul>') : US.empty('No warnings right now', 'Critical and warning alerts appear here.', 'check')}</div>
          </section>
        </div>

        <div class="grid grid-3" style="margin-bottom:16px">
          <section class="panel"><div class="panel-head"><h2>Incidents</h2><span class="hint">Reported vs resolved per day</span></div>
            <div class="panel-body"><div data-chart-incidents></div></div></section>
          <section class="panel"><div class="panel-head"><h2>Traffic congestion</h2><span class="hint">Daily average, % of capacity</span></div>
            <div class="panel-body"><div data-chart-traffic></div></div></section>
          <section class="panel"><div class="panel-head"><h2>Complaints</h2><span class="hint">Submitted per day</span></div>
            <div class="panel-body"><div data-chart-complaints></div></div></section>
        </div>

        <div class="grid grid-3" style="margin-bottom:16px">
          <section class="panel span-2"><div class="panel-head"><h2>Zone status</h2><a class="hint" href="${US.url('/app/twin.html')}">Open digital twin</a></div>
            <div class="panel-body"><div class="zone-tiles">${d.zones.map(zoneTile)}</div></div></section>
          <section class="panel"><div class="panel-head"><h2>Dispatch queue</h2><a class="hint" href="${US.url('/app/incidents.html?tab=queue')}">Full queue</a></div>
            <div class="panel-body flush">${d.priorityQueue.length ? US.raw('<ol class="list">' + d.priorityQueue.map(function (q) {
              return US.str(h`<li><span class="num muted">${q.position}</span><div class="grow">
                <a class="item-link" href="${US.url('/app/incidents.html?focus=' + q.incident.id)}">${q.incident.title}</a>
                <div class="meta">${q.incident.referenceCode}, ${q.incident.zoneName}</div><div class="meta">${q.reason}</div></div>
                ${US.badge('severity', q.incident.severity)}</li>`);
            }).join('') + '</ol>') : US.empty('Nothing waiting', 'Every active incident has a resource assigned.', 'check')}</div></section>
        </div>

        <div class="grid grid-3">
          <section class="panel"><div class="panel-head"><h2>Resource readiness</h2><a class="hint" href="${US.url('/app/resources.html')}">Resources</a></div>
            <div class="panel-body components">${d.readiness.byType.map(function (t) {
              return h`<div class="component-row"><span class="name">${t.label}</span><span class="score">${t.available}/${t.total}</span>
                <div class="meter"><span style="width:${t.readinessPct}%;background:${US.cssVar(t.belowTarget ? '--red' : '--go')}"></span></div>
                <span class="why">${t.readinessPct}% ready, ${t.assigned} assigned, ${t.maintenance} in maintenance${t.belowTarget ? ', below target' : ''}</span></div>`;
            })}</div></section>
          <section class="panel"><div class="panel-head"><h2>Recent activity</h2><a class="hint" href="${US.url('/app/activity.html')}">Activity log</a></div>
            <div class="panel-body flush">${d.recentActivity.length ? US.raw('<ul class="list">' + d.recentActivity.map(function (a) {
              return US.str(h`<li><div class="grow"><strong>${US.label(a.action)}</strong><div class="small">${a.details || ''}</div>
                <div class="meta">${a.actorName}, ${US.fmt.ago(a.createdAt)}</div></div></li>`);
            }).join('') + '</ul>') : US.empty('No activity yet', '')}</div></section>
          <section class="panel"><div class="panel-head"><h2>Recent simulations</h2><a class="hint" href="${US.url('/app/simulations.html')}">Run a scenario</a></div>
            <div class="panel-body flush">${d.recentSimulations.length ? US.raw('<ul class="list">' + d.recentSimulations.map(function (s) {
              return US.str(h`<li><div class="grow"><a class="item-link" href="${US.url('/app/simulations.html?run=' + s.id)}">${s.scenarioName}${s.runMode === 'SWEEP' ? ' sweep' : ''}</a>
                <div class="small">${s.summary}</div><div class="meta">${s.runByName}, ${US.fmt.ago(s.createdAt)}</div></div>
                ${US.badge('risk', s.riskLevel, Math.round(s.impactScore) + ' ' + US.label(s.riskLevel))}</li>`);
            }).join('') + '</ul>') : US.empty('No simulations yet', 'Run a what-if scenario to see it here.', 'simulation')}</div></section>
        </div>`);

      US.charts.gauge(US.$('[data-gauge]', body), d.health.score);
      var mapEl = US.$('[data-citymap-svg]', body), foot = US.$('[data-citymap-foot]', body);
      if (twin && !twin.error) {
        US.charts.cityMap(mapEl, twin, { label: twin.cityName + ' city map: zones, roads by traffic level, incidents and units' });
        var avail = twin.resources.filter(function (r) { return r.status === 'AVAILABLE'; }).length;
        US.set(foot, h`<span><i style="background:${US.cssVar('--red')};color:${US.cssVar('--red')}"></i>${twin.incidents.length} active incidents (${critical} critical)</span>
          <span><i style="background:${US.cssVar('--go')};color:${US.cssVar('--go')}"></i>${avail} of ${twin.resources.length} units available</span>
          <span><i style="background:${US.cssVar('--violet')};color:${US.cssVar('--violet')}"></i>${US.fmt.num(k.population)} residents in ${d.zones.length} zones</span>
          <span class="spacer"></span><span>Illustrative schematic of live records</span>`);
      } else {
        US.errorBox(mapEl, twin && twin.error, load);
        US.set(foot, h`<span>${US.fmt.num(k.population)} residents in ${d.zones.length} zones</span>`);
      }
      var labels = tr.incidentsCreated.map(function (p) { return US.fmt.day(p.date); });
      US.charts.line(US.$('[data-chart-incidents]', body), {
        labels: labels, label: 'Incidents reported and resolved per day',
        series: [{ name: 'Reported', color: '--orange', values: tr.incidentsCreated.map(v) },
          { name: 'Resolved', color: '--go', values: tr.incidentsResolved.map(v), area: false }]
      });
      US.charts.line(US.$('[data-chart-traffic]', body), {
        labels: labels, unit: '%', max: 100, legend: true, label: 'Average traffic congestion per day',
        series: [{ name: 'Average congestion', color: '--line', values: tr.trafficCongestionPct.map(v) }]
      });
      US.charts.bars(US.$('[data-chart-complaints]', body), {
        labels: labels, values: tr.complaintsCreated.map(v), color: '--violet', label: 'Complaints submitted per day'
      });
    }

    function meterGrad(score) {
      var c = US.cssVar(score >= 80 ? '--go' : score >= 60 ? '--line' : score >= 40 ? '--amber' : '--red');
      return 'linear-gradient(90deg, ' + c + ', ' + US.cssVar(score >= 60 ? '--sky' : '--orange') + ')';
    }
    function v(p) { return p.value; }
    function kpi(label, value, note, cls, icon, extra) {
      return h`<div class="kpi ${cls || ''}"><span class="kpi-icon" aria-hidden="true">${US.raw(US.icon(icon))}</span><div class="kpi-label">${label}</div>
        <div class="kpi-value">${value}</div><div class="kpi-note">${note}</div>${extra ? (typeof extra === 'string' ? US.raw(extra) : extra) : ''}</div>`;
    }
    function zoneTile(z) {
      return h`<a class="zone-tile" style="text-decoration:none;color:inherit" href="${US.url('/app/twin.html?zone=' + z.zone.id)}">
        <div class="top"><span class="zname">${z.zone.name}</span><span class="zscore" title="Zone health score">${z.health.score}</span></div>
        <div>${US.badge('grade', z.health.grade)} ${US.badge('traffic', z.worstTraffic, 'Traffic ' + US.label(z.worstTraffic).toLowerCase())}</div>
        <div class="facts"><span>${z.activeIncidents} incident${z.activeIncidents === 1 ? '' : 's'}</span>
          <span>${z.resourcesAvailable}/${z.resourcesTotal} units ready</span><span>${z.openComplaints} open complaint${z.openComplaints === 1 ? '' : 's'}</span></div></a>`;
    }

    US.$$('[data-days]', content).forEach(function (b) {
      b.addEventListener('click', function () {
        days = Number(b.dataset.days);
        US.$$('[data-days]', content).forEach(function (x) { x.setAttribute('aria-pressed', x === b ? 'true' : 'false'); });
        load();
      });
    });
    US.$('[data-refresh]', content).addEventListener('click', load);
    document.addEventListener('us:theme', load);
    await load();
  });
})();
